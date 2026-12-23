package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.ATTUNEMENT_LIMIT
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.BonusSource
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty

/**
 * A computed character ready to be shown or printed: names instead of ids, formatted numbers, rows of
 * attacks, spells and features. Made by [CharacterSheetLoader]; it knows nothing of the UI, so the in-app
 * sheet and the official PDF are filled from the same values.
 *
 * Names of entries are content, in English like the rest of the compendium. The vocabulary of the rules
 * (abilities, skills, armour training) stays typed, for whoever shows it to name it in their language.
 */
data class CharacterSheetModel(
    val name: String,
    val edition: RulesEdition,
    /** Total of all class levels; 0 before the first. */
    val characterLevel: Int,
    /** In the order the classes were first taken. */
    val classes: List<SheetClass>,
    val species: SheetEntry?,
    val background: SheetEntry?,
    val size: Size,
    val armorClass: SheetNumber,
    val hitPoints: SheetNumber,
    val hitDice: List<SheetHitDice>,
    val initiative: SheetNumber,
    /** Walking speed in feet. */
    val speed: SheetNumber,
    /** The other speeds the character has, in feet. */
    val specialSpeeds: List<SheetSpeed> = emptyList(),
    val proficiencyBonus: SheetNumber,
    /** The six abilities in their usual order. */
    val abilities: List<SheetAbility>,
    /** All eighteen skills, alphabetical in English. */
    val skills: List<SheetSkill>,
    /** Passive Perception, Investigation and Insight. */
    val passives: List<SheetPassive>,
    val senses: List<SheetSense>,
    val attacks: List<SheetAttack>,
    val proficiencies: SheetProficiencies,
    /** One per spellcasting class. */
    val casting: List<SheetCasting>,
    /** One per species, background or feat whose spells are cast with numbers of their own. */
    val grantedCasting: List<SheetCasting> = emptyList(),
    /** Spell slots of the Spellcasting feature, only the levels with slots. */
    val spellSlots: List<SheetSlots>,
    /** Pact Magic slots, which never mix with [spellSlots]. */
    val pactSlots: SheetSlots?,
    /** Cantrips (level 0) first, then each spell level with spells. */
    val spells: List<SheetSpellLevel>,
    /** Class features per class, then species traits, the background's feature and feats; empty groups are left out. */
    val features: List<SheetFeatureGroup>,
    val equipment: SheetEquipment,
    /** Who the character is, in the player's words. */
    val profile: CharacterProfile = CharacterProfile(),
    val portrait: PortraitRef? = null,
    /** What it spends and gets back by resting: features first, then spell slots and hit dice. */
    val resources: List<SheetResource> = emptyList(),
) {
    /** Every number the player can correct by hand. */
    val numbers: List<SheetNumber>
        get() =
            listOf(armorClass, hitPoints, initiative, speed, proficiencyBonus) +
                specialSpeeds.map { it.feet } +
                hitDice.map { it.count } +
                abilities.flatMap { listOf(it.score, it.save.bonus) } +
                skills.map { it.check.bonus } +
                passives.map { it.score } +
                (casting + grantedCasting).flatMap { listOf(it.saveDc, it.attackBonus) } +
                (spellSlots + listOfNotNull(pactSlots)).map { it.count } +
                listOf(equipment.carryingCapacity, equipment.dragLiftPush)

    /** True if the sheet has anything about spells to show. */
    val hasSpellcasting: Boolean
        get() = casting.isNotEmpty() || spellSlots.isNotEmpty() || pactSlots != null || spells.isNotEmpty()

    /** True if there are spellcasting numbers or slots, whatever gives them. */
    val hasCastingNumbers: Boolean
        get() = casting.isNotEmpty() || grantedCasting.isNotEmpty() || spellSlots.isNotEmpty() || pactSlots != null

    /** True if the spells come from more than one source, so each needs to say which. */
    val hasSeveralSpellSources: Boolean
        get() =
            spells
                .flatMap { it.spells }
                .flatMap { it.sources }
                .distinct()
                .size > 1
}

/** A named entry of the compendium. */
data class SheetEntry(
    val id: EntryId,
    val name: String,
)

/** A computed number with the player's correction, if any; [key] is what an override is stored under. */
data class SheetNumber(
    val key: StatKey,
    /** The number to show: the correction if there is one. */
    val value: Int,
    /** What the rules give. */
    val computed: Int,
    val isOverridden: Boolean,
    /** True for modifiers and bonuses, shown with their sign. */
    val signed: Boolean,
) {
    /** [value] as written on a sheet: `16`, `+5`, `−1` (with a real minus sign). */
    val text: String get() = format(value)

    val computedText: String get() = format(computed)

    /** [number] written like [text]. */
    fun format(number: Int): String = if (signed) signed(number) else number.toString()
}

/** A modifier or bonus with its sign: `+2`, `−1`. */
fun signed(value: Int): String = if (value >= 0) "+$value" else "−${-value}"

data class SheetClass(
    val entry: SheetEntry,
    val level: Int,
    val subclass: SheetEntry?,
)

