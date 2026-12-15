package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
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

    private const val WIZARD = "class:wizard|xphb"

    /** A wizard reaching level 2. */
    val wizardLevel =
        BuilderUiState(
            loading = false,
            level = 2,
            steps = listOf(BuilderStep.LevelClass, BuilderStep.Choices, BuilderStep.Spells, BuilderStep.Recap),
            step = BuilderStep.LevelClass,
            log = CharacterLog(RulesEdition.Edition2024, List(2) { Decision.GainClassLevel(WIZARD) }),
            levelClasses =
                listOf(
                    LevelClassItem(pick(WIZARD, "Wizard"), levels = 1),
                    LevelClassItem(pick("class:rogue|xphb", "Rogue")),
                ),
            recap =
                LevelRecap(
                    taken = ClassLevel(WIZARD, 2),
                    hitPoints = Change(8, 14),
                    spellSlots = mapOf(1 to Change(2, 3)),
                ),
            name = "Elminster",
        )
}
