package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.Pool
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty

/** Proficiencies and picks that a class or subclass feature, or a feat, gives only in prose (contract §11.10). */
internal data class FeatureGrant(
    val saves: Set<Ability> = emptySet(),
    val armor: Set<ArmorTraining> = emptySet(),
    val weapons: Set<WeaponProficiency> = emptySet(),
    val skills: Set<Skill> = emptySet(),
    /** Expertise in skills the character has or gets with this grant. */
    val expertise: Set<Skill> = emptySet(),
    /** Names of the tools and languages given, looked up in the core book of the feature's class. */
    val tools: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    /** Skills to pick among [skillOptions]. */
    val skillCount: Int = 0,
    val skillOptions: List<Skill> = emptyList(),
    /** Picks of expertise, among [expertiseOptions] or any proficiency when it is empty. */
    val expertiseCount: Int = 0,
    val expertiseOptions: List<Skill> = emptyList(),
    /** Tools to pick: [toolOptions] by name, or the members of [toolPool]. */
    val toolCount: Int = 0,
    val toolOptions: List<String> = emptyList(),
    val toolPool: Pool? = null,
    /** Languages to pick from [languagePool]. */
    val languageCount: Int = 0,
    val languagePool: Pool = Pool("language"),
    /** The languages may be left out: a favored enemy may speak none. */
    val languagesOptional: Boolean = false,
    /** Cantrips of the class's list on top of its table. */
    val extraCantrips: Int = 0,
    /** Named options of which the player takes one, with what each gives. */
    val options: Map<String, FeatureGrant> = emptyMap(),
    /** Further picks among words of the feature's text. */
    val picks: List<FeaturePick> = emptyList(),
    /** Picks among the spells of the class's spellbook. */
    val spellbookPicks: List<SpellbookPick> = emptyList(),
    val weaponPicks: List<WeaponPick> = emptyList(),
    /** Names of spells given, looked up in the core book. */
    val spells: List<String> = emptyList(),
    /** What the feature adds at later class levels. */
    val later: Map<Int, FeatureGrant> = emptyMap(),
    /** What the character gets for a proficiency of this grant it already has. */
    val instead: Fallback = Fallback.None,
)

/** "If you already have this proficiency, …": what the text gives in its place. */
internal data class Fallback(
    val tools: Pool? = null,
    val skills: List<Skill> = emptyList(),
    val saves: List<Ability> = emptyList(),
    val languages: Pool? = null,
    /** "…if you don't already have it": nothing takes its place, not even by the general rule of 2014. */
    val nothing: Boolean = false,
) {
    companion object {
        /** The text says nothing of it. */
        val None = Fallback()
    }
}

/** [count] kinds of weapons, among the members of [pools] and the weapons [named]. */
internal data class WeaponPick(
    val path: String,
    val pools: List<Pool>,
    val named: List<String> = emptyList(),
    val count: Int = 1,
    /** The title of the choice ([WeaponLabels]), or null for weapon proficiencies. */
    val label: String? = null,
    /** Only weapons the character is proficient with; otherwise the pick gives the proficiency. */
    val proficientOnly: Boolean = false,
    /** The picked weapons are monk weapons. */
    val monkWeapon: Boolean = false,
    /** The pick is a weapon mastery. */
    val mastery: Boolean = false,
    val optional: Boolean = false,
)

/** Names of the weapon choices of features, which the app shows translated. */
object WeaponLabels {
    const val KENSEI_MELEE = "Kensei weapon, melee"
    const val KENSEI_RANGED = "Kensei weapon, ranged"
    const val KENSEI = "Kensei weapon"
    const val DEDICATED = "Dedicated Weapon"
    const val ONE_HANDED = "One-handed melee weapon"
}

/** [count] of [options], under the choice path [path]; picks with the same [label] never repeat an option. */
internal data class FeaturePick(
    val path: String,
    val label: String,
    val options: Map<String, FeatureGrant>,
    val count: Int = 1,
)

/** [count] spells of [spellLevel] that are in the spellbook (Spell Mastery, Signature Spells). */
internal data class SpellbookPick(
    val path: String,
    val spellLevel: Int,
    val count: Int,
)

/**
 * The curated [FeatureGrant]s of class and subclass features at every level and of feats, checked against their
 * text. The data lists only the feature that wraps the others gained with a subclass ("Life Domain"
 * holds "Bonus Proficiency"), so what a subclass gives at once is keyed by that one. Picks the rules let the
 * player change at every rest are listed when the feature asks for them at the level up.
 */
