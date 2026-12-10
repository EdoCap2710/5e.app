package io.github.edocap2710.fiveeapp.feature.favorites

import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesViewModelTest {
    @Test
    fun startsWithNoFavorites() {
        assertTrue(
            FavoritesViewModel()
                .uiState.value.favorites
                .isEmpty(),
        )
    }
}
