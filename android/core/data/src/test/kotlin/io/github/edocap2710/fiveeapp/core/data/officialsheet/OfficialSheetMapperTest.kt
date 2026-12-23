package io.github.edocap2710.fiveeapp.core.data.officialsheet

import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.FeatureSource
import io.github.edocap2710.fiveeapp.core.data.sheet.ResourceKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetEntry
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeature
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFixture
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItem
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItemKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetResource
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpeed
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpellLevel
import io.github.edocap2710.fiveeapp.core.data.sheet.Uses
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.sheet.AbilityModifier
import io.github.edocap2710.fiveeapp.core.sheet.AbilityScore
import io.github.edocap2710.fiveeapp.core.sheet.ArmorTrainingMark
import io.github.edocap2710.fiveeapp.core.sheet.AttackCell
import io.github.edocap2710.fiveeapp.core.sheet.AttackColumn
import io.github.edocap2710.fiveeapp.core.sheet.AttunedItem
import io.github.edocap2710.fiveeapp.core.sheet.AttunedItemMark
import io.github.edocap2710.fiveeapp.core.sheet.DeathSaveFailure
import io.github.edocap2710.fiveeapp.core.sheet.DeathSaveSuccess
import io.github.edocap2710.fiveeapp.core.sheet.SavingThrowBonus
import io.github.edocap2710.fiveeapp.core.sheet.SavingThrowProficiency
import io.github.edocap2710.fiveeapp.core.sheet.SheetField
import io.github.edocap2710.fiveeapp.core.sheet.SheetLayout
import io.github.edocap2710.fiveeapp.core.sheet.SheetMark
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplates
import io.github.edocap2710.fiveeapp.core.sheet.SheetText
import io.github.edocap2710.fiveeapp.core.sheet.SkillBonus
import io.github.edocap2710.fiveeapp.core.sheet.SkillProficiency
import io.github.edocap2710.fiveeapp.core.sheet.SpellByLevelName
import io.github.edocap2710.fiveeapp.core.sheet.SpellByLevelPrepared
import io.github.edocap2710.fiveeapp.core.sheet.SpellColumn
import io.github.edocap2710.fiveeapp.core.sheet.SpellListCell
import io.github.edocap2710.fiveeapp.core.sheet.SpellListTag
import io.github.edocap2710.fiveeapp.core.sheet.SpellSlotExpendedMark
import io.github.edocap2710.fiveeapp.core.sheet.SpellSlotsExpended
import io.github.edocap2710.fiveeapp.core.sheet.SpellSlotsTotal
import io.github.edocap2710.fiveeapp.core.sheet.SpellTag
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fills the values of both official sheets from whole characters. */
class OfficialSheetMapperTest {
    private val fixture = SheetFixture()

    private suspend fun model(name: String): CharacterSheetModel = fixture.load(fixture.log(name)).model

    private fun map(
        model: CharacterSheetModel,
        layout: SheetLayout,
    ) = OfficialSheetMapper(SheetTemplates.of(layout)).map(model)

    private operator fun MappedSheet.get(field: SheetField.Text) = values.text(field)

    private fun MappedSheet.lines(field: SheetField.Text) = this[field].orEmpty().split('\n')

    private fun MappedSheet.row(
        row: Int,
        vararg columns: AttackColumn = AttackColumn.entries.toTypedArray(),
    ) = columns.map { this[AttackCell(row, it)] }

    private fun MappedSheet.spell(row: Int) = SpellColumn.entries.map { this[SpellListCell(row, it)] }

    // Cleric 5 (Life Domain), 2014

    @Test
    fun a2014CasterFillsIdentityAndNumbers() =
        runTest {
            val sheet = map(model("cleric-2014"), SheetLayout.Sheet2014)

            assertEquals("Test", sheet[SheetText.CharacterName])
            assertEquals("Cleric (Life Domain) 5", sheet[SheetText.ClassAndLevel])
            assertEquals("Dwarf (Hill)", sheet[SheetText.Species])
            assertEquals("Acolyte", sheet[SheetText.Background])
            assertEquals("5d8", sheet[SheetText.HitDiceTotal])
            assertEquals("25 ft.", sheet[SheetText.Speed])
            assertEquals("14", sheet[SheetText.PassivePerception])
            assertEquals("18", sheet[AbilityScore(Ability.Wisdom)])
            assertEquals("+4", sheet[AbilityModifier(Ability.Wisdom)])
            assertEquals("+7", sheet[SavingThrowBonus(Ability.Wisdom)])
            assertTrue(SavingThrowProficiency(Ability.Wisdom) in sheet.values.marks)
            assertFalse(SavingThrowProficiency(Ability.Strength) in sheet.values.marks)
            assertEquals("+7", sheet[SkillBonus(Skill.Medicine)])
            assertTrue(SkillProficiency(Skill.Medicine) in sheet.values.marks)
            assertFalse(SkillProficiency(Skill.Stealth) in sheet.values.marks)
        }

