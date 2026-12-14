package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Ability.Charisma
import io.github.edocap2710.fiveeapp.core.rules.Ability.Constitution
import io.github.edocap2710.fiveeapp.core.rules.Ability.Dexterity
import io.github.edocap2710.fiveeapp.core.rules.Ability.Intelligence
import io.github.edocap2710.fiveeapp.core.rules.Ability.Strength
import io.github.edocap2710.fiveeapp.core.rules.Ability.Wisdom

/**
 * Rules data transcribed from the Player's Handbooks for the classes, species and items the tests use.
 * Only what the tests need; the real data comes from the pipeline.
 */
object Fixtures {
    val FIGHTER_SKILLS = ChoiceId("fighter:skills")
    val FIGHTING_STYLE = ChoiceId("fighter:fighting-style")
    val ROGUE_SKILLS = ChoiceId("rogue:skills")
    val ROGUE_EXPERTISE = ChoiceId("rogue:expertise")
    val ROGUE_MULTICLASS_SKILL = ChoiceId("rogue:multiclass-skill")
    val HALF_ELF_ABILITIES = ChoiceId("half-elf:abilities")
    val RESILIENT_ABILITY = ChoiceId("feat:resilient#ability")
    val SKILLED_SKILLS = ChoiceId("feat:skilled#skills")

    private val allArmor = setOf(ArmorTraining.Light, ArmorTraining.Medium, ArmorTraining.Heavy, ArmorTraining.Shield)
    private val simpleAndMartial =
        setOf(WeaponProficiency.Category(WeaponCategory.Simple), WeaponProficiency.Category(WeaponCategory.Martial))
    private val asiLevels = setOf(4, 8, 12, 16, 19)

    val fighter =
        ClassDefinition(
            id = "fighter",
            hitDie = HitDie.D10,
            startingGrants =
                Grants(
                    savingThrows = setOf(Strength, Constitution),
                    armor = allArmor,
                    weapons = simpleAndMartial,
                    choices =
                        listOf(
                            ChoiceDefinition(
                                FIGHTER_SKILLS,
                                ChoiceKind.Skill,
                                count = 2,
                                options =
                                    listOf(
                                        Skill.Acrobatics,
                                        Skill.AnimalHandling,
                                        Skill.Athletics,
                                        Skill.History,
                                        Skill.Insight,
                                        Skill.Intimidation,
                                        Skill.Perception,
                                        Skill.Survival,
                                    ).map { it.id },
                            ),
                        ),
                ),
            multiclassRequirement = AbilityRequirement.anyOf(Strength to 13, Dexterity to 13),
            multiclassGrants =
                Grants(
                    armor = setOf(ArmorTraining.Light, ArmorTraining.Medium, ArmorTraining.Shield),
                    weapons = simpleAndMartial,
                ),
            abilityScoreImprovementLevels = asiLevels + setOf(6, 14),
            progression =
                mapOf(
                    1 to
                        Grants(
                            choices =
                                listOf(
                                    ChoiceDefinition(
                                        FIGHTING_STYLE,
                                        ChoiceKind.Feature,
                                        options =
                                            listOf(FeatureIds.FIGHTING_STYLE_ARCHERY, FeatureIds.FIGHTING_STYLE_DEFENSE)
                                                .map { it.value },
                                    ),
                                ),
                        ),
                ),
        )

    val eldritchKnight =
        SubclassDefinition(
            id = "fighter:eldritch-knight",
            classId = "fighter",
            spellcasting = Spellcasting(Intelligence, CasterProgression.Third, firstLevel = 3),
        )

    val champion =
        SubclassDefinition(
            id = "fighter:champion",
            classId = "fighter",
            progression = mapOf(7 to Grants(features = listOf(FeatureIds.FIGHTER_REMARKABLE_ATHLETE))),
        )

    val champion2024 =
        SubclassDefinition(
            id = "fighter:champion",
            classId = "fighter",
            progression = mapOf(3 to Grants(features = listOf(FeatureIds.FIGHTER_REMARKABLE_ATHLETE))),
        )

