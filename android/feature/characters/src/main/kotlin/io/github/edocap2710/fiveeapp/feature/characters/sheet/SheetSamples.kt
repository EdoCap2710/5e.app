package io.github.edocap2710.fiveeapp.feature.characters.sheet

import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.FeatureSource
import io.github.edocap2710.fiveeapp.core.data.sheet.ResourceKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAbility
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetCasting
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetCheck
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetClass
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetEntry
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetEquipment
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeature
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeatureGroup
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetHitDice
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItem
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItemKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetPassive
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetProficiencies
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetResource
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSense
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSkill
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSlots
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpeed
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpell
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpellLevel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetTool
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetWeaponTraining
import io.github.edocap2710.fiveeapp.core.data.sheet.signed
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.abilityModifier

/** A sheet for previews: a wizard who is also a cleric, with two numbers corrected by hand. */
internal object SheetSamples {
    private const val PROFICIENCY = 3
    private val wizard = entry("class:wizard|xphb", "Wizard")
    private val cleric = entry("class:cleric|xphb", "Cleric")
    private val scores = listOf(8, 12, 14, 18, 15, 10)

    private fun entry(
        id: String,
        name: String,
    ) = SheetEntry(EntryId(id), name)

    private fun number(
        key: StatKey,
        computed: Int,
        signed: Boolean = false,
        override: Int? = null,
    ) = SheetNumber(key, override ?: computed, computed, override != null, signed)

    private fun modifier(ability: Ability): Int = abilityModifier(scores[ability.ordinal])

    private fun check(
        key: StatKey,
        ability: Ability,
        level: ProficiencyLevel,
    ) = SheetCheck(number(key, modifier(ability) + level.bonus(PROFICIENCY), signed = true), level)

    private fun skillLevel(skill: Skill): ProficiencyLevel =
        when (skill) {
            Skill.Arcana -> ProficiencyLevel.Expertise
            Skill.History, Skill.Insight, Skill.Perception -> ProficiencyLevel.Proficient
            else -> ProficiencyLevel.None
        }

    private fun spell(
        name: String,
        source: SheetEntry,
        ready: Boolean = true,
        concentration: Boolean = false,
        ritual: Boolean = false,
    ) = SheetSpell(
        entry = entry("spell:${name.lowercase()}|xphb", name),
        sources = listOf(source.name),
        ready = ready,
        castingTime = "Action",
        range = "60 feet",
        components = "V, S",
        duration = "1 minute",
        concentration = concentration,
        ritual = ritual,
        material = false,
    )

    private fun casting(
        source: SheetEntry,
        ability: Ability,
    ): SheetCasting {
        val attack = modifier(ability) + PROFICIENCY
        return SheetCasting(
            source = source,
            ability = ability,
            modifier = signed(modifier(ability)),
            saveDc = number(StatKey.SpellSaveDc(source.id.value), attack + 8),
            attackBonus = number(StatKey.SpellAttackBonus(source.id.value), attack, signed = true),
            preparedDaily = null,
        )
    }

