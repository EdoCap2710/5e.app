package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.rules.BackgroundRules
import io.github.edocap2710.fiveeapp.core.model.rules.ClassRules
import io.github.edocap2710.fiveeapp.core.model.rules.FeatRules
import io.github.edocap2710.fiveeapp.core.model.rules.GrantRules
import io.github.edocap2710.fiveeapp.core.model.rules.ItemRules
import io.github.edocap2710.fiveeapp.core.model.rules.OptFeatureRules
import io.github.edocap2710.fiveeapp.core.model.rules.Pool
import io.github.edocap2710.fiveeapp.core.model.rules.Prerequisite
import io.github.edocap2710.fiveeapp.core.model.rules.RaceRules
import io.github.edocap2710.fiveeapp.core.model.rules.SubclassRules
import io.github.edocap2710.fiveeapp.core.model.rules.decodeRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.Armor
import io.github.edocap2710.fiveeapp.core.rules.ArmorCategory
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.BackgroundDefinition
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceDefinition
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassDefinition
import io.github.edocap2710.fiveeapp.core.rules.CuratedEffects
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.FeatDefinition
import io.github.edocap2710.fiveeapp.core.rules.FeatureEffect
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Grants
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.RulesCatalog
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesEngine
import io.github.edocap2710.fiveeapp.core.rules.Shield
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeciesDefinition
import io.github.edocap2710.fiveeapp.core.rules.SubclassDefinition
import io.github.edocap2710.fiveeapp.core.rules.Weapon
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A feature, feat or trait as the builder shows it: a name and the entry that describes it. */
data class FeatureLabel(
    val name: String,
    val entryId: EntryId?,
)

/**
 * The rules of one character: the engine's catalog of everything its log refers to, the curated effects
 * of its features, and the choices it offers with their options. Recomputed from the log by
 * [CharacterRulesLoader]: the choices offered depend on picks (an equipment option, an alternative).
 */
data class CharacterRules(
    val catalog: RulesCatalog,
    val effects: Map<FeatureId, FeatureEffect>,
    /** Choices in the order of their sources: classes, subclasses, species, background, then feats. */
    val choices: List<ChoiceSpec>,
    /** Every loaded entry by id (classes, species, background, feats, items, …), for names and links. */
    val entries: Map<EntryId, RulesEntry>,
    val featureLabels: Map<FeatureId, FeatureLabel>,
    val grantedSpells: List<GrantedSpell>,
    /** Starting equipment from the picked equipment options. */
    val inventory: List<ItemLine>,
    /** Starting coins, in copper pieces. */
    val coinsCp: Int,
    /** Senses of the species in feet (`darkvision`, …). */
    val senses: Map<String, Int>,
) {
    fun engine(): RulesEngine = RulesEngine(catalog, effects)

    fun evaluate(log: CharacterLog): Evaluation = engine().evaluate(log)

    /**
     * What the character wears and wields from [inventory]: the best armour and the shield it is trained in,
     * and every weapon.
     */
    fun suggestedEquipment(evaluation: Evaluation): Decision.Equip {
        val training = evaluation.sheet.proficiencies.armor
        val ids = inventory.mapNotNull { it.entryId?.value }
        val armor =
            ids
                .mapNotNull { catalog.armor[it] }
                .filter { trainingFor(it) in training }
                .maxByOrNull { it.baseArmorClass + it.magicBonus }
        val shield = ids.firstNotNullOfOrNull { catalog.shields[it] }?.takeIf { ArmorTraining.Shield in training }
        val weapons = ids.filter { it in catalog.weapons }.distinct()
        return Decision.Equip(armor?.id, shield?.id, weapons)
    }

    private fun trainingFor(armor: Armor): ArmorTraining =
        when (armor.category) {
            ArmorCategory.Light -> ArmorTraining.Light
            ArmorCategory.Medium -> ArmorTraining.Medium
            ArmorCategory.Heavy -> ArmorTraining.Heavy
        }

    companion object {
        val Empty =
            CharacterRules(
                catalog = RulesCatalog(),
                effects = CuratedEffects.registry,
                choices = emptyList(),
                entries = emptyMap(),
                featureLabels = emptyMap(),
                grantedSpells = emptyList(),
                inventory = emptyList(),
                coinsCp = 0,
                senses = emptyMap(),
            )
    }
}

