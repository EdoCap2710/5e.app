package io.github.edocap2710.fiveeapp.feature.search

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchViewModelTest {
    @Test
    fun startsWithAnEmptyQuery() {
        assertEquals(SearchUiState(query = ""), SearchViewModel().uiState.value)
    }

    @Test
    fun queryChangeUpdatesState() {
        val viewModel = SearchViewModel()

        viewModel.onQueryChange("fire")

        assertEquals("fire", viewModel.uiState.value.query)
    }
}