    val wizard =
        ClassDefinition(
            id = "wizard",
            hitDie = HitDie.D6,
            startingGrants = Grants(savingThrows = setOf(Intelligence, Wisdom)),
            multiclassRequirement = AbilityRequirement.allOf(Intelligence to 13),
            spellcasting = Spellcasting(Intelligence, CasterProgression.Full),
            subclassLevel = 2,
            abilityScoreImprovementLevels = asiLevels,
        )

    /** 2014 paladins cast from level 2, 2024 paladins from level 1. */
    fun paladin(edition: RulesEdition) =
        ClassDefinition(
            id = "paladin",
            hitDie = HitDie.D10,
            startingGrants =
                Grants(
                    savingThrows = setOf(Wisdom, Charisma),
                    armor = allArmor,
                    weapons = simpleAndMartial,
                ),
            multiclassRequirement = AbilityRequirement.allOf(Strength to 13, Charisma to 13),
            multiclassGrants =
                Grants(
                    armor = setOf(ArmorTraining.Light, ArmorTraining.Medium, ArmorTraining.Shield),
                    weapons = simpleAndMartial,
                ),
            spellcasting =
                Spellcasting(
                    Charisma,
                    CasterProgression.Half,
                    firstLevel = if (edition == RulesEdition.Edition2014) 2 else 1,
                ),
            abilityScoreImprovementLevels = asiLevels,
        )

    fun sorcerer(edition: RulesEdition) =
        ClassDefinition(
            id = "sorcerer",
            hitDie = HitDie.D6,
            startingGrants = Grants(savingThrows = setOf(Constitution, Charisma)),
            multiclassRequirement = AbilityRequirement.allOf(Charisma to 13),
            spellcasting = Spellcasting(Charisma, CasterProgression.Full),
            subclassLevel = if (edition == RulesEdition.Edition2014) 1 else 3,
            abilityScoreImprovementLevels = asiLevels,
        )

    fun draconicSorcery(edition: RulesEdition) =
        SubclassDefinition(
            id = "sorcerer:draconic",
            classId = "sorcerer",
            progression =
                mapOf(
                    (if (edition == RulesEdition.Edition2014) 1 else 3) to
                        Grants(features = listOf(FeatureIds.SORCERER_DRACONIC_RESILIENCE)),
                ),
        )

    val warlock =
        ClassDefinition(
            id = "warlock",
            hitDie = HitDie.D8,
            startingGrants =
                Grants(
                    savingThrows = setOf(Wisdom, Charisma),
                    armor = setOf(ArmorTraining.Light),
                    weapons = setOf(WeaponProficiency.Category(WeaponCategory.Simple)),
                ),
            multiclassRequirement = AbilityRequirement.allOf(Charisma to 13),
            multiclassGrants =
                Grants(
                    armor = setOf(ArmorTraining.Light),
                    weapons = setOf(WeaponProficiency.Category(WeaponCategory.Simple)),
                ),
            spellcasting = Spellcasting(Charisma, CasterProgression.Pact),
            subclassLevel = 1,
            abilityScoreImprovementLevels = asiLevels,
        )

    val monk =
        ClassDefinition(
            id = "monk",
            hitDie = HitDie.D8,
            startingGrants =
                Grants(
                    savingThrows = setOf(Strength, Dexterity),
                    weapons =
                        setOf(
                            WeaponProficiency.Category(WeaponCategory.Simple),
                            WeaponProficiency.Specific("shortsword"),
                        ),
                ),
            multiclassRequirement = AbilityRequirement.allOf(Dexterity to 13, Wisdom to 13),
            abilityScoreImprovementLevels = asiLevels,
            progression =
                mapOf(
                    1 to Grants(features = listOf(FeatureIds.MONK_UNARMORED_DEFENSE)),
                    2 to Grants(features = listOf(FeatureIds.MONK_UNARMORED_MOVEMENT)),
                ),
        )

    val barbarian =
        ClassDefinition(
            id = "barbarian",
            hitDie = HitDie.D12,
            startingGrants =
                Grants(
                    savingThrows = setOf(Strength, Constitution),
                    armor = setOf(ArmorTraining.Light, ArmorTraining.Medium, ArmorTraining.Shield),
                    weapons = simpleAndMartial,
                ),
            multiclassRequirement = AbilityRequirement.allOf(Strength to 13),
            multiclassGrants = Grants(armor = setOf(ArmorTraining.Shield), weapons = simpleAndMartial),
            abilityScoreImprovementLevels = asiLevels,
            progression =
                mapOf(
                    1 to Grants(features = listOf(FeatureIds.BARBARIAN_UNARMORED_DEFENSE)),
                    5 to Grants(features = listOf(FeatureIds.BARBARIAN_FAST_MOVEMENT)),
                ),
        )