internal object CuratedGrants {
    fun of(id: EntryId): FeatureGrant? {
        val kind = id.value.substringBefore(':')
        val parts = id.value.substringAfter(':').split('|')
        val rules =
            when (kind) {
                "classfeature" -> classFeatures
                "subclassfeature" -> subclassFeatures
                "feat" -> return feats[id.value.substringAfter(':')]
                else -> return null
            }
        // `<name>|<class>|<class source>|…`; for a subclass feature its subclass and source follow.
        val source = if (kind == "classfeature") parts.getOrNull(2) else parts.getOrNull(4)
        return rules
            .firstOrNull {
                it.name == parts.first() && it.className == parts.getOrNull(1) && it.source in setOf(null, source)
            }?.grant
    }

    /** The core book whose tools and languages the feature or feat [id] means. */
    fun coreBookOf(id: String): String {
        val parts = id.split('|')
        val book = if (id.startsWith("feat:")) parts.getOrNull(1) else parts.getOrNull(2)
        return if (book in setOf("phb", "tce")) "phb" else "xphb"
    }

    /** Feats that can be taken again, which the data does not mark. */
    val repeatableFeats = setOf("feat:elemental adept|phb")

    /** 2024 feats whose skill becomes expertise when the character already has it. */
    val expertiseIfProficient = setOf("feat:keen mind|xphb", "feat:observant|xphb")

    /** Feats that give a tool "if you don't already have it": the general rule of 2014 does not apply. */
    val quietFeats = setOf("feat:chef|tce", "feat:poisoner|tce")

    /**
     * True for the wizard schools that say of the cantrip they give "If you already know this cantrip, you learn a
     * different wizard cantrip of your choice".
     */
    fun replacesKnownCantrip(subclassId: String): Boolean =
        subclassId.startsWith("subclass:illusion|") || subclassId.startsWith("subclass:illusionist|")

    private class Rule(
        val name: String,
        val className: String,
        val grant: FeatureGrant,
        /** Only for the class, or the subclass, of this book, when versions differ. */
        val source: String? = null,
    )

    private val martial = setOf(WeaponProficiency.Category(WeaponCategory.Martial))
    private val heavy = setOf(ArmorTraining.Heavy)
    private val mediumAndShields = setOf(ArmorTraining.Medium, ArmorTraining.Shield)
    private val allSaves = Ability.entries.toSet()

    private fun toolPool(vararg types: String) =
        Pool(
            "item",
            mapOf("type" to types.toList(), "origin" to listOf("base", "item"), "magic" to listOf("false")),
        )

    private fun weapons(
        category: String,
        type: String? = null,
        without: List<String>,
    ) = Pool(
        "item",
        mapOf(
            "weapon" to listOf("true"),
            "weaponCategory" to listOf(category),
            "origin" to listOf("base"),
            "magic" to listOf("false"),
        ) + type?.let { mapOf("type" to listOf(it)) }.orEmpty(),
        not = if (without.isEmpty()) emptyMap() else mapOf("properties" to without),
    )

    /** Simple and martial weapons of [type] (`M` melee, `R` ranged), but those with a property of [without]. */
    private fun simpleAndMartial(
        type: String? = null,
        without: List<String> = emptyList(),
    ) = listOf("simple", "martial").map { weapons(it, type, without) }

    /** What makes a weapon unfit for a kensei or as a Dedicated Weapon. */
    private val heavyOrSpecial = listOf("H", "S")

    /** Every skill of a 2024 fighter's list. */
    private val fighterSkills =
        listOf(
            Skill.Acrobatics,
            Skill.AnimalHandling,
            Skill.Athletics,
            Skill.History,
            Skill.Insight,
            Skill.Intimidation,
            Skill.Perception,
            Skill.Persuasion,
            Skill.Survival,
        )

    private val artisansTools = toolPool("AT")

    /** Any tool: artisan's tools, gaming sets, instruments and the others. */
    val anyTool = toolPool("AT", "GS", "INS", "T")
    private val gamingSets = toolPool("GS")

    /** The language tables of the 2024 Player's Handbook. */
    private val tableLanguages = Pool("language", mapOf("type" to listOf("standard", "rare")))

    /** One of [options], none of which the engine computes with. */
    private fun oneOf(vararg options: String) = FeatureGrant(options = options.associateWith { FeatureGrant() })

