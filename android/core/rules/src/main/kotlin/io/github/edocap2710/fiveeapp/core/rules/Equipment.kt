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
)

/** A shield; [armorClassBonus] includes any magic bonus. */
data class Shield(
    val id: String,
    val armorClassBonus: Int = 2,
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
    /** Bonus of a magic weapon to attack and damage rolls. */
    val magicBonus: Int = 0,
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

    /** One weapon, e.g. longswords. */
    data class Specific(
        val weaponId: String,
    ) : WeaponProficiency {
        override fun covers(weapon: Weapon): Boolean = weapon.id == weaponId
    }
}
