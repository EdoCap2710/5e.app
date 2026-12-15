package io.github.edocap2710.fiveeapp.core.sheet

/** One AcroForm field of a blank sheet, as recorded in `src/test/resources/sheets/fields-<edition>.tsv`. */
data class InventoryField(
    val name: String,
    val type: String,
    val page: Int,
    val rect: PdfRect,
    val multiLine: Boolean,
    val quadding: Int,
    val onState: String,
) {
    val kind: FormFieldKind
        get() =
            when (type) {
                "text" -> FormFieldKind.Text
                "checkbox" -> FormFieldKind.CheckBox
                "button" -> FormFieldKind.Button
                else -> FormFieldKind.Other
            }

    val centerY: Float get() = (rect.y0 + rect.y1) / 2

    fun toFormBox() =
        FormBox(
            name = name,
            kind = kind,
            page = page,
            rect = rect,
            multiLine = multiLine,
            align = TextAlign.entries[quadding],
            onStates = if (onState.isEmpty()) emptySet() else setOf(onState),
        )
}

/** The committed field inventories of the official blank sheets (metadata only). */
object Inventory {
    private val cache = HashMap<SheetEdition, List<InventoryField>>()

    fun of(edition: SheetEdition): List<InventoryField> = cache.getOrPut(edition) { load(edition) }

    fun byName(edition: SheetEdition): Map<String, InventoryField> = of(edition).associateBy { it.name }

    /** Page size in points. */
    fun pageSize(edition: SheetEdition): Pair<Float, Float> =
        when (edition) {
            SheetEdition.Sheet2014 -> 612f to 792f
            SheetEdition.Sheet2024 -> 603f to 774f
        }

    private fun load(edition: SheetEdition): List<InventoryField> {
        val file =
            when (edition) {
                SheetEdition.Sheet2014 -> "fields-2014.tsv"
                SheetEdition.Sheet2024 -> "fields-2024.tsv"
            }
        val stream = checkNotNull(Inventory::class.java.getResourceAsStream("/sheets/$file")) { "missing $file" }
        return stream.bufferedReader().readLines().filter { it.isNotEmpty() && !it.startsWith("#") }.map { line ->
            val cells = line.split('\t')
            check(cells.size == 11) { "bad inventory line: $line" }
            InventoryField(
                name = cells[0],
                type = cells[1],
                page = cells[2].toInt(),
                rect = PdfRect(cells[3].toFloat(), cells[4].toFloat(), cells[5].toFloat(), cells[6].toFloat()),
                multiLine = cells[7] == "1",
                quadding = cells[8].toInt(),
                onState = cells[9],
            )
        }
    }
}

/** Helvetica-like metrics for tests: fixed advance, Latin-1 plus the WinAnsi extras the sheets' encodings have. */
object FakeFont : FontMetrics {
    const val ADVANCE = 0.5f
    private val extras = "Œœ…–—‘’“”•€".toSet()

    override fun width(text: String): Float = text.length * ADVANCE

    override fun canEncode(char: Char): Boolean = char in ' '..'~' || char in '¡'..'ÿ' || char in extras
}

/** Runs [action] on each pair of neighbours. */
fun <T> List<T>.forEachPair(action: (T, T) -> Unit) = zipWithNext().forEach { (a, b) -> action(a, b) }
