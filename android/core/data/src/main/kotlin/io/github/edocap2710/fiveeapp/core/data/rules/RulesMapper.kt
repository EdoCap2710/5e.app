package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.AbilityGrant
import io.github.edocap2710.fiveeapp.core.model.rules.ArmorRules
import io.github.edocap2710.fiveeapp.core.model.rules.ClassEquipment
import io.github.edocap2710.fiveeapp.core.model.rules.ClassRules
import io.github.edocap2710.fiveeapp.core.model.rules.EquipmentGroup
import io.github.edocap2710.fiveeapp.core.model.rules.EquipmentItem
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
import io.github.edocap2710.fiveeapp.core.model.rules.WeaponRules
import io.github.edocap2710.fiveeapp.core.rules.ABILITY_SCORE_CAP
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityRequirement
import io.github.edocap2710.fiveeapp.core.rules.Armor
import io.github.edocap2710.fiveeapp.core.rules.ArmorCategory
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.CasterProgression
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassDefinition
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Grants
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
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
    /** `known`, `prepared` or `innate` (contract §11.2). */
    val type: String,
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

    data class ClassLevel(
        val classId: String,
        val level: Int,
    ) : SpecOwner

    data class SubclassLevel(
        val subclassId: String,
        val level: Int,
    ) : SpecOwner

    /** A species, background, feat or optional feature. */
    data class Entry(
        val id: EntryId,
    ) : SpecOwner
}

/**
 * Maps the rules data of entries onto the engine's definitions and the builder's [ChoiceSpec]s. Choice
 * ids are `<entry id>#<path>`, stable for a given entry, so picks stored in a character stay valid.
 *
 * The mapping depends on picks already made ([chosen]): the grants of a chosen alternative, the items of
 * a chosen equipment option and the options of prepared spells (the spellbook's spells) are only known
 * then. [resolve] lists the members of a pool.
 */
