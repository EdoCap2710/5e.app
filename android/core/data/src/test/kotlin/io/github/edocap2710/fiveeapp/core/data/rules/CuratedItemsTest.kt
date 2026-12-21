package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.rules.ItemRules
import io.github.edocap2710.fiveeapp.core.model.rules.decodeRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Armor
import io.github.edocap2710.fiveeapp.core.rules.ArmorCategory
import io.github.edocap2710.fiveeapp.core.rules.EffectContext
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Shield
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.SpellScope
import io.github.edocap2710.fiveeapp.core.rules.WeaponScope
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The effects of items against real data: `rules/item-bonuses.json` holds one item of every kind of v2.42.0 with a
 * bonus, score or speed in its rules, or a speed only in its text (all the "defender" swords count as one kind).
 */
class CuratedItemsTest {
    @Serializable
    private data class Fixture(
        val items: List<Item>,
    )

    @Serializable
    private data class Item(
        val id: String,
        val parentId: String? = null,
        val type: String? = null,
        val attunement: Boolean,
        val rules: JsonObject,
    ) {
        val entry get() =
            RulesEntry(
                EntryId(id),
                Kind.Item,
                id.substringAfter(':').substringBefore('|'),
                id.substringAfter('|'),
                Edition.Modern,
                parentId?.let(::EntryId),
                rules,
            )
        val facts get() = ItemFacts(1.0, attunement, type)
    }

    private val items = FiveeJson.decodeFromString(Fixture.serializer(), rulesFixture("item-bonuses.json")).items

    private val bare = context()

    private fun context(
        armor: Armor? = null,
        shield: Shield? = null,
    ) = EffectContext(RulesEdition.Edition2024, 1, 0, 2, armor, shield)

    private fun modifiers(
        id: String,
        context: EffectContext = bare,
    ): List<RuleModifier> {
        val item = items.single { it.id == "item:$id" || it.parentId == "item:$id" }
        val definition = CuratedItems.definitionOf(item.entry, decodeRules<ItemRules>(item.rules), item.facts)
        return definition.effect?.modifiers(context).orEmpty()
    }

    @Test
    fun plainBonusesComeFromTheData() {
        assertEquals(
            listOf(RuleModifier.ArmorClassBonus(1), RuleModifier.SavingThrowBonus(1)),
            modifiers("ring of protection|xdmg"),
        )
        assertEquals(
            listOf(RuleModifier.SavingThrowBonus(1), RuleModifier.AbilityCheckBonus(1)),
            modifiers("stone of good luck|dmg"),
        )
        assertEquals(listOf(RuleModifier.ProficiencyBonusIncrease(1)), modifiers("ioun stone, mastery|xdmg"))
        assertEquals(
            listOf(RuleModifier.AbilityScoreSet(Ability.Strength, 19)),
            modifiers("gauntlets of ogre power|dmg"),
        )
        assertEquals(
            listOf(RuleModifier.AbilityScoreBonus(Ability.Constitution, 2, 20)),
            modifiers("belt of dwarvenkind|xdmg"),
        )
        assertEquals(listOf(RuleModifier.SpeedSet(30)), modifiers("boots of striding and springing|dmg"))
    }

    @Test
    fun aStaffGivesItsBonusesWhileItIsWielded() {
        val staff = modifiers("staff of power|xdmg")
        assertEquals(
            listOf(
                RuleModifier.ArmorClassBonus(2),
                RuleModifier.SavingThrowBonus(2),
                RuleModifier.SpellAttackBonus(2),
            ),
            staff,
        )
    }

    @Test
    fun bonusesThatHoldOnlyAtTimesAreLeftOut() {
        listOf(
            "defender|xdmg",
            "defender|dmg",
            "quarterstaff of the acrobat|xdmg",
            "arrow-catching shield|dmg",
            "rod of alertness|xdmg",
            "potion of storm giant strength|dmg",
            "manual of bodily health|dmg",
            "tome of understanding|xdmg",
            "deck of many things|dmg",
            "book of exalted deeds|xdmg",
            "war horn of valor|bgg",
            "teeth of dahlver-nar|tce",
            "ioun stone of vitality|imr",
            "hammer of thunderbolts|dmg",
            "hammer of thunderbolts|xdmg",
            "+1 arrow|dmg",
        ).filter { name -> items.any { it.id == "item:$name" || it.parentId == "item:$name" } }
            .forEach { assertEquals(it, emptyList<RuleModifier>(), modifiers(it)) }
    }