    private val expertiseInTwo = FeatureGrant(expertiseCount = 2)

    /** Humanoids a 2014 ranger can name as favored enemies. */
    private val humanoids =
        listOf(
            "Aarakocra",
            "Bugbear",
            "Bullywug",
            "Dragonborn",
            "Dwarf",
            "Elf",
            "Gith",
            "Gnoll",
            "Gnome",
            "Goblin",
            "Grimlock",
            "Half-Orc",
            "Halfling",
            "Hobgoblin",
            "Human",
            "Kenku",
            "Kobold",
            "Kuo-toa",
            "Lizardfolk",
            "Orc",
            "Sahuagin",
            "Tiefling",
            "Troglodyte",
            "Yuan-ti",
        )

    private val favoredEnemy =
        FeatureGrant(
            picks =
                listOf(
                    FeaturePick(
                        path = "enemy",
                        label = "Favored Enemy",
                        options =
                            FAVORED_ENEMIES.associateWith { FeatureGrant() } +
                                (
                                    FAVORED_HUMANOIDS to
                                        FeatureGrant(
                                            picks =
                                                listOf(
                                                    FeaturePick(
                                                        path = "humanoids",
                                                        label = "Favored Humanoids",
                                                        options = humanoids.associateWith { FeatureGrant() },
                                                        count = 2,
                                                    ),
                                                ),
                                        )
                                ),
                    ),
                ),
            languageCount = 1,
            languagesOptional = true,
        )

    private val naturalExplorer =
        FeaturePick("terrain", "Natural Explorer", FAVORED_TERRAINS.associateWith { FeatureGrant() })

    private val barbarianSkill =
        FeatureGrant(
            skillCount = 1,
            skillOptions =
                listOf(
                    Skill.AnimalHandling,
                    Skill.Athletics,
                    Skill.Intimidation,
                    Skill.Nature,
                    Skill.Perception,
                    Skill.Survival,
                ),
        )

    private val classFeatures: List<Rule> =
        listOf(
            Rule("expertise", "rogue", expertiseInTwo),
            Rule("expertise", "bard", expertiseInTwo),
            Rule("expertise", "ranger", expertiseInTwo),
            Rule("thieves' cant", "rogue", FeatureGrant(languages = listOf("thieves' cant")), source = "phb"),
            Rule(
                "thieves' cant",
                "rogue",
                FeatureGrant(
                    languages = listOf("thieves' cant"),
                    languageCount = 1,
                    languagePool = tableLanguages,
                ),
                source = "xphb",
            ),
            Rule("slippery mind", "rogue", FeatureGrant(saves = setOf(Ability.Wisdom)), source = "phb"),
            Rule(
                "slippery mind",
                "rogue",
                FeatureGrant(saves = setOf(Ability.Wisdom, Ability.Charisma)),
                source = "xphb",
            ),
            Rule("druidic", "druid", FeatureGrant(languages = listOf("druidic"))),
            Rule(
                "divine order",
                "cleric",
                FeatureGrant(
                    options =
                        mapOf(
                            "Protector" to FeatureGrant(armor = heavy, weapons = martial),
                            "Thaumaturge" to FeatureGrant(extraCantrips = 1),
                        ),
                ),
            ),
            Rule("blessed strikes", "cleric", oneOf("Divine Strike", "Potent Spellcasting"), source = "xphb"),
            Rule(
                "primal order",
                "druid",
                FeatureGrant(
                    options =
                        mapOf(
                            "Magician" to FeatureGrant(extraCantrips = 1),
                            "Warden" to FeatureGrant(armor = setOf(ArmorTraining.Medium), weapons = martial),
                        ),
                ),
            ),
            Rule("elemental fury", "druid", oneOf("Potent Spellcasting", "Primal Strike")),
            Rule("primal knowledge", "barbarian", barbarianSkill, source = "xphb"),
            // Tasha's: again at 10th level.
            Rule("primal knowledge", "barbarian", barbarianSkill.copy(later = mapOf(10 to barbarianSkill))),
            Rule(
                "dedicated weapon",
                "monk",
                FeatureGrant(
                    weaponPicks =
                        listOf(
                            WeaponPick(
                                "weapon",
                                simpleAndMartial(without = heavyOrSpecial),
                                label = WeaponLabels.DEDICATED,
                                proficientOnly = true,
                                monkWeapon = true,
                                optional = true,
                            ),
                        ),
                ),
            ),
            Rule("diamond soul", "monk", FeatureGrant(saves = allSaves)),
            Rule("disciplined survivor", "monk", FeatureGrant(saves = allSaves)),
            Rule("favored enemy", "ranger", favoredEnemy, source = "phb"),
            Rule("natural explorer", "ranger", FeatureGrant(picks = listOf(naturalExplorer))),
            Rule(
                "favored enemy and natural explorer improvements",
                "ranger",
                favoredEnemy.copy(picks = favoredEnemy.picks + naturalExplorer),
            ),
            Rule("natural explorer improvement", "ranger", FeatureGrant(picks = listOf(naturalExplorer))),
            Rule("favored enemy improvement", "ranger", favoredEnemy),
            Rule(
                "deft explorer",
                "ranger",
                FeatureGrant(expertiseCount = 1, languageCount = 2, languagePool = tableLanguages),
                source = "xphb",
            ),
            Rule("deft explorer", "ranger", FeatureGrant(expertiseCount = 1, languageCount = 2), source = "phb"),
            Rule(
                "primal awareness",
                "ranger",
                FeatureGrant(
                    spells = listOf("speak with animals"),
                    later =
                        mapOf(
                            5 to "beast sense",
                            9 to "speak with plants",
                            13 to "locate creature",
                            17 to "commune with nature",
                        ).mapValues { FeatureGrant(spells = listOf(it.value)) },
                ),
            ),
            Rule(
                "scholar",
                "wizard",
                FeatureGrant(
                    expertiseCount = 1,
                    expertiseOptions =
                        listOf(
                            Skill.Arcana,
                            Skill.History,
                            Skill.Investigation,
                            Skill.Medicine,
                            Skill.Nature,
                            Skill.Religion,
                        ),
                ),
            ),
            Rule(
                "spell mastery",
                "wizard",
                FeatureGrant(spellbookPicks = listOf(SpellbookPick("first", 1, 1), SpellbookPick("second", 2, 1))),
            ),
            Rule("signature spells", "wizard", FeatureGrant(spellbookPicks = listOf(SpellbookPick("spells", 3, 2)))),
        )

