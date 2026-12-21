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
import io.github.edocap2710.fiveeapp.core.rules.AbilityRequirement
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.Armor
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.BackgroundDefinition
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.CharacterSheet
import io.github.edocap2710.fiveeapp.core.rules.ChoiceDefinition
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassDefinition
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.CuratedEffects
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.FeatDefinition
import io.github.edocap2710.fiveeapp.core.rules.FeatureEffect
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Grants
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.ItemDefinition
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier
import io.github.edocap2710.fiveeapp.core.rules.RulesCatalog
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesEngine
import io.github.edocap2710.fiveeapp.core.rules.Shield
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeciesDefinition
import io.github.edocap2710.fiveeapp.core.rules.SubclassDefinition
import io.github.edocap2710.fiveeapp.core.rules.Weapon
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import io.github.edocap2710.fiveeapp.core.rules.inventory
import io.github.edocap2710.fiveeapp.core.rules.withInventory
import io.github.edocap2710.fiveeapp.core.rules.withoutEquipment
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A feature, feat or trait as the builder shows it: a name and the entry that describes it. */
data class FeatureLabel(
    val name: String,
    val entryId: EntryId?,
)

/** An Ability Score Improvement the character has at the class level [slot]: +2, +1 to two, or one of [feats]. */
data class ImprovementSpec(
    val slot: ClassLevel,
    /** The character level that brings it. */
    val level: Int,
    val className: String,
    /** The feats whose prerequisites the character meets at that level. */
    val feats: List<ChoiceOption>,
)

/** A class the character could take next, and the ability score minimums that keep it from multiclassing. */
data class ClassCandidate(
    val id: EntryId,
    /** Classes whose requirement is not met: the new one and those the character already has. */
    val unmet: List<UnmetRequirement> = emptyList(),
) {
    val available: Boolean get() = unmet.isEmpty()
}

data class UnmetRequirement(
    val className: String,
    val requirement: AbilityRequirement,
)