    @Test
    fun aShieldAgainstRangedAttacksIsAPlainShield() {
        val shield = items.single { it.id == "item:arrow-catching shield|dmg" }
        val rules = decodeRules<ItemRules>(shield.rules)
        assertEquals(2, RulesMapper.shieldOf(shield.entry, rules, shield.facts)?.armorClassBonus)
    }

    @Test
    fun bracersOfDefenseWantNeitherArmorNorShield() {
        val armor = Armor("item:leather armor|phb", ArmorCategory.Light, 11)
        assertEquals(listOf(RuleModifier.ArmorClassBonus(2)), modifiers("bracers of defense|dmg"))
        assertEquals(emptyList<RuleModifier>(), modifiers("bracers of defense|dmg", context(armor = armor)))
        assertEquals(emptyList<RuleModifier>(), modifiers("bracers of defense|dmg", context(shield = Shield("s"))))
    }

    @Test
    fun savesOfOneAbilityStayThere() {
        assertEquals(
            listOf(RuleModifier.SavingThrowBonus(1, setOf(Ability.Wisdom))),
            modifiers("wheel of stars|ai"),
        )
        // "+4 to avoid dropping what the hand holds" is not for every save.
        assertTrue(RuleModifier.SavingThrowBonus(1) in modifiers("netherese ring of protection|pabtso"))
    }

    @Test
    fun spellBonusesKnowTheirClass() {
        val warlock = SpellScope(setOf("warlock"))
        assertEquals(
            listOf(RuleModifier.SpellAttackBonus(2), RuleModifier.SpellSaveDcBonus(2, warlock)),
            modifiers("+2 rod of the pact keeper|dmg"),
        )
        assertEquals(
            listOf(RuleModifier.SpellAttackBonus(1), RuleModifier.SpellSaveDcBonus(1)),
            modifiers("+1 amulet of the devout|tce"),
        )
    }

    @Test
    fun weaponBonusesOfWornItemsAreForSomeWeapons() {
        val unarmed = RuleModifier.WeaponBonus(WeaponScope.UnarmedStrike, 1, 1)
        assertEquals(listOf(unarmed), modifiers("+1 wraps of unarmed power|xdmg"))
        assertEquals(listOf(unarmed), modifiers("eldritch claw tattoo|tce"))
        assertTrue(RuleModifier.UnarmedStrikeDie(8, "slashing") in modifiers("demon armor|dmg"))
        val bows = setOf("longbow", "shortbow")
        assertEquals(
            listOf(
                RuleModifier.WeaponBonus(WeaponScope.Kinds(bows), damage = 2),
                RuleModifier.WeaponTraining(bows),
            ),
            modifiers("bracers of archery|dmg"),
        )
    }

    @Test
    fun theRobeOfTheArchmagiIsWorthNothingUnderArmor() {
        val formula = RuleModifier.ArmorClassFormula(15, listOf(Ability.Dexterity), allowsShield = true)
        assertTrue(formula in modifiers("robe of the archmagi|dmg"))
        val armor = Armor("item:leather armor|phb", ArmorCategory.Light, 11)
        assertTrue(formula !in modifiers("robe of the archmagi|dmg", context(armor = armor)))
    }

