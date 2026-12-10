@file:OptIn(ExperimentalSerializationApi::class)

package io.github.edocap2710.fiveeapp.core.model.body

import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * An inline span of a paragraph or title (contract §4.2).
 *
 * In JSON a [Text] is a bare string; every other span is an object discriminated by `"t"`.
 */
@Serializable(with = InlineSerializer::class)
sealed interface Inline {
    /** Literal text. */
    data class Text(
        val value: String,
    ) : Inline

    /** Any span that is a JSON object (everything except [Text]). */
    @Serializable
    @JsonClassDiscriminator("t")
    sealed interface Span : Inline {
        val content: List<Inline>
    }

    @Serializable
    @SerialName("b")
    data class Bold(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    @Serializable
    @SerialName("i")
    data class Italic(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    @Serializable
    @SerialName("s")
    data class Strike(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    @Serializable
    @SerialName("u")
    data class Underline(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    @Serializable
    @SerialName("sup")
    data class Superscript(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    @Serializable
    @SerialName("sub")
    data class Subscript(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    /** Monospace (`{@code}`, `{@kbd}`). */
    @Serializable
    @SerialName("code")
    data class Code(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    @Serializable
    @SerialName("sc")
    data class SmallCaps(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    /** Editorial note: render muted/italic. */
    @Serializable
    @SerialName("note")
    data class Note(
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    /** Internal link to another entry; [content] is the display text. */
    @Serializable
    @SerialName("a")
    data class Link(
        @SerialName("k") val kind: String,
        val id: EntryId,
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    /** External `http(s)` link. */
    @Serializable
    @SerialName("url")
    data class ExternalLink(
        val href: String,
        @SerialName("c") override val content: List<Inline>,
    ) : Span

    /**
     * A rollable dice expression (contract §4.5, §4.7). Only [content] is always present; [expression]
     * is absent when the text is shown but not rollable.
     */
    @Serializable
    @SerialName("dice")
    data class Dice(
        @SerialName("c") override val content: List<Inline>,
        @SerialName("e") val expression: String? = null,
        @SerialName("mul") val multiplier: Int? = null,
        @SerialName("alt") val alternatives: List<String> = emptyList(),
        val mode: String? = null,
        @SerialName("tgt") val target: Int? = null,
        val scale: DiceScale? = null,
    ) : Span
}

/** `{@scaledice}` / `{@scaledamage}` data: [base] rolled at [levels], plus [step] per level above. */
@Serializable
data class DiceScale(
    val base: String,
    val levels: List<Int> = emptyList(),
    val step: String,
)

/** Plain text of an inline list (contract §4.8). */
fun List<Inline>.plainText(): String =
    joinToString(separator = "") {
        when (it) {
            is Inline.Text -> it.value
            is Inline.Span -> it.content.plainText()
        }
    }

internal object InlineSerializer : KSerializer<Inline> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("Inline")

    override fun deserialize(decoder: Decoder): Inline {
        val input = decoder as? JsonDecoder ?: throw SerializationException("Inline is JSON-only")
        return when (val element = input.decodeJsonElement()) {
            is JsonPrimitive -> {
                if (!element.isString) throw SerializationException("Inline text must be a string: $element")
                Inline.Text(element.content)
            }

            is JsonObject -> {
                input.json.decodeFromJsonElement(Inline.Span.serializer(), element)
            }

            else -> {
                throw SerializationException("Inline must be a string or an object: $element")
            }
        }
    }

    override fun serialize(
        encoder: Encoder,
        value: Inline,
    ) {
        val output = encoder as? JsonEncoder ?: throw SerializationException("Inline is JSON-only")
        val element: JsonElement =
            when (value) {
                is Inline.Text -> JsonPrimitive(value.value)
                is Inline.Span -> output.json.encodeToJsonElement(Inline.Span.serializer(), value)
            }
        output.encodeJsonElement(element)
    }
}