/** A spell the character has: picked in [choice], or given by [sourceName] when that is null. */
data class KnownSpell(
    val id: EntryId,
    val sourceName: String,
    /** The class it belongs to, if any: the same class never needs a spell twice. */
    val classId: String?,
    val choice: ChoiceId?,
    /** Only written in a spellbook. */
    val inSpellbook: Boolean = false,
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
    val improvements: List<ImprovementSpec> = emptyList(),
    /** The facts of every item the character has. */
    val itemFacts: Map<EntryId, ItemFacts> = emptyMap(),
) {
    fun engine(): RulesEngine = RulesEngine(catalog, effects)

    fun evaluate(log: CharacterLog): Evaluation = engine().evaluate(log.carrying(inventoryOf(log)))

    private fun CharacterLog.carrying(carried: Inventory) = if (inventory == null) withInventory(carried) else this

    /**
     * What the character carries: the inventory the player keeps or, until it is changed for the first time, the
     * starting equipment ([inventory], [coinsCp]) with what [Decision.Equip] wears and wields of it.
     */
    fun inventoryOf(log: CharacterLog): Inventory {
        log.inventory?.let { return it }
        val equip = log.decisions.filterIsInstance<Decision.Equip>().lastOrNull() ?: Decision.Equip()
        val equipped = (listOfNotNull(equip.armorId, equip.shieldId) + equip.weaponIds).toMutableSet()
        // The same thing from two sources (a robe of the class and of the background) goes on one line.
        val starting =
            inventory
                .filterNot { it.unpicked }
                .groupBy { it.entryId to it.name }
                .map { (item, lines) ->
                    val (id, name) = item
                    InventoryLine(
                        key = 0,
                        itemId = id?.value,
                        // A name of its own (a "prayer book" that is a book) is kept.
                        name = name.takeIf { id == null || it != entries[id]?.name },
                        quantity = lines.sumOf { it.quantity },
                        inUse = id != null && equipped.remove(id.value),
                    )
                }
        // Worn before, but no longer part of the starting equipment after an update of the content.
        val missing = equipped.map { InventoryLine(key = 0, itemId = it, inUse = true) }
        return Inventory(
            lines = (starting + missing).mapIndexed { index, line -> line.copy(key = index + 1) },
            coins = Coins.ofCopper(coinsCp),
        )
    }

    /** The options of [spec] the character still has in [log]: its picks but those replaced at a later level. */
    fun heldPicks(
        spec: ChoiceSpec,
        log: CharacterLog,
    ): List<String> = log.picks[spec.id].orEmpty().filter { it !in spec.replaced }

    /** Every spell and cantrip the character has in [log], picked or given, replaced ones left out. */
    fun knownSpells(log: CharacterLog): List<KnownSpell> =
        choices.filter { it.topic in SPELL_TOPICS }.flatMap { spec ->
            val classId = classOf(spec.sourceId)
            heldPicks(spec, log).map {
                val book = spec.topic == ChoiceTopic.Spellbook
                KnownSpell(EntryId(it), spec.sourceName, classId, spec.id, book)
            }
        } +
            grantedSpells.map { granted ->
                val source = entries[granted.sourceId]?.name ?: Keywords.nameOf(granted.sourceId.value)
                KnownSpell(granted.spellId, source, granted.classId, choice = null)
            }

    /**
     * Spells the character has from more than one source, with the names of the sources: a wasted pick. A
     * prepared spell of the same class's spellbook is not one, and versions of a spell count as one.
     */
    fun repeatedSpells(log: CharacterLog): Map<EntryId, List<String>> =
        knownSpells(log)
            .filterNot { it.inSpellbook }
            .groupBy { it.id.value.substringBefore('|') }
            .values
            .filter { it.size > 1 }
            .flatMap { known -> known.map { it.id to known.map(KnownSpell::sourceName) } }
            .toMap()

    /** The class that [sourceId] is, or is a subclass of; null for other sources. */
    fun classOf(sourceId: EntryId): String? =
        sourceId.value.takeIf { it in catalog.classes } ?: catalog.subclasses[sourceId.value]?.classId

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
                .filter { it.training in training }
                .maxByOrNull { it.baseArmorClass + it.magicBonus }
        val shield = ids.firstNotNullOfOrNull { catalog.shields[it] }?.takeIf { ArmorTraining.Shield in training }
        val weapons = ids.filter { it in catalog.weapons }.distinct()
        return Decision.Equip(armor?.id, shield?.id, weapons)
    }

    companion object {
        /** Choices whose picks are spells the character then has. */
        val SPELL_TOPICS =
            setOf(ChoiceTopic.Spells, ChoiceTopic.Cantrips, ChoiceTopic.ClassSpells, ChoiceTopic.Spellbook)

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

/** The picks of every choice in the log, those stored with a feat of an improvement included. */
val CharacterLog.picks: Map<ChoiceId, List<String>>
    get() =
        decisions.filterIsInstance<Decision.MakeChoice>().associate { it.choiceId to it.options } +
            decisions
                .filterIsInstance<Decision.ImproveAbilities>()
                .mapNotNull { (it.improvement as? Improvement.Feat)?.choices }
                .flatMap { it.entries }
                .associate { it.key to it.value }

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
    private val prerequisiteCache = mutableMapOf<EntryId, OptionRules>()
    private val factsCache = mutableMapOf<EntryId, ItemFacts>()

    /** The rules of [log], with pools listed under [visibility] and the books the character already uses. */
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

    /**
     * Which of the classes [candidates] the character of [log] could take its next level in, by the
     * multiclass requirements of its scores now (contract §11.4 `multiclass`). Classes without multiclass
     * rules (sidekicks) and other versions of a class it already has are left out.
     */
    suspend fun nextClasses(
        log: CharacterLog,
        candidates: List<EntryId>,
        visibility: ContentVisibility,
    ): List<ClassCandidate> {
        val current = log.levels.map { it.classId }.distinct()
        if (current.isEmpty()) return candidates.map { ClassCandidate(it) }
        val scores =
            load(log, visibility)
                // Items that raise a score do not count for what the character itself can do.
                .evaluate(log.withoutEquipment())
                .sheet.abilities
                .mapValues { it.value.score.value }
        val abilityScores = AbilityScores.of(*Ability.entries.map { scores.getValue(it) }.toIntArray())
        return mutex.withLock {
            val entries = fetch(candidates + current.map(::EntryId))
            val unmet = { id: EntryId ->
                val entry = entries[id]
                val requirement = entry?.rules?.let { multiclassRequirement(decodeRules<ClassRules>(it)) }
                if (requirement == null || requirement.isMetBy(abilityScores)) {
                    null
                } else {
                    UnmetRequirement(entry.name, requirement)
                }
            }
            val currentNames = current.mapNotNull { entries[EntryId(it)]?.name }.toSet()
            val unmetNow = current.mapNotNull { unmet(EntryId(it)) }
            current.map { ClassCandidate(EntryId(it)) } +
                candidates
                    .filter { id ->
                        val entry = entries[id]
                        val rules = entry?.rules?.let { decodeRules<ClassRules>(it) }
                        id.value !in current && rules?.multiclass != null && entry.name !in currentNames
                    }.map { ClassCandidate(it, listOfNotNull(unmet(it)) + unmetNow) }
        }
    }

    /** What the prerequisites of a feat or optional feature need to know about it. */
    private class OptionRules(
        val prerequisites: List<Prerequisite>,
        val category: String? = null,
    )

    /** The prerequisites of the feats and optional features [ids], decoded once. */
    private suspend fun prerequisites(ids: Collection<EntryId>): Map<EntryId, OptionRules> {
        val entries = fetch(ids.filter { it !in prerequisiteCache })
        entries.forEach { (id, entry) ->
            val json = entry.rules
            prerequisiteCache[id] =
                when {
                    json == null -> {
                        OptionRules(emptyList())
                    }

                    entry.kind == Kind.OptFeature -> {
                        OptionRules(decodeRules<OptFeatureRules>(json).prerequisites)
                    }

                    else -> {
                        decodeRules<FeatRules>(json).let { OptionRules(it.prerequisites, it.category) }
                    }
                }
        }
        return ids.mapNotNull { id -> prerequisiteCache[id]?.let { id to it } }.toMap()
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

                // One query per spell level, so the options know theirs: low levels first, then by name.
                Kind.Spell.id -> {
                    val levels = pool.filters["level"] ?: (0..MAX_SPELL_LEVEL).map(Int::toString)
                    levels.flatMap { level ->
                        entriesOf(pool.copy(filters = pool.filters + ("level" to listOf(level))), visibility)
                            .map { it.copy(spellLevel = level.toIntOrNull()) }
                    }
                }

                else -> {
                    entriesOf(pool, visibility)
                }
            }
        }

    private suspend fun entriesOf(
        pool: Pool,
        visibility: ContentVisibility,
    ): List<ChoiceOption> {
        val kind = Kind.fromId(pool.pool)
        val sources = pool.filters["source"]?.map { it.lowercase() }?.toSet()
        val filter = EntryFilter(values = pool.filters.filterKeys { it != "source" }.mapValues { it.value.toSet() })
        // Facets the members must not have (contract §11.2 `not`): the few entries of the pool that have them.
        val left =
            pool.not.flatMap { (key, values) ->
                source.members(kind, filter.copy(values = filter.values + (key to values.toSet())), visibility)
            }
        val leftOut = left.map { it.id }.toSet()
        return source
            .members(kind, filter, visibility)
            .filter { (sources == null || it.source.lowercase() in sources) && it.id !in leftOut }
            .map { ChoiceOption(it.id.value, it.name, it.id, it.source, detail = it.subtitle) }
    }

    private inner class Loading(
        private val log: CharacterLog,
        settings: ContentVisibility,
    ) {
        /** What pools list: a pick stays among its options when its book is turned off. */
        private val visibility = settings.withBooksOf(log)

        private val classic = log.edition == RulesEdition.Edition2014
        private val chosen: Map<ChoiceId, List<String>> = log.picks
        private val disabledBooks = settings.disabledSources.map { it.lowercase() }.toSet()
        private val mapper =
            RulesMapper(chosen, log.edition, usesBook = { it !in disabledBooks }) { pool -> members(pool, visibility) }
        private val classes = mutableListOf<ClassDefinition>()
        private val subclasses = mutableListOf<SubclassDefinition>()
        private val species = mutableListOf<SpeciesDefinition>()
        private val backgrounds = mutableListOf<BackgroundDefinition>()
        private val feats = mutableMapOf<FeatureId, FeatDefinition>()
        private val improvementFeats = mutableMapOf<ClassLevel, FeatDefinition>()

        /** Repeatable feats taken again outside improvements: the second time, the third and so on. */
        private val repeatedFeats = mutableMapOf<FeatureId, MutableList<FeatDefinition>>()
        private val labels = mutableMapOf<FeatureId, FeatureLabel>()
        private var senses: Map<String, Int> = emptyMap()

        /** The class and class level of each character level; the engine ignores levels past the twentieth. */
        private val levels = log.levels.take(MAX_CHARACTER_LEVEL)
        private val characterLevels = 1..levels.size.coerceAtLeast(1)

        /** The character levels taken in [classId], in order. */
        private fun levelsIn(classId: String): List<Int> =
            levels.withIndex().filter { it.value.classId == classId }.map { it.index + 1 }

        suspend fun run(): CharacterRules {
            val classIds = levels.map { it.classId }.distinct()
            val subclassIds =
                log.decisions
                    .filterIsInstance<Decision.ChooseSubclass>()
                    .associate { it.classId to it.subclassId }
                    .filterKeys { it in classIds }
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
            fetch((classIds + subclassIds.values + listOfNotNull(speciesId, backgroundId)).map(::EntryId))

            classIds.forEach { classId ->
                mapClass(classId, first = classes.isEmpty(), subclassIds[classId])
                subclassIds[classId]?.let { mapSubclass(classId, it) }
            }
            speciesId?.let { mapSpecies(EntryId(it)) }
            backgroundId?.let { mapBackground(EntryId(it)) }
            mapImprovements()
            mapFeats()
            mapper.replaceRepeated()
            val items = mapItems()
            fetchGrantedNames()
            val offered = mapper.finish(mapper.specs.distinctBy { it.id })
            val requirements = Requirements(offered, items)
            val choices = withNames(requirements.filter(offered))
            val inventory = withItemNames(mapper.inventory)
            val namedChoices =
                choices.map { spec ->
                    if (spec.options.none { it.items.isNotEmpty() }) {
                        spec
                    } else {
                        spec.copy(options = spec.options.map { it.copy(items = withItemNames(it.items)) })
                    }
                }
            return CharacterRules(
                catalog = catalogOf(choices, items),
                effects = effects(),
                choices = namedChoices,
                entries = entryCache.mapNotNull { (id, entry) -> entry?.let { id to it } }.toMap(),
                featureLabels = labels + featureLabels(),
                grantedSpells = mapper.grantedSpells.toList(),
                inventory = inventory,
                coinsCp = mapper.coinsCp,
                senses = senses,
                improvements = improvements(requirements),
                itemFacts = items.facts,
            )
        }

        /** The engine's catalog with the choices [specs] in the grants of their owners. */
        private fun catalogOf(
            specs: List<ChoiceSpec>,
            items: Items,
        ): RulesCatalog {
            val owned =
                specs.groupBy { mapper.owners[it.id] }.mapValues { (_, choices) ->
                    choices.map(ChoiceSpec::toDefinition)
                }
            val ofEntry = { id: String -> owned[SpecOwner.Entry(EntryId(id))] }
            val expertise = { owner: SpecOwner -> mapper.extraExpertise[owner].orEmpty() }
            return RulesCatalog(
                classes = classes.mapIndexed { index, definition -> definition.withChoices(owned, first = index == 0) },
                subclasses = subclasses.map { it.withChoices(owned) },
                species = species.map { it.copy(grants = it.grants.with(ofEntry(it.id))) },
                backgrounds = backgrounds.map { it.copy(grants = it.grants.with(ofEntry(it.id))) },
                feats =
                    feats.values.map {
                        val more = expertise(SpecOwner.Entry(EntryId(it.id.value)))
                        it.copy(grants = it.grants.with(ofEntry(it.id.value)).withExpertise(more))
                    },
                armor = items.armor,
                shields = items.shields,
                weapons = items.weapons,
                items = items.definitions,
                spellSources = mapper.spellAbilities(),
                improvementFeats =
                    improvementFeats.mapValues { (slot, feat) ->
                        val owner = SpecOwner.Improvement(slot)
                        feat.copy(grants = feat.grants.with(owned[owner]).withExpertise(expertise(owner)))
                    },
                repeatedFeats =
                    repeatedFeats.mapValues { (id, times) ->
                        times.mapIndexed { index, feat ->
                            val owner = SpecOwner.Repeated(EntryId(id.value), index + 2)
                            feat.copy(grants = feat.grants.with(owned[owner]))
                        }
                    },
            )
        }

        private suspend fun mapClass(
            classId: String,
            first: Boolean,
            subclassId: String?,
        ) {
            val entry = entryCache[EntryId(classId)] ?: return
            val rules = entry.rules?.let { decodeRules<ClassRules>(it) } ?: return
            val weapons = classes.flatMap { it.startingGrants.weapons + it.multiclassGrants.weapons }.toSet()
            val definition =
                mapper.mapClass(
                    entry,
                    rules,
                    levelsIn(classId),
                    first,
                    weapons,
                    chosenSubclass(rules, classId, subclassId),
                )
            // A choice the class offers but the engine never sees (equipment) is still part of its grants.
            classes += definition
            if (first) rules.equipment?.let { mapper.classEquipment(entry, it) }
        }

        /** The subclass [subclassId] of [classId], once the class has the level that gives it. */
        private fun chosenSubclass(
            rules: ClassRules,
            classId: String,
            subclassId: String?,
        ): ChosenSubclass? {
            val entry = subclassId?.let { entryCache[EntryId(it)] } ?: return null
            val startsAt = rules.subclassLevels.firstOrNull() ?: return null
            if (levelsIn(classId).size < startsAt) return null
            return ChosenSubclass(entry.id.value, entry.name, entry.rules?.let { decodeRules(it) } ?: SubclassRules())
        }

        private suspend fun mapSubclass(
            classId: String,
            subclassId: String,
        ) {
            val entry = entryCache[EntryId(subclassId)] ?: return
            val startsAt = classes.firstOrNull { it.id == classId }?.subclassLevel ?: return
            val rules = entry.rules?.let { decodeRules<SubclassRules>(it) } ?: SubclassRules()
            subclasses += mapper.mapSubclass(entry, rules, classId, levelsIn(classId), startsAt)
        }

        private suspend fun mapSpecies(id: EntryId) {
            val entry = entryCache[id] ?: return
            val json = entry.rules
            val rules = json?.let { decodeRules<RaceRules>(it) } ?: RaceRules()
            val grantRules = json?.let { decodeRules<GrantRules>(it) } ?: GrantRules()
            // 2024: species give no ability increases, even those of older books; the background does.
            val abilities = if (classic) rules.abilities else emptyList()
            val origin =
                if (classic) {
                    mapper.customOrigin(entry, grantRules, abilities)
                } else {
                    RulesMapper.Origin(grantRules, abilities)
                }
            val own = mapper.mapGrants(entry, origin.grants, origin.abilities, rules.spells, characterLevels)
            val grants = if (classic) own else mapper.startingLanguages(entry, own)
            val titles = titleCache.getOrPut(id) { source.sectionTitles(id) }
            val traits = CuratedFeatures.speciesEffects(entry.name, entry.edition, titles)
            traits.forEach { (trait, name) -> labels[trait] = FeatureLabel(name, id) }
            senses = CuratedSpecies.sensesOf(entry, rules)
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
                    effect = CuratedSpecies.effectOf(entry, rules),
                )
        }

        private suspend fun mapBackground(id: EntryId) {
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
            val own = mapper.mapGrants(entry, grantRules, emptyList(), rules.spells, characterLevels)
            if (!classic && grantRules.feats.isEmpty()) mapper.originFeat(entry)
            backgrounds += BackgroundDefinition(id.value, options, own)
            mapper.backgroundEquipment(entry, rules.equipment)
        }

        /** The feats taken at Ability Score Improvements the character has, each with its own choices. */
        private suspend fun mapImprovements() {
            log.decisions.filterIsInstance<Decision.ImproveAbilities>().forEach { decision ->
                val feat = (decision.improvement as? Improvement.Feat)?.featId ?: return@forEach
                val slot = ClassLevel(decision.classId, decision.classLevel)
                val level = improvementLevels[slot] ?: return@forEach
                val entry = fetch(listOf(EntryId(feat.value))).values.firstOrNull() ?: return@forEach
                improvementFeats[slot] = mapFeat(entry, level, slot)
            }
        }

        /** The character level of each Ability Score Improvement the character has. */
        private val improvementLevels: Map<ClassLevel, Int> by lazy {
            levels
                .withIndex()
                .filter { (_, taken) ->
                    val definition = classes.firstOrNull { it.id == taken.classId }
                    taken.level in definition?.abilityScoreImprovementLevels.orEmpty()
                }.associate { (index, taken) -> taken to index + 1 }
        }

        private suspend fun improvements(requirements: Requirements): List<ImprovementSpec> {
            if (improvementLevels.isEmpty()) return emptyList()
            val feats = members(Pool("feat"), visibility).filterNot { it.value.startsWith(IMPROVEMENT_FEAT) }
            return improvementLevels.map { (slot, level) ->
                val className = entryCache[EntryId(slot.classId)]?.name ?: Keywords.nameOf(slot.classId)
                ImprovementSpec(slot, level, className, requirements.filter(feats, level))
            }
        }

        /** Feats and optional features the character has or picked, and what they in turn grant, until none is new. */
        private suspend fun mapFeats() {
            repeat(MAX_FEAT_DEPTH) {
                val pending = mapper.featureIds.filterKeys { FeatureId(it) !in feats }
                fetch(pending.keys.map(::EntryId))
                pending.forEach { (value, level) ->
                    val entry = entryCache[EntryId(value)]
                    feats[FeatureId(value)] = entry?.let { mapFeat(it, level) } ?: FeatDefinition(FeatureId(value))
                }
                if (!mapRepeatedFeats() && pending.isEmpty()) return
            }
        }

        /** The further times a repeatable feat was taken, each with choices of its own; false if there is none new. */
        private suspend fun mapRepeatedFeats(): Boolean {
            var found = false
            feats.values.filter { it.repeatable && it.id.value.startsWith("feat:") }.forEach { feat ->
                val entry = entryCache[EntryId(feat.id.value)] ?: return@forEach
                val times = repeatedFeats.getOrPut(feat.id, ::mutableListOf)
                mapper.takenAgain(feat.id.value).drop(times.size).forEach { level ->
                    times += mapFeat(entry, level, time = times.size + 2)
                    found = true
                }
            }
            return found
        }

        /** A feat or optional feature held since the character level [level], taken at [improvement] if given. */
        private suspend fun mapFeat(
            entry: RulesEntry,
            level: Int,
            improvement: ClassLevel? = null,
            time: Int = 1,
        ): FeatDefinition {
            val json = entry.rules
            val id = FeatureId(entry.id.value)
            val grantRules = json?.let { decodeRules<GrantRules>(it) } ?: GrantRules()
            val held = level..maxOf(level, characterLevels.last)
            if (entry.kind == Kind.OptFeature) {
                val rules = json?.let { decodeRules<OptFeatureRules>(it) } ?: OptFeatureRules()
                val slots = rules.optionalFeatures + rules.featSlots
                val grants = mapper.mapGrants(entry, grantRules, emptyList(), rules.spells, held, slots, improvement)
                return FeatDefinition(id, grants, entry.id.value in RulesMapper.REPEATABLE_FEATURES)
            }
            val rules = json?.let { decodeRules<FeatRules>(it) } ?: FeatRules()
            val slots = rules.optionalFeatures + rules.featSlots
            // Resilient gives the saving throw of the ability it raises, not one of the player's choice.
            val sameAbility = entry.name.startsWith(RESILIENT)
            val given = if (sameAbility) grantRules.copy(saves = emptyList()) else grantRules
            val grants = mapper.mapGrants(entry, given, rules.abilities, rules.spells, held, slots, improvement, time)
            val saves = if (sameAbility) mapper.raisedAbilities(entry.id, improvement) else emptySet()
            mapper.noteSaves(saves, level)
            val repeatable = rules.repeatable || entry.id.value in CuratedGrants.repeatableFeats
            return FeatDefinition(id, grants.copy(savingThrows = grants.savingThrows + saves), repeatable)
        }

        /** Loads the tools, languages and weapons the definitions grant, so the sheet can name them. */
        private suspend fun fetchGrantedNames() {
            val grants =
                classes.flatMap { listOf(it.startingGrants, it.multiclassGrants) + it.progression.values } +
                    species.map { it.grants } +
                    backgrounds.map { it.grants } +
                    (feats.values + improvementFeats.values).map { it.grants }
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
            val definitions: List<ItemDefinition>,
            val facts: Map<EntryId, ItemFacts>,
        )

        /** What the engine needs of the starting equipment, of what is equipped and of the inventory. */
        private suspend fun mapItems(): Items {
            val equipped =
                log.decisions
                    .filterIsInstance<Decision.Equip>()
                    .lastOrNull()
                    ?.let {
                        listOfNotNull(it.armorId, it.shieldId) + it.weaponIds
                    }.orEmpty()
            val carried =
                log.inventory
                    ?.lines
                    .orEmpty()
                    .mapNotNull { it.itemId }
            val ids = (mapper.inventory.mapNotNull { it.entryId } + (equipped + carried).map(::EntryId)).distinct()
            val entries = fetch(ids)
            val missing = ids.filter { it !in factsCache }
            if (missing.isNotEmpty()) factsCache += source.itemFacts(missing)
            val facts = ids.associateWith { factsCache[it] ?: ItemFacts() }
            val rules =
                entries.values.associateWith {
                    it.rules?.let { json -> decodeRules<ItemRules>(json) }
                        ?: ItemRules()
                }

            fun <T : Any> map(of: (RulesEntry, ItemRules, ItemFacts) -> T?): List<T> =
                rules.mapNotNull { (entry, item) -> of(entry, item, facts.getValue(entry.id)) }
            return Items(
                armor = map(RulesMapper::armorOf),
                shields = map(RulesMapper::shieldOf),
                weapons = map(RulesMapper::weaponOf),
                definitions = map(CuratedItems::definitionOf),
                facts = facts,
            )
        }

        /**
         * Checks the prerequisites of feats and optional features against the character as it was at the level
         * of each choice, computed from [offered] before any option is dropped.
         */
        private inner class Requirements(
            private val offered: List<ChoiceSpec>,
            items: Items,
        ) {
            private val engine = RulesEngine(catalogOf(offered, items), effects())
            private val contexts = mutableMapOf<Int, Prerequisites.Context>()

            suspend fun filter(specs: List<ChoiceSpec>): List<ChoiceSpec> =
                specs.map { spec ->
                    when (spec.topic) {
                        ChoiceTopic.Feats, ChoiceTopic.OptionalFeatures -> {
                            spec.copy(options = filter(spec.options, spec.level))
                        }

                        ChoiceTopic.Replaced -> {
                            spec.copy(options = withoutNeeded(spec))
                        }

                        else -> {
                            spec
                        }
                    }
                }

            /** The options of [options] whose prerequisites the character met at the character level [level]. */
            suspend fun filter(
                options: List<ChoiceOption>,
                level: Int,
            ): List<ChoiceOption> {
                val rules = prerequisites(options.mapNotNull { it.entryId })
                val spellPools =
                    rules.values
                        .flatMap { it.prerequisites }
                        .flatMap { it.spellPools }
                        .distinct()
                val context =
                    contexts
                        .getOrPut(level) { contextAt(level) }
                        .copy(
                            pools =
                                spellPools.associateWith { pool ->
                                    members(pool, visibility).map { it.value }.toSet()
                                },
                        )
                return options.filter { option ->
                    val prerequisites =
                        option.entryId
                            ?.let { rules[it] }
                            ?.prerequisites
                            .orEmpty()
                    Prerequisites.met(prerequisites, context.without(option.value))
                }
            }

            /** An invocation others depend on cannot be replaced while the character has them. */
            private suspend fun withoutNeeded(spec: ChoiceSpec): List<ChoiceOption> {
                // Tasha's: another pact boon may leave invocations to be replaced too, which are then shown as wrong.
                if (spec.label == OptionalFeatures.PACT_BOON) return spec.options
                if (spec.options.none { it.value.startsWith("optfeature:") }) return spec.options
                val held =
                    offered
                        .filter { it.topic == ChoiceTopic.OptionalFeatures && it.level < spec.level }
                        .flatMap { chosen[it.id].orEmpty() - it.replaced }
                val needing = prerequisites(held.filter { it.startsWith("optfeature:") }.map(::EntryId))
                return spec.options.filter { option ->
                    needing.none { (id, rules) ->
                        id.value != option.value &&
                            rules.prerequisites.isNotEmpty() &&
                            rules.prerequisites.all { Prerequisites.needs(it, option.value) }
                    }
                }
            }

            private suspend fun contextAt(level: Int): Prerequisites.Context {
                // Without what is worn: a magic belt meets no prerequisite.
                val sheet = engine.sheet(log.upToLevel(level).withoutEquipment())
                val held =
                    offered.filter { it.level <= level }.flatMap { spec ->
                        chosen[spec.id].orEmpty().filter { it !in spec.replaced }
                    }
                val features =
                    sheet.features.map { it.value } +
                        held.filter { it.startsWith("feat:") || it.startsWith("optfeature:") }
                val spells =
                    held.filter { it.startsWith("spell:") } +
                        mapper.grantedSpells.filter { it.level <= level }.map { it.spellId.value }
                val category = WeaponProficiency.Category(WeaponCategory.Martial)
                return Prerequisites.Context(
                    level = level,
                    classLevels =
                        sheet.classes.associate { taken ->
                            (entryCache[EntryId(taken.classId)]?.name ?: taken.classId).lowercase() to taken.level
                        },
                    subclassLevels =
                        sheet.classes
                            .mapNotNull { taken -> taken.subclassId?.let { it to taken.level } }
                            .associate { (id, classLevel) -> subclassName(id) to classLevel },
                    scores = log.decisions.firstOrNull { it is Decision.SetAbilityScores }?.let { scoresOf(sheet) },
                    speciesName = species.firstOrNull()?.let { entryCache[EntryId(it.id)]?.name?.lowercase() },
                    backgroundName = backgrounds.firstOrNull()?.let { entryCache[EntryId(it.id)]?.name?.lowercase() },
                    armor = sheet.proficiencies.armor,
                    martialWeapons = category in sheet.proficiencies.weapons,
                    caster = sheet.spellcasting.isNotEmpty(),
                    canCast = sheet.spellcasting.isNotEmpty() || spells.isNotEmpty(),
                    featureNames = sheet.features.map { Keywords.nameOf(it.value).lowercase() }.toSet(),
                    features = features.toSet(),
                    featCategories =
                        prerequisites(features.filter { it.startsWith("feat:") }.map(::EntryId))
                            .mapNotNull { (id, rules) -> rules.category?.let { id.value to it } }
                            .toMap(),
                    spells = spells.toSet(),
                )
            }

            /** `subclass:four elements|monk|…` → `four elements`. */
            private fun subclassName(id: String): String = id.substringAfter(':').substringBefore('|')

            private fun scoresOf(sheet: CharacterSheet): AbilityScores =
                AbilityScores.of(
                    *Ability.entries
                        .map {
                            sheet.abilities
                                .getValue(it)
                                .score.value
                        }.toIntArray(),
                )
        }

        /** Names of entry options from the database, instead of the ones derived from their ids. */
        private suspend fun withNames(specs: List<ChoiceSpec>): List<ChoiceSpec> {
            val unnamed =
                specs.flatMap { spec ->
                    (spec.options + listOfNotNull(spec.insteadOf)).filter {
                        it.source ==
                            null
                    }
                }
            val ids = unnamed.flatMap { listOfNotNull(it.entryId, it.replaces?.let(::EntryId)) }
            if (ids.isEmpty()) return specs
            val entries = fetch(ids)
            val named = { option: ChoiceOption ->
                val entry = option.entryId?.takeIf { option.source == null }?.let { entries[it] }
                val replaces = option.replaces?.let { entries[EntryId(it)]?.name ?: Keywords.nameOf(it) }
                val known = if (entry == null) option else option.copy(name = entry.name, source = entry.source)
                if (replaces == null) known else known.copy(replaces = replaces)
            }
            return specs.map { it.copy(options = it.options.map(named), insteadOf = it.insteadOf?.let(named)) }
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
                        feats.keys + improvementFeats.values.map { it.id }
                ).filter { ':' in it.value }
            // A feature of which only a part is left goes by the name of that part.
            val entryOf = { id: FeatureId -> mapper.shownAs[id.value] ?: EntryId(id.value) }
            val entries = fetch(ids.map(entryOf))
            return ids.associateWith { id ->
                val entry = entries[entryOf(id)]
                FeatureLabel(entry?.name ?: Keywords.nameOf(id.value), entry?.id)
            }
        }

        /** The registry, plus each entry feature that maps onto a curated effect under its own id. */
        private fun effects(): Map<FeatureId, FeatureEffect> {
            val registry = CuratedEffects.registry
            val ids =
                classes.flatMap { definition -> definition.progression.values.flatMap { it.features } } +
                    subclasses.flatMap { definition -> definition.progression.values.flatMap { it.features } } +
                    feats.keys + improvementFeats.values.map { it.id }
            val curated =
                ids.mapNotNull { id ->
                    CuratedFeatures.effectIdOf(EntryId(id.value))?.let { curated ->
                        registry[curated]?.let { id to it }
                    }
                }
            val monkWeapons =
                mapper.monkWeapons.map { (id, kinds) ->
                    FeatureId(id) to FeatureEffect { listOf(RuleModifier.MonkWeapons(kinds)) }
                }
            return registry + curated + monkWeapons
        }
    }

    private companion object {
        const val DEFAULT_SPEED = 30

        const val MAX_SPELL_LEVEL = 9

        /** The 2024 feat an improvement gives by itself: offered as the increase, not among the feats. */
        const val IMPROVEMENT_FEAT = "feat:ability score improvement|"
        const val RESILIENT = "Resilient"

        /** Feats that grant feats that grant feats: deep enough for any real chain. */
        const val MAX_FEAT_DEPTH = 5
    }
}

private fun Grants.withExpertise(more: Set<Skill>): Grants =
    if (more.isEmpty()) {
        this
    } else {
        copy(
            expertise =
                expertise + more,
        )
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
            .filterIsInstance<SpecOwner.GainedInClass>()
            .filter { it.classId == id }
            .map { it.level }
    val progression =
        (progression.keys + levels).associateWith { level ->
            (progression[level] ?: Grants()).with(owned[SpecOwner.GainedInClass(id, level)])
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
            .filterIsInstance<SpecOwner.GainedInSubclass>()
            .filter { it.subclassId == id }
            .map { it.level }
    return copy(
        progression =
            (progression.keys + levels).associateWith { level ->
                (progression[level] ?: Grants()).with(owned[SpecOwner.GainedInSubclass(id, level)])
            },
    )
}

/** The rules edition whose content [visibility] prefers. */
private fun editionOf(visibility: ContentVisibility): RulesEdition =
    if (visibility.edition == Edition.Classic) RulesEdition.Edition2014 else RulesEdition.Edition2024
