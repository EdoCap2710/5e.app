package io.github.edocap2710.fiveeapp.core.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Skill

/**
 * A level 5 wizard with values for the fields of both sheets (each sheet ignores what it lacks), with accented text
 * in the languages of the app and long text areas to exercise wrapping and flowing.
 */
object SampleCharacter {
    private val scores =
        mapOf(
            Ability.Strength to 8,
            Ability.Dexterity to 14,
            Ability.Constitution to 13,
            Ability.Intelligence to 18,
            Ability.Wisdom to 12,
            Ability.Charisma to 10,
        )
    private const val PROFICIENCY = 3
    private val saves = setOf(Ability.Intelligence, Ability.Wisdom)
    private val skills = setOf(Skill.Arcana, Skill.History, Skill.Investigation, Skill.Insight)

    private fun modifier(ability: Ability) = Math.floorDiv(scores.getValue(ability) - 10, 2)

    private fun signed(value: Int) = if (value >= 0) "+$value" else "$value"

    private val spells =
        listOf(
            0 to listOf("Fire Bolt", "Mage Hand", "Prestidigitation", "Minor Illusion"),
            1 to listOf("Shield", "Magic Missile", "Detect Magic", "Find Familiar", "Identify", "Mage Armor"),
            2 to listOf("Misty Step", "Mirror Image", "Suggestion"),
            3 to listOf("Fireball", "Counterspell"),
        )

    private val features =
        listOf(SheetLine.Heading("WIZARD, EVOKER")) +
            listOf(
                "Arcane Recovery. Once per day when you finish a short rest, you can choose expended spell " +
                    "slots to recover. The spell slots can have a combined level equal to or less than half " +
                    "your wizard level (rounded up).",
                "Évocation savante (Evocation Savant): the gold and time you must spend to copy an " +
                    "evocation spell into your spellbook is halved.",
                "Sculpt Spells: when you cast an evocation spell that affects other creatures that you can " +
                    "see, you can choose a number of them equal to 1 + the spell's level. The chosen creatures " +
                    "automatically succeed on their saving throws against the spell, and they take no damage if" +
                    " they would normally take half damage on a successful save.",
                "Darkvision (Elfo alto): you can see in dim light within 60 feet of you as if it were " +
                    "bright light, and in darkness as if it were dim light.",
                "Fey Ancestry: you have advantage on saving throws against being charmed, and magic can't " +
                    "put you to sleep.",
                "Trance: elves don't need to sleep. Instead, they meditate deeply, remaining semiconscious," +
                    " for 4 hours a day.",
                "Ritual Casting: you can cast a wizard spell as a ritual if that spell has the ritual tag " +
                    "and you have the spell in your spellbook.",
                "Spellcasting Focus: you can use an arcane focus as a spellcasting focus for your wizard " +
                    "spells.",
            ).map { SheetLine.Item(it.substringAfter(": "), it.substringBefore(": ", "").ifEmpty { null }) }

    private val equipment =
        listOf(
            "Quarterstaff",
            "Arcane Focus (crystal)",
            "Scholar's Pack",
            "Spellbook",
            "2× Bottle of Black Ink",
            "Quill",
            "Small Knife",
            "Letter from a dead colleague",
            "Common Clothes",
            "10× Torch",
            "10× Rations",
            "Hempen Rope (50 feet)",
            "3× Potion of Healing",
            "Bedroll",
            "Mess Kit",
            "Waterskin",
            "Tinderbox",
        )

    private val lists: Map<SheetField.Text, SheetList> =
        mapOf(
            SheetText.FeaturesAndTraits to SheetList(features),
            SheetText.ClassFeatures to SheetList(features),
            SheetText.Equipment to SheetList(equipment.map { SheetLine.Item(it) }, equipment.joinToString()),
        )

