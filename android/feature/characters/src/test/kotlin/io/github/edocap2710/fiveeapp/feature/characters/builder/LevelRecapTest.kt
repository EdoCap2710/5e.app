package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ClassDefinition
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureEffect
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Grants
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier
import io.github.edocap2710.fiveeapp.core.rules.RulesCatalog
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.SubclassDefinition
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the last step of a level lists, on a barbarian of the 2024 rules. */
class LevelRecapTest {
    private val barbarian = "class:barbarian|xphb"
    private val wildHeart = "subclass:wild heart|barbarian|xphb|xphb"
    private val announcement = FeatureId("classfeature:barbarian subclass|barbarian|xphb|3|xphb")
    private val knowledge = FeatureId("classfeature:primal knowledge|barbarian|xphb|3|xphb")
    private val path = FeatureId("subclassfeature:path of the wild heart|barbarian|xphb|wild heart|xphb|3|xphb")
    private val rules =
        CharacterRules.Empty.copy(
            catalog =
                RulesCatalog(
                    classes =
                        listOf(
                            ClassDefinition(
                                barbarian,
                                HitDie.D12,
                                Grants(),
                                progression = mapOf(3 to Grants(features = listOf(announcement, knowledge))),
                            ),
                        ),
                    subclasses =
                        listOf(
                            SubclassDefinition(
                                wildHeart,
                                barbarian,
                                mapOf(3 to Grants(features = listOf(path))),
                            ),
                        ),
                ),
            effects = mapOf(path to FeatureEffect { listOf(RuleModifier.SpecialSpeed(SpeedMode.Climb)) }),
        )

    private fun recapOfLevelThree(vararg decisions: Decision): LevelRecap {
        val log =
            CharacterLog(
                RulesEdition.Edition2024,
                List(3) { Decision.GainClassLevel(barbarian) } + decisions,
            )
        val snapshot = { taken: CharacterLog -> LevelSnapshot(taken, rules, rules.evaluate(taken)) }
        return checkNotNull(recapOf(snapshot(log.upToLevel(2)), snapshot(log)))
    }

    @Test
    fun theSubclassIsAnnouncedOnlyUntilItIsChosen() {
        assertEquals(listOf(announcement, knowledge), recapOfLevelThree().features)
        val chosen = recapOfLevelThree(Decision.ChooseSubclass(barbarian, wildHeart))
        assertEquals(listOf(knowledge, path), chosen.features)
    }

    @Test
    fun aNewSpeedIsAChange() {
        val chosen = recapOfLevelThree(Decision.ChooseSubclass(barbarian, wildHeart))
        assertEquals(mapOf(SpeedMode.Climb to Change(0, 30)), chosen.specialSpeeds)
        assertEquals(emptyMap<SpeedMode, Change>(), recapOfLevelThree().specialSpeeds)
    }
}