    private val knowledgeSkills = listOf(Skill.Arcana, Skill.History, Skill.Nature, Skill.Religion)

    private fun skillOf(vararg skills: Skill) = FeatureGrant(skillCount = 1, skillOptions = skills.toList())

    /** A skill of [skills] or a language (2014 Cavalier and Samurai). */
    private fun skillOrLanguage(vararg skills: Skill) =
        FeatureGrant(
            options =
                mapOf(
                    OPTION_SKILL to skillOf(*skills),
                    OPTION_LANGUAGE to FeatureGrant(languageCount = 1),
                ),
        )

    private val totems = oneOf("Bear", "Eagle", "Elk", "Tiger", "Wolf")

    private val subclassFeatures: List<Rule> =
        artificerSubclasses() + barbarianSubclasses() + bardSubclasses() + clericSubclasses() + fighterSubclasses() +
            monkSubclasses() + paladinAndRangerSubclasses() + rogueSubclasses() + casterSubclasses()

    /** "If you already have this proficiency, you gain proficiency with one other type of artisan's tools". */
    private fun artisan(vararg tools: String) =
        FeatureGrant(tools = tools.toList(), instead = Fallback(tools = artisansTools))

    private fun artificerSubclasses() =
        listOf(
            Rule("alchemist", "artificer", artisan("alchemist's supplies", "herbalism kit"), source = "efa"),
            Rule("alchemist", "artificer", artisan("alchemist's supplies")),
            Rule("armorer", "artificer", artisan("smith's tools").copy(armor = heavy)),
            Rule("artillerist", "artificer", artisan("woodcarver's tools")),
            Rule("battle smith", "artificer", artisan("smith's tools").copy(weapons = martial)),
            Rule("cartographer", "artificer", artisan("calligrapher's supplies", "cartographer's tools")),
            Rule("reanimator", "artificer", artisan("alchemist's supplies")),
        )

    private fun barbarianSubclasses() =
        listOf(
            Rule(
                "path of the giant",
                "barbarian",
                FeatureGrant(languages = listOf("giant"), instead = Fallback(languages = Pool("language"))),
            ),
            Rule("path of the totem warrior", "barbarian", totems),
            Rule("aspect of the beast", "barbarian", totems),
            Rule("totemic attunement", "barbarian", totems),
            Rule("aspect of the wilds", "barbarian", oneOf("Owl", "Panther", "Salmon")),
            Rule("path of the storm herald", "barbarian", oneOf("Desert", "Sea", "Tundra")),
        )

