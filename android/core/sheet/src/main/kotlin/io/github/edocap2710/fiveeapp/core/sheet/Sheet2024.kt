package io.github.edocap2710.fiveeapp.core.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.Skill

/**
 * The official fillable 2024 sheet (`character-sheet.pdf`, linked by the D&D Beyond Basic Rules; 2 pages of
 * 612 x 792 pt, 411 fields).
 *
 * Its fields are numbered (`Text19`, `Check Box4`) in no useful order; what each one is was identified by page and
 * rectangle on rendered pages.
 */
internal object Sheet2024 {
    private const val BIG_NUMBER = 18f
    private const val NUMBER = 12f

    /** Small enough for most cells of the spell list, so its rows look alike. */
    private const val SPELL_CELL = 8f
    private const val ATTACK_ROWS = 6
    private const val SPELL_ROWS = 30
    private const val ATTUNEMENT_SLOTS = 3

    private fun box(
        field: String,
        align: TextAlign? = null,
        maxFontSize: Float? = null,
    ) = listOf(TextTarget.Box(field, align, maxFontSize))

    private fun text(
        id: Int,
        maxFontSize: Float? = null,
    ) = box("Text$id", maxFontSize = maxFontSize)

    private fun number(
        id: Int,
        maxFontSize: Float = NUMBER,
    ) = box("Text$id", TextAlign.Center, maxFontSize)

    private fun check(id: String) = MarkTarget.CheckBox("Check Box$id", "Yes")

    private fun check(id: Int) = check("$id")

    /** Modifier, score, saving throw bonus and saving throw proficiency box of an ability. */
    private class AbilityIds(
        val modifier: Int,
        val score: Int,
        val save: Int,
        val saveBox: Int,
    )

    private val abilityFields =
        mapOf(
            Ability.Strength to AbilityIds(21, 64, 91, 37),
            Ability.Dexterity to AbilityIds(22, 66, 87, 33),
            Ability.Constitution to AbilityIds(24, 67, 86, 32),
            Ability.Intelligence to AbilityIds(20, 63, 69, 4),
            Ability.Wisdom to AbilityIds(23, 65, 75, 21),
            Ability.Charisma to AbilityIds(25, 68, 81, 26),
        )

    /** Skill -> (proficiency box, bonus). */
    private val skillFields =
        mapOf(
            Skill.Athletics to (38 to 92),
            Skill.Acrobatics to (34 to 88),
            Skill.SleightOfHand to (35 to 89),
            Skill.Stealth to (36 to 90),
            Skill.Arcana to (16 to 70),
            Skill.History to (17 to 71),
            Skill.Investigation to (19 to 72),
            Skill.Nature to (20 to 73),
            Skill.Religion to (18 to 74),
            Skill.AnimalHandling to (22 to 76),
            Skill.Insight to (23 to 77),
            Skill.Medicine to (25 to 78),
            Skill.Perception to (31 to 79),
            Skill.Survival to (24 to 80),
            Skill.Deception to (27 to 82),
            Skill.Intimidation to (28 to 83),
            Skill.Performance to (30 to 84),
            Skill.Persuasion to (29 to 85),
        )

    private val armorBoxes =
        mapOf(
            ArmorTraining.Light to 13,
            ArmorTraining.Medium to 14,
            ArmorTraining.Heavy to 15,
            ArmorTraining.Shield to 12,
        )

    /** The "Total" field of the spell slots of levels 1 to 9. */
    private val slotTotals = listOf(112, 113, 114, 117, 116, 115, 118, 119, 120)

    /** Expended-slot check boxes per spell level. */
    private val slotMarks =
        mapOf(
            1 to (227..230),
            2 to (231..233),
            3 to (234..236),
            4 to (237..239),
            5 to (240..242),
            6 to (243..244),
            7 to (245..246),
            8 to (247..247),
            9 to (248..248),
        )

    /** The "Notes" field of each row of the spell list; the other columns are numbered by row. */
    private val spellNotes = listOf(108) + (208..225) + (227..230) + 244 + (231..236)

    /** Spell list row -> (concentration, ritual, material) boxes, numbered in three blocks of rows. */
    private fun spellTagBoxes(row: Int): List<String> =
        when {
            row < 7 -> listOf("252.$row", "253.$row", "254.0.$row")
            row < 20 -> (row - 7).let { listOf("255.$it", "256.$it", "257.$it") }
            else -> (row - 20).let { listOf("258.$it", "259.$it", "260.$it") }
        }

    val template: SheetTemplate by lazy { SheetTemplate(SheetLayout.Sheet2024, texts(), marks(), emptyMap()) }

