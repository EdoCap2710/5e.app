package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.ItemRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Ammunition
import io.github.edocap2710.fiveeapp.core.rules.EffectContext
import io.github.edocap2710.fiveeapp.core.rules.FeatureEffect
import io.github.edocap2710.fiveeapp.core.rules.ItemDefinition
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.SpellScope
import io.github.edocap2710.fiveeapp.core.rules.Weapon
import io.github.edocap2710.fiveeapp.core.rules.WeaponScope

/**
 * What an item does to the numbers while it is in use. The data gives flat bonuses (contract §11.9) without
 * saying when they apply, so every item of v2.42.0 with such a bonus was checked against its text: bonuses that
 * hold only at times (against ranged attacks, for a minute, after a command word) are left out, and those with a
 * condition the engine can check are listed here by the item's name. An item that is not listed has exactly the
 * bonuses of the data; one without any is carried as it is.
 */
internal object CuratedItems {
    /** The definition of the item [entry]; a generated variant ("Defender Longsword") goes by its model's name. */
    fun definitionOf(
        entry: RulesEntry,
        rules: ItemRules,
        facts: ItemFacts,
    ): ItemDefinition {
        val curated = curatedOf(entry)
        val fixed = modifiersOf(entry, rules, facts, curated)
        val effect =
            when {
                fixed.isEmpty() && curated.extra == null -> null
                else -> FeatureEffect { context -> curated.modifiersIn(context, fixed) }
            }
        return ItemDefinition(
            entry.id.value,
            facts.weight,
            facts.requiresAttunement,
            effect,
            ammunitionOf(entry, rules, facts),
        )
    }

    /** What magic ammunition adds; that without a bonus is shot like any other. */
    private fun ammunitionOf(
        entry: RulesEntry,
        rules: ItemRules,
        facts: ItemFacts,
    ): Ammunition? {
        if (facts.type !in ammunitionTypes) return null
        val attack = rules.bonuses["weaponAttack"] ?: 0
        val damage = rules.bonuses["weaponDamage"] ?: 0
        val kind = Weapon.kindOf(rules.baseItem ?: entry.id.value)
        return Ammunition(kind, attack, damage).takeIf { attack != 0 || damage != 0 }
    }

    /** Arrows and bolts, and what firearms shoot. */
    private val ammunitionTypes = setOf("A", "AF")

    /** The bonus to AC of the armour or shield [entry] itself, 0 when it only holds at times. */
    fun ownArmorClass(
        entry: RulesEntry,
        rules: ItemRules,
    ): Int = if (AC in curatedOf(entry).ignored) 0 else rules.bonuses[AC] ?: 0

    /** "You are considered trained with this armor even if you lack training" (and its 2014 wording). */
    fun trainsWearer(entry: RulesEntry): Boolean = nameOf(entry) == "elven chain"

    private fun nameOf(entry: RulesEntry): String = Weapon.kindOf((entry.parentId ?: entry.id).value)

    private fun curatedOf(entry: RulesEntry): Curated {
        val ownName = Weapon.kindOf(entry.id.value)
        return byId[entry.id.value] ?: byName[ownName.replace(plusPrefix, "")] ?: byName[nameOf(entry)] ?: Curated.None
    }

    private fun modifiersOf(
        entry: RulesEntry,
        rules: ItemRules,
        facts: ItemFacts,
        curated: Curated,
    ): List<RuleModifier> {
        // The scores and bonuses of a potion or an oil last an hour.
        if (facts.type == POTION || curated == Curated.Nothing) return emptyList()

        fun bonus(key: String): Int? = if (key in curated.ignored) null else rules.bonuses[key]
        // The bonus of armour and shields is part of their own statistics.
        val worn = rules.armor != null || rules.shield != null
        return buildList {
            if (!worn) bonus(AC)?.let { add(RuleModifier.ArmorClassBonus(it)) }
            bonus("savingThrow")?.let { add(RuleModifier.SavingThrowBonus(it)) }
            bonus("abilityCheck")?.let { add(RuleModifier.AbilityCheckBonus(it)) }
            bonus("proficiencyBonus")?.let { add(RuleModifier.ProficiencyBonusIncrease(it)) }
            bonus("spellAttack")?.let { add(RuleModifier.SpellAttackBonus(it, curated.spellAttacks)) }
            bonus("spellSaveDc")?.let { add(RuleModifier.SpellSaveDcBonus(it, curated.spells)) }
            rules.abilityScores.forEach { (key, score) ->
                Keywords.ability(key)?.let { add(RuleModifier.AbilityScoreSet(it, score)) }
            }
            // Without attunement it is a book that raises the score for good once it is read, not while it is carried.
            if (facts.requiresAttunement && ABILITIES !in curated.ignored) {
                val grant = rules.abilities.singleOrNull()
                grant?.fixed?.forEach { (key, amount) ->
                    Keywords.ability(key)?.let {
                        add(RuleModifier.AbilityScoreBonus(it, amount, grant.max ?: curated.maximumScore))
                    }
                }
            }
            if (SPEED !in curated.ignored) addAll(speedsOf(rules))
            curated.weaponBonus?.let { scope ->
                // On a weapon or armour these are the item's own, or of another form.
                val attack = if (rules.weapon == null) rules.bonuses["weaponAttack"] ?: 0 else 0
                val damage = if (rules.weapon == null) rules.bonuses["weaponDamage"] ?: 0 else 0
                add(RuleModifier.WeaponBonus(scope, attack, damage))
            }
        }
    }