    private fun bardSubclasses() =
        listOf(
            Rule("college of lore", "bard", FeatureGrant(skillCount = 3, skillOptions = Skill.entries)),
            Rule("college of valor", "bard", FeatureGrant(armor = mediumAndShields, weapons = martial)),
            Rule(
                "college of swords",
                "bard",
                FeatureGrant(
                    armor = setOf(ArmorTraining.Medium),
                    weapons = setOf(WeaponProficiency.Specific("item:scimitar|phb")),
                ),
            ),
            Rule(
                "college of the moon",
                "bard",
                skillOf(
                    Skill.AnimalHandling,
                    Skill.Insight,
                    Skill.Medicine,
                    Skill.Nature,
                    Skill.Perception,
                    Skill.Survival,
                ),
            ),
        )

    private fun clericSubclasses() =
        listOf(
            Rule("arcana domain", "cleric", FeatureGrant(skills = setOf(Skill.Arcana))),
            Rule("death domain", "cleric", FeatureGrant(weapons = martial)),
            Rule("forge domain", "cleric", FeatureGrant(armor = heavy, tools = listOf("smith's tools"))),
            Rule(
                "knowledge domain",
                "cleric",
                FeatureGrant(
                    skillCount = 2,
                    skillOptions = knowledgeSkills,
                    expertiseCount = 2,
                    expertiseOptions = knowledgeSkills,
                    toolCount = 1,
                    toolPool = artisansTools,
                ),
                source = "frhof",
            ),
            Rule(
                "knowledge domain",
                "cleric",
                FeatureGrant(
                    skillCount = 2,
                    skillOptions = knowledgeSkills,
                    expertiseCount = 2,
                    expertiseOptions = knowledgeSkills,
                    languageCount = 2,
                ),
            ),
            Rule(
                "unfettered mind",
                "cleric",
                FeatureGrant(saves = setOf(Ability.Intelligence), instead = Fallback(saves = Ability.entries)),
            ),
            Rule("life domain", "cleric", FeatureGrant(armor = heavy), source = "phb"),
            Rule(
                "nature domain",
                "cleric",
                skillOf(Skill.AnimalHandling, Skill.Nature, Skill.Survival).copy(armor = heavy),
            ),
            Rule("order domain", "cleric", skillOf(Skill.Intimidation, Skill.Persuasion).copy(armor = heavy)),
            Rule("peace domain", "cleric", skillOf(Skill.Insight, Skill.Performance, Skill.Persuasion)),
            Rule("solidarity domain (psa)", "cleric", FeatureGrant(armor = heavy)),
            Rule(
                "strength domain (psa)",
                "cleric",
                skillOf(Skill.AnimalHandling, Skill.Athletics, Skill.Nature, Skill.Survival).copy(armor = heavy),
            ),
            Rule("tempest domain", "cleric", FeatureGrant(armor = heavy, weapons = martial)),
            Rule("twilight domain", "cleric", FeatureGrant(armor = heavy, weapons = martial)),
            Rule("war domain", "cleric", FeatureGrant(armor = heavy, weapons = martial), source = "phb"),
            Rule("zeal domain (psa)", "cleric", FeatureGrant(armor = heavy, weapons = martial)),
        )

    /** "If you already have this proficiency, you instead gain proficiency in Intelligence or Charisma saves". */
    private fun wisdomSave() =
        FeatureGrant(
            saves = setOf(Ability.Wisdom),
            instead = Fallback(saves = listOf(Ability.Intelligence, Ability.Charisma)),
        )

