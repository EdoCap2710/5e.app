package io.github.edocap2710.fiveeapp.feature.characters

import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSource
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestion
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestions
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDraft
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDrafts
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsSources
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PictureCropper

/** What the roleplay details need: one background with suggestions, pictures that open, and drafts in memory. */
internal object FakeDetails {
    val acolyte = EntryId("background:acolyte|phb")
    val ideals = listOf("Tradition.", "Charity.", "Change.")

    val suggestions =
        CharacteristicSource { id ->
            if (id == acolyte) {
                CharacteristicSuggestions(ideals = ideals.map(::CharacteristicSuggestion))
            } else {
                CharacteristicSuggestions()
            }
        }

    /** The portrait says where it was cut from; a picture called "broken" cannot be opened. */
    val cropper =
        PictureCropper { uri, crop -> Portrait("$uri at ${crop.side}".toByteArray()).takeIf { uri != "broken" } }

    val sources get() = DetailsSources(suggestions, cropper, Drafts())

    class Drafts : DetailsDrafts {
        val kept = mutableMapOf<String, DetailsDraft>()

        override suspend fun read(key: String): DetailsDraft? = kept[key]

        override suspend fun write(
            key: String,
            draft: DetailsDraft,
        ) {
            kept[key] = draft
        }

        override suspend fun delete(key: String) {
            kept -= key
        }
    }
}
