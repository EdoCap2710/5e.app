package io.github.edocap2710.fiveeapp.core.rules

/** Which rules a character is built with: the 2014 Player's Handbook or its 2024 revision. */
enum class RulesEdition { Edition2014, Edition2024 }

/** The six abilities; [id] is the stable lowercase id used in choices and data. */
enum class Ability(
    val id: String,
) {
    Strength("str"),
    Dexterity("dex"),
    Constitution("con"),
    Intelligence("int"),
    Wisdom("wis"),
    Charisma("cha"),
    ;

    companion object {
        /** The ability with this [id], or null. */
        fun fromId(id: String): Ability? = entries.firstOrNull { it.id == id }
    }
}

/** One score per ability. */
data class AbilityScores(
    val strength: Int,
    val dexterity: Int,
    val constitution: Int,
    val intelligence: Int,
    val wisdom: Int,
    val charisma: Int,
) {
    operator fun get(ability: Ability): Int =
        when (ability) {
            Ability.Strength -> strength
            Ability.Dexterity -> dexterity
            Ability.Constitution -> constitution
            Ability.Intelligence -> intelligence
            Ability.Wisdom -> wisdom
            Ability.Charisma -> charisma
        }

    /** A copy with [ability] set to [score]. */
    fun with(
        ability: Ability,
        score: Int,
    ): AbilityScores =
        when (ability) {
            Ability.Strength -> copy(strength = score)
            Ability.Dexterity -> copy(dexterity = score)
            Ability.Constitution -> copy(constitution = score)
            Ability.Intelligence -> copy(intelligence = score)
            Ability.Wisdom -> copy(wisdom = score)
            Ability.Charisma -> copy(charisma = score)
        }

    /** The scores in [Ability] order. */
    fun toList(): List<Int> = Ability.entries.map(::get)

    /** The modifier of [ability]'s score. */
    fun modifier(ability: Ability): Int = abilityModifier(get(ability))

    companion object {
        /** Scores listed in [Ability] order (Str, Dex, Con, Int, Wis, Cha). */
        fun of(vararg scores: Int): AbilityScores {
            require(scores.size == Ability.entries.size) { "Expected six scores, got ${scores.size}" }
            return AbilityScores(scores[0], scores[1], scores[2], scores[3], scores[4], scores[5])
        }

        /** Every ability at [score]. */
        fun all(score: Int): AbilityScores = AbilityScores(score, score, score, score, score, score)
    }
}

/** Highest character level, and the total of all class levels. */
const val MAX_CHARACTER_LEVEL = 20

/** An ability score cannot be raised above this, unless a feature says otherwise. */
const val ABILITY_SCORE_CAP = 20

/** The modifier of an ability score: (score - 10) / 2, rounded down. */
fun abilityModifier(score: Int): Int = Math.floorDiv(score - 10, 2)

/** The proficiency bonus at a character level (total of all class levels), +2 at level 1 up to +6 at 17. */
fun proficiencyBonus(characterLevel: Int): Int {
    require(characterLevel in 1..MAX_CHARACTER_LEVEL) { "Character level out of range: $characterLevel" }
    return 2 + (characterLevel - 1) / 4
}
