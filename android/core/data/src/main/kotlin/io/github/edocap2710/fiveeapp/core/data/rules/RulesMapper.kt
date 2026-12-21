package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.AbilityGrant
import io.github.edocap2710.fiveeapp.core.model.rules.ClassEquipment
import io.github.edocap2710.fiveeapp.core.model.rules.ClassRules
import io.github.edocap2710.fiveeapp.core.model.rules.EquipmentGroup
import io.github.edocap2710.fiveeapp.core.model.rules.EquipmentItem
import io.github.edocap2710.fiveeapp.core.model.rules.FeatureRef
import io.github.edocap2710.fiveeapp.core.model.rules.GrantRules
import io.github.edocap2710.fiveeapp.core.model.rules.GrantSet
import io.github.edocap2710.fiveeapp.core.model.rules.ItemRules
import io.github.edocap2710.fiveeapp.core.model.rules.OptionSlot
import io.github.edocap2710.fiveeapp.core.model.rules.Pool
import io.github.edocap2710.fiveeapp.core.model.rules.RulesChoice
import io.github.edocap2710.fiveeapp.core.model.rules.SpellAlternative
import io.github.edocap2710.fiveeapp.core.model.rules.SpellGrant
import io.github.edocap2710.fiveeapp.core.model.rules.SpellcastingRules
import io.github.edocap2710.fiveeapp.core.model.rules.SubclassRules
import io.github.edocap2710.fiveeapp.core.rules.ABILITY_SCORE_CAP
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityRequirement
import io.github.edocap2710.fiveeapp.core.rules.Armor
import io.github.edocap2710.fiveeapp.core.rules.ArmorCategory
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassDefinition
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Grants
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Shield
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.Spellcasting
import io.github.edocap2710.fiveeapp.core.rules.SubclassDefinition
import io.github.edocap2710.fiveeapp.core.rules.Weapon
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty

/** The keyword vocabularies of contract §11.1 mapped onto the engine's types. */
internal object Keywords {
    fun ability(keyword: String): Ability? = Ability.fromId(keyword)

    /** Data writes `animal handling`, the engine `animal-handling`. */
    fun skill(keyword: String): Skill? = Skill.fromId(keyword.replace(' ', '-'))

    fun armorTraining(keyword: String): ArmorTraining? =
        when (keyword) {
            "light" -> ArmorTraining.Light
            "medium" -> ArmorTraining.Medium
            "heavy" -> ArmorTraining.Heavy
            "shield" -> ArmorTraining.Shield
            else -> null
        }

    fun armorCategory(keyword: String): ArmorCategory? =
        when (keyword) {
            "light" -> ArmorCategory.Light
            "medium" -> ArmorCategory.Medium
            "heavy" -> ArmorCategory.Heavy
            else -> null
        }

    fun size(keyword: String): Size? = Size.entries.firstOrNull { it.name.equals(keyword, ignoreCase = true) }

    fun weaponCategory(keyword: String): WeaponCategory? =
        when (keyword) {
            "simple" -> WeaponCategory.Simple
            "martial" -> WeaponCategory.Martial
            else -> null
        }

    /** Item property codes (contract §11.9), with or without a `|source` suffix. */
    fun weaponProperty(code: String): WeaponProperty? =
        when (code.substringBefore('|')) {
            "A" -> WeaponProperty.Ammunition
            "F" -> WeaponProperty.Finesse
            "H" -> WeaponProperty.Heavy
            "L" -> WeaponProperty.Light
            "LD" -> WeaponProperty.Loading
            "R" -> WeaponProperty.Reach
            "T" -> WeaponProperty.Thrown
            "2H" -> WeaponProperty.TwoHanded
            "V" -> WeaponProperty.Versatile
            else -> null
        }

    fun progression(keyword: String): CasterProgression? =
        when (keyword) {
            "full" -> CasterProgression.Full
            "1/2" -> CasterProgression.Half
            "1/3" -> CasterProgression.Third
            "pact" -> CasterProgression.Pact
            "artificer" -> CasterProgression.Artificer
            else -> null
        }

    /** A readable name for an entry id when its entry is not loaded: `item:thieves' tools|phb` → `Thieves' Tools`. */
    fun nameOf(id: String): String =
        id
            .substringAfter(':')
            .substringBefore('|')
            .split(' ')
            .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } }
}

/** A spell a species, class, feat or background gives without a choice, from [sourceId]. */
data class GrantedSpell(
    val spellId: EntryId,
    val sourceId: EntryId,
    /** `known`, `prepared` (always, without counting) or `innate` (contract §11.2). */
    val type: String,
    /** The character level that gives it. */
    val level: Int = 1,
    /** The class whose spell it is when a class or subclass gives it. */
    val classId: String? = null,
)

/** One line of starting equipment: an entry ([entryId]), something that is no entry ([name]) or a picked pool item. */
data class ItemLine(
    val entryId: EntryId?,
    val name: String,
    val quantity: Int = 1,
    /** Coins carried in it (a pouch), in copper pieces. */
    val containsCp: Int = 0,
    /** An item still to pick from a pool ("a martial weapon"). */
    val unpicked: Boolean = false,
)

private const val NO_COINS = 0

/** The definition whose grants carry a choice. */
internal sealed interface SpecOwner {
    /** The starting (first class) or multiclass grants of a class, and its starting equipment. */
    data class ClassStart(
        val classId: String,
    ) : SpecOwner

    data class GainedInClass(
        val classId: String,
        val level: Int,
    ) : SpecOwner

    data class GainedInSubclass(
        val subclassId: String,
        val level: Int,
    ) : SpecOwner

    /** A species, background, feat or optional feature. */
    data class Entry(
        val id: EntryId,
    ) : SpecOwner

    /** The feat taken at an Ability Score Improvement. */
    data class Improvement(
        val slot: ClassLevel,
    ) : SpecOwner
}

/**
 * Maps the rules data of entries onto the engine's definitions and the builder's [ChoiceSpec]s. Choice
 * ids are `<entry id>#<path>`, stable for a given entry, so picks stored in a character stay valid.
 *
 * The mapping depends on picks already made ([chosen]): the grants of a chosen alternative, the items of
 * a chosen equipment option and the options of prepared spells (the spellbook's spells) are only known
 * then. [resolve] lists the members of a pool. Classes are mapped level by level, so each choice knows the
 * character level that brings it and what later levels replace ([PickLedger]).
 */