    private fun fighterSubclasses() =
        listOf(
            Rule(
                "arcane archer",
                "fighter",
                FeatureGrant(
                    skills = setOf(Skill.Arcana, Skill.Nature),
                    instead = Fallback(skills = fighterSkills),
                ),
                source = "au",
            ),
            Rule("arcane archer", "fighter", skillOf(Skill.Arcana, Skill.Nature)),
            Rule(
                "banneret",
                "fighter",
                skillOf(Skill.Insight, Skill.Intimidation, Skill.Performance, Skill.Persuasion)
                    .copy(languageCount = 1, languagePool = tableLanguages),
            ),
            Rule(
                "battle master",
                "fighter",
                FeatureGrant(
                    toolCount = 1,
                    toolPool = artisansTools,
                    skillCount = 1,
                    skillOptions = fighterSkills,
                ),
                source = "xphb",
            ),
            Rule("battle master", "fighter", FeatureGrant(toolCount = 1, toolPool = artisansTools)),
            Rule(
                "cavalier",
                "fighter",
                skillOrLanguage(
                    Skill.AnimalHandling,
                    Skill.History,
                    Skill.Insight,
                    Skill.Performance,
                    Skill.Persuasion,
                ),
            ),
            Rule(
                "rune knight",
                "fighter",
                FeatureGrant(tools = listOf("smith's tools"), languages = listOf("giant")),
            ),
            Rule(
                "royal envoy",
                "fighter",
                FeatureGrant(
                    skills = setOf(Skill.Persuasion),
                    expertise = setOf(Skill.Persuasion),
                    instead =
                        Fallback(
                            skills =
                                listOf(Skill.AnimalHandling, Skill.Insight, Skill.Intimidation, Skill.Performance),
                        ),
                ),
            ),
            Rule(
                "samurai",
                "fighter",
                skillOrLanguage(Skill.History, Skill.Insight, Skill.Performance, Skill.Persuasion),
            ),
            Rule("elegant courtier", "fighter", wisdomSave()),
        )

    /** One melee and one ranged weapon, then one more of either at three later levels; the longbow is fine too. */
    private fun kensei(): FeatureGrant {
        val pick = { path: String, label: String, type: String?, named: List<String> ->
            WeaponPick(
                path,
                simpleAndMartial(type, without = heavyOrSpecial),
                named,
                label = label,
                monkWeapon = true,
            )
        }
        val longbow = listOf("longbow")
        return FeatureGrant(
            toolCount = 1,
            toolOptions = listOf("calligrapher's supplies", "painter's supplies"),
            weaponPicks =
                listOf(
                    pick("melee", WeaponLabels.KENSEI_MELEE, "M", emptyList()),
                    pick("ranged", WeaponLabels.KENSEI_RANGED, "R", longbow),
                ),
            later =
                listOf(6, 11, 17).associateWith {
                    FeatureGrant(weaponPicks = listOf(pick("weapon", WeaponLabels.KENSEI, null, longbow)))
                },
        )
    }

    private fun monkSubclasses(): List<Rule> {
        val mercy =
            FeatureGrant(skills = setOf(Skill.Insight, Skill.Medicine), tools = listOf("herbalism kit"))
        return listOf(
            Rule("way of mercy", "monk", mercy),
            Rule("warrior of mercy", "monk", mercy),
            Rule(
                "way of the drunken master",
                "monk",
                FeatureGrant(
                    skills = setOf(Skill.Performance),
                    tools = listOf("brewer's supplies"),
                    instead = Fallback(nothing = true),
                ),
            ),
            Rule(
                "warrior of mystic brews",
                "monk",
                FeatureGrant(
                    skills = setOf(Skill.Performance),
                    tools = listOf("brewer's supplies"),
                    instead =
                        Fallback(
                            skills =
                                listOf(
                                    Skill.Acrobatics,
                                    Skill.Athletics,
                                    Skill.History,
                                    Skill.Insight,
                                    Skill.Religion,
                                    Skill.Stealth,
                                ),
                        ),
                ),
            ),
            Rule("way of the kensei", "monk", kensei()),
        )
    }

    private fun paladinAndRangerSubclasses() =
        listOf(
            Rule(
                "oath of the noble genies",
                "paladin",
                skillOf(Skill.Acrobatics, Skill.Intimidation, Skill.Performance, Skill.Persuasion),
            ),
            Rule("fey wanderer", "ranger", skillOf(Skill.Deception, Skill.Performance, Skill.Persuasion)),
            Rule("iron mind", "ranger", wisdomSave()),
            Rule("hunter", "ranger", oneOf("Colossus Slayer", "Horde Breaker"), source = "xphb"),
            Rule("hunter", "ranger", oneOf("Colossus Slayer", "Giant Killer", "Horde Breaker")),
            Rule(
                "defensive tactics",
                "ranger",
                oneOf("Escape the Horde", "Multiattack Defense"),
                source = "xphb",
            ),
            Rule("defensive tactics", "ranger", oneOf("Escape the Horde", "Multiattack Defense", "Steel Will")),
            Rule("multiattack", "ranger", oneOf("Volley", "Whirlwind Attack")),
            Rule(
                "superior hunter's defense",
                "ranger",
                oneOf("Evasion", "Stand Against the Tide", "Uncanny Dodge"),
                source = "phb",
            ),
        )