    /** The speeds the item gives. Its bonuses and factors to speed all come from something that has to be used first. */
    private fun speedsOf(rules: ItemRules): List<RuleModifier> =
        rules.speed.static.mapNotNull { (id, feet) ->
            if (id == WALK) {
                RuleModifier.SpeedSet(feet)
            } else {
                SpeedMode.fromId(id)?.let { RuleModifier.SpecialSpeed(it, feet) }
            }
        } +
            rules.speed.equal
                .filterValues { it == WALK }
                .keys
                .mapNotNull(SpeedMode::fromId)
                .map { RuleModifier.SpecialSpeed(it) }

    /** What the data does not say about an item. */
    private class Curated(
        /** Keys of the data's bonuses that do not always apply, or are not for every roll. */
        val ignored: Set<String> = emptySet(),
        val spells: SpellScope = SpellScope.All,
        val spellAttacks: SpellScope = SpellScope.All,
        /** Which weapons the bonuses to weapon attacks and damage are for; null for the item itself. */
        val weaponBonus: WeaponScope? = null,
        val maximumScore: Int? = 20,
        /** True where the fixed bonuses hold. */
        val condition: (EffectContext) -> Boolean = { true },
        val extra: ((EffectContext) -> List<RuleModifier>)? = null,
    ) {
        fun modifiersIn(
            context: EffectContext,
            fixed: List<RuleModifier>,
        ): List<RuleModifier> = (if (condition(context)) fixed else emptyList()) + extra?.invoke(context).orEmpty()

        companion object {
            val None = Curated()

            /** None of the item's numbers is lasting: cards to draw, pages to read, auras to light. */
            val Nothing = Curated()
        }
    }

    private const val AC = "ac"
    private const val ABILITIES = "abilities"
    private const val SPEED = "speed"
    private const val WALK = "walk"
    private const val POTION = "P"
    private val plusPrefix = Regex("""^\+\d """)

    private val bare: (EffectContext) -> Boolean = { it.armor == null && it.shield == null }

    private fun ignoring(vararg keys: String) = Curated(ignored = keys.toSet())

    /** A speed the data leaves out; without [feet], one equal to the walking speed. */
    private fun moving(
        mode: SpeedMode,
        feet: Int? = null,
    ) = Curated(extra = { listOf(RuleModifier.SpecialSpeed(mode, feet)) })

    private fun ofClass(name: String) = SpellScope(setOf(name)).let { Curated(spells = it, spellAttacks = it) }

    /** The save DC is of one class's spells, the attack bonus of any spell. */
    private fun saveDcOfClass(name: String) = Curated(spells = SpellScope(setOf(name)))

    private fun oneSave(ability: Ability) =
        Curated(
            ignored = setOf("savingThrow"),
            extra = { listOf(RuleModifier.SavingThrowBonus(1, setOf(ability))) },
        )

    private val bows = setOf("longbow", "shortbow")

    /** Versions that differ from the others of their name. The 2024 boots fly for an hour at the cost of a charge. */
    private val byId: Map<String, Curated> = mapOf("item:winged boots|xdmg" to ignoring(SPEED))

