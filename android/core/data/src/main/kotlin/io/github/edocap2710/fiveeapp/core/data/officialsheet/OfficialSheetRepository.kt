package io.github.edocap2710.fiveeapp.core.data.officialsheet

import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.sheet.SheetDetection
import io.github.edocap2710.fiveeapp.core.sheet.SheetEdition
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplate
import io.github.edocap2710.fiveeapp.core.sheet.pdf.FillResult
import io.github.edocap2710.fiveeapp.core.sheet.pdf.SheetPdf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant

/** A blank official sheet the user gave the app. */
data class ImportedSheet(
    val edition: RulesEdition,
    val sizeBytes: Long,
    val importedAt: Instant,
)

/** Outcome of [OfficialSheetRepository.import]. */
sealed interface SheetImport {
    /** Recognised and kept, instead of an earlier one of the same edition. */
    data class Imported(
        val edition: RulesEdition,
    ) : SheetImport

    /** Nothing changed. */
    data class Rejected(
        val reason: SheetRejection,
    ) : SheetImport
}

/** Why a file cannot serve as a blank official sheet. */
enum class SheetRejection {
    /** The file could not be read, or there is no room to keep it. */
    Unreadable,
    NotAPdf,

    /** A PDF that is cut short or broken. */
    Damaged,
    Encrypted,

    /** A PDF without form fields, such as the print-only version of the sheet. */
    NoFields,

    /** A sheet already filled by this app. */
    AlreadyFilled,

    /** A form that is neither official sheet. */
    NotACharacterSheet,
}

/** Parts of an official sheet, to tell the user where something was lost. */
enum class SheetSection { Identity, Numbers, Attacks, Spells, Proficiencies, Features, Equipment, Roleplay }

/** What the user should know about a filled sheet. */
data class SheetNotes(
    /** Attacks that had no row left and are listed as text. */
    val attacksInText: Int = 0,
    /** Spells that had no row left and are listed with the features. */
    val spellsInText: Int = 0,
    /** Sections whose text was too long even in the smallest print and was cut. */
    val cut: Set<SheetSection> = emptySet(),
    /** Sections with characters the sheet's font does not have, printed as question marks. */
    val unprintable: Set<SheetSection> = emptySet(),
    /** True if the imported file lacks some of the sheet's boxes. */
    val incompleteForm: Boolean = false,
)

/** Outcome of [OfficialSheetRepository.fill]. */
sealed interface SheetFilling {
    data class Filled(
        val notes: SheetNotes,
    ) : SheetFilling

    /** The blank sheet of the character's edition is not there. */
    data object NoBlankSheet : SheetFilling

    /** The sheet could not be written (no room left, or the stored blank sheet is broken). */
    data object Failed : SheetFilling
}

/**
 * The official character sheets. They belong to Wizards of the Coast, so the app does not include them: the user
 * imports the blank PDF of each edition once and the app fills a copy of it, never the stored file.
 *
 * All functions are main-safe.
 */
interface OfficialSheetRepository {
    /** The imported blank sheets, at most one per edition. */
    val sheets: Flow<Map<RulesEdition, ImportedSheet>>

    /** Recognises the PDF that [open] gives (null when it cannot be opened) and keeps it for its edition. */
    suspend fun import(open: () -> InputStream?): SheetImport

    suspend fun remove(edition: RulesEdition)

    /** Writes the official sheet of the edition of [sheet] to [output], filled with the character. */
    suspend fun fill(
        sheet: CharacterSheetModel,
        output: File,
    ): SheetFilling
}