/**
 * Builds [CharacterRules] for character logs from the content database. Entries and pools are read
 * lazily, only for what a log refers to, and cached for the loader's lifetime (one per builder screen).
 * Pools follow [ContentVisibility]: the user's edition and enabled books, merged rows keeping their
 * preferred version.
 */
class CharacterRulesLoader(
    private val source: RulesSource,
) {
    private val mutex = Mutex()
    private val entryCache = mutableMapOf<EntryId, RulesEntry?>()
    private val poolCache = mutableMapOf<Pair<Pool, ContentVisibility>, List<ChoiceOption>>()
    private val titleCache = mutableMapOf<EntryId, List<String>>()

    /** The rules of [log], with pools listed under [visibility]. */
    suspend fun load(
        log: CharacterLog,
        visibility: ContentVisibility,
    ): CharacterRules =
        mutex.withLock {
            Loading(log, visibility).run()
        }

    /** The entries of [ids] that exist, from the cache when they were read before. */
    suspend fun entries(ids: Collection<EntryId>): Map<EntryId, RulesEntry> =
        mutex.withLock {
            fetch(ids)
        }

    private suspend fun fetch(ids: Collection<EntryId>): Map<EntryId, RulesEntry> {
        val missing = ids.filter { it !in entryCache }
        if (missing.isNotEmpty()) {
            val found = source.entries(missing)
            missing.forEach { entryCache[it] = found[it] }
        }
        return ids.mapNotNull { id -> entryCache[id]?.let { id to it } }.toMap()
    }

    private suspend fun members(
        pool: Pool,
        visibility: ContentVisibility,
    ): List<ChoiceOption> =
        poolCache.getOrPut(pool to visibility) {
            when (pool.pool) {
                "skill" -> {
                    Skill.entries.map { ChoiceOption.of(it, editionOf(visibility)) }
                }

                else -> {
                    val kind = Kind.fromId(pool.pool)
                    val sources = pool.filters["source"]?.map { it.lowercase() }?.toSet()
                    val filter =
                        EntryFilter(values = pool.filters.filterKeys { it != "source" }.mapValues { it.value.toSet() })
                    source
                        .members(kind, filter, visibility)
                        .filter { sources == null || it.source.lowercase() in sources }
                        .map { ChoiceOption(it.id.value, it.name, it.id, it.source) }
                }
            }
        }

    private inner class Loading(
        private val log: CharacterLog,
        private val visibility: ContentVisibility,
    ) {
        private val classic = log.edition == RulesEdition.Edition2014
        private val chosen: Map<ChoiceId, List<String>> =
            log.decisions.filterIsInstance<Decision.MakeChoice>().associate { it.choiceId to it.options }
        private val mapper = RulesMapper(chosen, log.edition) { pool -> members(pool, visibility) }
        private val classes = mutableListOf<ClassDefinition>()
        private val subclasses = mutableListOf<SubclassDefinition>()
        private val species = mutableListOf<SpeciesDefinition>()
        private val backgrounds = mutableListOf<BackgroundDefinition>()
        private val feats = mutableMapOf<FeatureId, FeatDefinition>()
        private val labels = mutableMapOf<FeatureId, FeatureLabel>()
        private var senses: Map<String, Int> = emptyMap()

        suspend fun run(): CharacterRules {
            val levels = log.decisions.filterIsInstance<Decision.GainClassLevel>()
            val classLevels = levels.groupingBy { it.classId }.eachCount()
            val subclassIds =
                log.decisions.filterIsInstance<Decision.ChooseSubclass>().associate {
                    it.classId to
                        it.subclassId
                }
            val speciesId =
                log.decisions
                    .filterIsInstance<Decision.ChooseSpecies>()
                    .lastOrNull()
                    ?.speciesId
            val backgroundId =
                log.decisions
                    .filterIsInstance<Decision.ChooseBackground>()
                    .lastOrNull()
                    ?.backgroundId
            val characterLevel = levels.size.coerceAtLeast(1)
            fetch(
                (classLevels.keys + subclassIds.values + listOfNotNull(speciesId, backgroundId)).map(::EntryId),
            )

            classLevels.keys.forEachIndexed { index, classId ->
                mapClass(
                    classId,
                    classLevels.getValue(classId),
                    first =
                        index == 0,
                )
            }
            subclassIds.forEach { (classId, subclassId) -> mapSubclass(classId, subclassId, classLevels[classId] ?: 0) }
            speciesId?.let { mapSpecies(EntryId(it), characterLevel) }
            backgroundId?.let { mapBackground(EntryId(it), characterLevel) }
            mapFeats(log.decisions, characterLevel)
            val items = mapItems()
            fetchGrantedNames()
            val choices =
                withNames(
                    filterByPrerequisites(mapper.withExpandedSpells(mapper.specs.distinctBy { it.id }), characterLevel),
                )
            val inventory = withItemNames(mapper.inventory)
            val namedChoices =
                choices.map { spec ->
                    if (spec.options.none { it.items.isNotEmpty() }) {
                        spec
                    } else {
                        spec.copy(options = spec.options.map { it.copy(items = withItemNames(it.items)) })
                    }
                }
            val owned =
                choices.groupBy { mapper.owners[it.id] }.mapValues { (_, specs) ->
                    specs.map(ChoiceSpec::toDefinition)
                }
            return CharacterRules(
                catalog =
                    RulesCatalog(
                        classes =
                            classes.mapIndexed { index, definition ->
                                definition.withChoices(
                                    owned,
                                    first =
                                        index == 0,
                                )
                            },
                        subclasses = subclasses.map { it.withChoices(owned) },
                        species =
                            species.map {
                                it.copy(
                                    grants = it.grants.with(owned[SpecOwner.Entry(EntryId(it.id))]),
                                )
                            },
                        backgrounds =
                            backgrounds.map {
                                it.copy(
                                    grants = it.grants.with(owned[SpecOwner.Entry(EntryId(it.id))]),
                                )
                            },
                        feats =
                            feats.values.map {
                                it.copy(
                                    grants = it.grants.with(owned[SpecOwner.Entry(EntryId(it.id.value))]),
                                )
                            },
                        armor = items.armor,
                        shields = items.shields,
                        weapons = items.weapons,
                    ),
                effects = effects(),
                choices = namedChoices,
                entries = entryCache.mapNotNull { (id, entry) -> entry?.let { id to it } }.toMap(),
                featureLabels = labels + featureLabels(),
                grantedSpells = mapper.grantedSpells.toList(),
                inventory = inventory,
                coinsCp = mapper.coinsCp,
                senses = senses,
            )
        }

        private suspend fun mapClass(
            classId: String,
            level: Int,
            first: Boolean,
        ) {
            val entry = entryCache[EntryId(classId)] ?: return
            val rules = entry.rules?.let { decodeRules<ClassRules>(it) } ?: return
            val definition = mapper.mapClass(entry, rules, level, first)
            // A choice the class offers but the engine never sees (equipment) is still part of its grants.
            classes += definition
            if (first) rules.equipment?.let { mapper.classEquipment(entry, it) }
        }

        private suspend fun mapSubclass(
            classId: String,
            subclassId: String,
            level: Int,
        ) {
            val entry = entryCache[EntryId(subclassId)] ?: return
            val rules = entry.rules?.let { decodeRules<SubclassRules>(it) } ?: SubclassRules()
            subclasses += mapper.mapSubclass(entry, rules, classId, level)
        }

        private suspend fun mapSpecies(
            id: EntryId,
            level: Int,
        ) {
            val entry = entryCache[id] ?: return
            val json = entry.rules
            val rules = json?.let { decodeRules<RaceRules>(it) } ?: RaceRules()
            val grantRules = json?.let { decodeRules<GrantRules>(it) } ?: GrantRules()
            // 2024: species give no ability increases, even those of older books; the background does.
            val abilities = if (classic) rules.abilities else emptyList()
            val own = mapper.mapGrants(entry, grantRules, abilities, rules.spells, level)
            val grants = if (classic) own else mapper.startingLanguages(entry, own)
            val titles = titleCache.getOrPut(id) { source.sectionTitles(id) }
            val traits = CuratedFeatures.speciesEffects(entry.name, entry.edition, titles)
            traits.forEach { (trait, name) -> labels[trait] = FeatureLabel(name, id) }
            senses = rules.senses
            species +=
                SpeciesDefinition(
                    id = id.value,
                    sizes =
                        rules.size
                            .mapNotNull(Keywords::size)
                            .toSet()
                            .ifEmpty { setOf(Size.Medium) },
                    speed = rules.speed["walk"] ?: DEFAULT_SPEED,
                    grants = grants.copy(features = grants.features + traits.keys),
                )
        }

        private suspend fun mapBackground(
            id: EntryId,
            level: Int,
        ) {
            val entry = entryCache[id] ?: return
            val json = entry.rules
            val rules = json?.let { decodeRules<BackgroundRules>(it) } ?: BackgroundRules()
            val grantRules = json?.let { decodeRules<GrantRules>(it) } ?: GrantRules()
            val weighted =
                rules.abilities
                    .flatMap { grant -> grant.choices.flatMap { it.from } }
                    .mapNotNull(Keywords::ability)
                    .toSet()
            // 2024, "Backgrounds and Species from Older Books": a background without increases lets the player
            // raise any ability, and one without a feat gives an Origin feat. In 2014 the species raises them.
            val options =
                when {
                    classic -> emptySet()
                    weighted.isEmpty() -> Ability.entries.toSet()
                    else -> weighted
                }
            val own = mapper.mapGrants(entry, grantRules, emptyList(), rules.spells, level)
            if (!classic && grantRules.feats.isEmpty()) mapper.originFeat(entry)
            backgrounds += BackgroundDefinition(id.value, options, own)
            mapper.backgroundEquipment(entry, rules.equipment)
        }

        /** Feats and optional features the character has or picked, and what they in turn grant, until none is new. */
        private suspend fun mapFeats(
            decisions: List<Decision>,
            level: Int,
        ) {
            decisions
                .filterIsInstance<Decision.ImproveAbilities>()
                .mapNotNull { (it.improvement as? Improvement.Feat)?.featId?.value }
                .forEach { mapper.featureIds += it }
            repeat(MAX_FEAT_DEPTH) {
                val pending = mapper.featureIds.map(::FeatureId).filter { it !in feats }
                if (pending.isEmpty()) return
                fetch(pending.map { EntryId(it.value) })
                pending.forEach { id ->
                    val entry = entryCache[EntryId(id.value)]
                    feats[id] = entry?.let { mapFeat(it, level) } ?: FeatDefinition(id)
                }
            }
        }

        private suspend fun mapFeat(
            entry: RulesEntry,
            level: Int,
        ): FeatDefinition {
            val json = entry.rules
            val grantRules = json?.let { decodeRules<GrantRules>(it) } ?: GrantRules()
            val definition =
                if (entry.kind == Kind.OptFeature) {
                    val rules = json?.let { decodeRules<OptFeatureRules>(it) } ?: OptFeatureRules()
                    val grants =
                        mapper.mapGrants(
                            entry,
                            grantRules,
                            emptyList(),
                            rules.spells,
                            level,
                            rules.optionalFeatures + rules.featSlots,
                        )
                    FeatDefinition(FeatureId(entry.id.value), grants)
                } else {
                    val rules = json?.let { decodeRules<FeatRules>(it) } ?: FeatRules()
                    val grants =
                        mapper.mapGrants(
                            entry,
                            grantRules,
                            rules.abilities,
                            rules.spells,
                            level,
                            rules.optionalFeatures + rules.featSlots,
                        )
                    FeatDefinition(FeatureId(entry.id.value), grants, rules.repeatable)
                }
            return definition
        }

        /** Loads the tools, languages and weapons the definitions grant, so the sheet can name them. */
        private suspend fun fetchGrantedNames() {
            val grants =
                classes.flatMap { listOf(it.startingGrants, it.multiclassGrants) + it.progression.values } +
                    species.map { it.grants } +
                    backgrounds.map { it.grants } +
                    feats.values.map { it.grants }
            val ids =
                grants.flatMap { grant ->
                    grant.tools + grant.languages +
                        grant.weapons.filterIsInstance<WeaponProficiency.Specific>().map { it.weaponId }
                } + chosen.values.flatten()
            fetch(ids.filter { ':' in it }.map(::EntryId) + mapper.grantedSpells.map { it.spellId })
        }

        private inner class Items(
            val armor: List<Armor>,
            val shields: List<Shield>,
            val weapons: List<Weapon>,
        )

        /** Armour, shields and weapons of the inventory and of the equipped items. */
        private suspend fun mapItems(): Items {
            val equipped =
                log.decisions
                    .filterIsInstance<Decision.Equip>()
                    .lastOrNull()
                    ?.let {
                        listOfNotNull(it.armorId, it.shieldId) + it.weaponIds
                    }.orEmpty()
            val ids = (mapper.inventory.mapNotNull { it.entryId } + equipped.map(::EntryId)).distinct()
            val entries = fetch(ids)
            val rules = entries.mapNotNull { (id, entry) -> entry.rules?.let { id to decodeRules<ItemRules>(it) } }
            return Items(
                armor = rules.mapNotNull { (id, item) -> RulesMapper.armorOf(id, item) },
                shields = rules.mapNotNull { (id, item) -> RulesMapper.shieldOf(id, item) },
                weapons = rules.mapNotNull { (id, item) -> RulesMapper.weaponOf(id, item) },
            )
        }

        /** Options of feats and optional features whose prerequisites the character does not meet are dropped. */
        private suspend fun filterByPrerequisites(
            specs: List<ChoiceSpec>,
            level: Int,
        ): List<ChoiceSpec> {
            val checked = specs.filter { it.topic == ChoiceTopic.Feats || it.topic == ChoiceTopic.OptionalFeatures }
            if (checked.isEmpty()) return specs
            val entries = fetch(checked.flatMap { spec -> spec.options.mapNotNull { it.entryId } })
            val context = prerequisiteContext(level)
            return specs.map { spec ->
                if (spec !in checked) return@map spec
                spec.copy(
                    options =
                        spec.options.filter { option ->
                            val json = option.entryId?.let { entries[it] }?.rules ?: return@filter true
                            val prerequisites =
                                if (option.entryId.value.startsWith("optfeature:")) {
                                    decodeRules<OptFeatureRules>(json).prerequisites
                                } else {
                                    decodeRules<FeatRules>(json).prerequisites
                                }
                            Prerequisites.met(prerequisites, context)
                        },
                )
            }
        }

        private fun prerequisiteContext(level: Int): Prerequisites.Context {
            val scores =
                log.decisions
                    .filterIsInstance<Decision.SetAbilityScores>()
                    .lastOrNull()
                    ?.scores
            val classNames =
                classes.associate { definition ->
                    (entryCache[EntryId(definition.id)]?.name?.lowercase() ?: definition.id) to
                        log.decisions.count { it is Decision.GainClassLevel && it.classId == definition.id }
                }
            val armor = (
                classes
                    .firstOrNull()
                    ?.startingGrants
                    ?.armor
                    .orEmpty() + species.flatMap { it.grants.armor }
            )
            val features =
                classes.flatMap { definition ->
                    val classLevel =
                        log.decisions.count {
                            it is Decision.GainClassLevel && it.classId == definition.id
                        }
                    definition.progression
                        .filterKeys { it <= classLevel }
                        .values
                        .flatMap { it.features }
                }
            val weapons =
                classes
                    .firstOrNull()
                    ?.startingGrants
                    ?.weapons
                    .orEmpty()
            return Prerequisites.Context(
                level = level,
                classLevels = classNames,
                scores = scores,
                speciesName = species.firstOrNull()?.let { entryCache[EntryId(it.id)]?.name?.lowercase() },
                armor = armor.toSet(),
                martialWeapons = weapons.any { it is WeaponProficiency.Category && it.category.name == "Martial" },
                caster = classes.any { it.spellcasting != null },
                featureNames = features.map { Keywords.nameOf(it.value).lowercase() }.toSet(),
            )
        }

        /** Names of entry options from the database, instead of the ones derived from their ids. */
        private suspend fun withNames(specs: List<ChoiceSpec>): List<ChoiceSpec> {
            val ids = specs.flatMap { spec -> spec.options.filter { it.source == null }.mapNotNull { it.entryId } }
            if (ids.isEmpty()) return specs
            val entries = fetch(ids)
            return specs.map { spec ->
                spec.copy(
                    options =
                        spec.options.map { option ->
                            val entry = option.entryId?.takeIf { option.source == null }?.let { entries[it] }
                            if (entry == null) option else option.copy(name = entry.name, source = entry.source)
                        },
                )
            }
        }

        private suspend fun withItemNames(lines: List<ItemLine>): List<ItemLine> {
            val entries = fetch(lines.mapNotNull { it.entryId })
            return lines.map { line ->
                val id = line.entryId ?: return@map line
                val name = entries[id]?.name
                // A name the data gives (a "prayer book" that is a book) is kept.
                if (name != null && line.name == Keywords.nameOf(id.value)) line.copy(name = name) else line
            }
        }

        private suspend fun featureLabels(): Map<FeatureId, FeatureLabel> {
            val ids =
                (
                    classes.flatMap { definition -> definition.progression.values.flatMap { it.features } } +
                        subclasses.flatMap { definition -> definition.progression.values.flatMap { it.features } } +
                        feats.keys
                ).filter { ':' in it.value }
            val entries = fetch(ids.map { EntryId(it.value) })
            return ids.associateWith { id ->
                val entry = entries[EntryId(id.value)]
                FeatureLabel(entry?.name ?: Keywords.nameOf(id.value), entry?.id)
            }
        }

        /** The registry, plus each entry feature that maps onto a curated effect under its own id. */
        private fun effects(): Map<FeatureId, FeatureEffect> {
            val registry = CuratedEffects.registry
            val ids =
                classes.flatMap { definition -> definition.progression.values.flatMap { it.features } } +
                    subclasses.flatMap { definition -> definition.progression.values.flatMap { it.features } } +
                    feats.keys
            return registry +
                ids.mapNotNull { id ->
                    CuratedFeatures.effectIdOf(EntryId(id.value))?.let { curated ->
                        registry[curated]?.let { id to it }
                    }
                }
        }
    }

    private companion object {
        const val DEFAULT_SPEED = 30

        /** Feats that grant feats that grant feats: deep enough for any real chain. */
        const val MAX_FEAT_DEPTH = 5
    }
}