/** The hit dice of one size: `5d10`. */
data class SheetHitDice(
    val die: HitDie,
    val count: SheetNumber,
) {
    val text: String get() = "${count.text}d${die.sides}"

    val computedText: String get() = "${count.computedText}d${die.sides}"
}

/** A speed other than walking. */
data class SheetSpeed(
    val mode: SpeedMode,
    val feet: SheetNumber,
)

data class SheetAbility(
    val ability: Ability,
    val score: SheetNumber,
    /** Derived from the score: correct that instead. */
    val modifier: String,
    val save: SheetCheck,
)

/** A saving throw or skill: its total bonus and how proficient the character is. */
data class SheetCheck(
    val bonus: SheetNumber,
    val proficiency: ProficiencyLevel,
)

data class SheetSkill(
    val skill: Skill,
    val check: SheetCheck,
)

data class SheetPassive(
    val skill: Skill,
    val score: SheetNumber,
)

/** A sense with its range; [id] is the keyword of the data (`darkvision`, `blindsight`, …). */
data class SheetSense(
    val id: String,
    val feet: Int,
)

/** What an attack is made with. */
enum class AttackKind { Weapon, UnarmedStrike, Cantrip, ByHand }

/** Damage a hit can deal on top of the attack's own. */
data class SheetExtra(
    /** The feature, feat or spell it comes from; null for what the weapon itself deals. */
    val name: String?,
    /** `3d6`, `1d6+2` or a flat `2`. */
    val damage: String,
    /** More than one is the player's choice; none is the weapon's own type, or one that only [text] tells. */
    val damageTypes: List<String> = emptyList(),
    val use: ExtraUse = ExtraUse.EveryHit,
    /** What using it adds to the attack roll. */
    val attackBonus: Int = 0,
    /** Set when the damage grows with the spell slot: what each slot the character has gives. */
    val slotDamage: Map<Int, String> = emptyMap(),
    /** The sentence of the rules it was read from. */
    val text: String? = null,
    /** At most one of those with the same group applies to a hit. */
    val group: String? = null,
    val fromSpell: Boolean = false,
    /** What using it spends, when the sheet counts it. */
    val resource: SheetResource? = null,
)

/** An attack with magic ammunition the character carries. */
data class SheetShot(
    val name: String,
    val attackBonus: String,
    val damage: String?,
)

/** One row of the attack table. */
data class SheetAttack(
    /** What a correction by hand is stored under; see [AttackKind.ByHand] for attacks that are wholly by hand. */
    val key: String,
    val name: String,
    /** Null for an unarmed strike and for what the player added. */
    val entryId: EntryId?,
    val ability: Ability?,
    val proficient: Boolean,
    /** `+5`; the number of the save DC when [save] is set. */
    val attackBonus: String,
    /** Dice and bonus, `1d8+3`; null for a weapon that deals no damage (a net). */
    val damage: String?,
    /** `slashing`, from the data. */
    val damageType: String?,
    /** The weapon's properties in words: `Finesse, Light, Thrown (20/60 ft.)`; the range of a cantrip. */
    val properties: String?,
    /** The mastery property (2024), only when the character has mastered this kind of weapon. */
    val mastery: String?,
    val kind: AttackKind = AttackKind.Weapon,
    /** The saving throw the target makes instead of an attack roll. */
    val save: Ability? = null,
    /** Damage of a versatile weapon in two hands, where that is possible. */
    val twoHandedDamage: String? = null,
    /** Damage when thrown, where it differs. */
    val thrownDamage: String? = null,
    /** The extra attack of two-weapon fighting. */
    val offHand: Boolean = false,
    /** Attack rolls the cantrip makes, each for this damage. */
    val beams: Int = 1,
    /** The bonus action strike with the other end of a polearm. */
    val polearmStrike: Boolean = false,
    /** It takes a bonus action. */
    val bonusAction: Boolean = false,
    /** Attacks the Attack action has with this weapon. */
    val attacksPerAction: Int = 1,
    /** A magic weapon that does nothing magic until the character is attuned to it. */
    val unattuned: Boolean = false,
    val extras: List<SheetExtra> = emptyList(),
    /** The same attack with each kind of magic ammunition carried. */
    val shots: List<SheetShot> = emptyList(),
    /** What the attack bonus is made of; empty where the player wrote it. */
    val attackParts: Map<BonusSource, Int> = emptyMap(),
    /** What the damage bonus is made of. */
    val damageParts: Map<BonusSource, Int> = emptyMap(),
    /** What the player wrote over the computed texts, or the whole attack for one added by hand. */
    val correction: AttackText? = null,
    /** The row as the rules give it, when it has a [correction]. */
    val computed: SheetAttack? = null,
) {
    /** The place of an attack added by hand among the others. */
    val addedIndex: Int? get() = key.substringAfter(AttackRows.ADDED, "").toIntOrNull()
}

/** What the character is proficient with. */
data class SheetProficiencies(
    val armor: List<ArmorTraining>,
    val weapons: List<SheetWeaponTraining>,
    /** Weapon kinds whose mastery property the character can use (2024). */
    val masteries: List<SheetEntry>,
    val tools: List<SheetTool>,
    val languages: List<SheetEntry>,
)

