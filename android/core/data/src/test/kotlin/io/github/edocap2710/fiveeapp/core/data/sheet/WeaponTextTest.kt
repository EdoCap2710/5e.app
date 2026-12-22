package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Extra damage read from the wordings the magic weapons of v2.42.0 use. */
class WeaponTextTest {
    private fun read(
        text: String,
        ranged: Boolean = false,
    ) = WeaponText.extrasOf(text, ranged).map { Triple(it.damage, it.damageTypes, it.use) }

    private fun one(
        dice: String,
        type: String?,
        use: ExtraUse,
    ) = listOf(Triple(dice, listOfNotNull(type), use))

    @Test
    fun whatEveryHitDealsIsToldApart() {
        listOf(
            "When you hit with an attack roll using this magic weapon, the target takes an extra 1d6 Cold damage.",
            "On a hit with this weapon, the target takes an additional 1d6 cold damage.",
            "It deals 1d6 extra cold damage on a hit when used to make a weapon attack.",
            "In addition, it deals an extra 1d6 Cold damage to any creature it hits.",
            // What else the hit does says nothing of the damage.
            "The target takes an extra 1d6 Cold damage, and it can't regain Hit Points until the end of its next turn.",
            "A hit creature takes an extra 1d6 Cold damage and starts burning, if it can.",
            "While you are attuned to this weapon, its bonus is +2, and a hit deals an extra 1d6 cold damage.",
        ).forEach { assertEquals(it, one("1d6", "cold", ExtraUse.EveryHit), read(it)) }
        // The dragon is the one the weapon is steeped in.
        val wrath = "On a hit, the weapon deals an extra 2d6 damage of the type dealt by the dragon's breath weapon."
        assertEquals(one("2d6", null, ExtraUse.EveryHit), read(wrath))
    }

    @Test
    fun targetsAndCircumstancesAreForThePlayerToJudge() {
        listOf(
            "When you hit a Fiend or an Undead with it, that creature takes an extra 2d10 Radiant damage.",
            "It scores a critical hit on a roll of 19 or 20, and deals an extra 2d10 radiant damage to undead.",
            "The weapon deals an extra 2d10 radiant damage if the target is a Dragon.",
            "When you hit with an attack using this hammer, you can deal an extra 2d10 radiant damage to the target.",
            "While glowing, the mace deals an extra 2d10 radiant damage to undead creatures.",
            "If the attack hits, your sworn enemy takes an extra 2d10 radiant damage.",
        ).forEach { assertEquals(it, one("2d10", "radiant", ExtraUse.Sometimes), read(it)) }
    }

    @Test
    fun flamesAndChargesAreTheirOwn() {
        val flames = "While the weapon is ablaze, it deals an extra 2d6 Fire damage on a hit."
        assertEquals(one("2d6", "fire", ExtraUse.WhileActive), read(flames))
        val charges = "For each charge you expend, the target takes an extra 1d6 Force damage."
        assertEquals(one("1d6", "force", ExtraUse.Limited), read(charges))
        assertEquals(charges, WeaponText.extrasOf("Three charges. $charges Then rest.", false).single().text)
    }

    @Test
    fun alternativesExcludeEachOther() {
        val text = "It deals an extra 1d10 Fire damage on a hit, or an extra 3d10 Fire damage if the target is Undead."
        assertEquals(
            one("1d10", "fire", ExtraUse.EveryHit) + one("3d10", "fire", ExtraUse.Sometimes),
            read(text),
        )
        val (always, undead) = WeaponText.extrasOf(text, ranged = false)
        assertEquals(always.group, undead.group)
        assertNotEquals(null, always.group)
        assertNull(WeaponText.extrasOf("It deals an extra 1d10 Fire damage.", ranged = false).single().group)
    }

    @Test
    fun aThrownWeaponDealsItOnlyWhenThrown() {
        val text =
            "When you hit with a ranged attack using this weapon, it deals an extra 1d8 damage or, if the target " +
                "is a giant, 2d8 damage."
        assertEquals(listOf(ExtraUse.Sometimes, ExtraUse.Sometimes), read(text).map { it.third })
        assertEquals(listOf("1d8", "2d8"), read(text).map { it.first })
        val bow = "When you hit with a ranged attack using this bow, the target takes an extra 1d6 fire damage."
        assertEquals(one("1d6", "fire", ExtraUse.EveryHit), read(bow, ranged = true))
    }

    @Test
    fun otherTextsGiveNothing() {
        listOf(
            "You gain a +2 bonus to attack and damage rolls made with this weapon.",
            "According to the SRD, it is an extra 3d6 necrotic damage, although this is incorrect.",
            "If you are not attuned to Hazirawn, you deal an extra 1d6 necrotic damage when you hit with the weapon.",
            "61-75\tWhen you hit with an attack roll, you deal an extra 1d6 Force damage.",
            "The target takes 4d6 fire damage.",
        ).forEach { assertTrue(it, read(it).isEmpty()) }
    }
}
