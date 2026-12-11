package io.github.edocap2710.fiveeapp.navigation

import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.feature.browse.KindListKey
import io.github.edocap2710.fiveeapp.feature.detail.DetailKey
import io.github.edocap2710.fiveeapp.feature.favorites.CollectionKey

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

/** A collection was picked on the favorites screen: show it above the root, dropping older lists and details. */
internal fun MutableList<NavKey>.openCollection(collectionId: Long) {
    backToRoot()
    add(CollectionKey(collectionId))
}

/** Back from a screen: pop, but never the root of the destination. */
internal fun MutableList<NavKey>.back() {
    if (size > 1) removeAt(lastIndex)
}

/** Leave everything above the root of the destination, e.g. after the open collection was deleted. */
internal fun MutableList<NavKey>.backToRoot() {
    while (size > 1) removeAt(lastIndex)
}
