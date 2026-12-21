package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CharacterDetailsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val characters = FakeCharacterRepository()
    private val savedState = SavedStateHandle()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun character(background: String = FakeDetails.acolyte.value): Long =
        characters.create(
            "Nim",
            CharacterLog(RulesEdition.Edition2014, listOf(Decision.ChooseBackground(background))),
            emptyMap(),
            CharacterProfile(age = "24"),
        )

    private fun viewModel(id: Long) =
        CharacterDetailsViewModel(
            id,
            characters,
            FakeDetails.suggestions,
            FakeDetails.cropper,
            savedState,
            CoroutineScope(dispatcher),
        )

    private fun saved(id: Long) = characters.saved.value.getValue(id)

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    @Test
    fun whatIsWrittenIsSavedAfterAPause() =
        test {
            val id = character()
            val model = viewModel(id)
            advanceUntilIdle()
            assertEquals("24", model.editor.details.profile.age)

            model.editor.onText(ProfileField.Backstory, "Born")
            model.editor.onText(ProfileField.Backstory, "Born in a tavern")
            runCurrent()
            assertEquals("not at every letter", "", saved(id).profile.backstory)
            advanceUntilIdle()

            assertEquals(CharacterProfile(age = "24", backstory = "Born in a tavern"), saved(id).profile)
        }

    @Test
    fun leavingTheScreenSavesTheLastWordsAtOnce() =
        test {
            val id = character()
            val model = viewModel(id)
            advanceUntilIdle()

            model.editor.onText(ProfileField.Notes, "Owes 5 gp")
            model.onLeave()
            runCurrent()
            assertEquals("Owes 5 gp", saved(id).profile.notes)

            val store = ViewModelStore().apply { put("details", model) }
            model.editor.onText(ProfileField.Notes, "Owes 6 gp")
            store.clear()
            runCurrent()
            assertEquals("Owes 6 gp", saved(id).profile.notes)
        }

    @Test
    fun suggestionsLandInTheFieldAndCanBeEdited() =
        test {
            val id = character()
            val model = viewModel(id)
            advanceUntilIdle()
            val editor = model.editor
            assertEquals(
                FakeDetails.ideals,
                editor.uiState.value.suggestions[ProfileField.Ideals]
                    .map { it.text },
            )

            editor.onSuggestion(ProfileField.Ideals, "Charity.")
            editor.onRoll(ProfileField.Ideals)
            assertTrue(editor.details.profile.ideals in FakeDetails.ideals - "Charity.")
            editor.onText(ProfileField.Ideals, "Change, slowly.")
            editor.onRoll(ProfileField.Ideals)
            advanceUntilIdle()

            assertEquals(
                "Change, slowly.",
                saved(id)
                    .profile.ideals
                    .lines()
                    .first(),
            )
        }

    @Test
    fun aBackgroundWithoutTablesSuggestsNothing() =
        test {
            val model = viewModel(character("background:acolyte|xphb"))
            advanceUntilIdle()

            val suggestions = model.editor.uiState.value.suggestions
            assertTrue(ProfileField.entries.all { suggestions[it].isEmpty() })
        }

    @Test
    fun aPortraitIsSetReplacedAndRemoved() =
        test {
            val id = character()
            val editor = viewModel(id).also { advanceUntilIdle() }.editor

            editor.onPicturePicked("first")
            editor.onCrop(PortraitCrop(side = 0.5f))
            advanceUntilIdle()
            assertEquals(Portrait("first at 0.5".toByteArray()), characters.portraits[id])
            assertNull(editor.uiState.value.picture)

            editor.onPicturePicked("second")
            editor.onCropCancelled()
            advanceUntilIdle()
            assertEquals(Portrait("first at 0.5".toByteArray()), characters.portraits[id])

            editor.onPicturePicked("second")
            editor.onCrop(PortraitCrop())
            advanceUntilIdle()
            assertEquals(Portrait("second at 1.0".toByteArray()), characters.portraits[id])

            editor.onRemovePortrait()
            advanceUntilIdle()
            assertNull(characters.portraits[id])
            assertNull(saved(id).portrait)
        }

    @Test
    fun aPictureThatCannotBeOpenedKeepsThePortrait() =
        test {
            val id = character()
            val editor = viewModel(id).also { advanceUntilIdle() }.editor
            editor.onPicturePicked("broken")
            editor.onCrop(PortraitCrop())
            advanceUntilIdle()

            assertTrue(editor.uiState.value.pictureRejected)
            assertNull(characters.portraits[id])
            editor.onPictureRejectedSeen()
            assertFalse(editor.uiState.value.pictureRejected)
        }

    @Test
    fun thePictureBeingCroppedSurvivesTheEndOfTheProcess() =
        test {
            val id = character()
            viewModel(id).also { advanceUntilIdle() }.editor.onPicturePicked("first")

            assertEquals(
                "first",
                viewModel(id)
                    .editor.uiState.value.picture,
            )
        }
}