    private fun texts(): Map<SheetField.Text, List<TextTarget>> =
        buildMap {
            put(SheetText.CharacterName, text(1))
            put(SheetText.Background, text(6))
            put(SheetText.Class, text(7))
            put(SheetText.Species, text(8))
            put(SheetText.Subclass, text(9))
            put(SheetText.Level, number(11, BIG_NUMBER))
            put(SheetText.ExperiencePoints, number(12))
            put(SheetText.ArmorClass, number(13, BIG_NUMBER))
            put(SheetText.HitPointsCurrent, number(14, BIG_NUMBER))
            put(SheetText.HitPointsTemporary, number(15))
            put(SheetText.HitPointMaximum, number(16))
            put(SheetText.HitDiceTotal, number(17))
            put(SheetText.HitDiceSpent, number(18))
            put(SheetText.ProficiencyBonus, number(19, BIG_NUMBER))
            put(SheetText.Initiative, number(26, BIG_NUMBER))
            put(SheetText.Speed, listOf(TextTarget.Box("Text27", TextAlign.Center, BIG_NUMBER, stacked = true)))
            put(SheetText.Size, number(28, BIG_NUMBER))
            put(SheetText.PassivePerception, number(29, BIG_NUMBER))
            abilityFields.forEach { (ability, ids) ->
                put(AbilityModifier(ability), number(ids.modifier, BIG_NUMBER))
                put(AbilityScore(ability), number(ids.score))
                put(SavingThrowBonus(ability), number(ids.save))
            }
            skillFields.forEach { (skill, ids) -> put(SkillBonus(skill), number(ids.second)) }
            put(SheetText.WeaponProficiencies, text(59))
            put(SheetText.ToolProficiencies, text(60))
            for (row in 0 until ATTACK_ROWS) {
                val first = 30 + AttackColumn.entries.size * row
                put(AttackCell(row, AttackColumn.Name), text(first))
                put(AttackCell(row, AttackColumn.AttackBonus), number(first + 1))
                put(AttackCell(row, AttackColumn.Damage), text(first + 2))
                put(AttackCell(row, AttackColumn.Notes), text(first + 3))
            }
            put(SheetText.ClassFeatures, listOf(TextTarget.Flow(listOf("Text54", "Text55"))))
            put(SheetText.SpeciesTraits, text(57))
            put(SheetText.Feats, text(58))
            put(SheetText.SpellcastingAbility, text(111))
            put(SheetText.SpellcastingModifier, number(93, BIG_NUMBER))
            put(SheetText.SpellSaveDc, number(94, BIG_NUMBER))
            put(SheetText.SpellAttackBonus, number(95, BIG_NUMBER))
            slotTotals.forEachIndexed { index, id -> put(SpellSlotsTotal(index + 1), number(id)) }
            for (row in 0 until SPELL_ROWS) {
                put(SpellListCell(row, SpellColumn.Level), box("Text105.$row", TextAlign.Center, SPELL_CELL))
                put(SpellListCell(row, SpellColumn.Name), box("Text106.$row", maxFontSize = SPELL_CELL))
                put(SpellListCell(row, SpellColumn.CastingTime), box("Text107.$row", maxFontSize = SPELL_CELL))
                put(SpellListCell(row, SpellColumn.Range), box("Text109.$row", maxFontSize = SPELL_CELL))
                put(SpellListCell(row, SpellColumn.Notes), text(spellNotes[row], SPELL_CELL))
            }
            put(SheetText.Appearance, text(96))
            put(SheetText.Backstory, text(97))
            put(SheetText.Alignment, text(100))
            put(SheetText.Languages, text(98))
            put(SheetText.Equipment, text(99))
            for (slot in 0 until ATTUNEMENT_SLOTS) put(AttunedItem(slot), text(101 + slot))
            put(SheetText.CopperPieces, number(226))
            put(SheetText.SilverPieces, number(267))
            put(SheetText.ElectrumPieces, number(268))
            put(SheetText.GoldPieces, number(269))
            put(SheetText.PlatinumPieces, number(270))
        }

    private fun marks(): Map<SheetField.Mark, MarkTarget> =
        buildMap {
            put(SheetMark.ShieldEquipped, check(3))
            put(SheetMark.Inspiration, check(11))
            for (index in 0..2) {
                put(DeathSaveSuccess(index), check(5 + index))
                put(DeathSaveFailure(index), check(8 + index))
            }
            abilityFields.forEach { (ability, ids) -> put(SavingThrowProficiency(ability), check(ids.saveBox)) }
            skillFields.forEach { (skill, ids) -> put(SkillProficiency(skill), check(ids.first)) }
            armorBoxes.forEach { (training, id) -> put(ArmorTrainingMark(training), check(id)) }
            slotMarks.forEach { (level, ids) ->
                ids.forEachIndexed { index, id -> put(SpellSlotExpendedMark(level, index), check(id)) }
            }
            for (row in 0 until SPELL_ROWS) {
                spellTagBoxes(row).forEachIndexed { index, id ->
                    put(SpellListTag(row, SpellTag.entries[index]), check(id))
                }
            }
            for (slot in 0 until ATTUNEMENT_SLOTS) put(AttunedItemMark(slot), check(249 + slot))
        }
}
