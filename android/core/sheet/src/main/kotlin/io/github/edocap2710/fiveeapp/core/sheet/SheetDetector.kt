package io.github.edocap2710.fiveeapp.core.sheet

/** Kind of an AcroForm field, as far as filling is concerned. */
enum class FormFieldKind { Text, CheckBox, Button, Other }

/** One AcroForm field of an imported PDF: its fully qualified name and kind. */
data class FormFieldInfo(
    val name: String,
    val kind: FormFieldKind,
)

/** What an imported PDF turned out to be. */
sealed interface SheetDetection {
    /** One of the known sheets; [missingFields] are fields of the template the PDF lacks (they stay empty). */
    data class Recognized(
        val template: SheetTemplate,
        val missingFields: Set<String>,
    ) : SheetDetection

    /** A readable PDF without form fields, such as the printable (non-fillable) sheets. */
    data object NoFormFields : SheetDetection

    /** A sheet this app filled: some of its text is drawn on the page, so it can no longer serve as the blank one. */
    data object AlreadyFilled : SheetDetection

    /**
     * A PDF with form fields that match no known sheet closely enough. [closest] is the best candidate and
     * [similarity] its score in 0..1, for diagnostics.
     */
    data class Unknown(
        val closest: SheetEdition?,
        val similarity: Float,
    ) : SheetDetection

    /** Not a PDF, damaged, or encrypted (with a password or for certificate holders). */
    data class Unreadable(
        val reason: Reason,
    ) : SheetDetection {
        /** Why the PDF could not be read. */
        enum class Reason { Damaged, Encrypted }
    }
}

/**
 * Recognises a sheet from its field names. A PDF matches a template when at least [MIN_SIMILARITY] of the template's
 * fields are present and at least [MIN_SIMILARITY] of the PDF's fields belong to the template, so copies re-saved by
 * other tools (a few fields renamed, dropped or added) still match while other forms do not. Names are compared after
 * trimming and collapsing spaces, since some tools normalise the trailing spaces of the 2014 names.
 */
object SheetDetector {
    const val MIN_SIMILARITY = 0.9f

    /** Detects which known sheet [fields] (all terminal fields of a PDF) belong to. */
    fun detect(
        fields: Collection<FormFieldInfo>,
        templates: List<SheetTemplate> = SheetTemplates.all,
    ): SheetDetection {
        if (fields.isEmpty()) return SheetDetection.NoFormFields
        val present = fields.mapTo(HashSet()) { normalize(it.name) }
        val scored =
            templates.map { template ->
                val expected = template.fieldNames.mapTo(HashSet()) { normalize(it) }
                val common = expected.count { it in present }.toFloat()
                val recall = common / expected.size
                val precision = common / present.size
                template to minOf(recall, precision)
            }
        val (best, similarity) = scored.maxBy { it.second }
        if (similarity < MIN_SIMILARITY) return SheetDetection.Unknown(best.edition, similarity)
        val missing = best.fieldNames.filterTo(HashSet()) { normalize(it) !in present }
        return SheetDetection.Recognized(best, missing)
    }

    /** The comparison key of a field name. */
    fun normalize(name: String): String = name.trim().replace(Regex("\\s+"), " ")
}
