package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition

/** Sample builder states for previews. */
internal object BuilderSamples {
    private fun pick(
        id: String,
        name: String,
    ) = PickItem(EntryId(id), name, listOf("XPHB"))

    val fighter =
        BuilderUiState(
            loading = false,
            classes =
                listOf(
                    pick("class:barbarian|xphb", "Barbarian"),
                    pick("class:fighter|xphb", "Fighter"),
                    pick("class:wizard|xphb", "Wizard"),
                ),
            log = CharacterLog(RulesEdition.Edition2024, listOf(Decision.GainClassLevel("class:fighter|xphb"))),
            name = "Aria",
        )
}
