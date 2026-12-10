@file:OptIn(ExperimentalSerializationApi::class)

package io.github.edocap2710.fiveeapp.core.model.body

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer

/** The `entry.body` JSON (contract §4.1). */
@Serializable
data class Body(
    val blocks: List<Block> = emptyList(),
    /** Lore shown in an "Info" tab; not indexed for search. */
    val fluff: List<Block> = emptyList(),
    /** Fluff images (phase 6). */
    val images: List<
        @Serializable(with = ImageBlockSerializer::class)
        Block.Image,
    > = emptyList(),
) {
    companion object {
        val Empty = Body()
    }
}

/** A block of a body, discriminated by `"t"` (contract §4.3). */
@Serializable
@JsonClassDiscriminator("t")
sealed interface Block {
    @Serializable
    @SerialName("p")
    data class Paragraph(
        @SerialName("c") val content: List<Inline>,
    ) : Block

    /**
     * Named group of blocks. [SectionStyle.Heading] renders a heading line sized by [level];
     * [SectionStyle.RunIn] renders the [title] bold-italic at the start of the first child paragraph.
     */
    @Serializable
    @SerialName("sec")
    data class Section(
        val title: List<Inline> = emptyList(),
        val style: SectionStyle = SectionStyle.Heading,
        @SerialName("lvl") val level: Int = 0,
        @SerialName("b") val blocks: List<Block> = emptyList(),
    ) : Block

    @Serializable
    @SerialName("list")
    data class ListBlock(
        val style: ListStyle = ListStyle.Bullet,
        val items: List<ListItem> = emptyList(),
    ) : Block

    @Serializable
    @SerialName("table")
    data class Table(
        val caption: List<Inline> = emptyList(),
        /** Die expression (e.g. `1d100`) when the first column is a roll column. */
        val roll: String? = null,
        val cols: List<TableColumn> = emptyList(),
        val rows: List<List<TableCell>> = emptyList(),
        val foot: List<List<Inline>> = emptyList(),
    ) : Block

    @Serializable
    @SerialName("inset")
    data class Inset(
        val style: InsetStyle = InsetStyle.Note,
        val title: List<Inline> = emptyList(),
        @SerialName("b") val blocks: List<Block> = emptyList(),
    ) : Block

    @Serializable
    @SerialName("quote")
    data class Quote(
        @SerialName("b") val blocks: List<Block> = emptyList(),
        val by: List<Inline> = emptyList(),
        val from: List<Inline> = emptyList(),
    ) : Block

    @Serializable
    @SerialName("hr")
    data object Rule : Block

    /** Image; [path] is relative to the `image_base_url` meta value. */
    @Serializable
    @SerialName("img")
    data class Image(
        val path: String,
        @SerialName("w") val width: Int? = null,
        @SerialName("h") val height: Int? = null,
        val title: List<Inline> = emptyList(),
        val credit: String? = null,
    ) : Block
}

@Serializable
enum class SectionStyle {
    @SerialName("h")
    Heading,

    @SerialName("run")
    RunIn,
}

@Serializable
enum class ListStyle {
    @SerialName("bullet")
    Bullet,

    @SerialName("plain")
    Plain,

    @SerialName("hang")
    Hang,
}

@Serializable
enum class InsetStyle {
    @SerialName("note")
    Note,

    @SerialName("readaloud")
    ReadAloud,

    @SerialName("variant")
    Variant,
}

@Serializable
enum class Align {
    @SerialName("l")
    Left,

    @SerialName("c")
    Center,

    @SerialName("r")
    Right,
}

/** A list item with an optional run-in [title]. */
@Serializable
data class ListItem(
    val title: List<Inline> = emptyList(),
    @SerialName("b") val blocks: List<Block> = emptyList(),
)

/** Table column; [weight] is the relative width (1..12) when given. */
@Serializable
data class TableColumn(
    val label: List<Inline> = emptyList(),
    val align: Align = Align.Left,
    @SerialName("w") val weight: Int? = null,
)

/** Table cell: either inline [content] or nested [blocks]; [span] columns wide. */
@Serializable
data class TableCell(
    @SerialName("c") val content: List<Inline>? = null,
    @SerialName("b") val blocks: List<Block>? = null,
    val span: Int = 1,
)

/** Writes the `"t":"img"` discriminator that a bare [Block.Image] would omit, as in [Body.images]. */
internal object ImageBlockSerializer : JsonTransformingSerializer<Block.Image>(Block.Image.serializer()) {
    override fun transformSerialize(element: JsonElement): JsonElement =
        JsonObject(mapOf("t" to JsonPrimitive("img")) + (element as JsonObject))
}
