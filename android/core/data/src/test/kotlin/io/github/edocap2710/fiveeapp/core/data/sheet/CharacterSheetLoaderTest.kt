package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lays out whole characters, from hand-written logs and real rules data. */
class CharacterSheetLoaderTest {
    private val fixture = SheetFixture()

    private suspend fun sheet(name: String): CharacterSheetModel {
        val loaded = fixture.load(fixture.log(name))
        assertEquals(emptyList<Any>(), loaded.evaluation.problems)
        assertEquals(emptyList<Any>(), loaded.evaluation.pending)
        return loaded.model
    }

    private fun CharacterSheetModel.group(
        source: FeatureSource,
        name: String? = null,
    ): List<SheetFeature> = features.single { it.source == source && (name == null || it.entry?.name == name) }.features

    private fun CharacterSheetModel.spell(name: String): SheetSpell =
        spells.flatMap { it.spells }.single { it.entry.name == name }

    private fun slots(slots: List<SheetSlots>): List<Pair<Int, String>> = slots.map { it.level to it.count.text }

    // Wizard 5 (Evoker) / Cleric 3 (Life Domain), 2024

    @Test
    fun aMulticlassCasterHasOneLinePerClassAndSharedSlots() =
        runTest {
            val sheet = sheet("wizard-cleric")

            assertEquals(listOf("Wizard" to 5, "Cleric" to 3), sheet.classes.map { it.entry.name to it.level })
            assertEquals(listOf("Evoker", "Life Domain"), sheet.classes.map { it.subclass?.name })
            assertEquals(8, sheet.characterLevel)
            assertEquals(listOf("5d6", "3d8"), sheet.hitDice.map { it.text })
            // 6 + 2, four times 4 + 2, three times 5 + 2.
            assertEquals("53", sheet.hitPoints.text)
            assertEquals(listOf("Wizard", "Cleric"), sheet.casting.map { it.source.name })
            assertEquals(listOf("15", "13"), sheet.casting.map { it.saveDc.text })
            assertEquals(listOf("+7", "+5"), sheet.casting.map { it.attackBonus.text })
            assertEquals(StatKey.SpellSaveDc("class:cleric|xphb"), sheet.casting[1].saveDc.key)
            assertEquals(listOf(1 to "4", 2 to "3", 3 to "3", 4 to "2"), slots(sheet.spellSlots))
            assertNull(sheet.pactSlots)
            assertTrue(sheet.casting.all { it.preparedDaily == null })
        }

    @Test
    fun spellsAreGroupedByLevelWithTheirSourcesAndFacts() =
        runTest {
            val sheet = sheet("wizard-cleric")

            assertEquals(listOf(0, 1, 2, 3), sheet.spells.map { it.level })
            assertEquals(sheet.spells[0].spells.sortedBy { it.entry.name }, sheet.spells[0].spells)
            assertTrue(sheet.hasSeveralSpellSources)
            assertEquals(listOf("Cleric"), sheet.spell("Guidance").sources)
            val detectMagic = sheet.spell("Detect Magic")
            assertTrue(detectMagic.ready && detectMagic.ritual && detectMagic.concentration)
            assertEquals("Action", detectMagic.castingTime)
            assertEquals("10 minutes", detectMagic.duration)
            // In the spellbook only.
            assertFalse(sheet.spell("Find Familiar").ready)
            val counterspell = sheet.spell("Counterspell")
            assertEquals("Reaction", counterspell.castingTime)
            assertEquals("S", counterspell.components)
            assertFalse(counterspell.material)
            assertTrue(sheet.spell("Fireball").material)
            assertEquals("V, S, M", sheet.spell("Fireball").components)
        }

    @Test
    fun featuresAreListedPerClassWithTheirLevelsAndPicks() =
        runTest {
            val sheet = sheet("wizard-cleric")

            val wizard = sheet.group(FeatureSource.Class, "Wizard")
            assertEquals(
                EntryId("subclassfeature:evoker|wizard|xphb|evoker|xphb|3|xphb"),
                wizard.single { it.name == "Evoker" }.entryId,
            )
            // The subclass's features take the place of the class's "Wizard Subclass".
            assertFalse(wizard.any { it.name == "Wizard Subclass" })
            val order = sheet.group(FeatureSource.Class, "Cleric").single { it.name == "Divine Order" }
            assertEquals("Thaumaturge", order.detail)
            assertEquals(listOf(1), order.levels)
            assertEquals(
                listOf("Resourceful", "Skillful", "Versatile"),
                sheet.group(FeatureSource.Species).map { it.name },
            )
            assertEquals(
                setOf("Alert", "Magic Initiate; Wizard"),
                sheet.group(FeatureSource.Feats).map { it.name }.toSet(),
            )
        }

