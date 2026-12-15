package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.Pool
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency

/** Proficiencies and picks that a class or subclass feature gives only in prose (contract §11.10). */
internal data class FeatureGrant(
    val armor: Set<ArmorTraining> = emptySet(),
    val weapons: Set<WeaponProficiency> = emptySet(),
    val skills: Set<Skill> = emptySet(),
    /** Names of the tools and languages given, looked up in the core book of the feature's class. */
    val tools: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    /** Skills to pick among [skillOptions]. */
    val skillCount: Int = 0,
    val skillOptions: List<Skill> = emptyList(),
    /** Picks of expertise, among [expertiseOptions] or any proficiency when it is empty. */
    val expertiseCount: Int = 0,
    val expertiseOptions: List<Skill> = emptyList(),
    /** Languages to pick from [languagePool]. */
    val languageCount: Int = 0,
    val languagePool: Pool = Pool("language"),
    /** Cantrips of the class's list on top of its table. */
    val extraCantrips: Int = 0,
    /** Named options of which the player takes one, with what each gives. */
    val options: Map<String, FeatureGrant> = emptyMap(),
)

/**
 * The curated [FeatureGrant]s of level 1 features (and of the same feature taken again later), checked
 * against the text of the features. 2014 subclasses list only the feature that wraps the others
 * ("Life Domain" holds "Bonus Proficiency"), so subclasses are keyed by that one.
 */
internal object CuratedGrants {
    fun of(id: EntryId): FeatureGrant? {
        val kind = id.value.substringBefore(':')
        val parts = id.value.substringAfter(':').split('|')
        val name = parts.first()
        val classSource = parts.getOrNull(2)
        return when (kind) {
            "classfeature" -> {
                classFeatures.firstOrNull {
                    it.name == name && it.className == parts.getOrNull(1) && it.classSource in setOf(null, classSource)
                }
            }

            "subclassfeature" -> {
                // The 2024 Player's Handbook has subclasses of the same names ("Life Domain") that give no training.
                subclassFeatures
                    .firstOrNull { it.name == name && it.className == parts.getOrNull(1) }
                    ?.takeIf { parts.getOrNull(SUBCLASS_SOURCE) != "xphb" }
            }

            else -> {
                null
            }
        }?.grant
    }

    /** `subclassfeature:<name>|<class>|<class source>|<subclass>|<subclass source>|…` */
    private const val SUBCLASS_SOURCE = 4

    private class Rule(
        val name: String,
        val className: String,
        val grant: FeatureGrant,
        /** Only for the class of this book, when the editions differ. */
        val classSource: String? = null,
    )

    private val martial = setOf(WeaponProficiency.Category(WeaponCategory.Martial))
    private val heavy = setOf(ArmorTraining.Heavy)

    private val classFeatures: List<Rule> =
        listOf(
            Rule("expertise", "rogue", FeatureGrant(expertiseCount = 2)),
            Rule("expertise", "bard", FeatureGrant(expertiseCount = 2)),
            Rule("thieves' cant", "rogue", FeatureGrant(languages = listOf("thieves' cant")), classSource = "phb"),
            Rule(
                "thieves' cant",
                "rogue",
                FeatureGrant(
                    languages = listOf("thieves' cant"),
                    languageCount = 1,
                    languagePool = Pool("language", mapOf("type" to listOf("standard", "rare"))),
                ),
                classSource = "xphb",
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
        )

    private val knowledgeSkills = listOf(Skill.Arcana, Skill.History, Skill.Nature, Skill.Religion)

    private val subclassFeatures: List<Rule> =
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
                    languageCount = 2,
                ),
            ),
            Rule("life domain", "cleric", FeatureGrant(armor = heavy)),
            Rule(
                "nature domain",
                "cleric",
                FeatureGrant(
                    armor = heavy,
                    skillCount = 1,
                    skillOptions = listOf(Skill.AnimalHandling, Skill.Nature, Skill.Survival),
                ),
            ),
            Rule(
                "order domain",
                "cleric",
                FeatureGrant(
                    armor = heavy,
                    skillCount = 1,
                    skillOptions = listOf(Skill.Intimidation, Skill.Persuasion),
                ),
            ),
            Rule(
                "peace domain",
                "cleric",
                FeatureGrant(
                    skillCount = 1,
                    skillOptions = listOf(Skill.Insight, Skill.Performance, Skill.Persuasion),
                ),
            ),
            Rule("tempest domain", "cleric", FeatureGrant(armor = heavy, weapons = martial)),
            Rule("twilight domain", "cleric", FeatureGrant(armor = heavy, weapons = martial)),
            Rule("war domain", "cleric", FeatureGrant(armor = heavy, weapons = martial)),
            Rule(
                "the hexblade",
                "warlock",
                FeatureGrant(armor = setOf(ArmorTraining.Medium, ArmorTraining.Shield), weapons = martial),
            ),
        )
}