    @Test
    fun otherSpeedsGoUnderTheWalkingSpeedWithTheirCorrections() =
        runTest {
            val swim = SheetNumber(StatKey.SpecialSpeed(SpeedMode.Swim), 40, 30, isOverridden = true, signed = false)
            val model = model("cleric-2014").copy(specialSpeeds = listOf(SheetSpeed(SpeedMode.Swim, swim)))

            SheetLayout.entries.forEach { layout ->
                assertEquals("25 ft.\nSwim 40 ft.", map(model, layout)[SheetText.Speed])
            }
        }

    @Test
    fun a2014CasterFillsItsSpellPage() =
        runTest {
            val sheet = map(model("cleric-2014"), SheetLayout.Sheet2014)

            assertEquals("Cleric", sheet[SheetText.SpellcastingClass])
            assertEquals("Wisdom", sheet[SheetText.SpellcastingAbility])
            assertEquals("15", sheet[SheetText.SpellSaveDc])
            assertEquals("+7", sheet[SheetText.SpellAttackBonus])
            assertEquals(listOf("4", "3", "2", null), (1..4).map { sheet[SpellSlotsTotal(it)] })
            // Domain spells are always prepared.
            assertEquals("Bless", sheet[SpellByLevelName(1, 0)])
            assertTrue(SpellByLevelPrepared(1, 0) in sheet.values.marks)
            assertTrue("Prepared Cleric spells: 9 a day" in sheet.lines(SheetText.AttacksAndSpellcasting))
        }

    @Test
    fun the2014FreeTextListsProficienciesFeaturesAndSenses() =
        runTest {
            val sheet = map(model("cleric-2014"), SheetLayout.Sheet2014)

            val known = sheet.lines(SheetText.OtherProficienciesAndLanguages)
            assertEquals("Armor: Light, Medium, Heavy, Shields", known.first())
            assertEquals(listOf("Armor", "Weapons", "Tools", "Languages"), known.map { it.substringBefore(':') })
            val features = sheet.lines(SheetText.FeaturesAndTraits)
            val limited = features.takeWhile { it != "CLERIC, LIFE DOMAIN" }
            assertEquals("LIMITED USES", limited.first())
            assertTrue(limited.any { it.startsWith("Channel Divinity: 1 per Short Rest [_]") })
            assertTrue(listOf("DWARF (HILL)", "ACOLYTE", "Shelter of the Faithful").all { it in features })
            assertEquals(listOf("SENSES", "Darkvision 60 ft."), features.takeLast(2))
            assertFalse(features.any { it.startsWith("Ability Score Improvement") })
        }

    // Fighter 4, 2024

    @Test
    fun a2024MartialFillsItsWeaponsAndTraining() =
        runTest {
            val sheet = map(model("unfinished"), SheetLayout.Sheet2024)

            assertEquals("Fighter", sheet[SheetText.Class])
            assertEquals("4", sheet[SheetText.Level])
            assertNull(sheet[SheetText.Subclass])
            assertEquals("Greatsword", sheet[AttackCell(0, AttackColumn.Name)])
            assertEquals("2d6+2 slashing", sheet[AttackCell(0, AttackColumn.Damage)])
            assertEquals("Heavy, Two\u2011Handed", sheet[AttackCell(0, AttackColumn.Notes)])
            assertEquals("Simple weapons, Martial weapons", sheet[SheetText.WeaponProficiencies])
            assertTrue(ArmorTraining.entries.all { ArmorTrainingMark(it) in sheet.values.marks })
            assertFalse(SheetMark.ShieldEquipped in sheet.values.marks)
            assertTrue("Chain Mail (worn)" in sheet[SheetText.Equipment].orEmpty())
            val wind = "Second Wind: 3 per Long Rest, 1 back per Short Rest [_][_][_]"
            assertTrue(sheet.lines(SheetText.ClassFeatures).containsAll(listOf("LIMITED USES", wind, "Second Wind")))
            // Nothing about spells.
            val spellFields = listOf(SheetText.SpellcastingAbility, SheetText.SpellSaveDc, SpellSlotsTotal(1))
            assertTrue(spellFields.all { sheet[it] == null })
        }

