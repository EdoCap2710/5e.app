package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetResourcesTest {
    private val points = SheetResource("monk/focus points", ResourceKind.Feature, "Focus Points", 5, Uses.ALL)
    private val wind = SheetResource("fighter/second wind", ResourceKind.Feature, "Second Wind", 3, 1)
    private val slots = SheetResource("slots:1", ResourceKind.SpellSlots, "", 4, slotLevel = 1)
    private val spent = mapOf(points.key to 5, wind.key to 2, slots.key to 3)

    private fun hitDice(
        die: String,
        max: Int,
    ) = SheetResource("hitDice:$die", ResourceKind.HitDice, die, max, die = die, halfOnLongRest = true)

    @Test
    fun usesStayBetweenNoneAndAll() {
        assertEquals(1, wind.left(spent))
        assertEquals(emptyMap<String, Int>(), wind.withLeft(emptyMap(), 9))
        assertEquals(mapOf(wind.key to 3), wind.withLeft(emptyMap(), -1))
        // A level or a correction can lower the maximum.
        assertEquals(0, wind.copy(max = 1).left(spent))
    }

    @Test
    fun aShortRestGivesBackWhatItSays() {
        assertEquals(mapOf(wind.key to 1, slots.key to 3), listOf(points, wind, slots).afterShortRest(spent))
    }

    @Test
    fun aLongRestGivesEverythingBackButHalfOfTheHitDiceOf2014() {
        assertEquals(emptyMap<String, Int>(), listOf(points, wind, slots).afterLongRest(spent))

        val dice = listOf(hitDice("d8", 3), hitDice("d10", 3))
        val allSpent = mapOf("hitDice:d8" to 3, "hitDice:d10" to 2, wind.key to 2)
        assertEquals(mapOf("hitDice:d8" to 2), (dice + wind).afterLongRest(allSpent))
        assertEquals(emptyMap<String, Int>(), listOf(hitDice("d8", 1)).afterLongRest(mapOf("hitDice:d8" to 1)))
    }

    private suspend fun sheet(
        source: FeatureSource,
        entry: String,
        name: String,
        level: Int,
    ): CharacterSheetModel {
        val fixture = SheetFixture()
        val sheet = fixture.load(fixture.log("wizard-cleric")).model
        val owner = SheetEntry(EntryId(entry), "Owner")
        return sheet.copy(
            classes = listOf(SheetClass(owner, level, null)),
            features = listOf(SheetFeatureGroup(source, owner, listOf(SheetFeature(name, featureId)))),
        )
    }

    private val featureId = EntryId("classfeature:feature|fighter|xphb|3")

    private fun text(text: String) = Block.Paragraph(listOf(Inline.Text(text)))

    private fun section(
        title: String,
        vararg blocks: Block,
    ) = Block.Section(listOf(Inline.Text(title)), blocks = blocks.toList())

    private fun CharacterSheetModel.resources(vararg blocks: Block) =
        ResourceRows(this, mapOf(featureId to blocks.toList())).addTo().resources.filter {
            it.kind ==
                ResourceKind.Feature
        }

    @Test
    fun usesThatGrowWithTheLevelAreKnown() =
        runTest {
            val fighter = sheet(FeatureSource.Class, "class:fighter|xphb", "Combat Superiority", level = 10)

            val dice = fighter.resources().single()
            assertEquals("Superiority Dice", dice.name)
            assertEquals(listOf(5, Uses.ALL, "d10"), listOf(dice.max, dice.shortRest, dice.die))
        }

    @Test
    fun aFightingStyleCanGiveASuperiorityDie() =
        runTest {
            val fighter = sheet(FeatureSource.Class, "class:fighter|phb", "Superior Technique", level = 1)

            val die = fighter.resources().single()
            assertEquals(listOf(1, Uses.ALL, "d6"), listOf(die.max, die.shortRest, die.die))
        }

    @Test
    fun thePartsOfAFeatureHaveTheirOwnUses() =
        runTest {
            val once = "Once you take this action, you can't do so again until you finish a Short or Long Rest."
            val fighter = sheet(FeatureSource.Class, "class:fighter|xphb", "Psionic Power", level = 5)

            val found =
                fighter.resources(
                    section("Telekinetic Movement.", text(once)),
                    section("Psionic Strike.", text("")),
                )
            assertEquals(listOf("Psionic Energy Dice", "Telekinetic Movement"), found.map { it.name })
            assertEquals(listOf(null, "Psionic Power"), found.map { it.origin })
            assertEquals(listOf(6, 1), found.map { it.max })
        }

    @Test
    fun aFeatureAndTheDamageItAddsKnowWhatTheySpend() =
        runTest {
            val fighter = sheet(FeatureSource.Class, "class:fighter|xphb", "Combat Superiority", level = 3)
            val extras = listOf(SheetExtra("Superiority Die", "1d8"), SheetExtra("Sneak Attack", "1d6"))
            val armed = fighter.copy(attacks = fighter.attacks.take(1).map { it.copy(extras = extras) })

            val found = ResourceRows(armed, emptyMap()).addTo()
            val dice = found.resources.first()
            assertEquals("Superiority Dice", dice.name)
            assertEquals(
                listOf(dice),
                found.features
                    .single()
                    .features
                    .single()
                    .resources,
            )
            assertEquals(
                listOf(dice, null),
                found.attacks
                    .single()
                    .extras
                    .map { it.resource },
            )
        }

    @Test
    fun optionsThatWereNotPickedGiveNothing() =
        runTest {
            val once = "Once you use it, you can't use it again until you finish a Short or Long Rest."
            val style = EntryId("optfeature:superior technique|tce")
            val option =
                Block.Section(
                    listOf(Inline.Link("optfeature", style, listOf(Inline.Text("Superior Technique")))),
                    blocks = listOf(text(once)),
                )
            val fighter = sheet(FeatureSource.Class, "class:fighter|phb", "Fighting Style", level = 5)
            assertEquals(emptyList<SheetResource>(), fighter.resources(option))

            val pick = SheetFeature("Superior Technique", style, detail = "Fighting Style")
            val group = fighter.features.single()
            val picked = fighter.copy(features = listOf(group.copy(features = group.features + pick)))
            assertEquals(listOf("Superiority Dice (Superior Technique)"), picked.resources(option).map { it.name })
        }

    @Test
    fun damageSpendsTheDiceOfItsOwnFeature() =
        runTest {
            val fighter = sheet(FeatureSource.Class, "class:fighter|phb", "Superior Technique", level = 5)
            val group = fighter.features.single()
            val both = group.copy(features = group.features + SheetFeature("Combat Superiority", null))
            val extra = SheetExtra("Superiority Die", "1d8")
            val attacks = fighter.attacks.take(1).map { it.copy(extras = listOf(extra)) }

            val found = ResourceRows(fighter.copy(features = listOf(both), attacks = attacks), emptyMap()).addTo()
            assertEquals(
                4,
                found.attacks
                    .single()
                    .extras
                    .single()
                    .resource
                    ?.max,
            )
        }

    @Test
    fun aStrikeOfTheGiantsIsCountedAsOneFeat() =
        runTest {
            val feat = sheet(FeatureSource.Feats, "class:fighter|phb", "Strike of the Giants", level = 5)
            val uses =
                "You can use this feat a number of times equal to your proficiency bonus, " +
                    "and you regain all expended uses when you finish a long rest."

            val found = feat.resources(section("Cloud Strike", text("")), section("Storm Strike", text(uses)))
            assertEquals(listOf("Strike of the Giants" to feat.proficiencyBonus.value), found.map { it.name to it.max })
            // The background that gives it only names it.
            val group = feat.features.single().copy(source = FeatureSource.Background)
            assertEquals(emptyList<SheetResource>(), feat.copy(features = listOf(group)).resources())
        }

    @Test
    fun aTraitIsReadInItsSectionOfTheSpecies() =
        runTest {
            val lucky = "You can't use it again until you finish a Long Rest."
            val orc = sheet(FeatureSource.Species, "race:orc|xphb", "Lucky", level = 1)

            val found = orc.resources(section("Darkvision", text(lucky)), section("Lucky", text(lucky)))
            assertEquals(listOf("Lucky" to 1), found.map { it.name to it.max })
        }

    @Test
    fun slotsAndHitDiceComeFromTheNumbersOfTheSheet() =
        runTest {
            val fixture = SheetFixture()
            val sheet = fixture.load(fixture.log("cleric-2014")).model

            assertEquals(RulesEdition.Edition2014, sheet.edition)
            assertEquals(sheet.spellSlots.map { it.level }, sheet.resources.mapNotNull { it.slotLevel })
            assertTrue(sheet.resources.filter { it.kind == ResourceKind.HitDice }.all { it.halfOnLongRest })
        }

    @Test
    fun theFirstFeatureOfASubclassNamesWhatItGives() =
        runTest {
            fun part(name: String) =
                Block.Section(
                    listOf(Inline.Link("subclassfeature", EntryId("subclassfeature:$name"), listOf(Inline.Text(name)))),
                )
            val fighter = sheet(FeatureSource.Class, "class:fighter|phb", "Battle Master", level = 5)
            val group = fighter.features.single()
            val pick = SheetFeature("Riposte", null, detail = "Maneuvers")
            val bodies =
                mapOf(
                    featureId to
                        listOf("Student of War", "Combat Superiority", "Maneuvers", "Maneuver Options").map(::part) +
                        section("Saving Throws"),
                )

            val found = fighter.copy(features = listOf(group.copy(features = group.features + pick)))
            val named =
                found
                    .withSubclassParts(bodies)
                    .features
                    .single()
                    .features
            assertEquals(listOf("Student of War, Combat Superiority", "Maneuvers"), named.map { it.detail })
        }
}
