package io.github.edocap2710.fiveeapp.feature.characters.export

import io.github.edocap2710.fiveeapp.core.data.files.UserFiles
import io.github.edocap2710.fiveeapp.core.data.officialsheet.ImportedSheet
import io.github.edocap2710.fiveeapp.core.data.officialsheet.OfficialSheetRepository
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetFilling
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetImport
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetNotes
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetRejection
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.io.InputStream
import java.time.Instant

/** Takes files that say `2014` or `2024`, and "fills" them with the name of the character. */
internal class FakeOfficialSheets : OfficialSheetRepository {
    override val sheets = MutableStateFlow<Map<RulesEdition, ImportedSheet>>(emptyMap())
    var notes = SheetNotes()

    override suspend fun import(open: () -> InputStream?): SheetImport {
        val text = open()?.reader()?.readText() ?: return SheetImport.Rejected(SheetRejection.Unreadable)
        val edition =
            when (text) {
                "2014" -> RulesEdition.Edition2014
                "2024" -> RulesEdition.Edition2024
                else -> return SheetImport.Rejected(SheetRejection.NoFields)
            }
        sheets.value += edition to ImportedSheet(edition, text.length.toLong(), Instant.EPOCH)
        return SheetImport.Imported(edition)
    }

    override suspend fun remove(edition: RulesEdition) {
        sheets.value -= edition
    }

    override suspend fun fill(
        sheet: CharacterSheetModel,
        output: File,
    ): SheetFilling {
        if (sheet.edition !in sheets.value) return SheetFilling.NoBlankSheet
        output.writeText(sheet.name)
        return SheetFilling.Filled(notes)
    }
}

/** Picked files by their address, and made files in [directory]. */
internal class FakeUserFiles(
    private val directory: File,
) : UserFiles {
    val documents = mutableMapOf<String, String>()

    override fun open(uri: String): InputStream? = documents[uri]?.byteInputStream()

    override suspend fun readText(
        uri: String,
        maxBytes: Int,
    ): String? = documents[uri]?.take(maxBytes)

    override suspend fun create(name: String): File = File(directory, name)

    override suspend fun find(name: String): File? = File(directory, name).takeIf(File::isFile)

    override suspend fun save(
        file: File,
        uri: String,
    ): Boolean {
        if (uri == FULL) return false
        documents[uri] = file.readText()
        return true
    }

    override fun shareUri(file: File): String = "share:${file.name}"

    companion object {
        /** An address where nothing can be written. */
        const val FULL = "full"
    }
}