    @Test
    fun attacksBeyondTheRowsGoOnAsText() =
        runTest {
            val model = model("unfinished")
            val many = model.copy(attacks = List(8) { model.attacks[0].copy(name = "Sword ${it + 1}") })

            val modern = map(many, SheetLayout.Sheet2024)
            assertEquals(2, modern.attacksInText)
            assertEquals(
                listOf(
                    "MORE ATTACKS",
                    "Sword 7: +4, 2d6+2 slashing; Heavy, Two\u2011Handed",
                    "Sword 8: +4, 2d6+2 slashing; Heavy, Two\u2011Handed",
                ),
                modern.lines(SheetText.ClassFeatures).takeLast(3),
            )
            val classic = map(many, SheetLayout.Sheet2014)
            assertEquals(5, classic.attacksInText)
            // The rows have no room for the properties; the attacks without a row are written once, whole.
            assertEquals(
                listOf("Sword 3: Heavy, Two\u2011Handed", "Sword 4: +4, 2d6+2 slashing; Heavy, Two\u2011Handed"),
                classic.lines(SheetText.AttacksAndSpellcasting).subList(2, 4),
            )
        }

    // Inventory and attacks

    private val bag = List(60) { SheetItem(it, "Curious thing ${it + 1}", null, quantity = 1 + it % 3) }

    @Test
    fun aLongInventoryIsWrittenWhole() =
        runTest {
            val model = model("unfinished")
            val full = model.copy(equipment = model.equipment.copy(items = bag))

            SheetLayout.entries.forEach { layout ->
                val sheet = map(full, layout)
                val written = sheet.lines(SheetText.Equipment)
                assertEquals(60, written.size)
                assertEquals(listOf("Curious thing 1", "2× Curious thing 2"), written.take(2))
                val compact =
                    sheet.values.lists
                        .getValue(SheetText.Equipment)
                        .compact
                assertEquals(written.joinToString(), compact)
            }
        }

    @Test
    fun allFiveCoinsHaveTheirBox() =
        runTest {
            val model = model("unfinished")
            val rich = model.copy(equipment = model.equipment.copy(coins = Coins(1, 2, 3, 4, 5)))

            SheetLayout.entries.forEach { layout ->
                val sheet = map(rich, layout)
                val boxes =
                    listOf(
                        SheetText.CopperPieces,
                        SheetText.SilverPieces,
                        SheetText.ElectrumPieces,
                        SheetText.GoldPieces,
                        SheetText.PlatinumPieces,
                    )
                assertEquals(listOf("1", "2", "3", "4", "5"), boxes.map { sheet[it] })
            }
        }

    @Test
    fun attunedItemsFillTheirSlotsAndTheRestIsSaidInTheInventory() =
        runTest {
            val model = model("unfinished")
            val rings =
                List(4) {
                    SheetItem(
                        it,
                        "Ring ${it + 1}",
                        null,
                        1,
                        inUse = true,
                        attuned = true,
                        notes =
                            if (it ==
                                3
                            ) {
                                "Odd"
                            } else {
                                ""
                            },
                    )
                }
            val sword = SheetItem(9, "Sword", null, 1, SheetItemKind.Weapon, inUse = true)
            val attuned = model.copy(equipment = model.equipment.copy(items = rings + sword))

            val modern = map(attuned, SheetLayout.Sheet2024)
            assertEquals(listOf("Ring 1", "Ring 2", "Ring 3"), (0..2).map { modern[AttunedItem(it)] })
            assertTrue((0..2).all { AttunedItemMark(it) in modern.values.marks })
            assertEquals(
                listOf("Ring 1 (worn)", "Ring 2 (worn)", "Ring 3 (worn)", "Ring 4 (worn, attuned) [Odd]", "Sword"),
                modern.lines(SheetText.Equipment),
            )
            val classic = map(attuned, SheetLayout.Sheet2014)
            assertTrue("Ring 1 (worn, attuned)" in classic[SheetText.Equipment].orEmpty())
        }

