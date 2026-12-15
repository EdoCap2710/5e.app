package io.github.edocap2710.fiveeapp.core.sheet

/** One AcroForm field of a blank sheet, as recorded in `src/test/resources/sheets/fields-<layout>.tsv`. */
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
    private val cache = HashMap<SheetLayout, List<InventoryField>>()

    fun of(layout: SheetLayout): List<InventoryField> = cache.getOrPut(layout) { load(layout) }

    fun byName(layout: SheetLayout): Map<String, InventoryField> = of(layout).associateBy { it.name }

    /** Page size in points. */
    fun pageSize(layout: SheetLayout): Pair<Float, Float> =
        when (layout) {
            SheetLayout.Sheet2014 -> 612f to 792f
            SheetLayout.Sheet2024 -> 612f to 792f
            SheetLayout.Sheet2024Book -> 603f to 774f
        }

    private fun load(layout: SheetLayout): List<InventoryField> {
        val file =
            when (layout) {
                SheetLayout.Sheet2014 -> "fields-2014.tsv"
                SheetLayout.Sheet2024 -> "fields-2024.tsv"
                SheetLayout.Sheet2024Book -> "fields-2024-book.tsv"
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