    @Test
    fun speedsOfWornItemsCount() {
        fun speeds(id: String) = modifiers(id).filterIsInstance<RuleModifier.SpecialSpeed>().distinct()
        assertEquals(listOf(RuleModifier.SpecialSpeed(SpeedMode.Fly)), speeds("winged boots|dmg"))
        assertEquals(listOf(RuleModifier.SpecialSpeed(SpeedMode.Climb)), speeds("slippers of spider climbing|xdmg"))
        assertEquals(listOf(RuleModifier.SpecialSpeed(SpeedMode.Swim, 40)), speeds("ring of swimming|dmg"))
        assertEquals(listOf(RuleModifier.SpecialSpeed(SpeedMode.Burrow, 20)), speeds("claws of the umber hulk|pota"))
        assertEquals(listOf(RuleModifier.SpecialSpeed(SpeedMode.Swim)), speeds("ruidium weapon|crcotn"))
        // Only their text says so.
        assertEquals(listOf(RuleModifier.SpecialSpeed(SpeedMode.Swim)), speeds("mariner's armor|xdmg"))
        assertEquals(
            listOf(RuleModifier.SpecialSpeed(SpeedMode.Swim, 60)),
            speeds("ring of elemental command (water)|xdmg"),
        )
        assertEquals(listOf(RuleModifier.SpeedBonus(10)), modifiers("bracers of celerity|pabtso"))
        assertEquals(listOf(RuleModifier.SpeedBonus(10, emptySet())), modifiers("wayfarer's boots|bgg"))
    }

    @Test
    fun speedsThatLastForAWhileAreLeftOut() {
        listOf(
            "winged boots|xdmg",
            "wings of flying|dmg",
            "wings of flying|xdmg",
            "potion of flying|xdmg",
            "potion of aqueous form|mot",
            "boots of speed|dmg",
            "eagle whistle|tftyp",
            "ring of air elemental command|dmg",
            "pennant of the vind rune|skt",
        ).forEach { assertEquals(it, emptyList<RuleModifier>(), modifiers(it)) }
    }

    /** Every item the data gives a bonus of its own either counts or is left out for a reason named here. */
    @Test
    fun nothingElseIsLeftOut() {
        val silent = items.filter { modifiersOf(it).isEmpty() }.map { it.entry.name }.toSet()
        val unexplained = silent.filterNot { name -> (leftOut + weaponsInDisguise).any { it in name } }
        assertEquals(emptyList<String>(), unexplained)
        assertEquals(emptyList<String>(), weaponsInDisguise.filterNot { name -> silent.any { name in it } })
    }

    private val leftOut =
        setOf(
            // For an hour, or for good once read or drawn.
            "potion",
            "oil",
            "manual",
            "tome",
            "deck",
            "book",
            // At times, or for others.
            "defender",
            "rod of alertness",
            "banner",
            "chariot",
            "horn",
            "keelboat",
            "teeth",
            "infernal machine",
            "statuette",
            "quarterstaff of the acrobat",
            "true-ice shards",
            "of thunderbolts",
            "ioun stone of vitality",
            "leather golem",
            // Only once the ruidium is destroyed; only in another form.
            "ruidium",
            "feral guardian",
            // A speed that has to be called up first, or deserved.
            "amethyst lodestone",
            "boots of speed",
            "crown of whirling comets",
            "dekella",
            "eagle whistle",
            "medal of the conch",
            "nimbus coronet",
            "pennant of the vind rune",
            "ring of air elemental command",
            "winged boots",
            "wings of flying",
            "wingwear",
            // Part of the armour and shield themselves.
            "shield",
            "armor",
            "chain",
            // For the shots, not for the bow.
            "arrow",
            "bullets",
            // The player picks the score it raises.
            "endless wisdom",
        )

    /** Items used as a weapon the compendium has no statistics for; their attack is written by hand. */
    private val weaponsInDisguise =
        setOf(
            "baba yaga's mortar and pestle",
            "donjon's sundering sphere",
            "infiltrator's key",
            "rod of lordly might",
            "ruby rod of asmodeus",
            "warrior's passkey",
            "witchlight vane",
        )

    private fun modifiersOf(item: Item): List<RuleModifier> =
        CuratedItems
            .definitionOf(item.entry, decodeRules<ItemRules>(item.rules), item.facts)
            .effect
            ?.modifiers(bare)
            .orEmpty()
}