    @Test
    fun anAttackSaysWhatElseItsHitsDeal() =
        runTest {
            val model = fixture.load(fixture.log("cleric-2014")).model
            val extras =
                listOf(
                    SheetExtra(null, "2d6", listOf("fire")),
                    SheetExtra("Sneak Attack", "3d6", use = ExtraUse.OncePerTurn),
                    SheetExtra("Sharpshooter", "10", use = ExtraUse.Sometimes, attackBonus = -5),
                    SheetExtra("Hex", "1d6", listOf("necrotic"), ExtraUse.WhileActive, fromSpell = true),
                )
            val plain = model.attacks.first().copy(damage = "1d8+3", damageType = "piercing", properties = null)
            val rows =
                listOf(
                    plain.copy(extras = extras, attacksPerAction = 2, twoHandedDamage = null),
                    plain.copy(name = "Glaive", polearmStrike = true, twoHandedDamage = null),
                )
            val sheet = map(model.copy(attacks = rows), SheetLayout.Sheet2024)
            assertEquals("1d8+3 piercing + 2d6 fire", sheet[AttackCell(0, AttackColumn.Damage)])
            assertEquals(
                "2 attacks; +3d6 Sneak Attack (once per turn); +10 Sharpshooter (conditional, −5 to hit)",
                sheet[AttackCell(0, AttackColumn.Notes)],
            )
            assertEquals("Glaive (bonus action)", sheet[AttackCell(1, AttackColumn.Name)])
        }

    @Test
    fun anAttackSaysItsSaveItsBeamsAndItsOtherDamage() =
        runTest {
            val model = model("unfinished")
            val flail = model.attacks.single { it.name == "Flail" }
            val rows =
                listOf(
                    flail.copy(name = "Longsword", properties = "Versatile", twoHandedDamage = "1d10+2"),
                    flail.copy(name = "Dagger", properties = null, offHand = true, thrownDamage = "1d4+4"),
                    flail.copy(name = "Sacred Flame", attackBonus = "13", save = Ability.Dexterity, properties = null),
                    flail.copy(name = "Eldritch Blast", beams = 2, properties = null),
                )

            val sheet = map(model.copy(attacks = rows), SheetLayout.Sheet2024)

            assertEquals("1d10+2 in two hands; Versatile", sheet[AttackCell(0, AttackColumn.Notes)])
            assertEquals("Dagger (off hand)", sheet[AttackCell(1, AttackColumn.Name)])
            assertEquals("1d4+4 thrown", sheet[AttackCell(1, AttackColumn.Notes)])
            assertEquals("DC 13", sheet[AttackCell(2, AttackColumn.AttackBonus)])
            assertEquals("Dex save", sheet[AttackCell(2, AttackColumn.Notes)])
            assertEquals("2 attacks", sheet[AttackCell(3, AttackColumn.Notes)])
        }

    @Test
    fun theNumbersOfFeatSpellsAreInTheNotes() =
        runTest {
            val sheet = map(model("wizard-cleric"), SheetLayout.Sheet2024)

            assertTrue(
                sheet
                    .lines(
                        SheetText.ClassFeatures,
                    ).any { it.startsWith("Magic Initiate; Wizard spells (Intelligence)") },
            )
        }

    // Wizard 5 (Evoker) / Cleric 3 (Life Domain), 2024

    @Test
    fun twoCastingClassesShareTheBoxesInOrder() =
        runTest {
            val sheet = map(model("wizard-cleric"), SheetLayout.Sheet2024)

            assertEquals("Wizard 5 / Cleric 3", sheet[SheetText.Class])
            assertEquals("Evoker / Life Domain", sheet[SheetText.Subclass])
            assertEquals("8", sheet[SheetText.Level])
            assertEquals("5d6+3d8", sheet[SheetText.HitDiceTotal])
            assertEquals("Int (Wizard) / Wis (Cleric)", sheet[SheetText.SpellcastingAbility])
            assertEquals("+4/+2", sheet[SheetText.SpellcastingModifier])
            assertEquals("15/13", sheet[SheetText.SpellSaveDc])
            assertEquals("+7/+5", sheet[SheetText.SpellAttackBonus])
            assertEquals(listOf("4", "3", "3", "2", null), (1..5).map { sheet[SpellSlotsTotal(it)] })
        }

