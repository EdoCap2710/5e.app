package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.EntryId
import org.junit.Assert.assertEquals
import org.junit.Test

class DetailViewModelTest {
    @Test
    fun stateCarriesTheRequestedEntryId() {
        val id = EntryId("spell:fireball|xphb")

        assertEquals(id, DetailViewModel(id).uiState.value.entryId)
    }
}