    @Test
    fun attacksAndEquipmentAreWrittenAsOnTheSheet() =
        runTest {
            val sheet = sheet("wizard-cleric")

            val (dagger, staff) = sheet.attacks
            assertEquals(
                listOf("Dagger", "+4", "1d4+1", "piercing"),
                dagger.run { listOf(name, attackBonus, damage, damageType) },
            )
            assertEquals("Finesse, Light, Thrown (20/60 ft.)", dagger.properties)
            assertEquals("1d6−1", staff.damage)
            assertNull(staff.mastery)
            // One robe from the class and one from the background.
            assertEquals(
                2,
                sheet.equipment.items
                    .single { it.name == "Robe" }
                    .quantity,
            )
            assertEquals(Coins(gold = 13), sheet.equipment.coins)
        }

    @Test
    fun the2024LifeDomainGivesNoHeavyArmorTraining() =
        runTest {
            assertFalse(ArmorTraining.Heavy in sheet("wizard-cleric").proficiencies.armor)
        }

    // Paladin 2 / Warlock 5 (Fiend), 2024

    @Test
    fun pactSlotsStayApartFromSpellSlots() =
        runTest {
            val sheet = sheet("paladin-warlock")

            assertEquals(listOf(1 to "2"), slots(sheet.spellSlots))
            assertEquals(listOf(3 to "2"), slots(listOfNotNull(sheet.pactSlots)))
            assertEquals(StatKey.PactSlots, sheet.pactSlots?.count?.key)
            assertEquals(listOf("Paladin", "Warlock"), sheet.casting.map { it.source.name })
            // 8 + 3 + Charisma 17 (14 + 2 + 1 from War Caster).
            assertEquals(listOf("14", "14"), sheet.casting.map { it.saveDc.text })
        }

    @Test
    fun invocationsAreListedWithTheWarlockAndFeatsApart() =
        runTest {
            val sheet = sheet("paladin-warlock")

            val warlock = sheet.group(FeatureSource.Class, "Warlock")
            val invocations = warlock.filter { it.detail == "Eldritch Invocations" }.map { it.name }
            assertEquals(5, invocations.size)
            assertTrue("Pact of the Blade" in invocations)
            assertFalse(warlock.any { it.name == "Eldritch Invocation Options" })
            assertEquals(
                setOf("Skilled", "Defense", "War Caster"),
                sheet.group(FeatureSource.Feats).map { it.name }.toSet(),
            )
        }

    @Test
    fun masteriesShowOnTheWeaponsTheCharacterMastered() =
        runTest {
            val sheet = sheet("paladin-warlock")

            assertEquals(listOf("Javelin", "Longsword"), sheet.proficiencies.masteries.map { it.name })
            assertEquals("Sap", sheet.attacks.single { it.name == "Longsword" }.mastery)
            assertEquals(
                listOf("Chain Mail", "Shield"),
                sheet.equipment.items
                    .filter { it.inUse && it.kind != SheetItemKind.Weapon }
                    .map { it.name },
            )
        }

    @Test
    fun anOverriddenNumberKeepsTheComputedOne() =
        runTest {
            val armorClass = sheet("paladin-warlock").armorClass

            assertTrue(armorClass.isOverridden)
            assertEquals("20", armorClass.text)
            // Chain mail 16, shield 2, Defense 1.
            assertEquals("19", armorClass.computedText)
        }

    @Test
    fun removingAnOverrideRestoresTheComputedNumber() =
        runTest {
            val log = fixture.log("paladin-warlock") + Decision.Override(StatKey.ArmorClass, null)

            val armorClass = fixture.load(log).model.armorClass

            assertFalse(armorClass.isOverridden)
            assertEquals("19", armorClass.text)
        }

    @Test
    fun anOverriddenAbilityScoreChangesWhatDependsOnIt() =
        runTest {
            val log = fixture.log("paladin-warlock") + Decision.Override(StatKey.AbilityScore(Ability.Charisma), 20)

            val sheet = fixture.load(log).model

            val charisma = sheet.abilities.single { it.ability == Ability.Charisma }
            assertEquals(
                listOf("20", "17", "+5"),
                listOf(charisma.score.text, charisma.score.computedText, charisma.modifier),
            )
            assertEquals(listOf("16", "16"), sheet.casting.map { it.saveDc.text })
        }

    // Cleric 5 (Life Domain), 2014 hill dwarf acolyte