/**
 * The prerequisites (contract §11.2) the builder checks for the options of feats and optional features.
 * Free text counts as met (the entry shows it); what the builder does not track yet counts as unmet.
 */
internal object Prerequisites {
    data class Context(
        val level: Int,
        /** Levels by lowercase class name. */
        val classLevels: Map<String, Int>,
        val scores: AbilityScores?,
        val speciesName: String?,
        val armor: Set<ArmorTraining>,
        val martialWeapons: Boolean,
        val caster: Boolean,
        /** Lowercase names of the class features the character has. */
        val featureNames: Set<String>,
    )

    /** True if any alternative holds; no prerequisites always hold. */
    fun met(
        alternatives: List<Prerequisite>,
        context: Context,
    ): Boolean = alternatives.isEmpty() || alternatives.any { met(it, context) }

    private fun met(
        prerequisite: Prerequisite,
        context: Context,
    ): Boolean {
        val level =
            prerequisite.level?.let { minimum ->
                val reached = prerequisite.className?.let { context.classLevels[it] ?: 0 } ?: context.level
                reached >= minimum
            } ?: (prerequisite.className == null || prerequisite.className in context.classLevels)
        val abilities =
            prerequisite.abilities.isEmpty() ||
                context.scores == null ||
                prerequisite.abilities.any { minimums ->
                    minimums.all { (key, minimum) ->
                        Ability.fromId(key)?.let { context.scores[it] >= minimum } ?: true
                    }
                }
        val casting = prerequisite.spellcasting.isEmpty() || context.caster
        val features = context.featureNames.containsAll(prerequisite.features)
        val races =
            prerequisite.races.isEmpty() ||
                prerequisite.races.any { race -> context.speciesName?.startsWith(race.name) == true }
        val proficiencies =
            prerequisite.proficiencies.isEmpty() ||
                prerequisite.proficiencies.any { proficiency ->
                    val armor = proficiency["armor"]?.toString()?.trim('"')?.let(Keywords::armorTraining)
                    val weapon = proficiency["weapon"]?.toString()?.trim('"')
                    (armor == null || armor in context.armor) && (weapon != "martial" || context.martialWeapons)
                }
        // Pact boons, patrons, other feats and known spells are not tracked yet: such options are not offered.
        val unreachable =
            prerequisite.pact != null ||
                prerequisite.patron != null ||
                prerequisite.feats.isNotEmpty() ||
                prerequisite.optionalFeatures.isNotEmpty() ||
                prerequisite.spells.isNotEmpty() ||
                prerequisite.spellPools.isNotEmpty() ||
                prerequisite.subclass != null
        return level && abilities && casting && features && races && proficiencies && !unreachable
    }
}

