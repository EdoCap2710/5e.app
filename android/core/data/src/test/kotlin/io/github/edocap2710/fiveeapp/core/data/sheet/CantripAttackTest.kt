package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.model.EntryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The dice of damage cantrips, from the texts of the compendium. */
class CantripAttackTest {
    private val facts = SheetFixture().cantripFacts

    private fun attack(
        id: String,
        level: Int,
    ) = EntryId(id).let { CantripAttack.of(it, facts.getValue(it), level) }

    @Test
    fun dicesGrowAtLevels5And11And17() {
        val levels = listOf(1, 4, 5, 10, 11, 16, 17, 20)
        assertEquals(
            listOf("1d10", "1d10", "2d10", "2d10", "3d10", "3d10", "4d10", "4d10"),
            levels.map { attack("spell:fire bolt|xphb", it)?.dice },
        )
        assertEquals("3d8", attack("spell:toll the dead|xphb", 11)?.dice)
    }

    @Test
    fun eldritchBlastGetsMoreBeamsInstead() {
        assertEquals(CantripAttack("1d10", beams = 1), attack("spell:eldritch blast|phb", 4))
        assertEquals(CantripAttack("1d10", beams = 4), attack("spell:eldritch blast|xphb", 17))
    }

    @Test
    fun magicStoneDoesNotGrowAndAddsTheModifier() {
        assertEquals(CantripAttack("1d6", addsAbility = true), attack("spell:magic stone|xge", 20))
    }

    @Test
    fun cantripsThatImproveAWeaponAreNoAttackOfTheirOwn() {
        assertNull(attack("spell:true strike|xphb", 11))
    }
}
