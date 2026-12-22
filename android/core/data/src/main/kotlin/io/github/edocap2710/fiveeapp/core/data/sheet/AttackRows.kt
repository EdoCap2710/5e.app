package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.CharacterSheet
import io.github.edocap2710.fiveeapp.core.rules.DamageRoll
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.SpellcastingLine
import io.github.edocap2710.fiveeapp.core.rules.Weapon
import io.github.edocap2710.fiveeapp.core.rules.WeaponAttack

/**
 * The rows of the attack table: weapons, the unarmed strike, what the player added by hand, then the cantrips
 * that deal damage. A correction is found by the key of its row: the entry of the weapon or cantrip, so it
 * stays with the weapon wherever it is in the inventory.
 */
internal class AttackRows(
    private val rules: CharacterRules,
    private val sheet: CharacterSheet,
    private val picks: SheetPicks,
    private val facts: SheetFacts,
    private val inventory: Inventory,
    private val byHand: Decision.SetAttacks,
    private val nameOf: (EntryId) -> String,
) {
    fun all(): List<SheetAttack> = sheet.weaponAttacks.map(::weapon) + byHand.added.mapIndexed(::added) + cantrips()

    private fun weapon(attack: WeaponAttack): SheetAttack {
        val unarmed = attack.weaponId == WeaponAttack.UNARMED_STRIKE
        val id = EntryId(attack.weaponId)
        val header = facts.headers[id]
        val suffix =
            when {
                attack.offHand -> OFF_HAND
                attack.polearmStrike -> POLEARM
                else -> ""
            }
        return SheetAttack(
            key = attack.weaponId + suffix,
            kind = if (unarmed) AttackKind.UnarmedStrike else AttackKind.Weapon,
            name = attack.line?.let { inventory[it]?.name } ?: if (unarmed) UNARMED_STRIKE else nameOf(id),
            entryId = id.takeUnless { unarmed },
            ability = attack.ability,
            proficient = attack.proficient,
            attackBonus = signed(attack.attackBonus),
            damage = written(attack.damage, attack.damageBonus),
            damageType = attack.damageType,
            twoHandedDamage = attack.twoHanded?.let { written(it.dice, it.bonus) },
            thrownDamage = attack.thrown?.let { written(it.dice, it.bonus) },
            offHand = attack.offHand,
            polearmStrike = attack.polearmStrike,
            // Nick: the extra attack is part of the Attack action.
            bonusAction = attack.polearmStrike || (attack.offHand && !hasNick),
            attacksPerAction = attack.attacksPerAction,
            unattuned = attack.unattuned,
            extras = extras.of(attack),
            shots =
                attack.ammunition.map { shot ->
                    SheetShot(
                        name = inventory[shot.line]?.name ?: nameOf(EntryId(shot.itemId)),
                        attackBonus = signed(shot.attackBonus),
                        damage = written(shot.damage.dice, shot.damage.bonus),
                    )
                },
            attackParts = attack.attackParts,
            damageParts = attack.damageParts,
            properties = header?.field("properties"),
            mastery = header?.field("mastery")?.takeIf { isMastered(attack.weaponId) },
        ).corrected()
    }

    private val extras = AttackExtras(rules, sheet, picks, facts, nameOf)

    /** A mastered Nick weapon is in use. */
    private val hasNick by lazy {
        sheet.weaponAttacks.any { attack ->
            facts.headers[EntryId(attack.weaponId)]?.field("mastery")?.contains("Nick") == true &&
                isMastered(attack.weaponId)
        }
    }

    private val mastered by lazy { picks.of(ChoiceTopic.WeaponMastery).map(Weapon::kindOf).toSet() }

    /** A mastery is of a kind of weapon, magic ones included. */
    private fun isMastered(weaponId: String): Boolean = rules.catalog.weapons[weaponId]?.kind in mastered

    private fun added(
        index: Int,
        text: AttackText,
    ) = SheetAttack(
        key = "$ADDED$index",
        kind = AttackKind.ByHand,
        name = text.name.orEmpty(),
        entryId = null,
        ability = null,
        proficient = true,
        attackBonus = text.toHit.orEmpty(),
        damage = text.damage,
        damageType = text.damageType,
        properties = text.notes,
        mastery = null,
        correction = text,
    )

    private fun SheetAttack.corrected(): SheetAttack {
        val text = byHand.corrections[key] ?: return this
        val attackBonusByHand = text.toHit
        return copy(
            name = text.name ?: name,
            attackBonus = attackBonusByHand ?: attackBonus,
            attackParts = attackParts.takeIf { attackBonusByHand == null }.orEmpty(),
            damageParts = damageParts.takeIf { text.damage == null }.orEmpty(),
            // A damage set by hand already has what the weapon itself deals; Sneak Attack still comes on top.
            extras = extras.filter { it.name != null || text.damage == null },
            shots = shots.takeIf { text.damage == null && attackBonusByHand == null }.orEmpty(),
            // "+7" is an attack roll, "15" still a save DC.
            save = save.takeIf { attackBonusByHand?.firstOrNull()?.isDigit() != false },
            damage = text.damage ?: damage,
            damageType = text.damageType ?: damageType,
            // What the rules give in two hands or thrown says nothing about a damage set by hand.
            twoHandedDamage = twoHandedDamage.takeIf { text.damage == null },
            thrownDamage = thrownDamage.takeIf { text.damage == null },
            properties = text.notes ?: properties,
            mastery = mastery.takeIf { text.notes == null },
            correction = text,
            computed = this,
        )
    }

    // Cantrips

    /** The numbers a spell from [source] is cast with: its class's, those of the species or feat, or the only ones. */
    fun castingOf(source: EntryId): SpellcastingLine? {
        val ownClass = rules.classOf(source)
        return sheet.spellcasting.firstOrNull { it.classId == ownClass }
            ?: sheet.grantedSpellcasting.firstOrNull { it.classId == source.value }
            // An invocation says nothing of the ability: it is the class's.
            ?: sheet.spellcasting.singleOrNull()
    }

    private fun cantrips(): List<SheetAttack> =
        picks.spellSources
            .filterKeys { facts.spellLevels[it] == 0 }
            .mapNotNull { (id, origins) ->
                val cantrip = facts.cantrips[id] ?: return@mapNotNull null
                val attack = CantripAttack.of(id, cantrip, sheet.characterLevel) ?: return@mapNotNull null
                // From two sources, the better one is used.
                val (origin, casting) =
                    origins
                        .mapNotNull { origin -> castingOf(origin.sourceId)?.let { origin to it } }
                        .maxByOrNull { it.second.attackBonus.value } ?: return@mapNotNull null
                SheetAttack(
                    key = id.value,
                    kind = AttackKind.Cantrip,
                    name = nameOf(id),
                    entryId = id,
                    ability = casting.ability,
                    proficient = true,
                    attackBonus =
                        if (cantrip.spellAttack) signed(casting.attackBonus.value) else casting.saveDc.value.toString(),
                    save = cantrip.save.takeUnless { cantrip.spellAttack },
                    damage = damage(attack, id, rules.classOf(origin.sourceId), casting.ability),
                    damageType = cantrip.damageTypes.singleOrNull(),
                    beams = attack.beams,
                    extras = if (cantrip.spellAttack) extras.ofSpellAttack() else emptyList(),
                    properties = facts.headers[id]?.field("range"),
                    mastery = null,
                ).corrected()
            }.sortedBy { it.name }

    private fun damage(
        attack: CantripAttack,
        id: EntryId,
        classId: String?,
        ability: Ability,
    ): String? {
        val bonus =
            (if (attack.addsAbility) modifier(ability) else 0) +
                (if (isAgonizing(id)) modifier(Ability.Charisma) else 0) +
                if (classId != null && hasPotentSpellcasting(classId)) modifier(Ability.Wisdom) else 0
        return DamageRoll(attack.dice, bonus).run { written(dice, bonus) }
    }

    private fun modifier(ability: Ability): Int = sheet.abilities.getValue(ability).modifier

    /** 2014: Eldritch Blast. 2024: the cantrips picked for the invocation. */
    private fun isAgonizing(cantrip: EntryId): Boolean =
        sheet.features.any { it.value.startsWith(AGONIZING_BLAST) } &&
            if (picked2024.isEmpty()) Weapon.kindOf(cantrip.value) == "eldritch blast" else cantrip.value in picked2024

    private val picked2024 by lazy { picks.ofFeature("${AGONIZING_BLAST}xphb").toSet() }

    /** "Add your Wisdom modifier to the damage you deal with any Cleric cantrip" (a 2014 domain, or a 2024 pick). */
    private fun hasPotentSpellcasting(classId: String): Boolean {
        val className = Weapon.kindOf(classId)
        val fromSubclass = "subclassfeature:$POTENT|$className|"
        return sheet.features.any { it.value.startsWith(fromSubclass) } ||
            rules.choices.any { spec ->
                spec.topic == ChoiceTopic.FeatureOption &&
                    spec.sourceId.value == classId &&
                    picks.of(spec.id).any { it.equals(POTENT, ignoreCase = true) }
            }
    }

    companion object {
        /** Ends the key of the extra attack of two-weapon fighting. */
        const val OFF_HAND = "#off-hand"

        /** Ends the key of the bonus action strike of Polearm Master. */
        const val POLEARM = "#polearm"

        /** Starts the key of an attack the player added; its place in the list follows. */
        const val ADDED = "added:"
        const val UNARMED_STRIKE = "Unarmed Strike"
        private const val AGONIZING_BLAST = "optfeature:agonizing blast|"
        private const val POTENT = "potent spellcasting"
    }
}
