package io.github.edocap2710.fiveeapp.core.model.facets

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/** One value of a facet (contract §6): a string, a number, a boolean or an array of strings. */
sealed interface FacetValue {
    data class Text(
        val value: String,
    ) : FacetValue

    data class Number(
        val value: Double,
    ) : FacetValue

    data class Flag(
        val value: Boolean,
    ) : FacetValue

    data class Texts(
        val values: List<String>,
    ) : FacetValue
}

/**
 * The `entry.facets` JSON (contract §6): a flat object of filterable values whose keys depend on
 * the kind. Keys are absent when unknown; the typed getters return `null`/empty in that case.
 */
@Serializable(with = FacetsSerializer::class)
data class Facets(
    val values: Map<String, FacetValue> = emptyMap(),
) {
    /** Single string value, e.g. `school`. */
    fun text(key: String): String? = (values[key] as? FacetValue.Text)?.value

    /** Numeric value, e.g. `level` or `crValue`. */
    fun number(key: String): Double? = (values[key] as? FacetValue.Number)?.value

    /** Boolean value, e.g. `ritual`. */
    fun flag(key: String): Boolean? = (values[key] as? FacetValue.Flag)?.value

    /** String array, e.g. `classes`; a single string counts as a one-element array. */
    fun texts(key: String): List<String> =
        when (val value = values[key]) {
            is FacetValue.Texts -> value.values
            is FacetValue.Text -> listOf(value.value)
            else -> emptyList()
        }

    companion object {
        val Empty = Facets()
    }
}

internal object FacetsSerializer : KSerializer<Facets> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Facets")

    override fun deserialize(decoder: Decoder): Facets {
        val input = decoder as? JsonDecoder ?: throw SerializationException("Facets is JSON-only")
        val obj = input.decodeJsonElement() as? JsonObject ?: throw SerializationException("Facets must be an object")
        return Facets(obj.mapValues { (key, element) -> element.toFacetValue(key) })
    }

    override fun serialize(
        encoder: Encoder,
        value: Facets,
    ) {
        val output = encoder as? JsonEncoder ?: throw SerializationException("Facets is JSON-only")
        output.encodeJsonElement(JsonObject(value.values.mapValues { (_, facet) -> facet.toJson() }))
    }

    private fun JsonElement.toFacetValue(key: String): FacetValue =
        when (this) {
            is JsonArray -> {
                FacetValue.Texts(map { (it as? JsonPrimitive)?.content ?: fail(key) })
            }

            is JsonPrimitive -> {
                when {
                    isString -> FacetValue.Text(content)
                    booleanOrNull != null -> FacetValue.Flag(booleanOrNull == true)
                    doubleOrNull != null -> FacetValue.Number(doubleOrNull ?: fail(key))
                    else -> fail(key)
                }
            }

            else -> {
                fail(key)
            }
        }

    private fun fail(key: String): Nothing = throw SerializationException("Unsupported facet value for key '$key'")

    private fun FacetValue.toJson(): JsonElement =
        when (this) {
            is FacetValue.Text -> JsonPrimitive(value)
            is FacetValue.Number -> JsonPrimitive(value)
            is FacetValue.Flag -> JsonPrimitive(value)
            is FacetValue.Texts -> JsonArray(values.map(::JsonPrimitive))
        }
}
