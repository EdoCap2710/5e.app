package io.github.edocap2710.fiveeapp.navigation

import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.feature.browse.BrowseKey
import io.github.edocap2710.fiveeapp.feature.browse.KindListKey
import io.github.edocap2710.fiveeapp.feature.characters.BuilderKey
import io.github.edocap2710.fiveeapp.feature.characters.CharacterDetailsKey
import io.github.edocap2710.fiveeapp.feature.characters.CharacterKey
import io.github.edocap2710.fiveeapp.feature.characters.CharactersKey
import io.github.edocap2710.fiveeapp.feature.characters.ItemPickerKey
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsStart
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
        val stack = mutableListOf<NavKey>(BrowseKey, SearchKey(), DetailKey(fireball), DetailKey(prone))

        stack.openFromList(fireball)

        assertEquals(listOf(BrowseKey, SearchKey(), DetailKey(fireball)), stack)
    }

    @Test
    fun followingALinkPushes() {
        val stack = mutableListOf<NavKey>(BrowseKey, SearchKey(), DetailKey(fireball))

        stack.openLinked(prone)

        assertEquals(listOf(BrowseKey, SearchKey(), DetailKey(fireball), DetailKey(prone)), stack)
    }

    @Test
    fun followingALinkToTheOpenEntryDoesNothing() {
        val stack = mutableListOf<NavKey>(BrowseKey, SearchKey(), DetailKey(fireball))

        stack.openLinked(fireball)

        assertEquals(listOf(BrowseKey, SearchKey(), DetailKey(fireball)), stack)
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
        val stack = mutableListOf<NavKey>(BrowseKey, SearchKey(), DetailKey(fireball))

        stack.back()
        stack.back()
        stack.back()

        assertEquals(listOf<NavKey>(BrowseKey), stack)
    }

    @Test
    fun openingSearchPushesItAboveTheCurrentScreen() {
        val stack = mutableListOf<NavKey>(BrowseKey, KindListKey(Kind.Monster))

        stack.openSearch(Kind.Monster)

        assertEquals(listOf(BrowseKey, KindListKey(Kind.Monster), SearchKey(Kind.Monster)), stack)
    }

    @Test
    fun openingTheSearchOnTopDoesNothing() {
        val stack = mutableListOf<NavKey>(FavoritesKey, SearchKey())

        stack.openSearch()

        assertEquals(listOf(FavoritesKey, SearchKey()), stack)
    }

    @Test
    fun openingSearchAgainDropsTheOlderSearchAndWhatItOpened() {
        val stack = mutableListOf<NavKey>(BrowseKey, SearchKey(), DetailKey(fireball), KindListKey(Kind.Spell))

        stack.openSearch(Kind.Spell)

        assertEquals(listOf(BrowseKey, SearchKey(Kind.Spell)), stack)
    }

    @Test
    fun aSavedCharacterReplacesTheBuilder() {
        val stack = mutableListOf<NavKey>(CharactersKey, CharacterKey(1), BuilderKey(1), DetailKey(fireball))

        stack.openCharacter(1)

        assertEquals(listOf(CharactersKey, CharacterKey(1)), stack)
    }

    @Test
    fun aNewCharacterClosesTheOpenOne() {
        val stack = mutableListOf<NavKey>(CharactersKey, CharacterKey(1))

        stack.openBuilder()

        assertEquals(listOf(CharactersKey, BuilderKey()), stack)
    }

    @Test
    fun aDraftOpensAboveTheList() {
        val stack = mutableListOf<NavKey>(CharactersKey, CharacterKey(1))

        stack.openDraft("a")
        stack.openDraft("a")

        assertEquals(listOf(CharactersKey, BuilderKey(draft = "a")), stack)
    }

    @Test
    fun selectingTheOpenTabNeverClosesTheBuilderOfASavedCharacter() {
        val editing = mutableListOf<NavKey>(CharactersKey, CharacterKey(1), BuilderKey(1), DetailKey(fireball))
        editing.reselected()
        assertEquals(listOf(CharactersKey, CharacterKey(1), BuilderKey(1)), editing)

        val creating = mutableListOf<NavKey>(CharactersKey, BuilderKey())
        creating.reselected()
        assertEquals(listOf<NavKey>(CharactersKey), creating)
    }

    @Test
    fun editingPushesTheBuilderAboveTheSummaryOnce() {
        val stack = mutableListOf<NavKey>(CharactersKey, CharacterKey(1))

        stack.openBuilder(1)
        stack.openBuilder(1)

        assertEquals(listOf(CharactersKey, CharacterKey(1), BuilderKey(1)), stack)
    }

    @Test
    fun aLevelUpOpensAboveTheSummary() {
        val stack = mutableListOf<NavKey>(CharactersKey, CharacterKey(1))

        stack.openBuilder(1, levelUp = true)

        assertEquals(listOf(CharactersKey, CharacterKey(1), BuilderKey(1, levelUp = true)), stack)
    }

    @Test
    fun theItemPickerOpensAboveTheSheetInPlaceOfItsEntry() {
        val stack = mutableListOf<NavKey>(CharactersKey, CharacterKey(1), DetailKey(EntryId("item:shield|xphb")))

        stack.openItemPicker(1)
        stack.openItemPicker(1)

        assertEquals(listOf(CharactersKey, CharacterKey(1), ItemPickerKey(1)), stack)
    }

    @Test
    fun theDetailsOpenAboveTheSheetOnce() {
        val stack = mutableListOf<NavKey>(CharactersKey, CharacterKey(1))
        val start = DetailsStart(ProfileField.Backstory, write = true)

        stack.openDetails(1, start)
        stack.openDetails(1)

        assertEquals(listOf(CharactersKey, CharacterKey(1), CharacterDetailsKey(1, start)), stack)
    }
}
