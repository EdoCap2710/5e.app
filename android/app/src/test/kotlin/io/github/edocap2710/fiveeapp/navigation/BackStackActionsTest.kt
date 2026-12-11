package io.github.edocap2710.fiveeapp.navigation

import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.feature.browse.BrowseKey
import io.github.edocap2710.fiveeapp.feature.browse.KindListKey
import io.github.edocap2710.fiveeapp.feature.detail.DetailKey
import io.github.edocap2710.fiveeapp.feature.favorites.CollectionKey
import io.github.edocap2710.fiveeapp.feature.favorites.FavoritesKey
import io.github.edocap2710.fiveeapp.feature.search.SearchKey
import org.junit.Assert.assertEquals
import org.junit.Test

class BackStackActionsTest {
    private val fireball = EntryId("spell:fireball|xphb")
    private val prone = EntryId("condition:prone|xphb")

    @Test
    fun openingFromAListReplacesOpenDetails() {
        val stack = mutableListOf<NavKey>(SearchKey, DetailKey(fireball), DetailKey(prone))

        stack.openFromList(fireball)

        assertEquals(listOf(SearchKey, DetailKey(fireball)), stack)
    }

    @Test
    fun followingALinkPushes() {
        val stack = mutableListOf<NavKey>(SearchKey, DetailKey(fireball))

        stack.openLinked(prone)

        assertEquals(listOf(SearchKey, DetailKey(fireball), DetailKey(prone)), stack)
    }

    @Test
    fun followingALinkToTheOpenEntryDoesNothing() {
        val stack = mutableListOf<NavKey>(SearchKey, DetailKey(fireball))

        stack.openLinked(fireball)

        assertEquals(listOf(SearchKey, DetailKey(fireball)), stack)
    }

    @Test
    fun openingAKindDropsEverythingAboveTheRoot() {
        val stack = mutableListOf<NavKey>(BrowseKey, KindListKey(Kind.Spell), DetailKey(fireball))

        stack.openKind(Kind.Condition)

        assertEquals(listOf(BrowseKey, KindListKey(Kind.Condition)), stack)
    }

    @Test
    fun openingACollectionDropsEverythingAboveTheRoot() {
        val stack = mutableListOf<NavKey>(FavoritesKey, CollectionKey(1), DetailKey(fireball))

        stack.openCollection(2)

        assertEquals(listOf(FavoritesKey, CollectionKey(2)), stack)
    }

    @Test
    fun backToRootDropsEverythingAboveTheRoot() {
        val stack = mutableListOf<NavKey>(FavoritesKey, CollectionKey(1), DetailKey(fireball))

        stack.backToRoot()

        assertEquals(listOf<NavKey>(FavoritesKey), stack)
    }

    @Test
    fun backNeverPopsTheRoot() {
        val stack = mutableListOf<NavKey>(SearchKey, DetailKey(fireball))

        stack.back()
        stack.back()

        assertEquals(listOf<NavKey>(SearchKey), stack)
    }
}
