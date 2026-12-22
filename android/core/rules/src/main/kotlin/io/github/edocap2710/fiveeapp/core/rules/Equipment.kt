package io.github.edocap2710.fiveeapp.core.rules

/** Creature size. */
enum class Size { Tiny, Small, Medium, Large, Huge, Gargantuan }

/** Armour category; [defaultDexterityCap] is the most Dexterity modifier it adds (null: no cap). */
enum class ArmorCategory(
    val defaultDexterityCap: Int?,
) {
    Light(null),
    Medium(2),

    /** Heavy armour adds no Dexterity modifier at all, not even a negative one. */
    Heavy(0),
}

/** A suit of armour. */
data class Armor(
    val id: String,
    val category: ArmorCategory,
    val baseArmorClass: Int,
    val dexterityCap: Int? = category.defaultDexterityCap,
    /** A wearer with a lower Strength score has their speed reduced by 10 feet. */
    val strengthRequirement: Int? = null,
    /** Bonus of magic armour, e.g. 1 for +1 armour. */
    val magicBonus: Int = 0,
    /** Its magic bonus counts only while attuned. */
    val requiresAttunement: Boolean = false,
    /** Anybody counts as trained with it (elven chain). */
    val trainsWearer: Boolean = false,
) {
    /** The training it takes to wear it. */
    val training: ArmorTraining
        get() =
            when (category) {
                ArmorCategory.Light -> ArmorTraining.Light
                ArmorCategory.Medium -> ArmorTraining.Medium
                ArmorCategory.Heavy -> ArmorTraining.Heavy
            }
}

/** A shield; [armorClassBonus] includes any magic bonus. */
data class Shield(
    val id: String,
    val armorClassBonus: Int = 2,
    /** The part of [armorClassBonus] that is magic: lost while not attuned if it [requiresAttunement]. */
    val magicBonus: Int = 0,
    val requiresAttunement: Boolean = false,
)

/** Weapon category. */
enum class WeaponCategory { Simple, Martial }

/** Weapon properties that change which ability an attack uses or who is proficient with it. */
enum class WeaponProperty { Ammunition, Finesse, Heavy, Light, Loading, Reach, Thrown, TwoHanded, Versatile }

/** A weapon; [damage] is a dice expression such as "1d8". */
data class Weapon(
    val id: String,
    val category: WeaponCategory,
    val ranged: Boolean,
    val damage: String,
    val properties: Set<WeaponProperty> = emptySet(),
    /** Bonus of a magic weapon to attack rolls. */
    val magicBonus: Int = 0,
    /** Bonus of a magic weapon to damage rolls. */
    val damageBonus: Int = magicBonus,
    /** The mundane weapon a magic one is made from. */
    val baseId: String? = null,
    val damageType: String? = null,
    /** Damage in two hands, for a versatile weapon. */
    val versatileDamage: String? = null,
    /** Its magic bonuses count only while attuned. */
    val requiresAttunement: Boolean = false,
    /** A magic weapon, whether or not it has a bonus. */
    val magic: Boolean = false,
    /** The [kindOf] of what it shoots. */
    val ammunition: String? = null,
) {
    /** The kind of weapon it is: the same for a magic longsword and for the longswords of both editions. */
    val kind: String get() = kindOf(baseId ?: id)

    companion object {
        /** Ids are `<kind of entry>:<name>|<book>`; a reprint of a weapon is the same weapon. */
        fun kindOf(id: String): String = id.substringAfter(':').substringBefore('|')
    }
}

/**
 * What the rules know of an item besides its armour, shield or weapon statistics. [effect] applies while the
 * item is in use and, if it [requiresAttunement], attuned.
 */
data class ItemDefinition(
    val id: String,
    /** Pounds. */
    val weight: Double = 0.0,
    val requiresAttunement: Boolean = false,
    val effect: FeatureEffect? = null,
    /** Set for magic ammunition. */
    val ammunition: Ammunition? = null,
)

/** Magic ammunition: its bonuses add to those of the weapon that shoots it. */
data class Ammunition(
    /** The [Weapon.kindOf] of the mundane ammunition. */
    val kind: String,
    val attackBonus: Int,
    val damageBonus: Int,
)

/** Armour training; [Shield] covers shields. */
enum class ArmorTraining { Light, Medium, Heavy, Shield }

/** A weapon proficiency. */
sealed interface WeaponProficiency {
    /** True if this proficiency covers [weapon]. */
    fun covers(weapon: Weapon): Boolean

    /** Every weapon of a category, e.g. martial weapons. */
    data class Category(
        val category: WeaponCategory,
    ) : WeaponProficiency {
        override fun covers(weapon: Weapon): Boolean = weapon.category == category
    }

    /** Weapons of a category with at least one of [properties], e.g. 2024 rogues' Finesse or Light martial weapons. */
    data class CategoryWithProperty(
        val category: WeaponCategory,
        val properties: Set<WeaponProperty>,
    ) : WeaponProficiency {
        override fun covers(weapon: Weapon): Boolean =
            weapon.category == category && weapon.properties.any { it in properties }
    }

    /**
     * Melee weapons of a category with none of [properties], e.g. a 2024 Bladesinger's martial weapons that are
     * neither two-handed nor heavy.
     */
    data class MeleeWithout(
        val category: WeaponCategory,
        val properties: Set<WeaponProperty>,
    ) : WeaponProficiency {
        override fun covers(weapon: Weapon): Boolean =
            weapon.category == category && !weapon.ranged && weapon.properties.none { it in properties }
    }

    /** One kind of weapon, e.g. longswords, magic ones included. */
    data class Specific(
        val weaponId: String,
    ) : WeaponProficiency {
        override fun covers(weapon: Weapon): Boolean = weapon.kind == Weapon.kindOf(weaponId)
    }
}