/** Keeps the blank sheets as files of [directory], which is private to the app and left out of backups. */
internal class FileOfficialSheetRepository(
    private val directory: File,
    private val pdf: () -> SheetPdf,
    private val portraits: suspend (PortraitRef) -> Portrait?,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : OfficialSheetRepository {
    private val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val mutex = Mutex()

    override val sheets: Flow<Map<RulesEdition, ImportedSheet>> =
        changes.onStart { emit(Unit) }.map { stored() }.flowOn(io)

    private fun stored(): Map<RulesEdition, ImportedSheet> =
        RulesEdition.entries
            .associateWith(::fileOf)
            .filterValues(File::isFile)
            .mapValues { (edition, file) ->
                ImportedSheet(edition, file.length(), Instant.ofEpochMilli(file.lastModified()))
            }

    private fun fileOf(edition: RulesEdition): File =
        File(directory, if (edition == RulesEdition.Edition2014) "sheet-2014.pdf" else "sheet-2024.pdf")

    override suspend fun import(open: () -> InputStream?): SheetImport =
        change {
            val candidate = File(directory, "import.tmp")
            try {
                keep(candidate, open)
            } catch (_: IOException) {
                SheetImport.Rejected(SheetRejection.Unreadable)
            } catch (_: SecurityException) {
                // The permission to read a picked file ends with the activity that picked it.
                SheetImport.Rejected(SheetRejection.Unreadable)
            } finally {
                candidate.delete()
            }
        }

    /** Copies the file before reading it, so what is kept is exactly what was recognised. */
    private fun keep(
        candidate: File,
        open: () -> InputStream?,
    ): SheetImport {
        directory.mkdirs()
        val input = open() ?: return SheetImport.Rejected(SheetRejection.Unreadable)
        val complete = input.use { source -> candidate.outputStream().use { source.copyAtMost(MAX_BYTES, it) } }
        // No character sheet is this large, and reading it could take all the memory.
        if (!complete) return SheetImport.Rejected(SheetRejection.NotACharacterSheet)
        val detection = candidate.inputStream().use(::detect)
        val rejection = detection.rejection(candidate)
        if (rejection != null) return SheetImport.Rejected(rejection)
        val edition = (detection as SheetDetection.Recognized).template.edition.rules
        val kept = fileOf(edition)
        if (!candidate.renameTo(kept)) throw IOException("cannot keep the sheet in $directory")
        kept.setLastModified(System.currentTimeMillis())
        return SheetImport.Imported(edition)
    }

    private fun detect(input: InputStream): SheetDetection =
        try {
            pdf().detect(input)
        } catch (_: RuntimeException) {
            // PdfBox trusts the structure of the PDF: a malformed one fails with any kind of exception.
            SheetDetection.Unreadable(SheetDetection.Unreadable.Reason.Damaged)
        }

    private fun SheetDetection.rejection(file: File): SheetRejection? =
        when (this) {
            is SheetDetection.Recognized -> {
                null
            }

            is SheetDetection.Unknown -> {
                SheetRejection.NotACharacterSheet
            }

            SheetDetection.NoFormFields -> {
                SheetRejection.NoFields
            }

            SheetDetection.AlreadyFilled -> {
                SheetRejection.AlreadyFilled
            }

            is SheetDetection.Unreadable -> {
                when {
                    reason == SheetDetection.Unreadable.Reason.Encrypted -> SheetRejection.Encrypted
                    file.looksLikePdf() -> SheetRejection.Damaged
                    else -> SheetRejection.NotAPdf
                }
            }
        }

    /** Readers accept some bytes before the header. */
    private fun File.looksLikePdf(): Boolean {
        val start = ByteArray(HEADER_WINDOW)
        val length = inputStream().use { it.read(start) }.coerceAtLeast(0)
        return PDF_HEADER in String(start, 0, length, Charsets.ISO_8859_1)
    }

    override suspend fun remove(edition: RulesEdition) {
        change { fileOf(edition).delete() }
    }

    override suspend fun fill(
        sheet: CharacterSheetModel,
        output: File,
    ): SheetFilling =
        withContext(io) {
            mutex.withLock {
                val blank = fileOf(sheet.edition)
                if (!blank.isFile) return@withLock SheetFilling.NoBlankSheet
                val portrait = sheet.portrait?.let { portraits(it) }
                val filling =
                    try {
                        fill(blank, sheet, portrait, output)
                    } catch (_: IOException) {
                        SheetFilling.Failed
                    } catch (_: RuntimeException) {
                        // See detect().
                        SheetFilling.Failed
                    }
                if (filling !is SheetFilling.Filled) output.delete()
                filling
            }
        }

    private fun fill(
        blank: File,
        sheet: CharacterSheetModel,
        portrait: Portrait?,
        output: File,
    ): SheetFilling {
        lateinit var mapped: MappedSheet
        val values = { template: SheetTemplate ->
            OfficialSheetMapper(template).map(sheet, portrait).also { mapped = it }.values
        }
        val result =
            blank.inputStream().use { input ->
                output.outputStream().use { out ->
                    pdf().fill(input, values, out)
                }
            }
        val report = (result as? FillResult.Filled)?.report ?: return SheetFilling.Failed
        return SheetFilling.Filled(
            SheetNotes(
                attacksInText = mapped.attacksInText,
                spellsInText = mapped.spellsInText,
                cut = report.overflowing.mapTo(sortedSetOf()) { it.section },
                unprintable = report.unprintable.mapTo(sortedSetOf()) { it.section },
                incompleteForm = report.missingFields.isNotEmpty(),
            ),
        )
    }

    /** Runs [block] on the I/O dispatcher, one change at a time, then updates [sheets]. */
    private suspend fun <T> change(block: () -> T): T =
        withContext(io) {
            mutex.withLock { block() }.also { changes.emit(Unit) }
        }

    private companion object {
        const val MAX_BYTES = 64L * 1024 * 1024
        const val HEADER_WINDOW = 1024
        const val PDF_HEADER = "%PDF-"

        val SheetEdition.rules
            get() =
                when (this) {
                    SheetEdition.Sheet2014 -> RulesEdition.Edition2014
                    SheetEdition.Sheet2024 -> RulesEdition.Edition2024
                }
    }
}

/** Copies this stream to [output]; false if it holds more than [limit] bytes, of which the rest is not copied. */
internal fun InputStream.copyAtMost(
    limit: Long,
    output: OutputStream,
): Boolean {
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var copied = 0L
    while (true) {
        val count = read(buffer)
        if (count < 0) return true
        copied += count
        if (copied > limit) return false
        output.write(buffer, 0, count)
    }
}