/** A weapon proficiency: a category, possibly only its weapons with one of [properties], or one kind of weapon. */
sealed interface SheetWeaponTraining {
    data class Category(
        val category: WeaponCategory,
        val properties: Set<WeaponProperty> = emptySet(),
    ) : SheetWeaponTraining

    /** Melee weapons of a category with none of [properties]. */
    data class MeleeWithout(
        val category: WeaponCategory,
        val properties: Set<WeaponProperty>,
    ) : SheetWeaponTraining

    data class Kind(
        val weapon: SheetEntry,
    ) : SheetWeaponTraining
}

data class SheetTool(
    val tool: SheetEntry,
    val expertise: Boolean,
)

/** The spellcasting numbers of one class, or of a species, background or feat that gives spells. */
data class SheetCasting(
    val source: SheetEntry,
    val ability: Ability,
    /** The ability's modifier, `+3`. */
    val modifier: String,
    val saveDc: SheetNumber,
    val attackBonus: SheetNumber,
    /** 2014 classes that prepare spells anew each day: how many. Null when the spells prepared are picks. */
    val preparedDaily: Int? = null,
)

data class SheetSlots(
    /** Spell level, 1 to 9. */
    val level: Int,
    val count: SheetNumber,
)

data class SheetSpellLevel(
    /** 0 for cantrips. */
    val level: Int,
    val spells: List<SheetSpell>,
)

/** One spell of the character. The words of the data are kept short enough for a row. */
data class SheetSpell(
    val entry: SheetEntry,
    /** Classes, species, backgrounds and feats it comes from. */
    val sources: List<String>,
    /** False for a spell that is in the spellbook but not prepared. */
    val ready: Boolean,
    /** `Action`, `1 bonus action`, without the condition of a reaction. */
    val castingTime: String?,
    val range: String?,
    /** `V, S, M`, without the materials. */
    val components: String?,
    /** `1 hour`, `Instantaneous`, without "Concentration, up to". */
    val duration: String?,
    val concentration: Boolean,
    val ritual: Boolean,
    val material: Boolean,
    /** The numbers it is cast with when they are not those of a class. */
    val grantedBy: SheetCasting? = null,
)

/** Where a group of features comes from. */
enum class FeatureSource { Class, Species, Background, Feats }

data class SheetFeatureGroup(
    val source: FeatureSource,
    /** The class, species or background; null for feats. */
    val entry: SheetEntry?,
    val features: List<SheetFeature>,
)

/** A feature, trait or feat. */
data class SheetFeature(
    val name: String,
    /** What describes it: its own entry, or the species or background whose text holds it. */
    val entryId: EntryId?,
    /** Class levels that give it, ascending; empty for what does not come with a level. */
    val levels: List<Int> = emptyList(),
    /** What was picked for it (Divine Order: "Protector") or the slot it fills ("Eldritch Invocations"). */
    val detail: String? = null,
    /** What it gives to spend; two features that share one resource have it on the first. */
    val resources: List<SheetResource> = emptyList(),
)

data class SheetEquipment(
    val items: List<SheetItem>,
    val coins: Coins,
    /** In pounds. */
    val carryingCapacity: SheetNumber,
    /** Weight the character can drag, lift or push, in pounds. */
    val dragLiftPush: SheetNumber,
    /** Weight of everything carried, coins included, in whole pounds. */
    val weight: Int = 0,
    /** Magic items attuned to, and how many there can be. */
    val attuned: Int = 0,
    val attunementLimit: Int = ATTUNEMENT_LIMIT,
) {
    /** True if a shield is in use. */
    val shieldWorn: Boolean get() = items.any { it.kind == SheetItemKind.Shield && it.inUse }
}

/** What an item is used as. */
enum class SheetItemKind { Armor, Shield, Weapon, Other }

/** One line of the inventory. */
data class SheetItem(
    /** The key of the line in the inventory. */
    val key: Int,
    val name: String,
    val entryId: EntryId?,
    val quantity: Int,
    val kind: SheetItemKind = SheetItemKind.Other,
    /** Worn, wielded or otherwise in use. */
    val inUse: Boolean = false,
    val attuned: Boolean = false,
    val requiresAttunement: Boolean = false,
    /** Wearing or holding it makes a difference the sheet knows of. */
    val usable: Boolean = kind != SheetItemKind.Other || requiresAttunement || inUse,
    /** Held in the other hand. */
    val offHand: Boolean = false,
    /** It can be held in the other hand. */
    val oneHanded: Boolean = false,
    val notes: String = "",
    /** Pounds of one piece, if known. */
    val weight: String? = null,
)

/** Pounds as written: `3`, `0.5`. */
fun pounds(weight: Double): String {
    val hundredths = Math.round(weight * HUNDRED)
    return if (hundredths % HUNDRED == 0L) {
        (hundredths / HUNDRED).toString()
    } else {
        (hundredths / HUNDRED.toDouble()).toString()
    }
}

private const val HUNDRED = 100
