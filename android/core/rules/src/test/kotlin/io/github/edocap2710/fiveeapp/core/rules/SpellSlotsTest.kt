package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.CasterProgression.Artificer
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression.Full
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression.Half
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression.Pact
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression.Third
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpellSlotsTest {
    private fun slots(vararg perLevel: Int) = perLevel.toList() + List(9 - perLevel.size) { 0 }

    @Test
    fun fullCasterTableMatchesThePlayersHandbook() {
        assertEquals(slots(2), SpellSlots.forCasterLevel(1))
        assertEquals(slots(4, 2), SpellSlots.forCasterLevel(3))
        assertEquals(slots(4, 3, 3, 1), SpellSlots.forCasterLevel(7))
        assertEquals(slots(4, 3, 3, 3, 2, 1), SpellSlots.forCasterLevel(11))
        assertEquals(slots(4, 3, 3, 3, 3, 1, 1, 1, 1), SpellSlots.forCasterLevel(18))
        assertEquals(slots(4, 3, 3, 3, 3, 2, 2, 1, 1), SpellSlots.forCasterLevel(20))
        assertEquals(slots(), SpellSlots.forCasterLevel(0))
    }

    @Test
    fun singleHalfCasterFollowsItsOwnTable() {
        // Paladin 5: four 1st-level and two 2nd-level slots; paladin 20: 4/3/3/3/2.
        assertEquals(slots(4, 2), SpellSlots.slots(Edition2014, listOf(CasterClassLevel(Half, 5))))
        assertEquals(slots(4, 3, 3, 3, 2), SpellSlots.slots(Edition2014, listOf(CasterClassLevel(Half, 20))))
        assertEquals(slots(2), SpellSlots.slots(Edition2024, listOf(CasterClassLevel(Half, 1))))
    }

    @Test
    fun singleThirdCasterFollowsItsOwnTable() {
        // Eldritch Knight 3: 2; 7: 4/2; 13: 4/3/2; 19: 4/3/3/1.
        val ek = { level: Int -> SpellSlots.slots(Edition2014, listOf(CasterClassLevel(Third, level))) }

        assertEquals(slots(2), ek(3))
        assertEquals(slots(4, 2), ek(7))
        assertEquals(slots(4, 3, 2), ek(13))
        assertEquals(slots(4, 3, 3, 1), ek(19))
    }

    @Test
    fun eldritchKnight5Wizard3IsCasterLevel4() {
        val casters = listOf(CasterClassLevel(Third, 5), CasterClassLevel(Full, 3))

        assertEquals(4, SpellSlots.casterLevel(Edition2014, casters))
        assertEquals(slots(4, 3), SpellSlots.slots(Edition2014, casters))
    }

    @Test
    fun paladin2Sorcerer3IsCasterLevel4InBothEditions() {
        val casters = listOf(CasterClassLevel(Half, 2), CasterClassLevel(Full, 3))

        assertEquals(slots(4, 3), SpellSlots.slots(Edition2014, casters))
        assertEquals(slots(4, 3), SpellSlots.slots(Edition2024, casters))
    }

    @Test
    fun oddHalfCasterLevelsRoundDownIn2014AndUpIn2024() {
        val casters = listOf(CasterClassLevel(Half, 3), CasterClassLevel(Full, 3))

        assertEquals(4, SpellSlots.casterLevel(Edition2014, casters))
        assertEquals(5, SpellSlots.casterLevel(Edition2024, casters))
        assertEquals(slots(4, 3, 2), SpellSlots.slots(Edition2024, casters))
    }

    @Test
    fun artificerRoundsUpWhenMulticlassed() {
        assertEquals(
            4,
            SpellSlots.casterLevel(Edition2014, listOf(CasterClassLevel(Artificer, 3), CasterClassLevel(Full, 2))),
        )
    }

    @Test
    fun pactMagicDoesNotAddToSlots() {
        val casters = listOf(CasterClassLevel(Pact, 3), CasterClassLevel(Full, 2))

        assertEquals(2, SpellSlots.casterLevel(Edition2014, casters))
        assertEquals(slots(3), SpellSlots.slots(Edition2014, casters))
    }

    @Test
    fun pactMagicTableMatchesTheWarlock() {
        assertNull(SpellSlots.pactMagic(0))
        assertEquals(PactMagicSlots(1, 1), SpellSlots.pactMagic(1))
        assertEquals(PactMagicSlots(2, 1), SpellSlots.pactMagic(2))
        assertEquals(PactMagicSlots(2, 2), SpellSlots.pactMagic(3))
        assertEquals(PactMagicSlots(2, 3), SpellSlots.pactMagic(5))
        assertEquals(PactMagicSlots(2, 5), SpellSlots.pactMagic(9))
        assertEquals(PactMagicSlots(3, 5), SpellSlots.pactMagic(11))
        assertEquals(PactMagicSlots(4, 5), SpellSlots.pactMagic(17))
        assertEquals(PactMagicSlots(4, 5), SpellSlots.pactMagic(20))
    }
}
