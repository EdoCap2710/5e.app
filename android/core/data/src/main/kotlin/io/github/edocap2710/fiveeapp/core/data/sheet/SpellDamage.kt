package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.rules.SlotDice

/** The attacks a spell adds damage to. */
internal enum class SpellTarget {
    /** Every attack roll, those of spells too. */
    Attack,

    /** With weapons and unarmed strikes. */
    WeaponAttack,

    /** With weapons only. */
    Weapon,

    /** With melee weapons and unarmed strikes. */
    Melee,

    RangedWeapon,
}

/** The damage a spell adds to the hits of who casts it. */
internal data class SpellDamage(
    val target: SpellTarget,
    val dice: String,
    val type: String? = null,
    val use: ExtraUse = ExtraUse.WhileActive,
    val slotDice: SlotDice? = null,
    val attackBonus: Int = 0,
) {
    companion object {
        private fun smite(
            dice: String,
            type: String,
            slotDice: SlotDice? = null,
        ) = SpellDamage(SpellTarget.Melee, dice, type, ExtraUse.SpellSlot, slotDice)

        /** `<name>|<source>`, as in the entry id: the editions differ. Checked against the texts of v2.42.0. */
        private val spells =
            mapOf(
                "banishing smite|phb" to
                    SpellDamage(SpellTarget.WeaponAttack, "5d10", "force", ExtraUse.SpellSlot),
                "banishing smite|xphb" to smite("5d10", "force"),
                "blinding smite|phb" to smite("3d8", "radiant"),
                "blinding smite|xphb" to smite("3d8", "radiant", SlotDice(0, 8)),
                "branding smite|phb" to
                    SpellDamage(SpellTarget.WeaponAttack, "2d6", "radiant", ExtraUse.SpellSlot, SlotDice(0, 6)),
                "conjure minor elementals|xphb" to
                    SpellDamage(SpellTarget.Attack, "2d8", slotDice = SlotDice(-2, 8)),
                "crusader's mantle|phb" to SpellDamage(SpellTarget.WeaponAttack, "1d4", "radiant"),
                "crusader's mantle|xphb" to SpellDamage(SpellTarget.WeaponAttack, "1d4", "radiant"),
                "divine favor|phb" to SpellDamage(SpellTarget.WeaponAttack, "1d4", "radiant"),
                "divine favor|xphb" to SpellDamage(SpellTarget.Weapon, "1d4", "radiant"),
                "divine smite|xphb" to smite("2d8", "radiant", SlotDice(1, 8)),
                "elemental weapon|phb" to SpellDamage(SpellTarget.Weapon, "1d4", attackBonus = 1),
                "elemental weapon|xphb" to SpellDamage(SpellTarget.Weapon, "1d4", attackBonus = 1),
                "flame arrows|xge" to SpellDamage(SpellTarget.RangedWeapon, "1d6", "fire"),
                "fount of moonlight|xphb" to SpellDamage(SpellTarget.Melee, "2d6", "radiant"),
                "hex|phb" to SpellDamage(SpellTarget.Attack, "1d6", "necrotic"),
                "hex|xphb" to SpellDamage(SpellTarget.Attack, "1d6", "necrotic"),
                "holy weapon|xge" to SpellDamage(SpellTarget.Weapon, "2d8", "radiant"),
                "hunter's mark|phb" to SpellDamage(SpellTarget.WeaponAttack, "1d6"),
                "hunter's mark|xphb" to SpellDamage(SpellTarget.Attack, "1d6", "force"),
                "searing smite|phb" to smite("1d6", "fire", SlotDice(0, 6)),
                "searing smite|xphb" to smite("1d6", "fire", SlotDice(0, 6)),
                "shining smite|xphb" to smite("2d6", "radiant", SlotDice(0, 6)),
                "spirit shroud|tce" to SpellDamage(SpellTarget.Attack, "1d8"),
                "staggering smite|phb" to smite("4d6", "psychic"),
                "staggering smite|xphb" to smite("4d6", "psychic", SlotDice(0, 6)),
                "tenser's transformation|xge" to SpellDamage(SpellTarget.WeaponAttack, "2d12", "force"),
                "thunderous smite|phb" to smite("2d6", "thunder"),
                "thunderous smite|xphb" to smite("2d6", "thunder", SlotDice(1, 6)),
                "wrathful smite|phb" to smite("1d6", "psychic"),
                "wrathful smite|xphb" to smite("1d6", "necrotic", SlotDice(0, 6)),
            )

        fun of(id: EntryId): SpellDamage? = spells[id.value.substringAfter(':')]
    }
}
