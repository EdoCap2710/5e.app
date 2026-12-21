package io.github.edocap2710.fiveeapp.core.data.character

import kotlinx.serialization.Serializable

/**
 * Who the character is beyond the rules, in the player's own words: every field is free text and may stay empty.
 *
 * It is stored with the [CharacterDocument] under these names: never rename a field.
 */
@Serializable
data class CharacterProfile(
    val alignment: String = "",
    val playerName: String = "",
    val experiencePoints: String = "",
    val personalityTraits: String = "",
    val ideals: String = "",
    val bonds: String = "",
    val flaws: String = "",
    val age: String = "",
    val height: String = "",
    val weight: String = "",
    val eyes: String = "",
    val skin: String = "",
    val hair: String = "",
    val appearance: String = "",
    val backstory: String = "",
    val allies: String = "",
    val factionName: String = "",
    val treasure: String = "",
    val notes: String = "",
) {
    val isEmpty: Boolean get() = ProfileField.entries.all { this[it].isBlank() }

    operator fun get(field: ProfileField): String =
        when (field) {
            ProfileField.Alignment -> alignment
            ProfileField.PlayerName -> playerName
            ProfileField.ExperiencePoints -> experiencePoints
            ProfileField.PersonalityTraits -> personalityTraits
            ProfileField.Ideals -> ideals
            ProfileField.Bonds -> bonds
            ProfileField.Flaws -> flaws
            ProfileField.Age -> age
            ProfileField.Height -> height
            ProfileField.Weight -> weight
            ProfileField.Eyes -> eyes
            ProfileField.Skin -> skin
            ProfileField.Hair -> hair
            ProfileField.Appearance -> appearance
            ProfileField.Backstory -> backstory
            ProfileField.Allies -> allies
            ProfileField.FactionName -> factionName
            ProfileField.Treasure -> treasure
            ProfileField.Notes -> notes
        }

    /** This profile with [text] in [field], cut at the field's limit. */
    fun with(
        field: ProfileField,
        text: String,
    ): CharacterProfile {
        val value = text.takeWhole(field.maxLength)
        return when (field) {
            ProfileField.Alignment -> copy(alignment = value)
            ProfileField.PlayerName -> copy(playerName = value)
            ProfileField.ExperiencePoints -> copy(experiencePoints = value)
            ProfileField.PersonalityTraits -> copy(personalityTraits = value)
            ProfileField.Ideals -> copy(ideals = value)
            ProfileField.Bonds -> copy(bonds = value)
            ProfileField.Flaws -> copy(flaws = value)
            ProfileField.Age -> copy(age = value)
            ProfileField.Height -> copy(height = value)
            ProfileField.Weight -> copy(weight = value)
            ProfileField.Eyes -> copy(eyes = value)
            ProfileField.Skin -> copy(skin = value)
            ProfileField.Hair -> copy(hair = value)
            ProfileField.Appearance -> copy(appearance = value)
            ProfileField.Backstory -> copy(backstory = value)
            ProfileField.Allies -> copy(allies = value)
            ProfileField.FactionName -> copy(factionName = value)
            ProfileField.Treasure -> copy(treasure = value)
            ProfileField.Notes -> copy(notes = value)
        }
    }

    /** True if no field is longer than the app lets the player write. */
    internal val isWithinLimits: Boolean get() = ProfileField.entries.all { this[it].length <= it.maxLength }
}

/** A field of the [CharacterProfile]. [isLong] ones hold paragraphs, the others a few words. */
enum class ProfileField(
    val isLong: Boolean = false,
) {
    Alignment,
    PlayerName,
    ExperiencePoints,
    PersonalityTraits(isLong = true),
    Ideals(isLong = true),
    Bonds(isLong = true),
    Flaws(isLong = true),
    Age,
    Height,
    Weight,
    Eyes,
    Skin,
    Hair,
    Appearance(isLong = true),
    Backstory(isLong = true),
    Allies(isLong = true),
    FactionName,
    Treasure(isLong = true),
    Notes(isLong = true),
    ;

    /** Most characters the field takes: far more than anyone writes, so that a file cannot fill the memory. */
    val maxLength: Int get() = if (isLong) LONG_LENGTH else SHORT_LENGTH

    private companion object {
        const val SHORT_LENGTH = 200
        const val LONG_LENGTH = 50_000
    }
}

/** The first [length] characters, without splitting the last one (an emoji takes two). */
private fun String.takeWhole(length: Int): String =
    when {
        this.length <= length -> this
        this[length - 1].isHighSurrogate() -> take(length - 1)
        else -> take(length)
    }