private fun Grants.with(choices: List<ChoiceDefinition>?): Grants =
    if (choices.isNullOrEmpty()) this else copy(choices = this.choices + choices)

/** The class with the choices of [owned] in its starting (or multiclass) grants and in its levels. */
private fun ClassDefinition.withChoices(
    owned: Map<SpecOwner?, List<ChoiceDefinition>>,
    first: Boolean,
): ClassDefinition {
    val start = owned[SpecOwner.ClassStart(id)]
    val levels =
        owned.keys
            .filterIsInstance<SpecOwner.ClassLevel>()
            .filter { it.classId == id }
            .map { it.level }
    val progression =
        (progression.keys + levels).associateWith { level ->
            (progression[level] ?: Grants()).with(owned[SpecOwner.ClassLevel(id, level)])
        }
    return copy(
        startingGrants = if (first) startingGrants.with(start) else startingGrants,
        multiclassGrants = if (first) multiclassGrants else multiclassGrants.with(start),
        progression = progression,
    )
}

private fun SubclassDefinition.withChoices(owned: Map<SpecOwner?, List<ChoiceDefinition>>): SubclassDefinition {
    val levels =
        owned.keys
            .filterIsInstance<SpecOwner.SubclassLevel>()
            .filter { it.subclassId == id }
            .map { it.level }
    return copy(
        progression =
            (progression.keys + levels).associateWith { level ->
                (progression[level] ?: Grants()).with(owned[SpecOwner.SubclassLevel(id, level)])
            },
    )
}

/** The rules edition whose content [visibility] prefers. */
private fun editionOf(visibility: ContentVisibility): RulesEdition =
    if (visibility.edition == Edition.Classic) RulesEdition.Edition2014 else RulesEdition.Edition2024