    @Test
    fun theSpellListHoldsCantripsAndPreparedSpellsOnly() =
        runTest {
            val model = model("wizard-cleric")
            val sheet = map(model, SheetLayout.Sheet2024)

            val ready = model.spells.flatMap { it.spells }.filter { it.ready }
            val names = ready.indices.map { sheet[SpellListCell(it, SpellColumn.Name)] }
            assertEquals(ready.map { it.entry.name }, names)
            assertNull(sheet[SpellListCell(ready.size, SpellColumn.Name)])
            assertFalse("Find Familiar" in names)
            val features = sheet.lines(SheetText.ClassFeatures)
            val spellbook = features.drop(features.indexOf("IN THE SPELLBOOK, NOT PREPARED") + 1)
            assertTrue("Find Familiar" in spellbook.single { it.startsWith("Level 1:") })
            assertEquals(0, sheet.spellsInText)

            val detectMagic = names.indexOf("Detect Magic")
            assertEquals(
                listOf("1", "Detect Magic", "Action", "Self", "V, S; 10 min; Wizard"),
                sheet.spell(detectMagic),
            )
            assertTrue(SpellListTag(detectMagic, SpellTag.Concentration) in sheet.values.marks)
            assertTrue(SpellListTag(detectMagic, SpellTag.Ritual) in sheet.values.marks)
            assertFalse(SpellListTag(detectMagic, SpellTag.Material) in sheet.values.marks)
        }

    @Test
    fun anEmptyRowSeparatesTheSpellLevelsWhenThereIsRoom() =
        runTest {
            val model = model("paladin-warlock")
            val sheet = map(model, SheetLayout.Sheet2024)

            val levels = (0 until 30).map { sheet[SpellListCell(it, SpellColumn.Level)] }
            val ready = model.spells.associate { group -> group.level to group.spells.count { it.ready } }
            val expected =
                ready.filterValues { it > 0 }.flatMap { (level, count) -> List(count) { "$level" } + null }
            assertEquals(expected + List(30 - expected.size) { null }, levels)
        }

    @Test
    fun aMulticlassCharacterOnThe2014SheetListsFeaturesPerClass() =
        runTest {
            val sheet = map(model("wizard-cleric"), SheetLayout.Sheet2014)

            assertEquals("Wizard 5 / Cleric 3", sheet[SheetText.ClassAndLevel])
            assertEquals("Wizard / Cleric", sheet[SheetText.SpellcastingClass])
            assertEquals("Int / Wis", sheet[SheetText.SpellcastingAbility])
            val features = sheet.lines(SheetText.FeaturesAndTraits)
            assertTrue("WIZARD, EVOKER" in features && "CLERIC, LIFE DOMAIN" in features)
            assertTrue("Divine Order: Thaumaturge" in features)
            // Ten cantrips, with those of the feat, for eight rows; more level 1 spells than its twelve.
            val cantrips = (0 until 8).mapNotNull { sheet[SpellByLevelName(0, it)] }
            assertTrue("Fire Bolt (Wizard)" in cantrips && "Chill Touch (Magic Initiate; Wizard)" in cantrips)
            assertEquals(5, sheet.spellsInText)
            val rest = features.drop(features.indexOf("MORE SPELLS") + 1)
            assertEquals(listOf("Cantrips", "Level 1"), rest.map { it.substringBefore(':') })
        }

    // Paladin 2 / Warlock 5 (Fiend), 2024, Armor Class corrected to 20

    @Test
    fun correctionsWinOverComputedNumbers() =
        runTest {
            val log =
                fixture.log("paladin-warlock") +
                    Decision.Override(StatKey.HitDice(HitDie.D10), 1) +
                    Decision.Override(StatKey.SkillBonus(Skill.Stealth), -2) +
                    Decision.Override(StatKey.PactSlots, 4)
            val sheet = map(fixture.load(log).model, SheetLayout.Sheet2024)

            assertEquals("20", sheet[SheetText.ArmorClass])
            assertEquals("5d8+1d10", sheet[SheetText.HitDiceTotal])
            assertEquals("−2", sheet[SkillBonus(Skill.Stealth)])
            assertEquals("4", sheet[SpellSlotsTotal(3)])
        }