internal class RulesMapper(
    private val chosen: Map<ChoiceId, List<String>>,
    /** Source, as written in ids, of the core book of the character's edition: `phb` or `xphb`. */
    private val coreBook: String,
    private val resolve: suspend (Pool) -> List<ChoiceOption>,
) {
    /** Which definition's grants carry each choice, so the engine knows it. */
    val owners = mutableMapOf<ChoiceId, SpecOwner>()
    private var owner: SpecOwner = SpecOwner.Entry(EntryId(""))

    /** Every choice offered, in mapping order; adding one records its [owners] entry. */
    val specs: MutableList<ChoiceSpec> =
        object : ArrayList<ChoiceSpec>() {
            override fun add(element: ChoiceSpec): Boolean {
                owners.putIfAbsent(element.id, owner)
                return super.add(element)
            }
        }

    /** Feats and optional features whose own definitions the catalog needs. */
    val featureIds = linkedSetOf<String>()
    val grantedSpells = mutableListOf<GrantedSpell>()
    val inventory = mutableListOf<ItemLine>()
    var coinsCp = 0
        private set

    private class Scope(
        val sourceId: EntryId,
        val sourceName: String,
    ) {
        fun id(path: String): ChoiceId = ChoiceId("${sourceId.value}#$path")
    }

    /** Accumulates grant values of one source. */
    private class GrantsBuilder {
        val saves = linkedSetOf<Ability>()
        val skills = linkedSetOf<Skill>()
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
     * A class at [classLevel]. Proficiencies and their choices are those of a [first] class or of a
     * multiclass; features are listed for every level, choices only up to [classLevel].
     */
    suspend fun mapClass(
        entry: RulesEntry,
        rules: ClassRules,
        classLevel: Int,
        first: Boolean,
    ): ClassDefinition {
        val scope = Scope(entry.id, entry.name)
        val starting = GrantsBuilder()
        val multiclass = GrantsBuilder()
        owner = SpecOwner.ClassStart(entry.id.value)
        if (first) {
            rules.saves.mapNotNullTo(starting.saves, Keywords::ability)
            applyGrants(scope, "proficiencies", rules.proficiencies, starting)
        } else {
            rules.multiclass?.let { applyGrants(scope, "multiclass", it.proficiencies, multiclass) }
        }
        val progression =
            (1..MAX_CHARACTER_LEVEL)
                .associateWith { level ->
                    val builder = GrantsBuilder()
                    val gained = rules.features.filter { it.level == level && !it.optional }
                    gained.forEach { builder.features += FeatureId(it.id) }
                    if (level <= classLevel) {
                        owner = SpecOwner.ClassLevel(entry.id.value, level)
                        gained.forEach { featureGrant(scope, it.id, builder) }
                        optionSlots(scope, rules.optionalFeatures + rules.featSlots, level)
                        weaponMasteries(scope, rules.weaponMasteries, level, starting.weapons)
                        rules.spellcasting?.let { classSpells(scope, entry.name, it, level) }
                        spells(scope, "spells", rules.spells, level)
                    }
                    builder.build()
                }.filterValues { it != Grants() }
        val spellcasting =
            rules.spellcasting?.let { casting ->
                val ability = Keywords.ability(casting.ability)
                val progressionKind = Keywords.progression(casting.progression)
                if (ability == null || progressionKind == null) {
                    null
                } else {
                    Spellcasting(ability, progressionKind, firstCastingLevel(casting))
                }
            }
        return ClassDefinition(
            id = entry.id.value,
            hitDie = HitDie.entries.firstOrNull { it.sides == rules.hitDie } ?: HitDie.D8,
            startingGrants = starting.build(),
            multiclassRequirement =
                AbilityRequirement(
                    rules.multiclass
                        ?.requirements
                        .orEmpty()
                        .map(::abilityMinimums),
                ),
            multiclassGrants = multiclass.build(),
            spellcasting = spellcasting,
            subclassLevel = rules.subclassLevels.firstOrNull() ?: DEFAULT_SUBCLASS_LEVEL,
            abilityScoreImprovementLevels = rules.asiLevels.toSet(),
            progression = progression,
        )
    }

    /** The subclass of [classId] (the class id the character's levels use), at [classLevel]. */
    suspend fun mapSubclass(
        entry: RulesEntry,
        rules: SubclassRules,
        classId: String,
        classLevel: Int,
    ): SubclassDefinition {
        val scope = Scope(entry.id, entry.name)
        val progression =
            (1..MAX_CHARACTER_LEVEL)
                .associateWith { level ->
                    val builder = GrantsBuilder()
                    val gained = rules.features.filter { it.level == level && !it.optional }
                    gained.forEach { builder.features += FeatureId(it.id) }
                    if (level <= classLevel) {
                        owner = SpecOwner.SubclassLevel(entry.id.value, level)
                        gained.forEach { featureGrant(scope, it.id, builder) }
                        optionSlots(scope, rules.optionalFeatures + rules.featSlots, level)
                        spells(scope, "spells", rules.spells, level)
                    }
                    builder.build()
                }.filterValues { it != Grants() }
        val spellcasting =
            rules.spellcasting?.let { casting ->
                val ability = Keywords.ability(casting.ability)
                val kind = Keywords.progression(casting.progression)
                if (ability == null || kind == null) null else Spellcasting(ability, kind, firstCastingLevel(casting))
            }
        return SubclassDefinition(entry.id.value, classId, progression, spellcasting)
    }

    private fun firstCastingLevel(casting: SpellcastingRules): Int {
        val bySlots = casting.slots.indexOfFirst { slots -> slots.any { it > 0 } }
        val byPact = casting.pactSlots.indexOfFirst { it.count > 0 }
        return listOf(bySlots, byPact).filter { it >= 0 }.minOrNull()?.plus(1) ?: 1
    }

    private fun abilityMinimums(minimums: Map<String, Int>): Map<Ability, Int> =
        minimums.mapNotNull { (key, value) -> Keywords.ability(key)?.let { it to value } }.toMap()

    /** What a feature gives only in prose ([CuratedGrants]): values into [builder], picks as choices. */
    private suspend fun featureGrant(
        scope: Scope,
        featureId: String,
        builder: GrantsBuilder,
    ) {
        val grant = CuratedGrants.of(EntryId(featureId)) ?: return
        curated(scope, featureId, grant, builder)
        if (grant.options.isEmpty()) return
        val spec =
            choice(
                scope,
                ChoiceId("$featureId#option"),
                ChoiceTopic.FeatureOption,
                1,
                grant.options.keys.map {
                    ChoiceOption(it, name = it)
                },
            ).copy(label = Keywords.nameOf(featureId))
        specs += spec
        grant.options[chosen[spec.id]?.firstOrNull()]?.let { curated(scope, featureId, it, builder) }
    }

    private suspend fun curated(
        scope: Scope,
        featureId: String,
        grant: FeatureGrant,
        builder: GrantsBuilder,
    ) {
        // `classfeature:<name>|<class>|<class source>|…`: PHB or XPHB, whose items and languages are meant.
        val book = featureId.split('|').getOrNull(2)
        builder.armor += grant.armor
        builder.weapons += grant.weapons
        builder.skills += grant.skills
        grant.tools.forEach { builder.tools += "item:$it|$book" }
        val languages = grant.languages.map { "language:$it|$book" }
        builder.languages += languages
        extraCantrips += grant.extraCantrips
        val skillOptions = { skills: List<Skill> -> skills.map { skillOption(it, coreBook) } }
        if (grant.skillCount > 0) {
            val id = ChoiceId("$featureId#skills")
            specs += choice(scope, id, ChoiceTopic.Skills, grant.skillCount, skillOptions(grant.skillOptions))
        }
        if (grant.expertiseCount > 0) {
            val id = ChoiceId("$featureId#expertise")
            specs +=
                choice(scope, id, ChoiceTopic.Expertise, grant.expertiseCount, skillOptions(grant.expertiseOptions))
                    .copy(anyOption = grant.expertiseOptions.isEmpty())
        }
        if (grant.languageCount > 0) {
            val options = resolve(grant.languagePool).filter { it.value !in languages }
            specs +=
                choice(scope, ChoiceId("$featureId#languages"), ChoiceTopic.Languages, grant.languageCount, options)
        }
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
        val options = resolve(Pool("feat", mapOf("category" to listOf("O"))))
        val spec = choice(scope, scope.id("feats:origin"), ChoiceTopic.Feats, 1, options)
        specs += spec
        featureIds += chosen[spec.id].orEmpty()
    }

    /**
     * Adds the spells that the species, background, feats and subclass put on the character's class list
     * (`expanded` grants, contract §11.2) to the class's own spell choices of the same spell levels.
     */
    fun withExpandedSpells(specs: List<ChoiceSpec>): List<ChoiceSpec> {
        if (expandedSpells.isEmpty()) return specs
        return specs.map { spec ->
            val levels = classSpellLevels[spec.id] ?: return@map spec
            val book = if (spec.topic == ChoiceTopic.ClassSpells) spellbookPicks[spec.sourceId] else null
            val added =
                expandedSpells
                    .filter { it.level in levels }
                    .flatMap { it.options }
                    .filter { book == null || it.value in book }
            spec.copy(options = (spec.options + added).distinctBy { it.value })
        }
    }

    private class ExpandedSpells(
        val level: Int,
        val options: List<ChoiceOption>,
    )

    private val expandedSpells = mutableListOf<ExpandedSpells>()

    /** The spell levels each choice of a class's own spells takes. */
    private val classSpellLevels = mutableMapOf<ChoiceId, IntRange>()

    /** For classes with a spellbook, the spells picked for it: prepared spells come from there. */
    private val spellbookPicks = mutableMapOf<EntryId, Set<String>>()
    private var extraCantrips = 0

    /** New picks of option slots at class [level]: the increase of `known` over the previous level. */
    private suspend fun optionSlots(
        scope: Scope,
        slots: List<OptionSlot>,
        level: Int,
    ) {
        slots.forEach { slot ->
            val gained = slot.known.getOrElse(level - 1) { 0 } - slot.known.getOrElse(level - 2) { 0 }
            if (gained > 0) {
                specs += slotSpec(scope, "slot:${slot.name}:$level", slot, gained)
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
            ChoiceSpec(
                id = scope.id(path),
                topic = ChoiceTopic.OptionalFeatures,
                count = count,
                options = resolve(slot.pool),
                sourceId = scope.sourceId,
                sourceName = scope.sourceName,
                label = slot.name,
            )
        chosen[spec.id].orEmpty().forEach { featureIds += it }
        return spec
    }

    /** 2024 weapon masteries: kinds of weapons the class is proficient with. */
    private suspend fun weaponMasteries(
        scope: Scope,
        masteries: List<Int>,
        level: Int,
        proficiencies: Set<WeaponProficiency>,
    ) {
        val gained = masteries.getOrElse(level - 1) { 0 } - masteries.getOrElse(level - 2) { 0 }
        if (gained <= 0) return
        val pools =
            proficiencies.mapNotNull { proficiency ->
                when (proficiency) {
                    is WeaponProficiency.Category -> {
                        weaponPool(proficiency.category, emptySet())
                    }

                    is WeaponProficiency.CategoryWithProperty -> {
                        weaponPool(proficiency.category, proficiency.properties)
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
        specs +=
            ChoiceSpec(
                id = scope.id("masteries:$level"),
                topic = ChoiceTopic.WeaponMastery,
                count = gained,
                options = (specific + pools.flatMap { resolve(it) }).distinctBy { it.value }.sortedBy { it.name },
                sourceId = scope.sourceId,
                sourceName = scope.sourceName,
            )
    }

    private fun weaponPool(
        category: WeaponCategory,
        properties: Set<WeaponProperty>,
    ): Pool {
        val filters =
            mutableMapOf(
                "weapon" to listOf("true"),
                "weaponCategory" to listOf(category.name.lowercase()),
                "origin" to listOf("base"),
                "magic" to listOf("false"),
            )
        if (properties.isNotEmpty()) filters["properties"] = properties.mapNotNull(::propertyCode)
        return Pool("item", filters)
    }

    private fun propertyCode(property: WeaponProperty): String? =
        listOf("A", "F", "H", "L", "LD", "R", "T", "2H", "V").firstOrNull { Keywords.weaponProperty(it) == property }

    /** Cantrips and spells a class learns at class [level], filtered by the class's spell list. */
    private suspend fun classSpells(
        scope: Scope,
        className: String,
        casting: SpellcastingRules,
        level: Int,
    ) {
        val maxSpellLevel = maxSpellLevel(casting, level)
        val classFilter = "classes" to listOf(className.lowercase())
        val cantrips = gain(casting.cantrips, level) + extraCantrips
        extraCantrips = 0
        if (cantrips > 0) {
            classSpellLevels[scope.id("cantrips:$level")] = 0..0
            specs +=
                ChoiceSpec(
                    id = scope.id("cantrips:$level"),
                    topic = ChoiceTopic.Cantrips,
                    count = cantrips,
                    options = resolve(Pool("spell", mapOf("level" to listOf("0"), classFilter))),
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                )
        }
        if (maxSpellLevel == 0) return
        val levelFilter = "level" to (1..maxSpellLevel).map { it.toString() }
        val spellPool = Pool("spell", mapOf(levelFilter, classFilter))
        val spellbook = gain(casting.spellbook, level, total = false)
        if (spellbook > 0) {
            classSpellLevels[scope.id("spellbook:$level")] = 1..maxSpellLevel
            specs +=
                ChoiceSpec(
                    id = scope.id("spellbook:$level"),
                    topic = ChoiceTopic.Spellbook,
                    count = spellbook,
                    options = resolve(spellPool),
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                )
        }
        val learned = gain(casting.known, level) + gain(casting.prepared, level)
        if (learned > 0) {
            classSpellLevels[scope.id("spells:$level")] = 1..maxSpellLevel
            val inBook =
                if (casting.spellbook.isEmpty()) {
                    null
                } else {
                    val picked =
                        chosen
                            .filterKeys { it.value.startsWith("${scope.sourceId.value}#spellbook:") }
                            .values
                            .flatten()
                            .toSet()
                    spellbookPicks[scope.sourceId] = picked
                    resolve(spellPool).filter { it.value in picked }
                }
            specs +=
                ChoiceSpec(
                    id = scope.id("spells:$level"),
                    topic = ChoiceTopic.ClassSpells,
                    count = learned,
                    options = inBook ?: resolve(spellPool),
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                )
        }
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
        characterLevel: Int,
        extraSlots: List<OptionSlot> = emptyList(),
    ): Grants {
        val scope = Scope(entry.id, entry.name)
        val builder = GrantsBuilder()
        owner = SpecOwner.Entry(entry.id)
        applyGrants(scope, null, grants, builder)
        abilityIncreases(scope, abilities, builder)
        spells(scope, "spells", spells, characterLevel)
        extraSlots.forEach { slot -> specs += slotSpec(scope, "slot:${slot.name}", slot, slot.count ?: 1) }
        return builder.build()
    }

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

    private suspend fun spells(
        scope: Scope,
        key: String,
        alternatives: List<SpellAlternative>,
        level: Int,
    ) {
        val picked =
            pickAlternative(scope, key, alternatives) { index, alternative ->
                ChoiceOption("${index + 1}", name = alternative.name)
            } ?: return
        val (path, alternative) = picked
        val choose =
            alternative.ability
                ?.choose
                .orEmpty()
                .mapNotNull(Keywords::ability)
        alternative.grants.filter { it.type == "expanded" && (it.level ?: 1) == level }.forEach { expand(it) }
        val gained =
            alternative.grants.withIndex().filter { (_, grant) ->
                grant.type != "expanded" && (grant.level ?: 1) == level && (grant.spellLevel ?: 1) <= 1
            }
        if (choose.isNotEmpty() && level == 1) {
            specs +=
                ChoiceSpec(
                    id = scope.id("$path:ability"),
                    topic = ChoiceTopic.SpellAbility,
                    count = 1,
                    options = choose.map { ChoiceOption(it.id) },
                    sourceId = scope.sourceId,
                    sourceName = scope.sourceName,
                    label = alternative.name,
                )
        }
        gained.forEach { (index, grant) ->
            grant.spell?.let { grantedSpells += GrantedSpell(EntryId(it), scope.sourceId, grant.type) }
            grant.choose?.let { choice ->
                val cantrips = choice.pools.all { it.pool == "spell" && it.filters["level"] == listOf("0") }
                specs +=
                    ChoiceSpec(
                        id = scope.id("$path:$index"),
                        topic = if (cantrips) ChoiceTopic.Cantrips else ChoiceTopic.Spells,
                        count = choice.count,
                        options = options(choice),
                        sourceId = scope.sourceId,
                        sourceName = scope.sourceName,
                        label = alternative.name,
                    )
            }
        }
    }

    private suspend fun expand(grant: SpellGrant) {
        val spellLevel = grant.spellLevel
        val spell = grant.spell
        val pool = grant.all
        if (spell != null && spellLevel != null) {
            val option = ChoiceOption(spell, Keywords.nameOf(spell), EntryId(spell))
            expandedSpells += ExpandedSpells(spellLevel, listOf(option))
        }
        // One group per spell level of the pool: the choices take some levels only.
        pool?.filters?.get("level").orEmpty().mapNotNull { it.toIntOrNull() }.forEach { level ->
            val filters = checkNotNull(pool).filters + ("level" to listOf(level.toString()))
            if (level <=
                BUILDER_SPELL_LEVEL
            ) {
                expandedSpells += ExpandedSpells(level, resolve(pool.copy(filters = filters)))
            }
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
            featureIds += value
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
            if (choiceTopic == ChoiceTopic.Feats) chosen[spec.id].orEmpty().forEach { featureIds += it }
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
            Keywords.skill(value) != null -> skillOption(checkNotNull(Keywords.skill(value)), coreBook)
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

    /** A background's starting equipment (contract §11.6). */
    suspend fun backgroundEquipment(
        entry: RulesEntry,
        groups: List<EquipmentGroup>,
    ) {
        owner = SpecOwner.Entry(entry.id)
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
        /** A skill as an option, linked to its entry in the core book [book]. */
        fun skillOption(
            skill: Skill,
            book: String,
        ): ChoiceOption = ChoiceOption(skill.id, entryId = EntryId("skill:${skill.id.replace('-', ' ')}|$book"))

        const val CP_PER_GP = 100
        private const val DEFAULT_SUBCLASS_LEVEL = 3
        private const val COMMON_2024 = "language:common|xphb"
        private const val STARTING_LANGUAGES = 2

        /** Highest spell level a level 1 character picks; larger expanded pools are not listed. */
        private const val BUILDER_SPELL_LEVEL = 1

        /** The engine's armour for an item's rules, if it is armour. */
        fun armorOf(
            id: EntryId,
            rules: ItemRules,
        ): Armor? {
            val armor = rules.armor ?: return null
            return armor(id, armor, rules.bonuses["ac"] ?: 0)
        }

        /** The engine's shield for an item's rules, if it is a shield. */
        fun shieldOf(
            id: EntryId,
            rules: ItemRules,
        ): Shield? = rules.shield?.let { Shield(id.value, it.ac + (rules.bonuses["ac"] ?: 0)) }

        /** The engine's weapon for an item's rules, if it is a weapon of a known category. */
        fun weaponOf(
            id: EntryId,
            rules: ItemRules,
        ): Weapon? = rules.weapon?.let { weapon(id, it, rules.bonuses["weaponAttack"] ?: 0) }

        private fun armor(
            id: EntryId,
            rules: ArmorRules,
            bonus: Int,
        ): Armor? {
            val category = Keywords.armorCategory(rules.category) ?: return null
            return Armor(
                id = id.value,
                category = category,
                baseArmorClass = rules.ac,
                dexterityCap = rules.dexCap ?: category.defaultDexterityCap,
                strengthRequirement = rules.strength,
                magicBonus = bonus,
            )
        }

        private fun weapon(
            id: EntryId,
            rules: WeaponRules,
            bonus: Int,
        ): Weapon? {
            val category = rules.category?.let(Keywords::weaponCategory) ?: return null
            return Weapon(
                id = id.value,
                category = category,
                ranged = rules.ranged,
                damage = rules.damage ?: "0",
                properties = rules.properties.mapNotNull(Keywords::weaponProperty).toSet(),
                magicBonus = bonus,
            )
        }
    }
}