    val bard =
        ClassDefinition(
            id = "bard",
            hitDie = HitDie.D8,
            startingGrants = Grants(savingThrows = setOf(Dexterity, Charisma), armor = setOf(ArmorTraining.Light)),
            multiclassRequirement = AbilityRequirement.allOf(Charisma to 13),
            spellcasting = Spellcasting(Charisma, CasterProgression.Full),
            abilityScoreImprovementLevels = asiLevels,
            progression = mapOf(2 to Grants(features = listOf(FeatureIds.BARD_JACK_OF_ALL_TRADES))),
        )

    private val rogueSkills =
        listOf(Skill.Acrobatics, Skill.Athletics, Skill.Deception, Skill.Insight, Skill.Stealth, Skill.Perception)
            .map { it.id }

    val rogue =
        ClassDefinition(
            id = "rogue",
            hitDie = HitDie.D8,
            startingGrants =
                Grants(
                    savingThrows = setOf(Dexterity, Intelligence),
                    armor = setOf(ArmorTraining.Light),
                    tools = setOf("thieves-tools"),
                    choices =
                        listOf(
                            ChoiceDefinition(ROGUE_SKILLS, ChoiceKind.Skill, count = 4, options = rogueSkills),
                        ),
                ),
            multiclassRequirement = AbilityRequirement.allOf(Dexterity to 13),
            multiclassGrants =
                Grants(
                    armor = setOf(ArmorTraining.Light),
                    tools = setOf("thieves-tools"),
                    choices = listOf(ChoiceDefinition(ROGUE_MULTICLASS_SKILL, ChoiceKind.Skill, options = rogueSkills)),
                ),
            abilityScoreImprovementLevels = asiLevels + 10,
            progression =
                mapOf(
                    1 to
                        Grants(
                            choices =
                                listOf(
                                    ChoiceDefinition(
                                        ROGUE_EXPERTISE,
                                        ChoiceKind.Expertise,
                                        count = 2,
                                    ),
                                ),
                        ),
                ),
        )

    val artificer =
        ClassDefinition(
            id = "artificer",
            hitDie = HitDie.D8,
            startingGrants = Grants(savingThrows = setOf(Constitution, Intelligence)),
            multiclassRequirement = AbilityRequirement.allOf(Intelligence to 13),
            spellcasting = Spellcasting(Intelligence, CasterProgression.Artificer),
            abilityScoreImprovementLevels = asiLevels,
        )

    val human = SpeciesDefinition(id = "human", grants = Grants(abilityIncreases = Ability.entries.associateWith { 1 }))

    val hillDwarf =
        SpeciesDefinition(
            id = "hill-dwarf",
            speed = 25,
            grants =
                Grants(
                    abilityIncreases = mapOf(Constitution to 2, Wisdom to 1),
                    features = listOf(FeatureIds.SPECIES_DWARVEN_TOUGHNESS, FeatureIds.SPECIES_DWARF_HEAVY_ARMOR_SPEED),
                ),
        )

    val halfElf =
        SpeciesDefinition(
            id = "half-elf",
            grants =
                Grants(
                    abilityIncreases = mapOf(Charisma to 2),
                    choices =
                        listOf(
                            ChoiceDefinition(
                                HALF_ELF_ABILITIES,
                                ChoiceKind.AbilityIncrease,
                                count = 2,
                                options = listOf(Strength, Dexterity, Constitution, Intelligence, Wisdom).map { it.id },
                            ),
                        ),
                ),
        )

    val goliath2024 =
        SpeciesDefinition(
            id = "goliath",
            speed = 35,
            grants = Grants(features = listOf(FeatureIds.SPECIES_POWERFUL_BUILD)),
        )

    /** 2024 species with a size to choose. */
    val human2024 = SpeciesDefinition(id = "human-2024", sizes = setOf(Size.Small, Size.Medium))

