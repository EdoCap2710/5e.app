package io.github.edocap2710.fiveeapp.core.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Skill

/**
 * The 2014 fillable sheet (`5E_CharacterSheet_Fillable.pdf`, 3 pages, 334 fields with readable names).
 *
 * Several names end in spaces ("Race ", "DEXmod "): they are the real field names, keep them verbatim.
 */
internal object Sheet2014 {
    private const val CHECKED = "Yes"
    private const val BIG_NUMBER = 16f
    private const val NUMBER = 12f

    /** Fits the lowest rows, so every level is written in the same size. */
    private const val SPELL_NAME = 8f

    private fun box(
        field: String,
        maxFontSize: Float? = null,
    ) = listOf(TextTarget.Box(field, maxFontSize = maxFontSize))

    private fun check(field: String) = MarkTarget.CheckBox(field, CHECKED)

    private val abilityFields =
        mapOf(
            Ability.Strength to Triple("STR", "STRmod", "ST Strength"),
            Ability.Dexterity to Triple("DEX", "DEXmod ", "ST Dexterity"),
            Ability.Constitution to Triple("CON", "CONmod", "ST Constitution"),
            Ability.Intelligence to Triple("INT", "INTmod", "ST Intelligence"),
            Ability.Wisdom to Triple("WIS", "WISmod", "ST Wisdom"),
            Ability.Charisma to Triple("CHA", "CHamod", "ST Charisma"),
        )

    /** Saving throw proficiency check boxes, top to bottom. */
    private val saveChecks = listOf(11, 18, 19, 20, 21, 22)

    /** Skill bonus fields in [Skill] order; their check boxes are "Check Box 23" to "Check Box 40", same order. */
    private val skillFields =
        listOf(
            "Acrobatics",
            "Animal",
            "Arcana",
            "Athletics",
            "Deception ",
            "History ",
            "Insight",
            "Intimidation",
            "Investigation ",
            "Medicine",
            "Nature",
            "Perception ",
            "Performance",
            "Persuasion",
            "Religion",
            "SleightofHand",
            "Stealth ",
            "Survival",
        )

    private val attackRows =
        listOf(
            listOf("Wpn Name", "Wpn1 AtkBonus", "Wpn1 Damage"),
            listOf("Wpn Name 2", "Wpn2 AtkBonus ", "Wpn2 Damage "),
            listOf("Wpn Name 3", "Wpn3 AtkBonus  ", "Wpn3 Damage "),
        )

    /**
     * Spell rows per level (index 0 = cantrips), top to bottom: the "Spells" field number and, for levels 1-9, the
     * number of its prepared check box. The numbering follows the PDF's authoring order, not the layout.
     */
    private val spellRows: List<List<Pair<String, Int?>>> =
        listOf(
            listOf(1014, 1016, 1017, 1018, 1019, 1020, 1021, 1022).map { "$it" to null },
            rows(
                listOf(1015, 1023, 1024, 1025, 1026, 1027, 1028, 1029, 1030, 1031, 1032, 1033),
                listOf(251, 309) + (3010..3019),
            ),
            rows(listOf(1046) + (1034..1045), listOf(313, 310) + (3020..3030)),
            rows(listOf(1048, 1047) + (1049..1059), listOf(315, 314) + (3031..3041)),
            rows(listOf(1061, 1060) + (1062..1072), listOf(317, 316) + (3042..3052)),
            rows(listOf(1074, 1073) + (1075..1081), listOf(319, 318) + (3053..3059)),
            rows(listOf(1083, 1082) + (1084..1090), listOf(321, 320) + (3060..3066)),
            rows(listOf(1092, 1091) + (1093..1099), listOf(323, 322) + (3067..3073)),
            rows(listOf(10101, 10100) + (10102..10106), listOf(325, 324) + (3074..3078)),
            rows(listOf(10108, 10107, 10109, 101010, 101011, 101012, 101013), listOf(327, 326) + (3079..3083)),
        )

    private fun rows(
        spells: List<Int>,
        checks: List<Int>,
    ): List<Pair<String, Int?>> {
        check(spells.size == checks.size) { "spell rows and prepared boxes differ: $spells / $checks" }
        return spells.zip(checks) { spell, box -> "$spell" to box }
    }

    val template: SheetTemplate by lazy {
        SheetTemplate(SheetLayout.Sheet2014, texts(), marks(), ignored, pictures)
    }

    private val pictures: Map<SheetField.Picture, String> = mapOf(SheetPicture.Portrait to "CHARACTER IMAGE")

    private val ignored = mapOf("Faction Symbol Image" to "image button: the app has no pictures of factions")

