package io.github.edocap2710.fiveeapp.navigation

import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.feature.browse.KindListKey
import io.github.edocap2710.fiveeapp.feature.characters.BuilderKey
import io.github.edocap2710.fiveeapp.feature.characters.CharacterDetailsKey
import io.github.edocap2710.fiveeapp.feature.characters.CharacterKey
import io.github.edocap2710.fiveeapp.feature.characters.ItemPickerKey
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStart
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsStart
import io.github.edocap2710.fiveeapp.feature.detail.DetailKey
import io.github.edocap2710.fiveeapp.feature.favorites.CollectionKey
import io.github.edocap2710.fiveeapp.feature.search.SearchKey

/*
 * Back stack edits shared by every top-level destination. On a wide window the list and the last
 * detail share the screen, so picking another list item replaces the open details instead of
 * piling them up; following a link inside a detail pushes, so Back returns to the previous entry.
 */

/** An entry was picked from a list: replace the details opened from it with [id]. */
internal fun MutableList<NavKey>.openFromList(id: EntryId) {
    while (lastOrNull() is DetailKey) removeAt(lastIndex)
    add(DetailKey(id))
}

/** A link was followed from a detail page: push [id], unless it is already on top. */
internal fun MutableList<NavKey>.openLinked(id: EntryId) {
    val key = DetailKey(id)
    if (lastOrNull() != key) add(key)
}

/** A kind was picked on the browse home: show its list above the root, dropping older lists and details. */
internal fun MutableList<NavKey>.openKind(kind: Kind) {
    backToRoot()
    add(KindListKey(kind))
}

/**
 * The search entry point of a screen was tapped: push the search screen (restricted to [kind] when it is
 * not null). Each back stack holds at most one search, so an older one is dropped with what was opened
 * from it; tapping the entry point of the search on top does nothing.
 */
internal fun MutableList<NavKey>.openSearch(kind: Kind? = null) {
    val key = SearchKey(kind)
    if (lastOrNull() == key) return
    val older = indexOfFirst { it is SearchKey }
    if (older > 0) {
        while (size > older) removeAt(lastIndex)
    }
    add(key)
}

/** A collection was picked on the favorites screen: show it above the root, dropping older lists and details. */
internal fun MutableList<NavKey>.openCollection(collectionId: Long) {
    backToRoot()
    add(CollectionKey(collectionId))
}

/** A character was picked or saved: show its sheet above the root, dropping the builder and older screens. */
internal fun MutableList<NavKey>.openCharacter(characterId: Long) {
    backToRoot()
    add(CharacterKey(characterId))
}

/**
 * The builder was asked for. A new character starts from the list, so no other character stays open beside
 * it on a wide window; editing [characterId], or giving it a level with [levelUp], goes above its sheet,
 * where closing the builder returns.
 * Nothing happens when a builder is already on top.
 */
internal fun MutableList<NavKey>.openBuilder(
    characterId: Long? = null,
    levelUp: Boolean = false,
    start: BuilderStart? = null,
) {
    if (lastOrNull() is BuilderKey) return
    if (characterId == null) backToRoot()
    add(BuilderKey(characterId, levelUp, start))
}

/** A new character left in the builder was picked from the list: go on with its [draft]. */
internal fun MutableList<NavKey>.openDraft(draft: String) {
    if (lastOrNull() is BuilderKey) return
    backToRoot()
    add(BuilderKey(draft = draft))
}

/** The items to add to [characterId] were asked for: list them above its sheet, in place of an entry opened there. */
internal fun MutableList<NavKey>.openItemPicker(characterId: Long) {
    while (lastOrNull() is DetailKey) removeAt(lastIndex)
    if (lastOrNull() !is ItemPickerKey) add(ItemPickerKey(characterId))
}

/** The roleplay details of [characterId] were asked for: show them above its sheet, at [start]. */
internal fun MutableList<NavKey>.openDetails(
    characterId: Long,
    start: DetailsStart? = null,
) {
    if (lastOrNull() !is CharacterDetailsKey) add(CharacterDetailsKey(characterId, start))
}

/** Back from a screen: pop, but never the root of the destination. */
internal fun MutableList<NavKey>.back() {
    if (size > 1) removeAt(lastIndex)
}

/**
 * The tab that is already open was selected: back to its first screen, as in other apps. The builder of a saved
 * character stays, without what was opened above it: only its own screen can ask what to do with the changes.
 */
internal fun MutableList<NavKey>.reselected() {
    val editing = indexOfLast { it is BuilderKey && it.characterId != null }
    while (size > maxOf(1, editing + 1)) removeAt(lastIndex)
}

/** Leave everything above the root of the destination, e.g. after the open collection was deleted. */
internal fun MutableList<NavKey>.backToRoot() {
    while (size > 1) removeAt(lastIndex)
}
