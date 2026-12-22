package io.github.edocap2710.fiveeapp.feature.characters.names

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.edocap2710.fiveeapp.core.data.names.NameBook
import io.github.edocap2710.fiveeapp.core.data.names.NameGender
import io.github.edocap2710.fiveeapp.core.data.names.NameStyle
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class NameGeneratorTest {
    @get:Rule
    val rule = createComposeRule()

    private fun names(prefix: String) = ('a'..'t').map { "$prefix$it" }

    private val book =
        NameBook(
            listOf(
                NameStyle(
                    name = "Human",
                    species = listOf("human"),
                    short = listOf("{given}"),
                    full = listOf("{given} {family}"),
                    lists = mapOf("feminine" to names("Fem"), "masculine" to names("Mas"), "family" to names("Fam")),
                ),
                NameStyle(
                    "Warforged",
                    listOf("warforged"),
                    listOf("{names}"),
                    listOf("{names}"),
                    mapOf("names" to names("War")),
                ),
            ),
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun model(speciesId: String?) = NameGeneratorViewModel(speciesId, { book }, Random(1))

    @Test
    fun itStartsWithTheNamesOfTheSpecies() {
        val state = model("race:warforged|erlw").uiState.value

        assertEquals("Warforged", state.style)
        assertFalse(state.gendered)
        assertFalse(state.hasSurnames)
        assertEquals(8, state.names.size)
        assertTrue(state.names.all { it.startsWith("War") })
    }

    @Test
    fun theKindOfNamesCanBeNarrowed() {
        val model = model(null)
        assertTrue(
            model.uiState.value.names
                .all { " Fam" in it },
        )

        model.onGender(NameGender.Feminine)
        model.onSurname(false)
        assertTrue(
            model.uiState.value.names
                .all { it.startsWith("Fem") && ' ' !in it },
        )

        val before = model.uiState.value.names
        model.onMore()
        assertTrue(model.uiState.value.names != before)
    }

    @Test
    fun aTapTakesAName() {
        val picked = mutableListOf<String>()
        rule.setContent {
            FiveeTheme {
                NameGenerator(
                    NamesUiState(names = listOf("Anna", "Bruno")),
                    NameActions(onPick = {
                        picked +=
                            it
                    }),
                )
            }
        }

        rule.onNodeWithText("Anna").assertIsDisplayed()
        rule.onNodeWithText("Bruno").performClick()

        assertEquals(listOf("Bruno"), picked)
    }
}