    @Test
    fun a2014ClericPreparesDailyAndHasItsDomainSpells() =
        runTest {
            val sheet = sheet("cleric-2014")

            // Wisdom 18 (15 + 1 + 2) and five levels.
            assertEquals(9, sheet.casting.single().preparedDaily)
            assertEquals(
                "15",
                sheet.casting
                    .single()
                    .saveDc.text,
            )
            assertEquals(listOf(1 to "4", 2 to "3", 3 to "2"), slots(sheet.spellSlots))
            assertEquals("1 action", sheet.spell("Sacred Flame").castingTime)
            assertTrue(ArmorTraining.Heavy in sheet.proficiencies.armor)
        }

    @Test
    fun a2014SheetHasTheTraitsAndTheFeatureOfTheBackground() =
        runTest {
            val sheet = sheet("cleric-2014")

            assertEquals(
                listOf(
                    "Dwarven Resilience",
                    "Dwarven Combat Training",
                    "Tool Proficiency",
                    "Stonecunning",
                    "Dwarven Toughness",
                ),
                sheet.group(FeatureSource.Species).map { it.name },
            )
            assertEquals(listOf("Shelter of the Faithful"), sheet.group(FeatureSource.Background).map { it.name })
            assertFalse(sheet.features.any { it.source == FeatureSource.Feats })
            val cleric = sheet.group(FeatureSource.Class).map { it.name }
            assertFalse(cleric.any { it.startsWith("Divine Domain") })
            assertTrue("Channel Divinity: Preserve Life" in cleric)
            assertEquals(listOf(SheetSense("darkvision", 60)), sheet.senses)
            assertEquals("25", sheet.speed.text)
            assertEquals("5d8", sheet.hitDice.single().text)
            assertEquals(HitDie.D8, sheet.hitDice.single().die)
        }

    @Test
    fun skillsAndSavesShowTheirProficiency() =
        runTest {
            val sheet = sheet("cleric-2014")

            assertEquals(Skill.entries, sheet.skills.map { it.skill })
            val medicine = sheet.skills.single { it.skill == Skill.Medicine }.check
            assertEquals(ProficiencyLevel.Proficient to "+7", medicine.proficiency to medicine.bonus.text)
            val stealth = sheet.skills.single { it.skill == Skill.Stealth }.check
            assertEquals(ProficiencyLevel.None to "−1", stealth.proficiency to stealth.bonus.text)
            val wisdom = sheet.abilities.single { it.ability == Ability.Wisdom }.save
            assertEquals(ProficiencyLevel.Proficient to "+7", wisdom.proficiency to wisdom.bonus.text)
            assertEquals(listOf("14", "10", "17"), sheet.passives.map { it.score.text })
        }

    // Unfinished and damaged characters

    @Test
    fun anUnfinishedCharacterStillHasASheet() =
        runTest {
            val loaded = fixture.load(fixture.log("unfinished"))

            assertTrue(loaded.evaluation.pending.isNotEmpty())
            assertEquals(1, loaded.evaluation.problems.size)
            // Until a subclass is picked, the class's own line says one is due.
            assertTrue(loaded.model.group(FeatureSource.Class).any { it.name == "Fighter Subclass" })
            assertFalse(loaded.model.hasSpellcasting)
        }

    @Test
    fun anEmptyCharacterHasASheet() =
        runTest {
            val sheet = fixture.load(CharacterLog(fixture.log("unfinished").edition)).model

            assertEquals(0, sheet.characterLevel)
            assertEquals(emptyList<SheetClass>(), sheet.classes)
            assertNull(sheet.species)
            assertEquals(emptyList<SheetFeatureGroup>(), sheet.features)
            assertTrue(sheet.equipment.coins.isEmpty)
        }

    @Test
    fun entriesGoneFromTheContentKeepTheirSavedName() =
        runTest {
            val gone = "background:gone|hb"
            val log = CharacterLog(fixture.log("unfinished").edition, listOf(Decision.ChooseBackground(gone)))

            assertEquals(
                "Haunted One",
                fixture
                    .load(log, mapOf(EntryId(gone) to "Haunted One"))
                    .model.background
                    ?.name,
            )
            assertEquals(
                "Gone",
                fixture
                    .load(log)
                    .model.background
                    ?.name,
            )
        }

    @Test
    fun onlyFeaturesThatAnnounceTheSubclassStandForIt() {
        fun stands(id: String) = FeatureListings.standsForSubclass(FeatureId(id))

        assertTrue(stands("classfeature:subclass feature|fighter|xphb|7|xphb"))
        assertTrue(stands("classfeature:martial archetype|fighter|phb|3|phb"))
        assertTrue(stands("classfeature:path feature|barbarian|phb|6|phb"))
        assertFalse(stands("classfeature:expertise|bard|phb|3|phb"))
    }
}
