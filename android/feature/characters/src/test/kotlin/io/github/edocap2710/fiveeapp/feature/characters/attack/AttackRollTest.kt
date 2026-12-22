package io.github.edocap2710.fiveeapp.feature.characters.attack

import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetShot
import io.github.edocap2710.fiveeapp.core.model.dice.Advantage
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRoller
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttackRollTest {
    private val radiant = SheetExtra("Improved Divine Smite", "1d8", listOf("radiant"), ExtraUse.EveryHit)
    private val sneak = SheetExtra("Sneak Attack", "3d6", use = ExtraUse.OncePerTurn)
    private val smite =
        SheetExtra(
            "Divine Smite",
            "2d8",
            listOf("radiant"),
            ExtraUse.SpellSlot,
            slotDamage =
                mapOf(
                    1 to "2d8",
                    2 to "3d8",
                ),
        )

    /** Rolls the [dice] in their order. */
    private fun roller(
        attack: SheetAttack,
        vararg dice: Int,
    ): AttackRoller {
        val next = dice.iterator()
        return AttackRoller(attack, DiceRoller { next.next() })
    }

    @Test
    fun onlyWhatEveryHitDealsIsOnFromTheStart() {
        val roller = roller(sword(extras = listOf(sneak, radiant)))

        assertEquals(listOf("1d8+3" to "slashing", "1d8" to "radiant"), roller.damage(roller.initial()))
    }

    @Test
    fun aNatural20MakesTheDamageCritical() {
        val roller = roller(sword(extras = listOf(sneak)), 20, 1, 2, 3, 3, 3, 3, 3, 3)
        val hit = roller.rollToHit(roller.toggle(roller.initial(), 0))

        assertEquals(26, hit.toHit?.total)
        assertTrue(hit.isNatural20)
        assertTrue(hit.critical)
        // 2d8 (1, 2) + 3 and 6d6 (3 each): the bonus counts once.
        assertEquals(6 + 18, roller.rollDamage(hit).damageTotal)
    }

    @Test
    fun aNewAttackRollForgetsTheLastCriticalHit() {
        val roller = roller(sword(), 20, 7)
        val second = roller.rollToHit(roller.rollToHit(roller.initial()))

        assertFalse(second.critical)
        assertEquals(13, second.toHit?.total)
    }

    @Test
    fun disadvantageKeepsTheLowestDie() {
        val roller = roller(sword(), 20, 1)
        val state = roller.rollToHit(roller.initial().copy(advantage = Advantage.Disadvantage))

        assertEquals(RolledPart("", kept = listOf(1), dropped = listOf(20), bonus = 6), state.toHit?.parts?.single())
        assertTrue(state.isNatural1)
    }

    @Test
    fun anExtraCountsWithTheSlotChosen() {
        val roller = roller(sword(extras = listOf(smite)))
        val on = roller.toggle(roller.initial(), 0)

        assertEquals("2d8", roller.damageOf(on, 0))
        assertEquals("3d8", roller.damageOf(on.copy(slots = mapOf(0 to 2)), 0))
    }

    @Test
    fun ofAlternativesOneIsOn() {
        val every = SheetExtra(null, "1d6", use = ExtraUse.EveryHit, group = "a")
        val undead = SheetExtra(null, "3d6", use = ExtraUse.Sometimes, group = "a")
        val roller = roller(sword(extras = listOf(every, undead)))

        val changed = roller.toggle(roller.initial(), 1)
        assertEquals(setOf(1), changed.used)
        assertEquals(setOf(0), roller.toggle(changed, 1).used)
    }

    @Test
    fun anExtraMayChangeTheAttackBonus() {
        val power = SheetExtra("Great Weapon Master", "10", use = ExtraUse.Sometimes, attackBonus = -5)
        val roller = roller(sword(extras = listOf(power)))

        assertEquals(6, roller.attackBonus(roller.initial()))
        assertEquals(1, roller.attackBonus(roller.toggle(roller.initial(), 0)))
    }

    @Test
    fun ammunitionAndGripsAreModes() {
        val attack = sword().copy(twoHandedDamage = "1d10+3", shots = listOf(SheetShot("+1 Arrow", "+7", "1d8+4")))
        val roller = roller(attack)

        assertEquals("1d10+3", roller.damage(roller.initial().copy(mode = 1))?.single()?.first)
        assertEquals(7, roller.attackBonus(roller.initial().copy(mode = 2)))
    }

    @Test
    fun aSaveHasNoAttackRollAndDamageIsNeverNegative() {
        val save = sword().copy(save = Ability.Dexterity, attackBonus = "14", damage = "1−3")
        val roller = roller(save)

        assertNull(roller.attackBonus(roller.initial()))
        assertNull(roller.rollToHit(roller.initial()).toHit)
        assertEquals(0, roller.rollDamage(roller.initial()).damageTotal)
    }

    @Test
    fun textTheAppCannotReadIsNotRolled() {
        val roller = roller(sword().copy(attackBonus = "", damage = "see notes"))

        assertNull(roller.attackBonus(roller.initial()))
        assertNull(roller.damage(roller.initial()))
    }
}

internal fun sword(extras: List<SheetExtra> = emptyList()) =
    SheetAttack(
        key = "item:longsword|xphb",
        name = "Longsword",
        entryId = null,
        ability = Ability.Strength,
        proficient = true,
        attackBonus = "+6",
        damage = "1d8+3",
        damageType = "slashing",
        properties = null,
        mastery = null,
        extras = extras,
    )