    @Test
    fun pactSlotsAreWrittenOnTheRowOfTheirLevel() =
        runTest {
            val model = model("paladin-warlock")
            val sheet = map(model, SheetLayout.Sheet2024)

            // Both classes cast with the same numbers.
            assertEquals("Charisma", sheet[SheetText.SpellcastingAbility])
            assertEquals("14", sheet[SheetText.SpellSaveDc])
            assertEquals(listOf("2", null, "2"), (1..3).map { sheet[SpellSlotsTotal(it)] })
            val note = "Pact Magic: 2 of the level 3 slots, back after a Short Rest"
            assertTrue(note in sheet.lines(SheetText.ClassFeatures))

            val pact = checkNotNull(model.pactSlots).copy(level = 1)
            assertEquals("2+2", map(model.copy(pactSlots = pact), SheetLayout.Sheet2024)[SpellSlotsTotal(1)])
        }

    @Test
    fun aSpellReplacedAtALaterLevelIsNotWritten() =
        runTest {
            val swap = "class:warlock|xphb#swap:spells:4"
            val log =
                fixture.log("paladin-warlock") +
                    Decision.MakeChoice(ChoiceId("$swap:out"), listOf("spell:hex|xphb")) +
                    Decision.MakeChoice(ChoiceId("$swap:in"), listOf("spell:sleep|xphb"))
            val model = fixture.load(log).model

            SheetLayout.entries.forEach { layout ->
                val written =
                    map(model, layout)
                        .values
                        .run { texts.values + lists.values.map { it.text } }
                        .joinToString("\n")
                assertFalse("$layout", Regex("\\bHex\\b") in written)
                assertTrue("$layout", Regex("\\bSleep\\b") in written)
            }
        }

    @Test
    fun whatRunsOutHasABoxForEachUse() =
        runTest {
            val fighter = model("unfinished")
            val dice = SheetResource("dice", ResourceKind.Feature, "Superiority Dice", 4, Uses.ALL, "d8")
            val wind = SheetResource("wind", ResourceKind.Feature, "Second Wind", 3, 1)
            val pool = SheetResource("pool", ResourceKind.Feature, "Lay on Hands", 25)
            val features =
                listOf(
                    SheetFeature("Second Wind", null, listOf(1), resources = listOf(wind)),
                    SheetFeature("Combat Superiority", null, listOf(3), resources = listOf(dice)),
                    SheetFeature("Extra Attack", null, listOf(5)),
                )
            val extra = SheetExtra("Superiority Die", "1d8", use = ExtraUse.Limited, resource = dice)
            val sheet =
                fighter.copy(
                    resources = listOf(wind, dice, pool),
                    features =
                        listOf(
                            fighter.features.first { it.source == FeatureSource.Class }.copy(features = features),
                        ),
                    attacks = fighter.attacks.take(1).map { it.copy(extras = listOf(extra)) },
                )

            val expected =
                listOf(
                    "LIMITED USES",
                    "Second Wind: 3 per Long Rest, 1 back per Short Rest [_][_][_]",
                    "Superiority Dice: 4d8 per Short Rest [_][_][_][_]",
                    "Lay on Hands: 25 per Long Rest",
                )
            assertEquals(expected, map(sheet, SheetLayout.Sheet2024).lines(SheetText.ClassFeatures).take(4))
            val classic = map(sheet, SheetLayout.Sheet2014).lines(SheetText.FeaturesAndTraits)
            assertEquals(expected, classic.take(4))
            assertTrue(classic.containsAll(listOf("Second Wind", "Combat Superiority", "Extra Attack")))
            val notes = map(sheet, SheetLayout.Sheet2024)[AttackCell(0, AttackColumn.Notes)].orEmpty()
            assertTrue(notes, "+1d8 Superiority Die (4 per Short Rest)" in notes)
        }

    @Test
    fun picksAreWrittenBesideTheFeatureThatGivesThem() =
        runTest {
            val sheet = map(model("paladin-warlock"), SheetLayout.Sheet2024)

            val features = sheet.lines(SheetText.ClassFeatures)
            assertEquals(1, features.count { it.startsWith("Eldritch Invocations: ") })
            assertTrue("Pact of the Blade" in features.single { it.startsWith("Eldritch Invocations") })
            assertTrue("Defense" in sheet.lines(SheetText.Feats))
            assertTrue(SheetMark.ShieldEquipped in sheet.values.marks)
            assertEquals("Sap; Versatile (1d10)", sheet[AttackCell(0, AttackColumn.Notes)])
            val weapons = sheet.lines(SheetText.WeaponProficiencies)
            assertEquals("Weapon Mastery: Javelin, Longsword", weapons.last())
        }

