package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.auraSection
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.classBlocks
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.classFeatures
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.devotion
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.devotionBlocks
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.devotionIntro
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.devotionLevels
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.devotionWow
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.featureLevels
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.features
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.glory
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.hitPoints
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.progression
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.sacredWeaponSection
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.subclassList
import io.github.edocap2710.fiveeapp.feature.detail.ClassPageSamples.subclassRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassLayoutTest {
    private val heading = ClassPageItem.Body(classFeatures.copy(blocks = emptyList()))

    @Test
    fun withoutAChoiceEachSubclassLevelPromptsAfterItsClassFeatures() {
        val items = ClassLayout.build(classBlocks, featureLevels, setOf(3, 7), chosen = null)

        assertEquals(
            listOf(
                ClassPageItem.Body(progression),
                ClassPageItem.Body(hitPoints),
                heading,
                ClassPageItem.SubclassSelector(),
                ClassPageItem.Body(features[0]),
                ClassPageItem.Body(features[1]),
                ClassPageItem.Body(features[2]),
                ClassPageItem.ChooseSubclass(3),
                ClassPageItem.Body(features[3]),
                ClassPageItem.Body(features[4]),
                ClassPageItem.ChooseSubclass(7),
                ClassPageItem.Body(subclassList),
            ),
            items,
        )
    }

    @Test
    fun aChosenSubclassShowsItsFeaturesOfEachLevelInline() {
        val chosen = ClassLayout.subclassBlocksByLevel(devotionBlocks, devotionLevels)

        val items = ClassLayout.build(classBlocks, featureLevels, setOf(3, 7), chosen)

        assertEquals(ClassPageItem.SubclassFeatures(3, listOf(devotionIntro, sacredWeaponSection)), items[7])
        assertEquals(ClassPageItem.SubclassFeatures(7, listOf(auraSection)), items[10])
        assertTrue(items.none { it is ClassPageItem.ChooseSubclass })
    }

    @Test
    fun levelsWithoutFeaturesOfTheChosenSubclassShowNothing() {
        val chosen = mapOf(3 to listOf(devotionIntro))

        val items = ClassLayout.build(classBlocks, featureLevels, setOf(3, 7, 15), chosen)

        assertEquals(listOf(3), items.filterIsInstance<ClassPageItem.SubclassFeatures>().map { it.level })
    }

    @Test
    fun levelsAboveTheLastClassFeatureComeAtTheEndOfTheSection() {
        val items = ClassLayout.build(classBlocks, featureLevels, setOf(20), chosen = null)

        assertEquals(ClassPageItem.ChooseSubclass(20), items[items.indexOf(ClassPageItem.Body(subclassList)) - 1])
    }

    @Test
    fun featuresOfUnknownLevelStayInPlace() {
        val items = ClassLayout.build(classBlocks, featureLevels - ClassPageSamples.extraAttack, setOf(3), null)

        val order = items.filter { it is ClassPageItem.ChooseSubclass || it in features.map(ClassPageItem::Body) }
        // Extra Attack has no known level: the level 3 prompt waits for the next feature of a known higher level.
        assertEquals(ClassPageItem.Body(features[3]), order[3])
        assertEquals(ClassPageItem.ChooseSubclass(3), order[4])
    }

    @Test
    fun aBodyWithoutSubclassLevelsIsUnchanged() {
        assertEquals(
            classBlocks.map(ClassPageItem::Body),
            ClassLayout.build(classBlocks, featureLevels, emptySet(), null),
        )
        val noFeatures = listOf(progression, hitPoints)
        assertEquals(noFeatures.map(ClassPageItem::Body), ClassLayout.build(noFeatures, featureLevels, setOf(3), null))
    }

    @Test
    fun theIntroductionBelongsToTheFirstLevelAndLooseBlocksToTheLevelBefore() {
        val loose = ClassPageSamples.paragraph("A note on the aura.")

        val byLevel = ClassLayout.subclassBlocksByLevel(devotionBlocks + loose, devotionLevels)

        assertEquals(mapOf(3 to listOf(devotionIntro, sacredWeaponSection), 7 to listOf(auraSection, loose)), byLevel)
        assertTrue(ClassLayout.subclassBlocksByLevel(listOf(devotionIntro), devotionLevels).isEmpty())
    }

    @Test
    fun linksAreReadFromTheContractSections() {
        assertEquals(featureLevels.keys.toList(), ClassLayout.classFeatureIds(classBlocks))
        assertEquals(listOf(devotion, devotionWow, glory), ClassLayout.subclassIds(classBlocks))
        assertEquals(devotionLevels.keys.toList(), ClassLayout.subclassFeatureIds(devotionBlocks))
        assertTrue(ClassLayout.subclassIds(listOf<Block>(hitPoints)).isEmpty())
    }

    @Test
    fun subclassOptionsMergeVersionsByName() {
        val split =
            subclassRows +
                ClassPageSamples.row(
                    "oath of devotion",
                    EntryVersion(EntryId("subclass:devotion|paladin|phb|phb"), "PHB", Edition.Classic),
                )

        val options = ClassLayout.subclassOptions(split)

        assertEquals(listOf("Oath of Devotion", "Oath of Glory"), options.map { it.name })
        assertEquals(listOf("XPHB", "WoW", "PHB"), options.first().versions.map { it.source })
        assertEquals(devotion, options.first().id)
    }
}
