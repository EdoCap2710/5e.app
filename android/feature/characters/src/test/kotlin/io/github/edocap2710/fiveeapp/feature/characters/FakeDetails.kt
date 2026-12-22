package io.github.edocap2710.fiveeapp.feature.characters

import io.github.edocap2710.fiveeapp.core.data.character.CharacterDraft
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDrafts
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSource
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestion
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestions
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDraft
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDrafts
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.feature.characters.builder.DraftSaving
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsSources
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PictureCropper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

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

    /** Drafts that nobody looks at. */
    val drafting get() = CharactersDrafts().let { DraftSaving(it, it.details, CoroutineScope(Dispatchers.Unconfined)) }

    class CharactersDrafts(
        val details: Drafts = Drafts(),
    ) : CharacterDrafts {
        val kept = MutableStateFlow<Map<String, CharacterDraft>>(emptyMap())

        override fun drafts() = kept.map { it.values.reversed() }

        override suspend fun read(key: String): CharacterDraft? = kept.value[key]

        override suspend fun write(draft: CharacterDraft) = kept.update { it - draft.key + (draft.key to draft) }

        override suspend fun delete(key: String) {
            details.delete(key)
            kept.update { it - key }
        }
    }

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
