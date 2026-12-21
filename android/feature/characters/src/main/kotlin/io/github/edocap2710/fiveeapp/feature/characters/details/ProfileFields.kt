package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.annotation.StringRes
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.feature.characters.R

/** The fields that belong together, in the order they are written and read. */
internal enum class ProfileGroup(
    @StringRes val labelRes: Int,
    val fields: List<ProfileField>,
) {
    Personality(
        R.string.details_personality,
        listOf(
            ProfileField.Alignment,
            ProfileField.PersonalityTraits,
            ProfileField.Ideals,
            ProfileField.Bonds,
            ProfileField.Flaws,
        ),
    ),
    Looks(
        R.string.details_looks,
        listOf(
            ProfileField.Age,
            ProfileField.Height,
            ProfileField.Weight,
            ProfileField.Eyes,
            ProfileField.Skin,
            ProfileField.Hair,
            ProfileField.Appearance,
        ),
    ),
    Story(
        R.string.details_story,
        listOf(ProfileField.Backstory, ProfileField.Allies, ProfileField.FactionName),
    ),
    Table(
        R.string.details_table,
        listOf(
            ProfileField.PlayerName,
            ProfileField.ExperiencePoints,
            ProfileField.Treasure,
            ProfileField.Notes,
        ),
    ),
}

@get:StringRes
internal val ProfileField.labelRes: Int
    get() =
        when (this) {
            ProfileField.Alignment -> R.string.details_alignment
            ProfileField.PlayerName -> R.string.details_player_name
            ProfileField.ExperiencePoints -> R.string.details_experience
            ProfileField.PersonalityTraits -> R.string.details_traits
            ProfileField.Ideals -> R.string.details_ideals
            ProfileField.Bonds -> R.string.details_bonds
            ProfileField.Flaws -> R.string.details_flaws
            ProfileField.Age -> R.string.details_age
            ProfileField.Height -> R.string.details_height
            ProfileField.Weight -> R.string.details_weight
            ProfileField.Eyes -> R.string.details_eyes
            ProfileField.Skin -> R.string.details_skin
            ProfileField.Hair -> R.string.details_hair
            ProfileField.Appearance -> R.string.details_appearance
            ProfileField.Backstory -> R.string.details_backstory
            ProfileField.Allies -> R.string.details_allies
            ProfileField.FactionName -> R.string.details_faction
            ProfileField.Treasure -> R.string.details_treasure
            ProfileField.Notes -> R.string.details_notes
        }

/** The fields of a sentence or two, which have suggestions: they are written in place, the other long ones apart. */
internal val ProfileField.isCharacteristic: Boolean
    get() =
        this == ProfileField.PersonalityTraits || this == ProfileField.Ideals ||
            this == ProfileField.Bonds || this == ProfileField.Flaws

/** How many suggestions a field takes: the rules give a character two personality traits and one of the others. */
internal val ProfileField.suggestionCount: Int get() = if (this == ProfileField.PersonalityTraits) 2 else 1