    private fun rogueSubclasses() =
        listOf(
            Rule("assassin", "rogue", FeatureGrant(tools = listOf("disguise kit", "poisoner's kit"))),
            Rule(
                "mastermind",
                "rogue",
                FeatureGrant(
                    tools = listOf("disguise kit", "forgery kit"),
                    toolCount = 1,
                    toolPool = gamingSets,
                    languageCount = 2,
                ),
            ),
            Rule(
                "scout",
                "rogue",
                FeatureGrant(
                    skills = setOf(Skill.Nature, Skill.Survival),
                    expertise = setOf(Skill.Nature, Skill.Survival),
                    instead = Fallback(nothing = true),
                ),
            ),
        )

    private fun casterSubclasses(): List<Rule> {
        val ancestors =
            listOf("Black", "Blue", "Brass", "Bronze", "Copper", "Gold", "Green", "Red", "Silver", "White")
        return listOf(
            Rule(
                "draconic bloodline",
                "sorcerer",
                FeatureGrant(
                    languages = listOf("draconic"),
                    options = ancestors.associateWith { FeatureGrant() },
                ),
            ),
            Rule(
                "elemental affinity",
                "sorcerer",
                oneOf("Acid", "Cold", "Fire", "Lightning", "Poison"),
                source = "xphb",
            ),
            Rule("the hexblade", "warlock", FeatureGrant(armor = mediumAndShields, weapons = martial)),
            Rule(
                "bladesinging",
                "wizard",
                FeatureGrant(
                    armor = setOf(ArmorTraining.Light),
                    skills = setOf(Skill.Performance),
                    weaponPicks =
                        listOf(
                            WeaponPick(
                                "weapon",
                                simpleAndMartial("M", without = listOf("2H")),
                                label = WeaponLabels.ONE_HANDED,
                            ),
                        ),
                    instead = Fallback(nothing = true),
                ),
            ),
            Rule(
                "bladesinger",
                "wizard",
                skillOf(Skill.Acrobatics, Skill.Athletics, Skill.Performance, Skill.Persuasion)
                    .copy(
                        weapons =
                            setOf(
                                WeaponProficiency.MeleeWithout(
                                    WeaponCategory.Martial,
                                    setOf(WeaponProperty.TwoHanded, WeaponProperty.Heavy),
                                ),
                            ),
                    ),
            ),
            Rule("enchanter", "wizard", skillOf(Skill.Deception, Skill.Intimidation, Skill.Persuasion)),
        )
    }

    private val elementalAdept =
        FeatureGrant(
            picks =
                listOf(FeaturePick("damage", "Elemental Adept", DAMAGE_TYPES.associateWith { FeatureGrant() })),
        )

    /** By name and book: `<name>|<source>`. */
    private val feats: Map<String, FeatureGrant> =
        mapOf(
            "elemental adept|phb" to elementalAdept,
            "elemental adept|xphb" to elementalAdept,
            "weapon master|phb" to
                FeatureGrant(weaponPicks = listOf(WeaponPick("weapons", simpleAndMartial(), count = 4))),
            "weapon master|xphb" to
                FeatureGrant(
                    weaponPicks =
                        listOf(WeaponPick("mastery", simpleAndMartial(), proficientOnly = true, mastery = true)),
                ),
        )
}

/** Options of features that are words of the rules, stored as keywords and shown translated. */
const val OPTION_SKILL = "skill"
const val OPTION_LANGUAGE = "language"
const val FAVORED_HUMANOIDS = "humanoid"

/** The damage types an Elemental Adept picks from, in both editions. */
val DAMAGE_TYPES = listOf("acid", "cold", "fire", "lightning", "thunder")
val FAVORED_ENEMIES =
    listOf(
        "aberration",
        "beast",
        "celestial",
        "construct",
        "dragon",
        "elemental",
        "fey",
        "fiend",
        "giant",
        "monstrosity",
        "ooze",
        "plant",
        "undead",
    )
val FAVORED_TERRAINS =
    listOf("arctic", "coast", "desert", "forest", "grassland", "mountain", "swamp", "underdark")
