package io.github.edocap2710.fiveeapp.core.model.body

import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.fixture
import org.junit.Assert.assertEquals
import org.junit.Test

class PlainTextTest {
    private val body = FiveeJson.decodeFromString(Body.serializer(), fixture("body-spell.json"))

    @Test
    fun paragraphFlattensSpans() {
        assertEquals(
            "A bright streak flashes from you to a point you choose within range. " +
                "Each creature in a 20-foot-radius Sphere centered on that point makes a Dexterity saving throw, " +
                "taking 8d6 Fire damage on a failed save.",
            body.blocks[0].plainText(),
        )
    }

    @Test
    fun sectionPutsItsTitleOnItsOwnLine() {
        assertEquals(
            "Using a Higher-Level Spell Slot\nThe damage increases by 1d6 for each slot level above 3.",
            body.blocks[1].plainText(),
        )
    }

    @Test
    fun tableJoinsCellsWithTabsAndRowsWithNewlines() {
        assertEquals("Chaos Bolt\nd8\tDamage Type\n1\tAcid\n2\tCold\n3–4", body.blocks[3].plainText())
    }

    @Test
    fun ruleHasNoText() {
        assertEquals("", Block.Rule.plainText())
    }
}