    private val byName: Map<String, Curated> =
        buildMap {
            // Only against ranged attacks; for every two allies nearby.
            listOf("arrow-catching shield", "pariah's shield").forEach { put(it, ignoring(AC)) }
            // "If ruidium is destroyed", the armour becomes +1 armour and the shield a +2 shield.
            listOf("ruidium armor", "ruidium shield").forEach { put(it, ignoring(AC)) }
            // Attack bonus moved to AC each turn; a bonus action; the off hand only.
            listOf("defender", "quarterstaff of the acrobat", "true-ice shards (dagger)").forEach {
                put(it, ignoring(AC))
            }
            listOf("bracers of defense", "bracers of asmodeus").forEach { put(it, Curated(condition = bare)) }
            put("badge of the watch", Curated(condition = { it.shield == null }))
            // Saves against magic only; against dropping what the hand holds (+1 to all the others).
            put("leather golem armor", ignoring("savingThrow"))
            put(
                "netherese ring of protection",
                Curated(ignored = setOf("savingThrow"), extra = { listOf(RuleModifier.SavingThrowBonus(1)) }),
            )
            put("dimensional loop", oneSave(Ability.Strength))
            put("timepiece of travel", oneSave(Ability.Dexterity))
            put("rotor of return", oneSave(Ability.Constitution))
            put("chronolometer", oneSave(Ability.Intelligence))
            put("ioun stone, self-preservation", oneSave(Ability.Intelligence))
            put("wheel of stars", oneSave(Ability.Wisdom))
            put("far gear", oneSave(Ability.Charisma))
            // Death saving throws only.
            put("ioun stone of vitality", ignoring("savingThrow"))
            // The data leaves out the same bonus to ability checks.
            put("harkon's bite", Curated(extra = { listOf(RuleModifier.AbilityCheckBonus(1)) }))

            put("all-purpose tool", ofClass("artificer"))
            listOf("arcane grimoire" to "wizard", "bloodwell vial" to "sorcerer", "rhythm-maker's drum" to "bard")
                .forEach { (name, owner) -> put(name, saveDcOfClass(owner)) }
            put("reveler's concertina", saveDcOfClass("bard"))
            listOf(
                "rod of the pact keeper",
                "psionic rod of the honed mind",
                "tranquil rod of the honed mind",
                "vigilant rod of the honed mind",
            ).forEach { put(it, saveDcOfClass("warlock")) }
            put("moon sickle", Curated(spells = SpellScope(setOf("druid", "ranger"))))
            put(
                "jester's mask",
                SpellScope(ability = Ability.Charisma).let { Curated(spells = it, spellAttacks = it) },
            )

            // "If you aren't wearing armor, your base Armor Class is 15 + your Dexterity modifier."
            put(
                "robe of the archmagi",
                Curated(
                    extra = { context ->
                        if (context.armor == null) {
                            listOf(RuleModifier.ArmorClassFormula(15, listOf(Ability.Dexterity), allowsShield = true))
                        } else {
                            emptyList()
                        }
                    },
                ),
            )

            put(
                "bracers of archery",
                Curated(
                    weaponBonus = WeaponScope.Kinds(bows),
                    extra = { listOf(RuleModifier.WeaponTraining(bows)) },
                ),
            )
            val ashenBand = "ashen band of"
            val degrees = listOf("", "greater ", "unmatched ", "endless ")
            degrees.forEach { degree ->
                put("$ashenBand ${degree}might", Curated(weaponBonus = WeaponScope.Melee))
                put("$ashenBand ${degree}vengeance", Curated(weaponBonus = WeaponScope.Ranged))
            }
            listOf("wraps of unarmed power", "wraps of unarmed prowess", "eldritch claw tattoo", "insignia of claws")
                .forEach { put(it, Curated(weaponBonus = WeaponScope.UnarmedStrike)) }
            put(
                "demon armor",
                Curated(
                    weaponBonus = WeaponScope.UnarmedStrike,
                    extra = { listOf(RuleModifier.UnarmedStrikeDie(8, "slashing")) },
                ),
            )

            put("orb of the veil", Curated(maximumScore = null))
            put("shard of xeluan", Curated(maximumScore = 22))
            // Only with a belt of giant strength and gauntlets of ogre power.
            put("hammer of thunderbolts", ignoring(ABILITIES))

            listOf(
                // For a while: after a charge, an action or a command word, while blown, or in another form.
                "amethyst lodestone",
                "crown of whirling comets",
                "eagle whistle",
                "medal of the conch",
                "nimbus coronet",
                "wings of flying",
                "wingwear",
                // Only for a worshiper of Thassa with the piety for it.
                "dekella, bident of thassa",
                // Only after helping to slay an elemental.
                "ring of air elemental command",
            ).forEach { put(it, ignoring(SPEED)) }
            put("mariner's armor", moving(SpeedMode.Swim))
            put("sword of zariel", moving(SpeedMode.Fly, 90))
            put("ring of elemental command (water)", moving(SpeedMode.Swim, 60))
            put("life-staff of the web lair", moving(SpeedMode.Climb))
            put("calimemnon crystal", moving(SpeedMode.Fly, 30))
            put("orb of damara", moving(SpeedMode.Fly, 60))
            // "All your speeds increase by 10 feet."
            put("bracers of celerity", Curated(extra = { listOf(RuleModifier.SpeedBonus(10)) }))
            // "Your walking speed increases by 10 feet."
            put("wayfarer's boots", Curated(extra = { listOf(RuleModifier.SpeedBonus(10, modes = emptySet())) }))

            listOf(
                "banner of the krig rune",
                "book of exalted deeds",
                "book of vile darkness",
                "book of vile darkness (variant)",
                "deck of many more things",
                "deck of many things",
                "deck of several things",
                "deck of wonder",
                "flying chariot",
                "rod of alertness",
                // Only for creatures of good alignment, which the rules do not track.
                "statuette of saint markovia",
                "tasha's creeping keelboat",
                "teeth of dahlver-nar",
                "the infernal machine of lum the mad",
                "war horn of valor",
            ).forEach { put(it, Curated.Nothing) }
        }
}