internal class RulesMapper(
    private val chosen: Map<ChoiceId, List<String>>,
    private val edition: RulesEdition,
    private val resolve: suspend (Pool) -> List<ChoiceOption>,
) {
    /** Which definition's grants carry each choice, so the engine knows it. */
    val owners = mutableMapOf<ChoiceId, SpecOwner>()
    private var owner: SpecOwner = SpecOwner.Entry(EntryId(""))

    /** The character level whose choices are being mapped. */
    private var characterLevel = 1

    /** Every choice offered, in mapping order; adding one records its [owners] entry and its level. */
    val specs: MutableList<ChoiceSpec> =
        object : ArrayList<ChoiceSpec>() {
            override fun add(element: ChoiceSpec): Boolean {
                owners.putIfAbsent(element.id, owner)
                val improvement = (owner as? SpecOwner.Improvement)?.slot
                return super.add(element.copy(level = characterLevel, improvement = improvement))
            }
        }

    /** Feats and optional features whose own definitions the catalog needs, with the level that gives them. */
    val featureIds = linkedMapOf<String, Int>()
    val grantedSpells = mutableListOf<GrantedSpell>()

    /** What gives spells that belong to no class, with how the ability they are cast with is decided. */
    private val spellSources = mutableMapOf<EntryId, SpellSource>()

    private class SpellSource(
        /** The ability, or the one picked for it; null when the entry does not say. */
        val ability: Ability?,
        /** The ability is the one the entry raises (Fey Touched). */
        val raised: Boolean,
        val improvement: ClassLevel?,
    )

    /** The spellcasting ability of each source of spells that belong to no class, once everything is mapped. */
    fun spellAbilities(): Map<String, Ability> =
        spellSources
            .mapNotNull { (id, source) ->
                val ability =
                    source.ability
                        ?: if (source.raised) raisedAbilities(id, source.improvement).singleOrNull() else null
                ability?.let { id.value to it }
            }.toMap()

    val inventory = mutableListOf<ItemLine>()
    var coinsCp = 0
        private set

    /** Where choices come from; their ids start with [idPrefix]. */
    private class Scope(
        val sourceId: EntryId,
        val sourceName: String,
        private val idPrefix: String = "${sourceId.value}#",
    ) {
        fun id(path: String): ChoiceId = ChoiceId("$idPrefix$path")
    }

    /** Accumulates grant values of one source. */
    private class GrantsBuilder {
        val saves = linkedSetOf<Ability>()
        val skills = linkedSetOf<Skill>()
        val expertise = linkedSetOf<Skill>()
        val armor = linkedSetOf<ArmorTraining>()
        val weapons = linkedSetOf<WeaponProficiency>()
        val tools = linkedSetOf<String>()
        val languages = linkedSetOf<String>()
        val increases = mutableMapOf<Ability, Int>()
        val features = mutableListOf<FeatureId>()

        fun build(): Grants =
            Grants(
                savingThrows = saves,
                skills = skills,
                expertise = expertise,
                armor = armor,
                weapons = weapons,
                tools = tools,
                languages = languages,
                abilityIncreases = increases,
                features = features,
            )
    }

    // Classes

    /**
     * A class whose levels are the character levels [levels]. Proficiencies and their choices are those of a
     * [first] class or of a multiclass; features are listed for every level, choices only up to the class's
     * level. [weaponsHeld] are the weapons the character's earlier classes train it in.
     */
    suspend fun mapClass(
        entry: RulesEntry,
        rules: ClassRules,
        levels: List<Int>,
        first: Boolean,
        weaponsHeld: Set<WeaponProficiency> = emptySet(),
    ): ClassDefinition {
        val scope = Scope(entry.id, entry.name)
        val starting = GrantsBuilder()
        val multiclass = GrantsBuilder()
        owner = SpecOwner.ClassStart(entry.id.value)
        characterLevel = levels.first()
        if (first) {
            rules.saves.mapNotNullTo(starting.saves, Keywords::ability)
            applyGrants(scope, "proficiencies", rules.proficiencies, starting)
        } else {
            rules.multiclass?.let { applyGrants(scope, "multiclass", it.proficiencies, multiclass) }
        }
        val caster =
            casterOf(scope, entry, rules.spellcasting, entry.id.value, levels.size, listOf(entry.name.lowercase()))
        val progression =
            mapLevels(
                scope,
                levels,
                startsAt = 1,
                rules.features,
                { SpecOwner.GainedInClass(entry.id.value, it) },
            ) { at ->
                optionSlots(scope, entry, rules.optionalFeatures + rules.featSlots, at.classLevel, at.builder)
                weaponMasteries(scope, rules.weaponMasteries, at.classLevel, weaponsHeld + starting.weapons)
                caster?.let { classSpells(it, at.classLevel, secretsLearned(rules.spells, at.classLevel)) }
                // Not "spells:<n>", which are the spells the class learns at level n.
                spells(scope, "grantedSpells", rules.spells, at.grants(entry.id.value))
            }
        return ClassDefinition(
            id = entry.id.value,
            hitDie = HitDie.entries.firstOrNull { it.sides == rules.hitDie } ?: HitDie.D8,
            startingGrants = starting.build(),
            multiclassRequirement = multiclassRequirement(rules),
            multiclassGrants = multiclass.build(),
            spellcasting = spellcastingOf(rules.spellcasting),
            subclassLevel = rules.subclassLevels.firstOrNull() ?: DEFAULT_SUBCLASS_LEVEL,
            abilityScoreImprovementLevels = rules.asiLevels.toSet(),
            progression = progression,
        )
    }

    /**
     * The subclass [entry] of [classId] (the class id the character's levels use), chosen at class level
     * [startsAt]: what the subclass of an older book gives before that is gained then. [levels] are the
     * character levels taken in the class.
     */
    suspend fun mapSubclass(
        entry: RulesEntry,
        rules: SubclassRules,
        classId: String,
        levels: List<Int>,
        startsAt: Int,
    ): SubclassDefinition {
        val scope = Scope(entry.id, entry.name)
        val lists =
            rules.spells.flatMap { it.grants }.flatMap {
                it.all
                    ?.filters
                    ?.get("classes")
                    .orEmpty()
            }
        val caster = casterOf(scope, entry, rules.spellcasting, classId, levels.size, lists.distinct())
        val owners = { level: Int -> SpecOwner.GainedInSubclass(entry.id.value, level) }
        val progression =
            mapLevels(scope, levels, startsAt, rules.features, owners) { at ->
                optionSlots(scope, entry, rules.optionalFeatures + rules.featSlots, at.classLevel, at.builder)
                caster?.let { classSpells(it, at.classLevel, secrets = 0) }
                replaceDiscoveries(scope, entry, classId, at.classLevel)
                spells(scope, "spells", rules.spells, at.grants(classId), ownList = caster != null)
            }
        return SubclassDefinition(entry.id.value, classId, progression, spellcastingOf(rules.spellcasting))
    }

    /** A class level being mapped, with what it gives. */
    private inner class AtLevel(
        val classLevel: Int,
        val startsAt: Int,
        val builder: GrantsBuilder,
    ) {
        /** The spell grants of [classId] (or its subclass) that begin at this level. */
        fun grants(classId: String) =
            SpellGrants(
                classId = classId,
                classLevel = classLevel,
                first = classLevel == startsAt,
                beginsAt = { grant ->
                    characterLevel.takeIf { maxOf(grant.level ?: 1, startsAt) == classLevel }
                },
            )
    }

    /**
     * What each class level gives: [features] for all twenty, and the choices [choices] adds for those the
     * character has.
     */
    private suspend fun mapLevels(
        scope: Scope,
        levels: List<Int>,
        startsAt: Int,
        features: List<FeatureRef>,
        ownerOf: (Int) -> SpecOwner,
        choices: suspend (AtLevel) -> Unit,
    ): Map<Int, Grants> =
        (1..MAX_CHARACTER_LEVEL)
            .associateWith { level ->
                val builder = GrantsBuilder()
                val gained = features.filter { maxOf(it.level, startsAt) == level && !it.optional }
                gained.forEach { builder.features += FeatureId(it.id) }
                if (level in startsAt..levels.size) {
                    owner = ownerOf(level)
                    characterLevel = levels[level - 1]
                    gained.forEach { featureGrant(scope, it.id, builder) }
                    choices(AtLevel(level, startsAt, builder))
                    // What this level replaces comes after what it adds.
                    replacements.forEach { specs += it }
                    replacements.clear()
                }
                builder.build()
            }.filterValues { it != Grants() }

    private fun spellcastingOf(casting: SpellcastingRules?): Spellcasting? {
        val ability = casting?.let { Keywords.ability(it.ability) } ?: return null
        val progression = Keywords.progression(casting.progression) ?: return null
        return Spellcasting(ability, progression, firstCastingLevel(casting))
    }

    private fun firstCastingLevel(casting: SpellcastingRules): Int {
        val bySlots = casting.slots.indexOfFirst { slots -> slots.any { it > 0 } }
        val byPact = casting.pactSlots.indexOfFirst { it.count > 0 }
        return listOf(bySlots, byPact).filter { it >= 0 }.minOrNull()?.plus(1) ?: 1
    }

    /** What a feature gives only in prose ([CuratedGrants]): values into [builder], picks as choices. */
    private suspend fun featureGrant(
        scope: Scope,
        featureId: String,
        builder: GrantsBuilder,
    ) {
        val grant = CuratedGrants.of(EntryId(featureId)) ?: return
        val feature = Scope(scope.sourceId, scope.sourceName, "$featureId#")
        curated(feature, featureId, grant, builder)
    }

    private suspend fun curated(
        scope: Scope,
        featureId: String,
        grant: FeatureGrant,
        builder: GrantsBuilder,
    ) {
        val book = CuratedGrants.coreBookOf(featureId)
        builder.saves += grant.saves
        builder.armor += grant.armor
        builder.weapons += grant.weapons
        builder.skills += grant.skills
        builder.expertise += grant.expertise
        grant.tools.forEach { builder.tools += "item:$it|$book" }
        val languages = grant.languages.map { "language:$it|$book" }
        builder.languages += languages
        extraCantrips += grant.extraCantrips
        val skillOptions = { skills: List<Skill> -> skills.map { ChoiceOption.of(it, edition) } }
        if (grant.skillCount > 0) {
            specs +=
                choice(
                    scope,
                    scope.id("skills"),
                    ChoiceTopic.Skills,
                    grant.skillCount,
                    skillOptions(grant.skillOptions),
                )
        }
        if (grant.expertiseCount > 0) {
            val options = skillOptions(grant.expertiseOptions)
            specs +=
                choice(scope, scope.id("expertise"), ChoiceTopic.Expertise, grant.expertiseCount, options)
                    .copy(anyOption = grant.expertiseOptions.isEmpty())
        }
        if (grant.toolCount > 0) {
            val named = grant.toolOptions.map { optionOf("item:$it|$book") }
            val options = named + grant.toolPool?.let { resolve(it) }.orEmpty()
            specs += choice(scope, scope.id("tools"), ChoiceTopic.Tools, grant.toolCount, options)
        }
        if (grant.languageCount > 0) {
            val options = resolve(grant.languagePool).filter { it.value !in languages }
            specs +=
                choice(scope, scope.id("languages"), ChoiceTopic.Languages, grant.languageCount, options)
                    .copy(optional = grant.languagesOptional)
        }
        if (grant.options.isNotEmpty()) {
            pick(scope, featureId, FeaturePick("option", Keywords.nameOf(featureId), grant.options), builder)
        }
        grant.picks.forEach { pick(scope, featureId, it, builder) }
        grant.spellbookPicks.forEach { pick ->
            val spec = choice(scope, scope.id(pick.path), ChoiceTopic.FeatureOption, pick.count, emptyList())
            specs += spec.copy(label = Keywords.nameOf(featureId))
            spellbookFeatures[spec.id] = pick.spellLevel
        }
    }

    /** The choice of [pick], and what the picked options give in turn. */
    private suspend fun pick(
        scope: Scope,
        featureId: String,
        pick: FeaturePick,
        builder: GrantsBuilder,
    ) {
        val spec =
            choice(
                scope,
                scope.id(pick.path),
                ChoiceTopic.FeatureOption,
                pick.count,
                pick.options.keys.map { ChoiceOption(it, name = it) },
            ).copy(label = pick.label)
        specs += spec
        chosen[spec.id].orEmpty().mapNotNull { pick.options[it] }.forEach { curated(scope, featureId, it, builder) }
    }

    private fun choice(
        scope: Scope,
        id: ChoiceId,
        topic: ChoiceTopic,
        count: Int,
        options: List<ChoiceOption>,
    ): ChoiceSpec = ChoiceSpec(id, topic, count, options, scope.sourceId, scope.sourceName)

    /**
     * 2024: every character knows Common and two standard languages, a rule of character creation that no
     * entry carries. Older species that bring their own languages keep them instead.
     */
    suspend fun startingLanguages(
        entry: RulesEntry,
        grants: Grants,
    ): Grants {
        if (grants.languages.isNotEmpty()) return grants
        owner = SpecOwner.Entry(entry.id)
        characterLevel = 1
        val scope = Scope(entry.id, entry.name)
        val standard = resolve(Pool("language", mapOf("type" to listOf("standard"))))
        val options = standard.filter { it.value != COMMON_2024 }
        specs += choice(scope, scope.id("languages:starting"), ChoiceTopic.Languages, STARTING_LANGUAGES, options)
        return grants.copy(languages = setOf(COMMON_2024))
    }

    /** 2024: the Origin feat of the player's choice that a background of an older book gives. */
    suspend fun originFeat(entry: RulesEntry) {
        owner = SpecOwner.Entry(entry.id)
        val scope = Scope(entry.id, entry.name)
        characterLevel = 1
        val options = resolve(Pool("feat", mapOf("category" to listOf("O"))))
        val spec = choice(scope, scope.id("feats:origin"), ChoiceTopic.Feats, 1, options)
        specs += spec
        takeFeatures(chosen[spec.id].orEmpty())
    }

    /** Feats or optional features the character gets at the level being mapped. */
    private fun takeFeatures(ids: Collection<String>) = ids.forEach { featureIds.putIfAbsent(it, characterLevel) }

    /**
     * The choices with what is only known once everything is mapped: the spells that the species, background,
     * feats and subclass put on a class's list (`expanded` grants, contract §11.2) join its own spell choices
     * of the same spell levels, prepared spells of a spellbook class are those in its book, and picks that a
     * later level replaced are marked.
     */
    suspend fun finish(specs: List<ChoiceSpec>): List<ChoiceSpec> {
        val expanded =
            specs.map { spec ->
                val spells = classSpellChoices[spec.id] ?: return@map spec
                val added =
                    expandedSpells
                        .filter { it.spellLevel in spells.levels }
                        .filter { it.classId == null || (it.classId == spells.classId && it.from <= spells.classLevel) }
                        .flatMap { it.options }
                spec.copy(options = (spec.options + added).distinctBy { it.value })
            }
        val books =
            expanded
                .filter { it.topic == ChoiceTopic.Spellbook }
                .groupBy { spellbookOwner[it.id] ?: it.sourceId.value }
                .mapValues { (_, choices) ->
                    choices
                        .flatMap { spec -> spec.options.filter { it.value in chosen[spec.id].orEmpty() } }
                        .distinctBy { it.value }
                        .sortedWith(compareBy({ it.spellLevel }, { it.name }))
                }
        return expanded.map { spec ->
            val fromBook = classSpellChoices[spec.id]?.takeIf { it.fromSpellbook }
            val mastery = spellbookFeatures[spec.id]
            val options =
                when {
                    fromBook != null -> {
                        books[fromBook.classId].orEmpty()
                    }

                    mastery != null -> {
                        val ofLevel =
                            resolve(
                                Pool("spell", mapOf("level" to listOf("$mastery"))),
                            ).map { it.value }.toSet()
                        books[spec.sourceId.value].orEmpty().filter { it.value in ofLevel }
                    }

                    else -> {
                        spec.options
                    }
                }
            spec.copy(options = options, replaced = ledger.replaced[spec.id].orEmpty())
        }
    }

    /** Spells added to a class's list from class level [from] on; a null [classId] means every class. */
    private class ExpandedSpells(
        val spellLevel: Int,
        val options: List<ChoiceOption>,
        val classId: String?,
        val from: Int,
    )

    /** A choice of a class's own spells, made with what the class can do at [classLevel]. */
    private class ClassSpellChoice(
        val classId: String,
        val levels: IntRange,
        val classLevel: Int,
        val fromSpellbook: Boolean = false,
    )

    private val expandedSpells = mutableListOf<ExpandedSpells>()
    private val classSpellChoices = mutableMapOf<ChoiceId, ClassSpellChoice>()

    /** The class whose spellbook a subclass's choice adds to. */
    private val spellbookOwner = mutableMapOf<ChoiceId, String>()

    /** Picks among the spells of one level in the spellbook, by choice. */
    private val spellbookFeatures = mutableMapOf<ChoiceId, Int>()

    /** Classes that keep a spellbook. */
    private val spellbookClasses = mutableSetOf<String>()

    /** The highest spell level each class casts now. */
    private val castableLevels = mutableMapOf<String, Int>()

    /** The character level at which a class first casts spells of each level. */
    private val castableFrom = mutableMapOf<Int, Int>()
    private val ledger = PickLedger()
    private val replacements = mutableListOf<ChoiceSpec>()
    private var extraCantrips = 0
    private var startsWithGold = false

    /** How many times the character takes the optional feature [id] (2024: some invocations repeat). */
    fun copiesOf(id: String): Int = ledger.count(id)

    /**
     * The choice to give up one of the picks of [group] at class level [level] and, once one is given up, the
     * choice of what takes its place among [options].
     */
    private suspend fun replaceOne(
        scope: Scope,
        group: String,
        path: String,
        topic: ChoiceTopic,
        label: String? = null,
        register: (ChoiceId) -> Unit = {},
        options: suspend (PickLedger.Pick) -> List<ChoiceOption>,
    ) {
        val held = ledger.held(group)
        if (held.isEmpty()) return
        val out =
            choice(scope, scope.id("$path:out"), ChoiceTopic.Replaced, 1, held.map { optionOf(it.option) })
                .copy(label = label, optional = true)
        replacements += out
        val given = held.firstOrNull { it.option == chosen[out.id]?.firstOrNull() } ?: return
        ledger.replace(group, given)
        featureIds -= given.option
        val others = options(given).filter { it.value != given.option }
        val into = choice(scope, scope.id("$path:in"), topic, 1, others).copy(label = label)
        replacements += into
        register(into.id)
        val taken = chosen[into.id].orEmpty().take(1)
        ledger.add(group, taken.map { given.copy(choiceId = into.id, option = it) })
        if (topic == ChoiceTopic.OptionalFeatures) takeFeatures(taken)
    }

    /** New picks of option slots at class [level] (the increase of `known`) and what the level may replace. */
    private suspend fun optionSlots(
        scope: Scope,
        entry: RulesEntry,
        slots: List<OptionSlot>,
        level: Int,
        builder: GrantsBuilder,
    ) {
        slots.forEach { slot ->
            val group = "${scope.sourceId.value}|slot:${slot.name}"
            val gained = slot.known.getOrElse(level - 1) { 0 } - slot.known.getOrElse(level - 2) { 0 }
            val timing = CuratedSwaps.ofSlot(slot.name, entry)
            if (timing == SwapTiming.EveryLevel || (timing == SwapTiming.WithNewOptions && gained > 0)) {
                val path = "swap:${slot.name}:$level"
                replaceOne(scope, group, path, ChoiceTopic.OptionalFeatures, slot.name) { slotOptions(slot) }
            }
            if (gained <= 0) return@forEach
            val required = slot.required.filter { it.level == level }.map { it.id }
            takeFeatures(required)
            builder.features += required.map(::FeatureId)
            if (gained > required.size) {
                val spec = slotSpec(scope, "slot:${slot.name}:$level", slot, gained - required.size)
                specs += spec
                val picks = chosen[spec.id].orEmpty().take(spec.count)
                ledger.add(group, picks.map { PickLedger.Pick(spec.id, it) })
            }
        }
    }

    private suspend fun slotSpec(
        scope: Scope,
        path: String,
        slot: OptionSlot,
        count: Int,
    ): ChoiceSpec {
        val spec =
            choice(
                scope,
                scope.id(path),
                ChoiceTopic.OptionalFeatures,
                count,
                slotOptions(slot),
            ).copy(label = slot.name)
        takeFeatures(chosen[spec.id].orEmpty())
        return spec
    }

    /** The members of the slot's pool, but those everyone gets. */
    private suspend fun slotOptions(slot: OptionSlot): List<ChoiceOption> {
        // 2024: the level 19 feature gives "an Epic Boon feat or another feat of your choice".
        val alsoAnyFeat =
            if (EPIC_BOON in slot.pool.filters["category"].orEmpty()) resolve(Pool("feat")) else emptyList()
        val required = slot.required.map { it.id }
        return (resolve(slot.pool) + alsoAnyFeat).distinctBy { it.value }.filter { it.value !in required }
    }

    /** 2024 weapon masteries: kinds of weapons the character is proficient with. */
    private suspend fun weaponMasteries(
        scope: Scope,
        masteries: List<Int>,
        level: Int,
        proficiencies: Set<WeaponProficiency>,
    ) {
        val gained = gain(masteries, level)
        if (gained <= 0) return
        val meleeOnly = scope.sourceName.lowercase() in MELEE_MASTERY_CLASSES
        val pools =
            proficiencies.mapNotNull { proficiency ->
                when (proficiency) {
                    is WeaponProficiency.Category -> {
                        weaponPool(proficiency.category, emptySet(), meleeOnly)
                    }

                    is WeaponProficiency.CategoryWithProperty -> {
                        weaponPool(proficiency.category, proficiency.properties, meleeOnly)
                    }

                    is WeaponProficiency.Specific -> {
                        null
                    }
                }
            }
        val specific =
            proficiencies.filterIsInstance<WeaponProficiency.Specific>().map {
                ChoiceOption(it.weaponId, Keywords.nameOf(it.weaponId), EntryId(it.weaponId))
            }
        val options = (specific + pools.flatMap { resolve(it) }).distinctBy { it.value }.sortedBy { it.name }
        specs += choice(scope, scope.id("masteries:$level"), ChoiceTopic.WeaponMastery, gained, options)
    }

    private fun weaponPool(
        category: WeaponCategory,
        properties: Set<WeaponProperty>,
        meleeOnly: Boolean,
    ): Pool {
        val filters =
            mutableMapOf(
                "weapon" to listOf("true"),
                "weaponCategory" to listOf(category.name.lowercase()),
                "origin" to listOf("base"),
                "magic" to listOf("false"),
            )
        if (properties.isNotEmpty()) filters["properties"] = properties.mapNotNull(::propertyCode)
        if (meleeOnly) filters["type"] = listOf("M")
        return Pool("item", filters)
    }

    private fun propertyCode(property: WeaponProperty): String? =
        listOf("A", "F", "H", "L", "LD", "R", "T", "2H", "V").firstOrNull { Keywords.weaponProperty(it) == property }

    /** A spellcasting class, or a subclass that makes its class a caster. */
    private class Caster(
        val scope: Scope,
        val entry: RulesEntry,
        val casting: SpellcastingRules,
        val classId: String,
        /** The classes whose spell lists it picks from. */
        val lists: List<String>,
        val classLevel: Int,
    ) {
        /** 2014 Eldritch Knights and Arcane Tricksters learn most of their spells from two schools. */
        val schools: List<String>? =
            SCHOOLS_BY_SUBCLASS.entries.firstOrNull { entry.id.value.matches(it.key) }?.value
    }

    /** The caster [casting] describes; also records which spell levels it casts and since when. */
    private fun casterOf(
        scope: Scope,
        entry: RulesEntry,
        casting: SpellcastingRules?,
        classId: String,
        classLevel: Int,
        lists: List<String>,
    ): Caster? {
        if (casting == null || spellcastingOf(casting) == null) return null
        castableLevels[classId] = maxSpellLevel(casting, classLevel)
        if (casting.spellbook.isNotEmpty()) spellbookClasses += classId
        return Caster(scope, entry, casting, classId, lists, classLevel)
    }

    /** Spells of the Spells Known column that a class feature lets the player pick from any list (2014 bard). */
    private fun secretsLearned(
        spells: List<SpellAlternative>,
        level: Int,
    ): Int =
        spells
            .flatMap { it.grants }
            .filter { it.type == "known" && it.level == level }
            .sumOf { it.choose?.count ?: 0 }

    /**
     * Cantrips and spells a caster learns at class [level], from its own lists and of the levels its class
     * casts on its own: the slots of a multiclass character do not count. [secrets] of them are picked in
     * another choice. Spells that may be prepared anew at every long rest can be of any level the class
     * casts now, whatever level gave the pick.
     */
    private suspend fun classSpells(
        caster: Caster,
        level: Int,
        secrets: Int,
    ) {
        val casting = caster.casting
        val highest = maxSpellLevel(casting, level)
        for (spellLevel in 1..highest) {
            castableFrom[spellLevel] =
                minOf(castableFrom[spellLevel] ?: MAX_CHARACTER_LEVEL, characterLevel)
        }
        classCantrips(caster, level)
        if (highest == 0) return
        val scope = caster.scope
        val spellsGroup = "${caster.classId}|spells"
        if (CuratedSwaps.spells(casting)) {
            replaceOne(
                scope,
                spellsGroup,
                "swap:spells:$level",
                ChoiceTopic.ClassSpells,
                register = { classSpellChoices[it] = ClassSpellChoice(caster.classId, 1..highest, level) },
            ) { given -> classList(caster, 1..highest, caster.schools.takeUnless { given.anySchool }) }
        }
        mysticArcanum(caster, level)
        val spellbook = casting.spellbook.getOrElse(level - 1) { 0 }
        if (spellbook > 0) {
            val id = scope.id("spellbook:$level")
            classSpellChoices[id] = ClassSpellChoice(caster.classId, 1..highest, level)
            specs += choice(scope, id, ChoiceTopic.Spellbook, spellbook, classList(caster, 1..highest))
        }
        val learned = gain(casting.known, level) + gain(casting.prepared, level) - secrets
        if (learned <= 0) return
        val daily = casting.preparedChange == "longRest"
        val levels = 1..(if (daily) maxSpellLevel(casting, caster.classLevel) else highest)
        val free =
            when {
                caster.schools == null -> 0
                level in FREE_SCHOOL_LEVELS -> learned
                level == THIRD_CASTER_START -> 1
                else -> 0
            }
        val limited = learned - free
        val parts =
            listOf(
                Triple("spells:$level", limited, caster.schools),
                Triple("spells:$level:any", free, null),
            )
        parts.filter { it.second > 0 }.forEach { (path, count, schools) ->
            val id = scope.id(path)
            val fromBook = casting.spellbook.isNotEmpty()
            classSpellChoices[id] =
                ClassSpellChoice(caster.classId, levels, if (daily) caster.classLevel else level, fromBook)
            val options = if (fromBook) emptyList() else classList(caster, levels, schools)
            val label = schools?.joinToString(" / ") { school -> school.replaceFirstChar { it.titlecase() } }
            specs += choice(scope, id, ChoiceTopic.ClassSpells, count, options).copy(label = label)
            val picks = chosen[id].orEmpty().take(count)
            ledger.add(spellsGroup, picks.map { PickLedger.Pick(id, it, anySchool = schools == null) })
        }
    }

    private suspend fun classCantrips(
        caster: Caster,
        level: Int,
    ) {
        val scope = caster.scope
        val group = "${caster.classId}|cantrips"
        val register = { id: ChoiceId ->
            classSpellChoices[id] = ClassSpellChoice(caster.classId, 0..0, level)
        }
        if (CuratedSwaps.cantrips(caster.entry, caster.casting)) {
            replaceOne(
                scope,
                group,
                "swap:cantrips:$level",
                ChoiceTopic.Cantrips,
                register = register,
            ) { classList(caster, 0..0) }
        }
        val cantrips = gain(caster.casting.cantrips, level) + extraCantrips
        extraCantrips = 0
        if (cantrips <= 0) return
        val id = scope.id("cantrips:$level")
        register(id)
        specs += choice(scope, id, ChoiceTopic.Cantrips, cantrips, classList(caster, 0..0))
        ledger.add(group, chosen[id].orEmpty().take(cantrips).map { PickLedger.Pick(id, it) })
    }

    /** The warlock's spells of 6th level and higher, cast once a day without a slot. */
    private suspend fun mysticArcanum(
        caster: Caster,
        level: Int,
    ) {
        val group = "${caster.classId}|arcanum"
        if (CuratedSwaps.arcanum(caster.entry)) {
            replaceOne(
                caster.scope,
                group,
                "swap:arcanum:$level",
                ChoiceTopic.ClassSpells,
                MYSTIC_ARCANUM,
            ) { given -> given.spellLevel?.let { classList(caster, it..it) }.orEmpty() }
        }
        caster.casting.fixedSpells.filter { it.level == level }.forEach { fixed ->
            val id = caster.scope.id("arcanum:$level")
            val options = classList(caster, fixed.spellLevel..fixed.spellLevel)
            specs +=
                choice(caster.scope, id, ChoiceTopic.ClassSpells, fixed.count, options).copy(label = MYSTIC_ARCANUM)
            val picks = chosen[id].orEmpty().take(fixed.count)
            ledger.add(group, picks.map { PickLedger.Pick(id, it, spellLevel = fixed.spellLevel) })
        }
    }

    /** 2024 College of Lore: a bard level may replace one of the two spells of Magical Discoveries. */
    private suspend fun replaceDiscoveries(
        scope: Scope,
        entry: RulesEntry,
        classId: String,
        level: Int,
    ) {
        if (entry.id.value != COLLEGE_OF_LORE) return
        replaceOne(scope, "$classId|discoveries", "swap:discoveries:$level", ChoiceTopic.Spells, entry.name) {
            val levels = (0..(castableLevels[classId] ?: 0)).map(Int::toString)
            resolve(Pool("spell", mapOf("level" to levels, "classes" to listOf("cleric", "druid", "wizard"))))
        }
    }

    /** The spells of [levels] on the caster's lists, of [schools] if given. */
    private suspend fun classList(
        caster: Caster,
        levels: IntRange,
        schools: List<String>? = null,
    ): List<ChoiceOption> {
        val filters =
            mapOf("level" to levels.map(Int::toString), "classes" to caster.lists) +
                if (schools == null) emptyMap() else mapOf("school" to schools)
        return resolve(Pool("spell", filters))
    }

    private fun maxSpellLevel(
        casting: SpellcastingRules,
        level: Int,
    ): Int {
        val slots = casting.slots.getOrNull(level - 1).orEmpty()
        val fromSlots = slots.indexOfLast { it > 0 } + 1
        val fromPact =
            casting.pactSlots
                .getOrNull(level - 1)
                ?.takeIf { it.count > 0 }
                ?.level ?: 0
        return maxOf(fromSlots, fromPact)
    }

    /** What a per-level array adds at [level]: totals by default, or the value itself for gains. */
    private fun gain(
        values: List<Int>,
        level: Int,
        total: Boolean = true,
    ): Int {
        val current = values.getOrElse(level - 1) { 0 }
        return if (total) current - values.getOrElse(level - 2) { 0 } else current
    }

    // Species, backgrounds, feats

    /** Grant keys, ability increases and spells of a species, background, feat or optional feature. */
    suspend fun mapGrants(
        entry: RulesEntry,
        grants: GrantRules,
        abilities: List<AbilityGrant>,
        spells: List<SpellAlternative>,
        levels: IntRange,
        extraSlots: List<OptionSlot> = emptyList(),
        improvement: ClassLevel? = null,
    ): Grants {
        // A feat taken at an improvement has its own choices each time: their ids name the class level.
        val scope =
            if (improvement == null) {
                Scope(entry.id, entry.name)
            } else {
                Scope(entry.id, entry.name, "${improvement.classId}#feat:${improvement.level}:")
            }
        val builder = GrantsBuilder()
        owner = improvement?.let(SpecOwner::Improvement) ?: SpecOwner.Entry(entry.id)
        characterLevel = levels.first
        applyGrants(scope, null, grants, builder)
        abilityIncreases(scope, abilities, builder)
        spells(scope, "spells", spells, entrySpells(levels))
        characterLevel = levels.first
        val copies = if (improvement == null) maxOf(1, copiesOf(entry.id.value)) else 1
        extraSlots.forEach { slot -> specs += slotSpec(scope, "slot:${slot.name}", slot, (slot.count ?: 1) * copies) }
        improvedCantrip(scope, entry, copies)
        return builder.build()
    }

    /** 2024: the invocations that improve "one of your known Warlock cantrips", a different one each time. */
    private suspend fun improvedCantrip(
        scope: Scope,
        entry: RulesEntry,
        copies: Int,
    ) {
        val filter = IMPROVED_CANTRIPS[entry.id.value] ?: return
        val eligible = Pool("spell", mapOf("level" to listOf("0"), "classes" to listOf("warlock")) + filter)
        val held = ledger.heldIn("class:warlock|", "|cantrips")
        specs +=
            choice(
                scope,
                scope.id("cantrip"),
                ChoiceTopic.FeatureOption,
                copies,
                resolve(eligible).filter { it.value in held },
            ).copy(label = entry.name)
    }

    /** The abilities the player raised with the feat [id], taken at [improvement] if given. */
    fun raisedAbilities(
        id: EntryId,
        improvement: ClassLevel?,
    ): Set<Ability> =
        specs
            .filter { it.topic == ChoiceTopic.AbilityIncrease && it.sourceId == id && it.improvement == improvement }
            .flatMap { chosen[it.id].orEmpty() }
            .mapNotNull(Keywords::ability)
            .toSet()

    /** The spell grants of an entry held at the character levels [levels] (from when it was gained until now). */
    private fun entrySpells(levels: IntRange): SpellGrants =
        SpellGrants(
            classId = null,
            classLevel = 1,
            first = true,
            beginsAt = { grant ->
                val castable = grant.spellLevel?.takeIf { it > 0 }?.let { castableFrom[it] ?: Int.MAX_VALUE } ?: 1
                maxOf(grant.level ?: 1, levels.first, castable).takeIf { it <= levels.last }
            },
        )

    private suspend fun abilityIncreases(
        scope: Scope,
        alternatives: List<AbilityGrant>,
        builder: GrantsBuilder,
    ) {
        val grant =
            pickAlternative(scope, "abilities", alternatives) { index, _ -> ChoiceOption("${index + 1}") } ?: return
        grant.second.fixed.forEach { (key, amount) ->
            Keywords.ability(key)?.let { builder.increases[it] = (builder.increases[it] ?: 0) + amount }
        }
        grant.second.choices.forEachIndexed { index, choice ->
            val options = choice.from.mapNotNull(Keywords::ability).map { ChoiceOption(it.id) }
            val byAmount =
                choice.amounts
                    .groupingBy { it }
                    .eachCount()
                    .toSortedMap(compareByDescending { it })
            byAmount.forEach { (amount, count) ->
                specs +=
                    ChoiceSpec(
                        id = scope.id("${grant.first}:$index:+$amount"),
                        topic = ChoiceTopic.AbilityIncrease,
                        count = count,
                        options = options,
                        sourceId = scope.sourceId,
                        sourceName = scope.sourceName,
                        amount = amount,
                        maximum = grant.second.max ?: ABILITY_SCORE_CAP,
                    )
            }
        }
    }

    /**
     * The alternative to apply among [alternatives] with its path: the only one, or the one picked in an
     * [ChoiceTopic.Alternative] choice (then null until it is picked).
     */
    private suspend fun <T> pickAlternative(
        scope: Scope,
        key: String,
        alternatives: List<T>,
        option: suspend (Int, T) -> ChoiceOption,
    ): Pair<String, T>? {
        if (alternatives.isEmpty()) return null
        if (alternatives.size == 1) return key to alternatives.single()
        val spec =
            ChoiceSpec(
                id = scope.id("$key:alt"),
                topic = ChoiceTopic.Alternative,
                count = 1,
                options = alternatives.mapIndexed { index, alternative -> option(index, alternative) },
                sourceId = scope.sourceId,
                sourceName = scope.sourceName,
            )
        specs += spec
        val index = chosen[spec.id]?.firstOrNull()?.toIntOrNull()?.minus(1) ?: return null
        return alternatives.getOrNull(index)?.let { "$key:${index + 1}" to it }
    }

    /** Whose spell grants are mapped, and from which character level each holds (null: not at this level). */
    private class SpellGrants(
        val classId: String?,
        val classLevel: Int,
        val first: Boolean,
        val beginsAt: (SpellGrant) -> Int?,
    )

    /**
     * Spells given outright and spells to pick, from the alternative that applies. [ownList] skips the list
     * of a subclass that is the caster itself: its choices already draw from it.
     */
    private suspend fun spells(
        scope: Scope,
        key: String,
        alternatives: List<SpellAlternative>,
        source: SpellGrants,
        ownList: Boolean = false,
    ) {
        val level = characterLevel
        val picked =
            pickAlternative(scope, key, alternatives) { index, alternative ->
                val spells = alternative.grants.mapNotNull { it.spell }.map(Keywords::nameOf)
                ChoiceOption("${index + 1}", name = alternative.name ?: spells.joinToString(", ").ifEmpty { null })
            } ?: return
        val (path, alternative) = picked
        val abilities =
            alternative.ability
                ?.choose
                .orEmpty()
                .mapNotNull(Keywords::ability)
        if (abilities.isNotEmpty() && source.first) {
            specs +=
                choice(
                    scope,
                    scope.id("$path:ability"),
                    ChoiceTopic.SpellAbility,
                    1,
                    abilities.map { ChoiceOption(it.id) },
                ).copy(label = alternative.name)
        }
        if (source.classId == null) {
            val picked = chosen[scope.id("$path:ability")]?.firstOrNull()
            spellSources[scope.sourceId] =
                SpellSource(
                    ability = (alternative.ability?.fixed ?: picked)?.let(Keywords::ability),
                    raised = alternative.ability?.inherit == true,
                    improvement = (owner as? SpecOwner.Improvement)?.slot,
                )
        }
        alternative.grants.forEachIndexed { index, grant ->
            characterLevel = level
            val from = source.beginsAt(if (grant.type == "expanded") grant.copy(spellLevel = null) else grant)
            if (from == null) return@forEachIndexed
            if (grant.type == "expanded") {
                if (!ownList) expand(grant, source)
                return@forEachIndexed
            }
            characterLevel = from
            grant.spell?.let {
                grantedSpells += GrantedSpell(EntryId(it), scope.sourceId, grant.type, from, source.classId)
            }
            grant.choose?.let {
                pickedSpells(
                    scope,
                    scope.id("$path:$index"),
                    grant.type,
                    it,
                    alternative.name,
                    source,
                )
            }
        }
        characterLevel = level
    }

    /** A choice of [RulesChoice.count] spells given as [type]; a wizard subclass's go into the spellbook. */
    private suspend fun pickedSpells(
        scope: Scope,
        id: ChoiceId,
        type: String,
        choice: RulesChoice,
        label: String?,
        source: SpellGrants,
    ) {
        val cantrips = choice.pools.all { it.pool == "spell" && it.filters["level"] == listOf("0") }
        val classId = source.classId
        val intoSpellbook = !cantrips && type == "known" && classId in spellbookClasses
        val topic =
            when {
                cantrips -> ChoiceTopic.Cantrips
                intoSpellbook -> ChoiceTopic.Spellbook
                else -> ChoiceTopic.Spells
            }
        // A spellbook holds no cantrips, though the data's filter ("no higher than level 2") includes them.
        val offered =
            if (intoSpellbook) {
                choice.copy(
                    pools = choice.pools.map { it.copy(filters = it.filters.mapValues { (_, v) -> v - "0" }) },
                )
            } else {
                choice
            }
        specs += choice(scope, id, topic, choice.count, options(offered)).copy(label = label)
        if (classId == null) return
        if (intoSpellbook) spellbookOwner[id] = classId
        val picks = chosen[id].orEmpty().take(choice.count).map { PickLedger.Pick(id, it) }
        when {
            cantrips || intoSpellbook -> Unit

            // Magical Secrets count as the bard's own spells, which a later level may replace.
            type == "known" -> ledger.add("$classId|spells", picks)

            type == "prepared" -> ledger.add("$classId|discoveries", picks)
        }
    }

    /** Adds the spells of an `expanded` grant to the lists of the class, or of every class. */
    private suspend fun expand(
        grant: SpellGrant,
        source: SpellGrants,
    ) {
        val spell = grant.spell
        val spellLevel = grant.spellLevel
        if (spell != null && spellLevel != null) {
            val option = ChoiceOption(spell, Keywords.nameOf(spell), EntryId(spell))
            expandedSpells += ExpandedSpells(spellLevel, listOf(option), source.classId, source.classLevel)
        }
        val pool = grant.all ?: return
        val castable = source.classId?.let { castableLevels[it] } ?: castableLevels.values.maxOrNull() ?: 0
        // One group per spell level of the pool: the choices take some levels only.
        pool.filters["level"].orEmpty().mapNotNull { it.toIntOrNull() }.filter { it <= castable }.forEach { level ->
            val options = resolve(pool.copy(filters = pool.filters + ("level" to listOf("$level"))))
            expandedSpells += ExpandedSpells(level, options, source.classId, source.classLevel)
        }
    }

    // Grant keys

    private suspend fun applyGrants(
        scope: Scope,
        prefix: String?,
        rules: GrantRules,
        builder: GrantsBuilder,
    ) {
        val path = { key: String -> if (prefix == null) key else "$prefix:$key" }
        grantKey(scope, path("saves"), rules.saves, ChoiceTopic.SavingThrows) { value ->
            Keywords.ability(value)?.let { builder.saves += it }
        }
        grantKey(scope, path("skills"), rules.skills, ChoiceTopic.Skills) { value ->
            Keywords.skill(value)?.let { builder.skills += it }
        }
        grantKey(scope, path("expertise"), rules.expertise, ChoiceTopic.Expertise) {}
        grantKey(scope, path("armor"), rules.armor, ChoiceTopic.Proficiencies) { value ->
            Keywords.armorTraining(value)?.let { builder.armor += it }
        }
        grantKey(scope, path("weapons"), rules.weapons, ChoiceTopic.Weapons, allPools = { pool ->
            weaponProficiency(pool)?.let { builder.weapons += it }
        }) { value ->
            val category = Keywords.weaponCategory(value)
            when {
                category != null -> builder.weapons += WeaponProficiency.Category(category)
                ':' in value -> builder.weapons += WeaponProficiency.Specific(value)
            }
        }
        grantKey(scope, path("tools"), rules.tools, ChoiceTopic.Tools) { builder.tools += it }
        grantKey(scope, path("languages"), rules.languages, ChoiceTopic.Languages) { builder.languages += it }
        grantKey(scope, path("skillsToolsLanguages"), rules.skillsToolsLanguages, null) { value ->
            val skill = Keywords.skill(value)
            when {
                skill != null -> builder.skills += skill
                value.startsWith("language:") -> builder.languages += value
                else -> builder.tools += value
            }
        }
        grantKey(scope, path("feats"), rules.feats, ChoiceTopic.Feats) { value ->
            builder.features += FeatureId(value)
            takeFeatures(listOf(value))
        }
        listOf(
            "resist" to rules.resist,
            "immune" to rules.immune,
            "vulnerable" to rules.vulnerable,
            "conditionImmune" to rules.conditionImmune,
        ).forEach { (key, alternatives) -> grantKey(scope, path(key), alternatives, ChoiceTopic.Resistances) {} }
    }

    private fun weaponProficiency(pool: Pool): WeaponProficiency? {
        val category = pool.filters["weaponCategory"]?.singleOrNull()?.let(Keywords::weaponCategory) ?: return null
        val properties =
            pool.filters["properties"]
                .orEmpty()
                .mapNotNull(Keywords::weaponProperty)
                .toSet()
        return if (properties.isEmpty()) {
            WeaponProficiency.Category(category)
        } else {
            WeaponProficiency.CategoryWithProperty(category, properties)
        }
    }

    /**
     * One grant key: the alternative that applies (merging alternatives that are each a single choice of the
     * same size into one choice), its [fixed] values, pools given in full ([allPools]) and its choices as specs.
     * A null [topic] is decided from the pools of each choice (the mixed `skillsToolsLanguages`).
     */
    private suspend fun grantKey(
        scope: Scope,
        key: String,
        alternatives: List<GrantSet>,
        topic: ChoiceTopic?,
        allPools: (Pool) -> Unit = {},
        fixed: (String) -> Unit,
    ) {
        if (alternatives.isEmpty()) return
        val merged = mergeSingleChoices(alternatives)
        val picked =
            if (merged != null) {
                key to merged
            } else {
                pickAlternative(scope, key, alternatives) { index, set -> alternativeOption(index, set) } ?: return
            }
        val (path, set) = picked
        set.fixed.forEach(fixed)
        set.all.forEach(allPools)
        set.choices.forEachIndexed { index, choice ->
            val choiceTopic = topic ?: topicOf(choice)
            val expertiseOfProficiencies =
                choiceTopic == ChoiceTopic.Expertise && choice.pools.any { it.pool == "skill" }
            val spec =
                ChoiceSpec(
                    id = scope.id("$path:$index"),
                    topic = choiceTopic,
                    count = choice.count,
                    options = if (expertiseOfProficiencies) emptyList() else options(choice),
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                    anyOption = expertiseOfProficiencies,
                )
            specs += spec
            if (choiceTopic == ChoiceTopic.Feats) takeFeatures(chosen[spec.id].orEmpty())
        }
    }

    private fun mergeSingleChoices(alternatives: List<GrantSet>): GrantSet? {
        if (alternatives.size == 1) return alternatives.single()
        val singles =
            alternatives.map { set -> set.choices.singleOrNull()?.takeIf { set.fixed.isEmpty() && set.all.isEmpty() } }
        if (singles.any { it == null }) return null
        val choices = singles.filterNotNull()
        if (choices.map { it.count }.distinct().size != 1) return null
        return GrantSet(
            choices =
                listOf(RulesChoice(choices.first().count, choices.flatMap { it.from }, choices.flatMap { it.pools })),
        )
    }

    private suspend fun alternativeOption(
        index: Int,
        set: GrantSet,
    ): ChoiceOption {
        val parts = set.fixed.map { if (':' in it) Keywords.nameOf(it) else it } + set.choices.map { "${it.count}×" }
        return ChoiceOption("${index + 1}", name = parts.joinToString(", "))
    }

    private fun topicOf(choice: RulesChoice): ChoiceTopic {
        val listed = choice.from.map { if (Keywords.skill(it) != null) "skill" else it.substringBefore(':') }
        val kinds = choice.pools.map { it.pool }.toSet() + listed
        return when {
            kinds == setOf("skill") -> ChoiceTopic.Skills
            kinds == setOf("item") -> ChoiceTopic.Tools
            kinds == setOf("language") -> ChoiceTopic.Languages
            kinds == setOf("skill", "item") -> ChoiceTopic.SkillsOrTools
            else -> ChoiceTopic.Proficiencies
        }
    }

    /** The options of a choice: its listed values and the members of its pools, without duplicates. */
    private suspend fun options(choice: RulesChoice): List<ChoiceOption> =
        (choice.from.map(::optionOf) + choice.pools.flatMap { resolve(it) }).distinctBy { it.value }

    private fun optionOf(value: String): ChoiceOption =
        when {
            Keywords.skill(value) != null -> ChoiceOption.of(checkNotNull(Keywords.skill(value)), edition)
            ':' in value -> ChoiceOption(value, Keywords.nameOf(value), EntryId(value))
            else -> ChoiceOption(value)
        }

    // Equipment

    /** Starting equipment of the first class: its groups, or (2014) starting gold instead. */
    suspend fun classEquipment(
        entry: RulesEntry,
        equipment: ClassEquipment,
    ) {
        val scope = Scope(entry.id, entry.name)
        owner = SpecOwner.ClassStart(entry.id.value)
        characterLevel = 1
        val gold = equipment.goldAlternative
        if (gold != null) {
            val mode =
                ChoiceSpec(
                    id = scope.id("equipment"),
                    topic = ChoiceTopic.EquipmentMode,
                    count = 1,
                    options =
                        listOf(ChoiceOption(ChoiceTopic.EQUIPMENT_ITEMS), ChoiceOption(ChoiceTopic.EQUIPMENT_GOLD)),
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                )
            specs += mode
            if (chosen[mode.id]?.firstOrNull() == ChoiceTopic.EQUIPMENT_GOLD) {
                startsWithGold = true
                val amount =
                    ChoiceSpec(
                        id = scope.id("gold"),
                        topic = ChoiceTopic.Gold,
                        count = 1,
                        options = emptyList(),
                        sourceId = scope.sourceId,
                        sourceName = scope.sourceName,
                        label = "${gold.dice} × ${gold.multiplier}",
                        anyOption = true,
                    )
                specs += amount
                chosen[amount.id]?.firstOrNull()?.toIntOrNull()?.let { coinsCp += it * CP_PER_GP }
                return
            }
        }
        equipmentGroups(scope, equipment.groups)
    }

    /**
     * A background's starting equipment (contract §11.6); nothing when the character starts with gold, which
     * in 2014 takes the place of the equipment of both class and background. Map the class first.
     */
    suspend fun backgroundEquipment(
        entry: RulesEntry,
        groups: List<EquipmentGroup>,
    ) {
        if (startsWithGold) return
        owner = SpecOwner.Entry(entry.id)
        characterLevel = 1
        equipmentGroups(Scope(entry.id, entry.name), groups)
    }

    private suspend fun equipmentGroups(
        scope: Scope,
        groups: List<EquipmentGroup>,
    ) {
        groups.forEachIndexed { index, group ->
            group.fixed.forEachIndexed { item, line -> addItem(scope, "equipment:$index:fixed:$item", line) }
            if (group.options.isEmpty()) return@forEachIndexed
            val spec =
                ChoiceSpec(
                    id = scope.id("equipment:$index"),
                    topic = ChoiceTopic.EquipmentOption,
                    count = 1,
                    options =
                        group.options.map { option ->
                            ChoiceOption(
                                value = option.label,
                                name = option.label.uppercase(),
                                items = option.items.mapNotNull(::contentLine),
                                coinsCp = option.items.sumOf { (it.valueCp ?: 0) * it.quantity },
                            )
                        },
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                )
            specs += spec
            val picked = chosen[spec.id]?.firstOrNull()
            val option = group.options.firstOrNull { it.label == picked } ?: return@forEachIndexed
            option.items.forEachIndexed { item, line -> addItem(scope, "equipment:$index:${option.label}:$item", line) }
        }
    }

    /** An item of an equipment option as listed before it is picked; money is counted apart. */
    private fun contentLine(item: EquipmentItem): ItemLine? {
        val id = item.item
        val special = item.special
        return when {
            id != null -> ItemLine(EntryId(id), item.name ?: Keywords.nameOf(id), item.quantity)
            special != null -> ItemLine(null, special, item.quantity)
            item.pools.isNotEmpty() -> ItemLine(null, "", item.quantity, unpicked = true)
            else -> null
        }
    }

    private suspend fun addItem(
        scope: Scope,
        path: String,
        item: EquipmentItem,
    ) {
        item.valueCp?.let { coinsCp += it * item.quantity }
        item.item?.let { id ->
            val name = item.name ?: Keywords.nameOf(id)
            inventory += ItemLine(EntryId(id), name, item.quantity, item.containsCp ?: NO_COINS)
            coinsCp += item.containsCp ?: NO_COINS
        }
        item.special?.let { inventory += ItemLine(null, it, item.quantity) }
        if (item.pools.isNotEmpty()) {
            val spec =
                ChoiceSpec(
                    id = scope.id(path),
                    topic = ChoiceTopic.EquipmentItem,
                    count = 1,
                    options = item.pools.flatMap { resolve(it) }.distinctBy { it.value },
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                )
            specs += spec
            val picked = chosen[spec.id]?.firstOrNull()
            inventory +=
                if (picked == null) {
                    ItemLine(null, "", item.quantity, unpicked = true)
                } else {
                    ItemLine(EntryId(picked), Keywords.nameOf(picked), item.quantity)
                }
        }
    }

    companion object {
        const val CP_PER_GP = 100
        private const val DEFAULT_SUBCLASS_LEVEL = 3
        private const val COMMON_2024 = "language:common|xphb"
        private const val STARTING_LANGUAGES = 2

        private const val EPIC_BOON = "EB"
        private const val MYSTIC_ARCANUM = "Mystic Arcanum"
        private const val COLLEGE_OF_LORE = "subclass:lore|bard|xphb|xphb"

        /** Their Weapon Mastery takes "Simple or Martial Melee weapons". */
        private val MELEE_MASTERY_CLASSES = setOf("barbarian", "shaman")

        /** The schools 2014 third casters learn from, except for the spells learned at these class levels. */
        private val SCHOOLS_BY_SUBCLASS =
            mapOf(
                Regex("""subclass:eldritch knight\|.*\|phb""") to listOf("abjuration", "evocation"),
                Regex("""subclass:arcane trickster\|.*\|phb""") to listOf("enchantment", "illusion"),
            )
        private val FREE_SCHOOL_LEVELS = setOf(8, 14, 20)

        /** One of the three spells learned first is free too. */
        private const val THIRD_CASTER_START = 3

        private val damageTypes =
            listOf(
                "acid",
                "bludgeoning",
                "cold",
                "fire",
                "force",
                "lightning",
                "necrotic",
                "piercing",
                "poison",
                "psychic",
                "radiant",
                "slashing",
                "thunder",
            )

        /** 2024 invocations that improve a cantrip, with the facets the cantrip must have. */
        private val IMPROVED_CANTRIPS =
            mapOf(
                "optfeature:agonizing blast|xphb" to mapOf("damage" to damageTypes),
                "optfeature:eldritch spear|xphb" to mapOf("damage" to damageTypes),
                "optfeature:repelling blast|xphb" to mapOf("attack" to listOf("melee", "ranged")),
            )

        /** Invocations a warlock can take more than once. */
        val REPEATABLE_FEATURES = IMPROVED_CANTRIPS.keys + "optfeature:lessons of the first ones|xphb"

        /** The engine's armour for an item's rules, if it is armour. */
        fun armorOf(
            entry: RulesEntry,
            rules: ItemRules,
            facts: ItemFacts,
        ): Armor? {
            val armor = rules.armor ?: return null
            val category = Keywords.armorCategory(armor.category) ?: return null
            return Armor(
                id = entry.id.value,
                category = category,
                baseArmorClass = armor.ac,
                dexterityCap = armor.dexCap ?: category.defaultDexterityCap,
                strengthRequirement = armor.strength,
                magicBonus = CuratedItems.ownArmorClass(entry, rules),
                requiresAttunement = facts.requiresAttunement,
                trainsWearer = CuratedItems.trainsWearer(entry),
            )
        }

        /** The engine's shield for an item's rules, if it is a shield. */
        fun shieldOf(
            entry: RulesEntry,
            rules: ItemRules,
            facts: ItemFacts,
        ): Shield? {
            val shield = rules.shield ?: return null
            val bonus = CuratedItems.ownArmorClass(entry, rules)
            return Shield(entry.id.value, shield.ac + bonus, magicBonus = bonus, facts.requiresAttunement)
        }

        /** The engine's weapon for an item's rules, if it is a weapon of a known category. */
        fun weaponOf(
            entry: RulesEntry,
            rules: ItemRules,
            facts: ItemFacts,
        ): Weapon? {
            val weapon = rules.weapon ?: return null
            val category = weapon.category?.let(Keywords::weaponCategory) ?: return null
            return Weapon(
                id = entry.id.value,
                category = category,
                ranged = weapon.ranged,
                damage = weapon.damage ?: "0",
                properties = weapon.properties.mapNotNull(Keywords::weaponProperty).toSet(),
                magicBonus = rules.bonuses["weaponAttack"] ?: 0,
                damageBonus = rules.bonuses["weaponDamage"] ?: 0,
                baseId = rules.baseItem,
                damageType = weapon.damageType?.takeIf { weapon.damage != null },
                versatileDamage = weapon.versatileDamage,
                requiresAttunement = facts.requiresAttunement,
                magic = facts.magic,
            )
        }
    }
}

/** The ability score minimums to multiclass into or out of a class (contract §11.4 `multiclass`). */
internal fun multiclassRequirement(rules: ClassRules): AbilityRequirement =
    AbilityRequirement(
        rules.multiclass
            ?.requirements
            .orEmpty()
            .map { minimums ->
                minimums.mapNotNull { (key, value) -> Keywords.ability(key)?.let { it to value } }.toMap()
            },
    )
