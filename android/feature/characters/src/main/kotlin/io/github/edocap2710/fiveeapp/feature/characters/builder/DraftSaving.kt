package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.data.character.CharacterDraft
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDrafts
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDraft
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDrafts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Keeps the draft of a new character while the builder is used, and deletes it. It writes in [scope], which outlives
 * the screens: the last pick must not be lost because the player leaves right after it.
 */
class DraftSaving(
    private val drafts: CharacterDrafts,
    private val details: DetailsDrafts,
    private val scope: CoroutineScope,
) {
    private var last: CharacterDraft? = null

    fun drafts(): Flow<List<CharacterDraft>> = drafts.drafts()

    suspend fun read(key: String): CharacterDraft? = drafts.read(key)

    fun write(draft: CharacterDraft) {
        if (draft == last) return
        last = draft
        scope.launch { drafts.write(draft) }
    }

    fun writeDetails(
        key: String,
        draft: DetailsDraft,
    ) {
        scope.launch { details.write(key, draft) }
    }

    /** Deletes the draft [key] with its roleplay details. */
    fun delete(key: String) {
        scope.launch { drafts.delete(key) }
    }
}