    val values: SheetValues by lazy {
        val texts =
            buildMap<SheetField.Text, String> {
                put(SheetText.CharacterName, "Élodie Dürrenmatt")
                put(SheetText.PlayerName, "Sample player")
                put(SheetText.ClassAndLevel, "Wizard (Evocation) 5")
                put(SheetText.Class, "Wizard")
                put(SheetText.Subclass, "École d'Évocation")
                put(SheetText.Level, "5")
                put(SheetText.Background, "Sage")
                put(SheetText.Species, "High Elf")
                put(SheetText.Alignment, "Neutral Good")
                put(SheetText.ExperiencePoints, "6500")
                put(SheetText.Size, "Medium")
                put(SheetText.ArmorClass, "12")
                put(SheetText.Initiative, signed(modifier(Ability.Dexterity)))
                put(SheetText.Speed, "30 ft")
                put(SheetText.ProficiencyBonus, signed(PROFICIENCY))
                put(SheetText.PassivePerception, "${10 + modifier(Ability.Wisdom)}")
                put(SheetText.HitPointMaximum, "27")
                put(SheetText.HitPointsCurrent, "27")
                put(SheetText.HitDiceTotal, "5d6")
                put(SheetText.HitDiceCurrent, "5d6")
                put(SheetText.HitDiceSpent, "0")
                put(
                    SheetText.PersonalityTraits,
                    "Parlo sempre a bassa voce e cito libri che nessuno ha letto. Più leggo, più ho " +
                        "domande.",
                )
                put(SheetText.Ideals, "Knowledge. The path to power and self-improvement is through knowledge.")
                put(SheetText.Bonds, "Ich habe eine alte Schuld gegenüber der Bibliothek von Candlekeep.")
                put(SheetText.Flaws, "Me distraigo con facilidad ante cualquier misterio, aunque haya peligro.")
                Ability.entries.forEach { ability ->
                    put(AbilityScore(ability), "${scores.getValue(ability)}")
                    put(AbilityModifier(ability), signed(modifier(ability)))
                    val save = modifier(ability) + if (ability in saves) PROFICIENCY else 0
                    put(SavingThrowBonus(ability), signed(save))
                }
                Skill.entries.forEach { skill ->
                    val bonus = modifier(skill.ability) + if (skill in skills) PROFICIENCY else 0
                    put(SkillBonus(skill), signed(bonus))
                }
                val attacks =
                    listOf(
                        listOf("Quarterstaff", "+2", "1d6 bludgeoning", "Versatile (1d8)"),
                        listOf("Fire Bolt", "+7", "2d10 fire", "120 ft, ignites objects"),
                        listOf("Dagger", "+5", "1d4+2 piercing", "Finesse, light, thrown (20/60)"),
                    )
                attacks.forEachIndexed { row, cells ->
                    AttackColumn.entries.forEachIndexed { index, column -> put(AttackCell(row, column), cells[index]) }
                }
                put(SheetText.AttacksAndSpellcasting, "Spell save DC 15, spell attack +7. Arcane focus: crystal.")
                put(
                    SheetText.OtherProficienciesAndLanguages,
                    "Armor: none. Weapons: daggers, darts, slings, quarterstaffs, light crossbows. " +
                        "Tools: calligrapher's supplies.\nLanguages: Common, Elvish, Draconic, Sylvan.",
                )
                put(SheetText.WeaponProficiencies, "Simple weapons")
                put(SheetText.ToolProficiencies, "Calligrapher's supplies")
                put(SheetText.Languages, "Common, Elvish, Draconic, Sylvan")
                put(SheetText.SpeciesTraits, "Darkvision 60 ft. Fey Ancestry. Trance. Keen Senses.")
                put(SheetText.Feats, "Magic Initiate (Wizard): Find Familiar.")
                put(SheetText.GoldPieces, "15")
                put(SheetText.SilverPieces, "8")
                put(SheetText.CopperPieces, "120")
                put(SheetText.Age, "112")
                put(SheetText.Height, "5'6\"")
                put(SheetText.Weight, "120 lb")
                put(SheetText.Eyes, "Green")
                put(SheetText.Skin, "Pale")
                put(SheetText.Hair, "Silver")
                put(
                    SheetText.Appearance,
                    "Silver hair, green eyes, ink-stained fingers; a long blue robe with too many " +
                        "pockets.",
                )
                put(SheetText.AlliesAndOrganizations, "Candlekeep scholars; the Harpers (unofficially).")
                put(SheetText.FactionName, "Harpers")
                put(
                    SheetText.Backstory,
                    "Cresciuta tra i libri di Candlekeep, Élodie ha lasciato la biblioteca per " +
                        "ritrovare un tomo rubato. Ce qu'elle a trouvé à la place a changé sa vie.",
                )
                put(SheetText.Treasure, "A silver ring with an unknown sigil.")
                put(SheetText.SpellcastingClass, "Wizard")
                put(SheetText.SpellcastingAbility, "Intelligence")
                put(SheetText.SpellcastingModifier, signed(modifier(Ability.Intelligence)))
                put(SheetText.SpellSaveDc, "${8 + PROFICIENCY + modifier(Ability.Intelligence)}")
                put(SheetText.SpellAttackBonus, signed(PROFICIENCY + modifier(Ability.Intelligence)))
                mapOf(1 to 4, 2 to 3, 3 to 2).forEach { (level, slots) -> put(SpellSlotsTotal(level), "$slots") }
                put(SpellSlotsExpended(1), "1")
                put(AttunedItem(0), "Wand of Magic Missiles")
                spells.forEach { (level, names) ->
                    names.forEachIndexed { row, name -> put(SpellByLevelName(level, row), name) }
                }
                spells.flatMap { (level, names) -> names.map { level to it } }.forEachIndexed { row, (level, name) ->
                    put(SpellListCell(row, SpellColumn.Level), if (level == 0) "C" else "$level")
                    put(SpellListCell(row, SpellColumn.Name), name)
                    val reaction = name == "Shield" || name == "Counterspell"
                    put(SpellListCell(row, SpellColumn.CastingTime), if (reaction) "Reaction" else "Action")
                    put(SpellListCell(row, SpellColumn.Range), "60 ft")
                    put(SpellListCell(row, SpellColumn.Notes), "PHB")
                }
            }
        val marks =
            buildSet<SheetField.Mark> {
                add(SheetMark.Inspiration)
                saves.forEach { add(SavingThrowProficiency(it)) }
                skills.forEach { add(SkillProficiency(it)) }
                add(DeathSaveSuccess(0))
                add(DeathSaveFailure(0))
                add(SpellSlotExpendedMark(1, 0))
                add(AttunedItemMark(0))
                (1..2).forEach { row -> add(SpellByLevelPrepared(1, row)) }
                add(SpellByLevelPrepared(2, 0))
                add(SpellListTag(4, SpellTag.Concentration))
                add(SpellListTag(6, SpellTag.Ritual))
                add(SpellListTag(6, SpellTag.Material))
            }
        SheetValues(texts, marks, lists = lists)
    }
}
