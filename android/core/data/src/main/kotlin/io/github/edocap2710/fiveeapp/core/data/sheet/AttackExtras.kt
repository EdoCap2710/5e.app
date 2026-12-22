package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.AttackExtra
import io.github.edocap2710.fiveeapp.core.rules.CharacterSheet
import io.github.edocap2710.fiveeapp.core.rules.SlotDice
import io.github.edocap2710.fiveeapp.core.rules.WeaponAttack

/** What the hits of each attack can deal on top of its damage: by the weapon itself, by features and by spells. */
internal class AttackExtras(
    private val rules: CharacterRules,
    private val sheet: CharacterSheet,
    private val picks: SheetPicks,
    private val facts: SheetFacts,
    private val nameOf: (EntryId) -> String,
) {
    /** The levels of the spell slots the character has. */
    private val slotLevels: List<Int> =
        (
            sheet.spellSlots.mapIndexedNotNull { index, slots -> (index + 1).takeIf { slots.value > 0 } } +
                listOfNotNull(sheet.pactMagic?.takeIf { it.slots.value > 0 }?.slotLevel)
        ).distinct().sorted()

    /** The spells the character can cast that add damage to attacks. */
    private val spells: List<Pair<EntryId, SpellDamage>> =
        picks.spellSources
            .filterValues { origins -> origins.any { it.ready } }
            .keys
            .mapNotNull { id -> SpellDamage.of(id)?.let { id to it } }
            .sortedBy { (id, _) -> nameOf(id) }

    fun of(attack: WeaponAttack): List<SheetExtra> {
        val weapon = rules.catalog.weapons[attack.weaponId]
        val ranged = weapon?.ranged == true
        val own = facts.weaponTexts[EntryId(attack.weaponId)]?.let { WeaponText.extrasOf(it, ranged) }.orEmpty()
        val fromSpells =
            spells.filter { (_, spell) ->
                when (spell.target) {
                    SpellTarget.Attack, SpellTarget.WeaponAttack -> true
                    SpellTarget.Weapon -> weapon != null
                    SpellTarget.Melee -> !ranged
                    SpellTarget.RangedWeapon -> ranged
                }
            }
        return own + attack.extras.map(::ofFeature) + fromSpells.map { (id, spell) -> ofSpell(id, spell) }
    }

    fun ofSpellAttack(): List<SheetExtra> =
        spells.filter { (_, spell) -> spell.target == SpellTarget.Attack }.map { (id, spell) -> ofSpell(id, spell) }

    private fun ofFeature(extra: AttackExtra) =
        SheetExtra(
            name = extra.name,
            damage = extra.dice?.let { written(it, extra.bonus) } ?: extra.bonus.toString(),
            damageTypes = extra.damageTypes,
            use = extra.use,
            attackBonus = extra.attackBonus,
            slotDamage = extra.slotDice?.let { slotDamage(it, from = 1) }.orEmpty(),
        )

    private fun ofSpell(
        id: EntryId,
        spell: SpellDamage,
    ) = SheetExtra(
        name = nameOf(id),
        damage = if (id == HUNTERS_MARK && isFoeSlayer) FOE_SLAYER_DIE else spell.dice,
        damageTypes = listOfNotNull(spell.type),
        use = spell.use,
        attackBonus = spell.attackBonus,
        slotDamage = spell.slotDice?.let { slotDamage(it, from = facts.spellLevels[id] ?: 1) }.orEmpty(),
        fromSpell = true,
    )

    private fun slotDamage(
        dice: SlotDice,
        from: Int,
    ): Map<Int, String> = slotLevels.filter { it >= from }.associateWith(dice::at)

    /** The level 20 feature of the 2024 ranger. */
    private val isFoeSlayer get() = sheet.features.any { it.value.startsWith("classfeature:foe slayer|ranger|xphb|") }

    private companion object {
        val HUNTERS_MARK = EntryId("spell:hunter's mark|xphb")
        const val FOE_SLAYER_DIE = "1d10"
    }
}

/** `1d8+3`; a flat number is added up, and no damage at all (a net) is null. */
internal fun written(
    dice: String,
    bonus: Int,
): String? {
    val flat = dice.toIntOrNull()
    return when {
        flat == 0 -> null
        flat != null -> maxOf(0, flat + bonus).toString()
        bonus == 0 -> dice
        else -> dice + signed(bonus)
    }
}