    val wizardCleric: CharacterSheetModel =
        CharacterSheetModel(
            name = "Mirela Quill",
            edition = RulesEdition.Edition2024,
            characterLevel = 8,
            classes =
                listOf(
                    SheetClass(wizard, 5, entry("subclass:evoker|wizard|xphb|xphb", "Evoker")),
                    SheetClass(cleric, 3, entry("subclass:life|cleric|xphb|xphb", "Life Domain")),
                ),
            species = entry("race:human|xphb", "Human"),
            background = entry("background:sage|xphb", "Sage"),
            size = Size.Medium,
            armorClass = number(StatKey.ArmorClass, 11, override = 14),
            hitPoints = number(StatKey.MaxHitPoints, 53),
            resources =
                listOf(
                    SheetResource(
                        "cleric/channel divinity",
                        ResourceKind.Feature,
                        "Channel Divinity",
                        2,
                        1,
                        entryId = EntryId("classfeature:channel divinity|cleric|xphb|2"),
                    ),
                    SheetResource("wizard/arcane recovery", ResourceKind.Feature, "Arcane Recovery", 1),
                    SheetResource(
                        "feats/battle medic",
                        ResourceKind.Feature,
                        "Superiority Dice (Martial Adept)",
                        1,
                        Int.MAX_VALUE,
                        die = "d6",
                    ),
                    SheetResource("slots:1", ResourceKind.SpellSlots, "", 4, slotLevel = 1),
                    SheetResource("slots:2", ResourceKind.SpellSlots, "", 3, slotLevel = 2),
                    SheetResource("hitDice:d6", ResourceKind.HitDice, "d6", 5, die = "d6"),
                    SheetResource("hitDice:d8", ResourceKind.HitDice, "d8", 3, die = "d8"),
                ),
            hitDice =
                listOf(
                    SheetHitDice(HitDie.D6, number(StatKey.HitDice(HitDie.D6), 5)),
                    SheetHitDice(HitDie.D8, number(StatKey.HitDice(HitDie.D8), 3)),
                ),
            initiative = number(StatKey.Initiative, 1, signed = true),
            speed = number(StatKey.Speed, 30),
            specialSpeeds = listOf(SheetSpeed(SpeedMode.Climb, number(StatKey.SpecialSpeed(SpeedMode.Climb), 30))),
            proficiencyBonus = number(StatKey.ProficiencyBonus, PROFICIENCY, signed = true),
            abilities =
                Ability.entries.map { ability ->
                    val saves = setOf(Ability.Intelligence, Ability.Wisdom)
                    val level = if (ability in saves) ProficiencyLevel.Proficient else ProficiencyLevel.None
                    SheetAbility(
                        ability = ability,
                        score = number(StatKey.AbilityScore(ability), scores[ability.ordinal]),
                        modifier = signed(modifier(ability)),
                        save = check(StatKey.SavingThrow(ability), ability, level),
                    )
                },
            skills =
                Skill.entries.map {
                    SheetSkill(it, check(StatKey.SkillBonus(it), it.ability, skillLevel(it)))
                },
            passives =
                listOf(Skill.Perception, Skill.Investigation, Skill.Insight).mapIndexed { index, skill ->
                    SheetPassive(skill, number(StatKey.Passive(skill), 15 - index))
                },
            senses = listOf(SheetSense("darkvision", 60)),
            attacks =
                listOf(
                    SheetAttack(
                        key = "item:dagger|xphb",
                        name = "Dagger",
                        entryId = EntryId("item:dagger|xphb"),
                        ability = Ability.Dexterity,
                        proficient = true,
                        attackBonus = "+4",
                        damage = "1d4+1",
                        damageType = "piercing",
                        properties = "Finesse, Light, Thrown (20/60 ft.)",
                        mastery = "Nick",
                        attacksPerAction = 2,
                        extras =
                            listOf(
                                SheetExtra(null, "2d6", listOf("fire"), ExtraUse.WhileActive),
                                SheetExtra("Sneak Attack", "3d6", use = ExtraUse.OncePerTurn),
                            ),
                    ),
                ),
            proficiencies =
                SheetProficiencies(
                    armor = listOf(ArmorTraining.Light, ArmorTraining.Medium, ArmorTraining.Shield),
                    weapons = listOf(SheetWeaponTraining.Category(WeaponCategory.Simple)),
                    masteries = emptyList(),
                    tools =
                        listOf(
                            SheetTool(entry("item:calligrapher's supplies|xphb", "Calligrapher's Supplies"), false),
                        ),
                    languages =
                        listOf(
                            entry("language:common|xphb", "Common"),
                            entry("language:elvish|xphb", "Elvish"),
                        ),
                ),
            casting = listOf(casting(wizard, Ability.Intelligence), casting(cleric, Ability.Wisdom)),
            spellSlots =
                listOf(4, 3, 3, 2).mapIndexed { index, slots ->
                    SheetSlots(index + 1, number(StatKey.SpellSlots(index + 1), slots))
                },
            pactSlots = null,
            spells =
                listOf(
                    SheetSpellLevel(
                        0,
                        listOf(spell("Fire Bolt", wizard), spell("Guidance", cleric, concentration = true)),
                    ),
                    SheetSpellLevel(
                        1,
                        listOf(
                            spell("Bless", cleric, concentration = true),
                            spell("Detect Magic", wizard, ritual = true, concentration = true),
                            spell("Identify", wizard, ready = false, ritual = true),
                        ),
                    ),
                ),
            features =
                listOf(
                    SheetFeatureGroup(
                        FeatureSource.Class,
                        wizard,
                        listOf(
                            SheetFeature("Arcane Recovery", EntryId("classfeature:arcane recovery"), listOf(1)),
                            SheetFeature("Evoker", EntryId("subclassfeature:evoker"), listOf(3)),
                        ),
                    ),
                    SheetFeatureGroup(
                        FeatureSource.Class,
                        cleric,
                        listOf(
                            SheetFeature(
                                "Divine Order",
                                EntryId("classfeature:divine order"),
                                listOf(1),
                                detail = "Thaumaturge",
                            ),
                        ),
                    ),
                    SheetFeatureGroup(
                        FeatureSource.Feats,
                        null,
                        listOf(SheetFeature("Alert", EntryId("feat:alert|xphb"))),
                    ),
                ),
            equipment =
                SheetEquipment(
                    items =
                        listOf(
                            SheetItem(1, "Shield", EntryId("item:shield|xphb"), 1, SheetItemKind.Shield, inUse = true),
                            SheetItem(
                                2,
                                "Dagger",
                                EntryId("item:dagger|xphb"),
                                2,
                                SheetItemKind.Weapon,
                                oneHanded = true,
                            ),
                            SheetItem(3, "Spellbook", null, 1, notes = "Bound in blue leather"),
                        ),
                    coins = Coins(gold = 13, silver = 4),
                    carryingCapacity = number(StatKey.CarryingCapacity, 120),
                    dragLiftPush = number(StatKey.DragLiftPush, 240),
                ),
        )
}