    // Level 20

    /** A level 20 wizard with [perLevel] prepared spells of each level and as many only in the spellbook. */
    private suspend fun archmage(perLevel: Int): CharacterSheetModel {
        val log = fixture.log("wizard-cleric")
        val levels = List(12) { Decision.GainClassLevel("class:wizard|xphb") }
        val model = fixture.load(log.copy(decisions = log.decisions + levels)).model
        val sample =
            model.spells
                .flatMap { it.spells }
                .first { it.ready && it.sources == listOf("Wizard") }
        val spells =
            (0..9).map { level ->
                val known =
                    List(2 * perLevel) {
                        val name = "Spell $level-${it + 1}"
                        sample.copy(entry = SheetEntry(EntryId("spell:$name|xphb"), name), ready = it < perLevel)
                    }
                SheetSpellLevel(level, known)
            }
        return model.copy(spells = spells)
    }

    @Test
    fun noSpellOfALevel20CharacterIsLost() =
        runTest {
            val model = archmage(perLevel = 8)
            assertEquals(20, model.characterLevel)
            val names = model.spells.flatMap { it.spells }.map { it.entry.name }

            listOf(
                SheetLayout.Sheet2014 to SheetText.FeaturesAndTraits,
                SheetLayout.Sheet2024 to SheetText.ClassFeatures,
            ).forEach { (layout, free) ->
                val sheet = map(model, layout)
                val rows =
                    sheet.values.texts
                        .filterKeys { it is SpellByLevelName || (it as? SpellListCell)?.column == SpellColumn.Name }
                        .values
                        .map { it.removeSuffix(" (Wizard)") }
                val text = sheet.lines(free).joinToString(", ")
                val missing = names.filterNot { it in rows || Regex("${Regex.escape(it)}\\b") in text }
                assertEquals("$layout", emptyList<String>(), missing)
                assertTrue(sheet.spellsInText > 0)
            }
        }

    @Test
    fun the2014RowsGoToSpellsThatCanBeCastFirst() =
        runTest {
            val sheet = map(archmage(perLevel = 6), SheetLayout.Sheet2014)

            // Nine rows for twelve 5th level spells: the six prepared ones and three others.
            val rows = (0 until 9).map { sheet[SpellByLevelName(5, it)].orEmpty().substringBefore(" (") }
            assertEquals((1..9).map { "Spell 5-$it" }, rows)
            assertEquals(6, (0 until 9).count { SpellByLevelPrepared(5, it) in sheet.values.marks })
        }

    @Test
    fun whatChangesInPlayStaysBlank() =
        runTest {
            listOf("cleric-2014", "paladin-warlock").forEach { name ->
                SheetLayout.entries.forEach { layout ->
                    val values = map(model(name), layout).values
                    val play =
                        setOf(
                            SheetText.HitPointsCurrent,
                            SheetText.HitPointsTemporary,
                            SheetText.HitDiceCurrent,
                            SheetText.HitDiceSpent,
                            SheetText.ExperiencePoints,
                        )
                    assertTrue(values.texts.keys.none { it in play || it is SpellSlotsExpended })
                    assertTrue(
                        values.marks.none {
                            it is DeathSaveSuccess || it is DeathSaveFailure || it is SpellSlotExpendedMark ||
                                it == SheetMark.Inspiration
                        },
                    )
                }
            }
        }

    @Test
    fun theWordsOfSpellsAreShortened() {
        assertEquals("Action", SheetAbbreviations.castingTime("1 action"))
        assertEquals("Bonus", SheetAbbreviations.castingTime("Bonus action"))
        assertEquals("Reaction", SheetAbbreviations.castingTime("1 reaction"))
        assertEquals("10 min", SheetAbbreviations.castingTime("10 minutes"))
        assertEquals("Action/8 h", SheetAbbreviations.castingTime("Action (Overgrowth) or 8 hours (Enrichment)"))
        assertEquals("Self (30 ft radius)", SheetAbbreviations.range("Self (30-foot radius)"))
        assertEquals("120 ft", SheetAbbreviations.range("120 feet"))
        assertEquals("1 h", SheetAbbreviations.duration("1 hour"))
        assertNull(SheetAbbreviations.duration("Instantaneous"))
    }
}
