package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the builder's choices ask of the engine: opt-in picks, feats taken again, weapons a feature trains with. */
class BuilderChoicesTest {
    private val skilled = FeatureId("feat:skilled|xphb")

    private fun skills(id: String) = ChoiceDefinition(ChoiceId(id), ChoiceKind.Skill, count = 2)

    private fun classOf(grants: Grants) = ClassDefinition("class:test|phb", HitDie.D8, grants)

    private fun evaluate(
        catalog: RulesCatalog,
        vararg decisions: Decision,
        effects: Map<FeatureId, FeatureEffect> = CuratedEffects.registry,
    ): Evaluation =
        RulesEngine(catalog, effects)
            .evaluate(CharacterLog(Edition2014, listOf(Decision.GainClassLevel("class:test|phb")) + decisions))

    private fun Evaluation.pendingChoices() = pending.filterIsInstance<PendingDecision.Choice>()

    @Test
    fun anOptionalChoiceLeftHalfMadeAsksForNothing() {
        val optional = skills("optional").copy(optional = true)
        val catalog = RulesCatalog(classes = listOf(classOf(Grants(choices = listOf(optional)))))

        val evaluation = evaluate(catalog, Decision.MakeChoice(optional.id, listOf(Skill.Arcana.id)))

        assertEquals(emptyList<PendingDecision>(), evaluation.pendingChoices())
        assertEquals(emptyList<RulesProblem>(), evaluation.problems)
        assertEquals(
            ProficiencyLevel.Proficient,
            evaluation.sheet.skills
                .getValue(Skill.Arcana)
                .proficiency,
        )
    }

    @Test
    fun aRepeatableFeatTakenTwiceHasItsChoicesTwice() {
        val feats =
            RulesCatalog(
                classes = listOf(classOf(Grants())),
                species = listOf(SpeciesDefinition("human", grants = Grants(features = listOf(skilled)))),
                backgrounds = listOf(BackgroundDefinition("scribe", grants = Grants(features = listOf(skilled)))),
                feats = listOf(FeatDefinition(skilled, Grants(choices = listOf(skills("first"))), repeatable = true)),
                repeatedFeats =
                    mapOf(
                        skilled to
                            listOf(
                                FeatDefinition(skilled, Grants(choices = listOf(skills("second"))), repeatable = true),
                                FeatDefinition(skilled, Grants(choices = listOf(skills("third"))), repeatable = true),
                            ),
                    ),
            )
        val both =
            evaluate(
                feats,
                Decision.ChooseSpecies("human"),
                Decision.ChooseBackground("scribe"),
                Decision.MakeChoice(ChoiceId("first"), listOf(Skill.Arcana.id, Skill.History.id)),
            )

        assertEquals(emptyList<RulesProblem>(), both.problems)
        assertEquals(listOf(ChoiceId("second")), both.pendingChoices().map { it.choiceId })
    }

    @Test
    fun theWeaponsOfAKenseiAreMonkWeapons() {
        val feature = FeatureId("kensei")
        val grants =
            Grants(
                weapons = setOf(WeaponProficiency.Category(WeaponCategory.Martial)),
                features = listOf(FeatureIds.MONK_MARTIAL_ARTS, feature),
            )
        val whip = Weapon("item:whip|phb", WeaponCategory.Martial, ranged = false, damage = "1d4")
        val catalog = RulesCatalog(classes = listOf(classOf(grants)), weapons = listOf(whip))
        val decisions =
            arrayOf(
                Decision.SetAbilityScores(AbilityScoreMethod.Manual, AbilityScores.of(10, 16, 10, 10, 10, 10)),
                Decision.Equip(weaponIds = listOf(whip.id)),
            )
        val attack = { evaluation: Evaluation ->
            evaluation.sheet.weaponAttacks
                .single { it.weaponId == whip.id }
                .attackBonus
        }

        assertEquals(2, attack(evaluate(catalog, *decisions)))
        val effect = FeatureEffect { listOf(RuleModifier.MonkWeapons(setOf(whip.kind))) }
        val trained = evaluate(catalog, *decisions, effects = CuratedEffects.registry + (feature to effect))
        assertEquals(5, attack(trained))
    }

    @Test
    fun aProficiencyCanLeaveOutPropertiesAndRangedWeapons() {
        val training =
            WeaponProficiency.MeleeWithout(
                WeaponCategory.Martial,
                setOf(WeaponProperty.TwoHanded, WeaponProperty.Heavy),
            )

        assertTrue(training.covers(Fixtures.longsword))
        assertEquals(false, training.covers(Fixtures.longbow))
        assertEquals(false, training.covers(Fixtures.longsword.copy(properties = setOf(WeaponProperty.TwoHanded))))
        assertEquals(false, training.covers(Fixtures.longsword.copy(category = WeaponCategory.Simple)))
    }
}