    private fun texts(): Map<SheetField.Text, List<TextTarget>> =
        buildMap {
            put(SheetText.CharacterName, box("CharacterName") + box("CharacterName 2"))
            put(SheetText.ClassAndLevel, box("ClassLevel"))
            put(SheetText.Background, box("Background"))
            put(SheetText.PlayerName, box("PlayerName"))
            put(SheetText.Species, box("Race "))
            put(SheetText.Alignment, box("Alignment"))
            put(SheetText.ExperiencePoints, box("XP"))
            put(SheetText.ProficiencyBonus, box("ProfBonus", NUMBER))
            put(SheetText.ArmorClass, box("AC", BIG_NUMBER))
            put(SheetText.Initiative, box("Initiative", BIG_NUMBER))
            put(SheetText.Speed, listOf(TextTarget.Box("Speed", maxFontSize = BIG_NUMBER, stacked = true)))
            put(SheetText.HitPointMaximum, box("HPMax"))
            put(SheetText.HitPointsCurrent, box("HPCurrent", BIG_NUMBER))
            put(SheetText.HitPointsTemporary, box("HPTemp", BIG_NUMBER))
            put(SheetText.HitDiceTotal, box("HDTotal"))
            put(SheetText.HitDiceCurrent, box("HD", NUMBER))
            put(SheetText.PersonalityTraits, box("PersonalityTraits "))
            put(SheetText.Ideals, box("Ideals"))
            put(SheetText.Bonds, box("Bonds"))
            put(SheetText.Flaws, box("Flaws"))
            abilityFields.forEach { (ability, fields) ->
                put(AbilityScore(ability), box(fields.first, BIG_NUMBER))
                put(AbilityModifier(ability), box(fields.second, NUMBER))
                put(SavingThrowBonus(ability), box(fields.third))
            }
            Skill.entries.forEach { skill -> put(SkillBonus(skill), box(skillFields[skill.ordinal])) }
            attackRows.forEachIndexed { row, fields ->
                put(AttackCell(row, AttackColumn.Name), box(fields[0]))
                put(AttackCell(row, AttackColumn.AttackBonus), box(fields[1]))
                put(AttackCell(row, AttackColumn.Damage), box(fields[2]))
            }
            put(SheetText.AttacksAndSpellcasting, box("AttacksSpellcasting"))
            put(SheetText.PassivePerception, box("Passive", NUMBER))
            put(SheetText.CopperPieces, box("CP"))
            put(SheetText.SilverPieces, box("SP"))
            put(SheetText.ElectrumPieces, box("EP"))
            put(SheetText.GoldPieces, box("GP"))
            put(SheetText.PlatinumPieces, box("PP"))
            put(SheetText.OtherProficienciesAndLanguages, box("ProficienciesLang"))
            put(SheetText.Equipment, box("Equipment"))
            put(SheetText.FeaturesAndTraits, listOf(TextTarget.Flow(listOf("Features and Traits", "Feat+Traits"))))
            put(SheetText.Age, box("Age"))
            put(SheetText.Height, box("Height"))
            put(SheetText.Weight, box("Weight"))
            put(SheetText.Eyes, box("Eyes"))
            put(SheetText.Skin, box("Skin"))
            put(SheetText.Hair, box("Hair"))
            put(SheetText.AlliesAndOrganizations, box("Allies"))
            put(SheetText.FactionName, box("FactionName"))
            put(SheetText.Backstory, box("Backstory"))
            put(SheetText.Treasure, box("Treasure"))
            put(SheetText.SpellcastingClass, box("Spellcasting Class 2"))
            put(SheetText.SpellcastingAbility, box("SpellcastingAbility 2"))
            put(SheetText.SpellSaveDc, box("SpellSaveDC  2"))
            put(SheetText.SpellAttackBonus, box("SpellAtkBonus 2"))
            for (level in 1..9) {
                put(SpellSlotsTotal(level), box("SlotsTotal ${18 + level}"))
                put(SpellSlotsExpended(level), box("SlotsRemaining ${18 + level}"))
            }
            spellRows.forEachIndexed { level, rows ->
                rows.forEachIndexed {
                    row,
                    (spell, _),
                    ->
                    put(SpellByLevelName(level, row), box("Spells $spell", SPELL_NAME))
                }
            }
        }

    private fun marks(): Map<SheetField.Mark, MarkTarget> =
        buildMap {
            put(SheetMark.Inspiration, MarkTarget.TextMark("Inspiration"))
            Ability.entries.forEach { ability ->
                put(SavingThrowProficiency(ability), check("Check Box ${saveChecks[ability.ordinal]}"))
            }
            Skill.entries.forEach { skill -> put(SkillProficiency(skill), check("Check Box ${23 + skill.ordinal}")) }
            for (index in 0..2) {
                put(DeathSaveSuccess(index), check("Check Box ${12 + index}"))
                put(DeathSaveFailure(index), check("Check Box ${15 + index}"))
            }
            spellRows.forEachIndexed { level, rows ->
                rows.forEachIndexed { row, (_, box) ->
                    if (box != null) put(SpellByLevelPrepared(level, row), check("Check Box $box"))
                }
            }
        }
}
