package io.github.edocap2710.fiveeapp.core.render

import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HeaderCardTest {
    @Test
    fun modifiersAreSignedWithARealMinus() {
        assertEquals("+5", signed(5))
        assertEquals("+0", signed(0))
        assertEquals("−2", signed(-2))
    }

    @Test
    fun everyDocumentedKeyHasALabel() {
        val keys =
            listOf(
                "time",
                "range",
                "components",
                "duration",
                "classes",
                "ac",
                "initiative",
                "hp",
                "speed",
                "saves",
                "skills",
                "vulnerabilities",
                "resistances",
                "immunities",
                "conditionImmunities",
                "gear",
                "senses",
                "languages",
                "cr",
                "damage",
                "properties",
                "mastery",
                "strength",
                "stealth",
                "weight",
                "value",
                "charges",
                "hitDie",
                "primaryAbility",
                "armor",
                "weapons",
                "tools",
                "creatureType",
                "size",
                "abilityScores",
                "prerequisite",
                "abilityIncrease",
                "ability",
                "threat",
                "speakers",
                "script",
                "pantheon",
                "alignment",
                "domains",
                "province",
                "symbol",
                "subtype",
                "tier",
                "pb",
                "carryingCapacity",
                "vehicle",
                "dimensions",
                "repeatable",
            )
        keys.forEach { assertNotNull("label of $it", fieldLabelRes(it)) }
    }

    @Test
    fun unknownKeyHasNoLabelSoItIsShownAsIs() {
        assertNull(fieldLabelRes("homebrewKey"))
    }

    @Test
    fun spellsCallTheTimeFieldCastingTime() {
        assertEquals(R.string.header_field_casting_time, fieldLabelRes("time", Kind.Spell))
        assertEquals(R.string.header_field_time, fieldLabelRes("time", Kind.Action))
        assertEquals(R.string.header_field_time, fieldLabelRes("time"))
    }

    @Test
    fun sampleHeadersDecode() {
        assertEquals("Level 3 Evocation", Samples.fireballHeader.subtitle.plainText())
        assertEquals(5, Samples.fireballHeader.fields.size)
        assertEquals(
            21,
            Samples.monsterHeader.abilities
                ?.str
                ?.score,
        )
        assertEquals(
            "varies",
            Samples.monsterHeader.abilities
                ?.cha
                ?.special
                ?.plainText(),
        )
    }
}
