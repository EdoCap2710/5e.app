package io.github.edocap2710.fiveeapp.core.model.body

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.fixture
import io.github.edocap2710.fiveeapp.core.model.fixtureElement
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BodyRoundTripTest {
    private val inlines = ListSerializer(Inline.serializer())

    private fun decodeInlines(json: String): List<Inline> = FiveeJson.decodeFromString(inlines, json)

    @Test
    fun bodyFixtureEncodesBackToTheSameJson() {
        val body = FiveeJson.decodeFromString(Body.serializer(), fixture("body-spell.json"))

        assertEquals(fixtureElement("body-spell.json"), FiveeJson.encodeToJsonElement(Body.serializer(), body))
    }

    @Test
    fun bodyFixtureDecodesEveryBlockType() {
        val body = FiveeJson.decodeFromString(Body.serializer(), fixture("body-spell.json"))

        val blockTypes = body.blocks.map { it::class }
        assertEquals(
            listOf(
                Block.Paragraph::class,
                Block.Section::class,
                Block.ListBlock::class,
                Block.Table::class,
                Block.Inset::class,
                Block.Quote::class,
                Block.Rule::class,
                Block.Paragraph::class,
            ),
            blockTypes,
        )
        assertEquals(1, body.fluff.size)
        assertEquals("spells/PHB/Fireball.webp", body.images.single().path)
    }

    @Test
    fun sectionFieldsAreMapped() {
        val body = FiveeJson.decodeFromString(Body.serializer(), fixture("body-spell.json"))

        val section = body.blocks[1] as Block.Section

        assertEquals(SectionStyle.RunIn, section.style)
        assertEquals(2, section.level)
        assertEquals("Using a Higher-Level Spell Slot", section.title.plainText())
    }

    @Test
    fun tableFieldsAreMapped() {
        val body = FiveeJson.decodeFromString(Body.serializer(), fixture("body-spell.json"))

        val table = body.blocks[3] as Block.Table

        assertEquals("1d8", table.roll)
        assertEquals(Align.Center, table.cols[0].align)
        assertEquals(Align.Left, table.cols[1].align)
        assertEquals(2, table.cols[0].weight)
        assertEquals(2, table.rows[2][0].span)
        assertTrue(table.rows[1][1].blocks?.single() is Block.Paragraph)
    }

    @Test
    fun emptyBodyIsValid() {
        assertEquals(Body.Empty, FiveeJson.decodeFromString(Body.serializer(), "{}"))
    }

    @Test
    fun unknownKeysAreIgnored() {
        val body =
            FiveeJson.decodeFromString(
                Body.serializer(),
                """{"blocks":[{"t":"p","c":["x"],"future":1}],"extra":true}""",
            )

        assertEquals(listOf<Block>(Block.Paragraph(listOf(Inline.Text("x")))), body.blocks)
    }

    @Test
    fun inlineExampleFromTheContractRoundTrips() {
        val json =
            """["Each creature in a 20-foot-radius ",""" +
                """{"t":"a","k":"variantrule","id":"variantrule:sphere [area of effect]|xphb","c":["Sphere"]},""" +
                """" centered on that point makes a Dexterity saving throw, taking ",""" +
                """{"t":"dice","c":["8d6"],"e":"8d6"}," Fire damage …"]"""

        val spans = FiveeJson.decodeFromString(inlines, json)

        assertEquals(
            Inline.Link(
                kind = "variantrule",
                id = EntryId("variantrule:sphere [area of effect]|xphb"),
                content = listOf(Inline.Text("Sphere")),
            ),
            spans[1],
        )
        assertEquals(Inline.Dice(content = listOf(Inline.Text("8d6")), expression = "8d6"), spans[3])
        assertEquals(FiveeJson.parseToJsonElement(json), FiveeJson.encodeToJsonElement(inlines, spans))
    }

    @Test
    fun attackExampleFromTheContractKeepsDiceMode() {
        val json =
            """[{"t":"i","c":["Melee Attack Roll:"]}," ",{"t":"dice","c":["+7"],"e":"1d20+7","mode":"d20"},""" +
                """", reach 5 ft. ",{"t":"i","c":["Hit: "]},"10 (",{"t":"dice","c":["2d6 + 3"],"e":"2d6+3"},""" +
                """") Slashing damage."]"""

        val spans = FiveeJson.decodeFromString(inlines, json)

        assertEquals("d20", (spans[2] as Inline.Dice).mode)
        assertEquals("Melee Attack Roll: +7, reach 5 ft. Hit: 10 (2d6 + 3) Slashing damage.", spans.plainText())
        assertEquals(FiveeJson.parseToJsonElement(json), FiveeJson.encodeToJsonElement(inlines, spans))
    }

    @Test
    fun diceScaleIsDecoded() {
        val dice =
            FiveeJson
                .decodeFromString(
                    inlines,
                    """[{"t":"dice","c":["1d6"],"e":"1d6","scale":{"base":"8d6","levels":[4,5],"step":"1d6"}}]""",
                ).single() as Inline.Dice

        assertEquals(DiceScale(base = "8d6", levels = listOf(4, 5), step = "1d6"), dice.scale)
    }

    @Test
    fun unknownInlineTypeIsRejected() {
        try {
            decodeInlines("""[{"t":"future","c":[]}]""")
            fail("expected a SerializationException")
        } catch (expected: SerializationException) {
            assertTrue(expected.message.orEmpty().contains("future"))
        }
    }

    @Test
    fun nonStringPrimitiveInlineIsRejected() {
        try {
            decodeInlines("[42]")
            fail("expected a SerializationException")
        } catch (expected: SerializationException) {
            assertTrue(expected.message.orEmpty().contains("string"))
        }
    }
}