    val soldier2024 =
        BackgroundDefinition(
            id = "soldier",
            abilityOptions = setOf(Strength, Dexterity, Constitution),
            grants =
                Grants(
                    skills = setOf(Skill.Athletics, Skill.Intimidation),
                    features = listOf(FeatureId("feat:savage-attacker")),
                ),
        )

    val sage2024 =
        BackgroundDefinition(
            id = "sage",
            abilityOptions = setOf(Constitution, Intelligence, Wisdom),
            grants = Grants(skills = setOf(Skill.Arcana, Skill.History), features = listOf(FeatureIds.FEAT_ALERT)),
        )

    val acolyte2014 =
        BackgroundDefinition(id = "acolyte", grants = Grants(skills = setOf(Skill.Insight, Skill.Religion)))

    val feats =
        listOf(
            FeatDefinition(FeatureIds.FEAT_TOUGH),
            FeatDefinition(FeatureIds.FEAT_ALERT),
            FeatDefinition(FeatureIds.FEAT_MEDIUM_ARMOR_MASTER),
            FeatDefinition(FeatureIds.FEAT_OBSERVANT),
            FeatDefinition(FeatureId("feat:savage-attacker")),
            FeatDefinition(
                FeatureId("feat:resilient"),
                Grants(
                    choices =
                        listOf(
                            ChoiceDefinition(RESILIENT_ABILITY, ChoiceKind.AbilityIncrease),
                            ChoiceDefinition(ChoiceId("feat:resilient#save"), ChoiceKind.SavingThrow),
                        ),
                ),
            ),
            FeatDefinition(
                FeatureId("feat:skilled"),
                Grants(choices = listOf(ChoiceDefinition(SKILLED_SKILLS, ChoiceKind.SkillOrTool, count = 3))),
                repeatable = true,
            ),
        )

    val chainMail = Armor("chain-mail", ArmorCategory.Heavy, 16, strengthRequirement = 13)
    val plate = Armor("plate", ArmorCategory.Heavy, 18, strengthRequirement = 15)
    val leather = Armor("leather", ArmorCategory.Light, 11)
    val halfPlate = Armor("half-plate", ArmorCategory.Medium, 15)
    val shield = Shield("shield")
    val longsword = Weapon("longsword", WeaponCategory.Martial, ranged = false, damage = "1d8")
    val rapier =
        Weapon(
            "rapier",
            WeaponCategory.Martial,
            ranged = false,
            damage = "1d8",
            properties = setOf(WeaponProperty.Finesse),
        )
    val longbow = Weapon("longbow", WeaponCategory.Martial, ranged = true, damage = "1d8", magicBonus = 1)

    fun catalog(edition: RulesEdition) =
        RulesCatalog(
            classes =
                listOf(
                    fighter,
                    wizard,
                    paladin(edition),
                    sorcerer(edition),
                    warlock,
                    monk,
                    barbarian,
                    bard,
                    rogue,
                    artificer,
                ),
            subclasses =
                listOf(
                    eldritchKnight,
                    if (edition == RulesEdition.Edition2014) champion else champion2024,
                    draconicSorcery(edition),
                ),
            species = listOf(human, hillDwarf, halfElf, goliath2024, human2024),
            backgrounds = listOf(soldier2024, sage2024, acolyte2014),
            feats = feats,
            armor = listOf(chainMail, plate, leather, halfPlate),
            shields = listOf(shield),
            weapons = listOf(longsword, rapier, longbow),
        )

    fun engine(edition: RulesEdition) = RulesEngine(catalog(edition))

    /** Str, Dex, Con, Int, Wis, Cha set by hand. */
    fun scores(vararg values: Int) = Decision.SetAbilityScores(AbilityScoreMethod.Manual, AbilityScores.of(*values))

    fun levels(
        classId: String,
        count: Int,
    ): List<Decision> = List(count) { Decision.GainClassLevel(classId) }

    fun log(
        edition: RulesEdition,
        vararg decisions: Decision,
    ) = CharacterLog(edition, decisions.toList())

    fun log(
        edition: RulesEdition,
        decisions: List<Decision>,
    ) = CharacterLog(edition, decisions)
}
