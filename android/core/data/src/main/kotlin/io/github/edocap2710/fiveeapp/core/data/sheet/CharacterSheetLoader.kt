package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.data.rules.Keywords
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.rules.ClassRules
import io.github.edocap2710.fiveeapp.core.model.rules.SubclassRules
import io.github.edocap2710.fiveeapp.core.model.rules.decodeRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.CharacterSheet
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassSummary
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Grants
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpellcastingLine
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.rules.StatValue
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty
import kotlin.math.roundToInt

/** Builds the [CharacterSheetModel] of a character from its evaluated rules and the facts of its entries. */
class CharacterSheetLoader(
    private val source: SheetSource,
) {
    /**
     * The sheet of the character [name] with decisions [log], whose [rules] gave the computed [sheet].
     * [names] are the names saved with the character, for entries that are no longer in the content. The [profile] and
     * the [portrait] go on the sheet as they are.
     */
    suspend fun load(
        name: String,
        log: CharacterLog,
        rules: CharacterRules,
        sheet: CharacterSheet,
        names: Map<EntryId, String> = emptyMap(),
        profile: CharacterProfile = CharacterProfile(),
        portrait: PortraitRef? = null,
    ): CharacterSheetModel {
        val picks = SheetPicks(log, rules)
        val spells = picks.spellSources.keys
        val weapons = sheet.weaponAttacks.map { EntryId(it.weaponId) }
        // The magic of the others does not work.
        val magic =
            sheet.weaponAttacks
                .filter { !it.unattuned && rules.catalog.weapons[it.weaponId]?.magic == true }
                .map { EntryId(it.weaponId) }
        val levels = source.spellLevels(spells)
        val facts =
            SheetFacts(
                spellLevels = levels,
                headers = source.headers(spells + weapons),
                cantrips = source.cantrips(levels.filterValues { it == 0 }.keys),
                weaponTexts = source.texts(magic.distinct()),
                speciesSections = sheet.speciesId?.let { source.sectionTitles(EntryId(it)) }.orEmpty(),
                backgroundSections = sheet.backgroundId?.let { source.sectionTitles(EntryId(it)) }.orEmpty(),
            )
        val model = SheetAssembler(log, rules, sheet, names, picks, facts).assemble(name)
        val features = model.features.flatMap { it.features }.mapNotNull { it.entryId }
        val bodies = source.bodies(features.distinct())
        val laidOut = ResourceRows(model.withSubclassParts(bodies), bodies).addTo()
        return laidOut.copy(profile = profile, portrait = portrait)
    }
}

/** What [SheetSource] knows about the entries of one character. */
internal class SheetFacts(
    val spellLevels: Map<EntryId, Int>,
    val headers: Map<EntryId, Header>,
    val speciesSections: List<String>,
    val backgroundSections: List<String>,
    val cantrips: Map<EntryId, CantripFacts> = emptyMap(),
    /** The texts of the magic weapons in use whose magic works. */
    val weaponTexts: Map<EntryId, String> = emptyMap(),
)

/** The options the player picked and still has, and the spells they add up to. */
internal class SheetPicks(
    log: CharacterLog,
    private val rules: CharacterRules,
) {
    /** The picks of every choice, with those of the feats taken at Ability Score Improvement levels. */
    private val selections: Map<ChoiceId, List<String>> =
        buildMap {
            log.decisions.forEach { decision ->
                when (decision) {
                    is Decision.MakeChoice -> {
                        put(decision.choiceId, decision.options)
                    }

                    is Decision.ImproveAbilities -> {
                        (decision.improvement as? Improvement.Feat)?.choices?.forEach { (id, options) ->
                            put(id, get(id).orEmpty() + options)
                        }
                    }

                    else -> {}
                }
            }
        }

    /** What a later level replaced, by the choice it was picked in. */
    private val replaced: Map<ChoiceId, Set<String>> = rules.choices.associate { it.id to it.replaced }

    fun of(id: ChoiceId): List<String> = selections[id].orEmpty() - replaced[id].orEmpty()

    /** What was picked for the feature [id], whose choices are named after it ("<feature id>#terrain"). */
    fun ofFeature(id: String): List<String> =
        rules.choices
            .filter { it.topic in ChoiceTopic.FEATURE_PICKS && it.id.value.startsWith("$id#") }
            .flatMap { of(it.id) }

    /** What was picked for the feat [id], each time it was taken. */
    fun ofFeat(id: String): List<String> =
        rules.choices
            .filter { it.topic in ChoiceTopic.FEATURE_PICKS && it.sourceId.value == id }
            .flatMap { of(it.id) }

    fun of(topic: ChoiceTopic): List<String> = rules.choices.filter { it.topic == topic }.flatMap { of(it.id) }

    /** How a spell was obtained: from what, and whether it can be cast or is only in the spellbook. */
    class SpellOrigin(
        val sourceId: EntryId,
        val ready: Boolean,
    )

    val spellSources: Map<EntryId, List<SpellOrigin>> =
        buildMap<EntryId, MutableList<SpellOrigin>> {
            rules.choices.filter { it.topic in spellTopics }.forEach { spec ->
                val origin = SpellOrigin(spec.sourceId, ready = spec.topic != ChoiceTopic.Spellbook)
                of(spec.id).forEach { getOrPut(EntryId(it), ::mutableListOf) += origin }
            }
            rules.grantedSpells.forEach { granted ->
                getOrPut(granted.spellId, ::mutableListOf) += SpellOrigin(granted.sourceId, ready = true)
            }
        }

    /** The choices of optional features (invocations, fighting styles, …) that [sourceId] offers. */
    fun optionChoices(sourceId: EntryId): List<ChoiceSpec> =
        rules.choices.filter { it.sourceId == sourceId && it.topic == ChoiceTopic.OptionalFeatures }

    private companion object {
        val spellTopics =
            setOf(ChoiceTopic.Spells, ChoiceTopic.Cantrips, ChoiceTopic.ClassSpells, ChoiceTopic.Spellbook)
    }
}

/** Lays the computed [sheet] out as a [CharacterSheetModel]; pure. */
internal class SheetAssembler(
    log: CharacterLog,
    private val rules: CharacterRules,
    private val sheet: CharacterSheet,
    private val names: Map<EntryId, String>,
    private val picks: SheetPicks,
    private val facts: SheetFacts,
) {
    private val inventory = rules.inventoryOf(log)
    private val attacksByHand =
        log.decisions.filterIsInstance<Decision.SetAttacks>().lastOrNull() ?: Decision.SetAttacks()
    private val attackRows = AttackRows(rules, sheet, picks, facts, inventory, attacksByHand, ::nameOf)

    // The engine leaves out what is no longer in the content; the sheet still names it.
    private val species =
        sheet.speciesId ?: log.decisions
            .filterIsInstance<Decision.ChooseSpecies>()
            .lastOrNull()
            ?.speciesId
    private val background =
        sheet.backgroundId ?: log.decisions
            .filterIsInstance<Decision.ChooseBackground>()
            .lastOrNull()
            ?.backgroundId

    fun assemble(name: String): CharacterSheetModel =
        CharacterSheetModel(
            name = name,
            edition = sheet.edition,
            characterLevel = sheet.characterLevel,
            classes = sheet.classes.map { SheetClass(entry(it.classId), it.level, it.subclassId?.let(::entry)) },
            species = species?.let(::entry),
            background = background?.let(::entry),
            size = sheet.size,
            armorClass = number(StatKey.ArmorClass, sheet.armorClass),
            hitPoints = number(StatKey.MaxHitPoints, sheet.maxHitPoints),
            hitDice = sheet.hitDice.map { (die, count) -> SheetHitDice(die, number(StatKey.HitDice(die), count)) },
            initiative = number(StatKey.Initiative, sheet.initiative, signed = true),
            speed = number(StatKey.Speed, sheet.speed),
            specialSpeeds =
                sheet.specialSpeeds.map { (mode, feet) ->
                    SheetSpeed(mode, number(StatKey.SpecialSpeed(mode), feet))
                },
            proficiencyBonus = number(StatKey.ProficiencyBonus, sheet.proficiencyBonus, signed = true),
            abilities = Ability.entries.map(::ability),
            skills =
                Skill.entries.map { skill ->
                    val line = sheet.skills.getValue(skill)
                    val bonus = number(StatKey.SkillBonus(skill), line.bonus, signed = true)
                    SheetSkill(skill, SheetCheck(bonus, line.proficiency))
                },
            passives =
                listOf(
                    passive(Skill.Perception, sheet.passivePerception),
                    passive(Skill.Investigation, sheet.passiveInvestigation),
                    passive(Skill.Insight, sheet.passiveInsight),
                ),
            senses = rules.senses.filterValues { it > 0 }.map { (id, feet) -> SheetSense(id, feet) },
            attacks = attackRows.all(),
            proficiencies = proficiencies(),
            casting = sheet.spellcasting.map { casting(it, preparedDaily(it.classId)) },
            grantedCasting = grantedCasting,
            spellSlots =
                sheet.spellSlots.mapIndexedNotNull { index, slots ->
                    val level = index + 1
                    SheetSlots(level, number(StatKey.SpellSlots(level), slots))
                        .takeIf { slots.computed > 0 || slots.isOverridden }
                },
            pactSlots = sheet.pactMagic?.let { SheetSlots(it.slotLevel, number(StatKey.PactSlots, it.slots)) },
            spells = spells(),
            features = features(),
            equipment =
                SheetEquipment(
                    items = items(),
                    coins = inventory.coins,
                    carryingCapacity = number(StatKey.CarryingCapacity, sheet.carryingCapacity),
                    dragLiftPush = number(StatKey.DragLiftPush, sheet.dragLiftPush),
                    weight = sheet.load.weight.roundToInt(),
                    attuned = sheet.load.attuned,
                    attunementLimit = sheet.load.attunementLimit,
                ),
        )

    private fun items(): List<SheetItem> = inventory.lines.map(::item)

    private fun item(line: InventoryLine): SheetItem {
        val id = line.itemId?.let(::EntryId)
        val catalog = rules.catalog
        val weapon = catalog.weapons[line.itemId]
        val definition = catalog.items[line.itemId]
        val kind =
            when {
                line.itemId in catalog.armor -> SheetItemKind.Armor
                line.itemId in catalog.shields -> SheetItemKind.Shield
                weapon != null -> SheetItemKind.Weapon
                else -> SheetItemKind.Other
            }
        val requiresAttunement = id?.let { rules.itemFacts[it] }?.requiresAttunement == true
        return SheetItem(
            key = line.key,
            name = line.name ?: id?.let(::nameOf).orEmpty(),
            // An entry that is gone cannot be opened.
            entryId = id?.takeIf { it in rules.entries },
            quantity = line.quantity,
            kind = kind,
            inUse = line.inUse,
            attuned = line.attuned,
            requiresAttunement = requiresAttunement,
            usable =
                kind != SheetItemKind.Other || requiresAttunement || line.inUse || definition?.effect != null,
            offHand = line.offHand,
            oneHanded = weapon != null && WeaponProperty.TwoHanded !in weapon.properties,
            notes = line.notes,
            weight = (line.weight ?: definition?.weight?.takeIf { it > 0 })?.let(::pounds),
        )
    }

    private fun nameOf(id: EntryId): String = rules.entries[id]?.name ?: names[id] ?: Keywords.nameOf(id.value)

    private fun entry(id: String): SheetEntry = EntryId(id).let { SheetEntry(it, nameOf(it)) }

    /** Weights are whole pounds on a sheet. */
    private fun number(
        key: StatKey,
        stat: StatValue<out Number>,
        signed: Boolean = false,
    ): SheetNumber = SheetNumber(key, stat.value.toInt(), stat.computed.toInt(), stat.isOverridden, signed)

    private fun ability(ability: Ability): SheetAbility {
        val line = sheet.abilities.getValue(ability)
        val save = sheet.savingThrows.getValue(ability)
        return SheetAbility(
            ability = ability,
            score = number(StatKey.AbilityScore(ability), line.score),
            modifier = signed(line.modifier),
            save = SheetCheck(number(StatKey.SavingThrow(ability), save.bonus, signed = true), save.proficiency),
        )
    }

    private fun passive(
        skill: Skill,
        score: StatValue<Int>,
    ): SheetPassive = SheetPassive(skill, number(StatKey.Passive(skill), score))

    // Proficiencies

    private fun proficiencies(): SheetProficiencies {
        val known = sheet.proficiencies
        val training =
            known.weapons.map { proficiency ->
                when (proficiency) {
                    is WeaponProficiency.Category -> {
                        SheetWeaponTraining.Category(proficiency.category)
                    }

                    is WeaponProficiency.CategoryWithProperty -> {
                        SheetWeaponTraining.Category(proficiency.category, proficiency.properties)
                    }

                    is WeaponProficiency.MeleeWithout -> {
                        SheetWeaponTraining.MeleeWithout(proficiency.category, proficiency.properties)
                    }

                    is WeaponProficiency.Specific -> {
                        SheetWeaponTraining.Kind(entry(proficiency.weaponId))
                    }
                }
            }
        val picked = picks.of(ChoiceTopic.Weapons).filter { ':' in it }.map { SheetWeaponTraining.Kind(entry(it)) }
        return SheetProficiencies(
            armor = known.armor.sorted(),
            weapons = (training + picked).distinct(),
            masteries = picks.of(ChoiceTopic.WeaponMastery).map(::entry).sortedBy { it.name },
            tools = known.tools.map { SheetTool(entry(it), it in known.toolExpertise) }.sortedBy { it.tool.name },
            languages = known.languages.map(::entry).sortedBy { it.name },
        )
    }

    // Spells

    private fun casting(
        line: SpellcastingLine,
        preparedDaily: Int? = null,
    ): SheetCasting =
        SheetCasting(
            source = entry(line.classId),
            ability = line.ability,
            modifier = signed(sheet.abilities.getValue(line.ability).modifier),
            saveDc = number(StatKey.SpellSaveDc(line.classId), line.saveDc),
            attackBonus = number(StatKey.SpellAttackBonus(line.classId), line.attackBonus, signed = true),
            preparedDaily = preparedDaily,
        )

    /** What gives spells of its own, as far as the character has any of them. */
    private val grantedCasting: List<SheetCasting> =
        sheet.grantedSpellcasting
            .filter { line ->
                picks.spellSources.values.any { origins -> origins.any { it.sourceId.value == line.classId } }
            }.map { casting(it) }

    /** 2014: class level divided by the formula's divisor, plus the ability modifier, at least one. */
    private fun preparedDaily(classId: String): Int? {
        val summary = sheet.classes.first { it.classId == classId }
        val classCasting =
            rules.entries[EntryId(classId)]
                ?.rules
                ?.let { decodeRules<ClassRules>(it) }
                ?.spellcasting
        val subclassCasting =
            summary.subclassId
                ?.let { rules.entries[EntryId(it)]?.rules }
                ?.let { decodeRules<SubclassRules>(it) }
                ?.spellcasting
        val formula = (subclassCasting ?: classCasting)?.preparedFormula ?: return null
        val modifier = Keywords.ability(formula.ability)?.let { sheet.abilities.getValue(it).modifier } ?: 0
        return maxOf(1, summary.level / formula.levelDivisor.coerceAtLeast(1) + modifier)
    }

    private fun spells(): List<SheetSpellLevel> =
        picks.spellSources
            .map { (id, origins) ->
                val header = facts.headers[id]
                val time = header?.field("time").orEmpty()
                val duration = header?.field("duration").orEmpty()
                val components = header?.field("components")?.substringBefore(" (")
                val spell =
                    SheetSpell(
                        entry = SheetEntry(id, nameOf(id)),
                        sources = origins.map { nameOf(it.sourceId) }.distinct(),
                        ready = origins.any { it.ready },
                        castingTime = time.substringBefore(',').removeSuffix(RITUAL_TIME).ifEmpty { null },
                        range = header?.field("range"),
                        components = components,
                        duration = duration.removePrefix(CONCENTRATION).ifEmpty { null },
                        concentration = duration.startsWith("Concentration"),
                        ritual =
                            time.endsWith(RITUAL_TIME) ||
                                header
                                    ?.subtitle
                                    ?.plainText()
                                    .orEmpty()
                                    .endsWith("(ritual)"),
                        material = components.orEmpty().split(", ").contains("M"),
                        // A spell the character also has from a class is cast as that class's.
                        grantedBy =
                            grantedCasting
                                .filter { casting -> origins.any { it.sourceId == casting.source.id } }
                                .takeIf { origins.none { rules.classOf(it.sourceId) != null } }
                                ?.maxByOrNull { it.attackBonus.value },
                    )
                (facts.spellLevels[id] ?: 0) to spell
            }.groupBy({ it.first }, { it.second })
            .toSortedMap()
            .map { (level, spells) -> SheetSpellLevel(level, spells.sortedBy { it.entry.name }) }

    // Features

    /** Optional features already listed under the class whose slot they fill. */
    private val shownInClasses = mutableSetOf<String>()

    private fun features(): List<SheetFeatureGroup> {
        val classes =
            sheet.classes.map { SheetFeatureGroup(FeatureSource.Class, entry(it.classId), classFeatures(it)) }
        val species =
            sheet.speciesId?.let { SheetFeatureGroup(FeatureSource.Species, entry(it), speciesTraits(EntryId(it))) }
        // After the classes, which take the options that fill their slots.
        val feats = feats()
        val background =
            sheet.backgroundId?.let { id ->
                val features =
                    facts.backgroundSections
                        .filter { it.startsWith(BACKGROUND_FEATURE) }
                        .map { SheetFeature(it.removePrefix(BACKGROUND_FEATURE).trim(), EntryId(id)) }
                        // A feature that only gives a feat goes by its name.
                        .filterNot { feature -> feats.any { it.name.substringBefore(';') == feature.name } }
                SheetFeatureGroup(FeatureSource.Background, entry(id), features)
            }
        val ofFeats = SheetFeatureGroup(FeatureSource.Feats, null, feats)
        return (classes + listOfNotNull(species, background, ofFeats)).filter { it.features.isNotEmpty() }
    }

    /**
     * The features of a class and its subclass by level, one line for a feature gained again at later
     * levels, then the options picked for it. The lines of the class that only stand for the
     * subclass's features ("Subclass Feature", "Martial Archetype") are dropped once those are listed.
     */
    private fun classFeatures(summary: ClassSummary): List<SheetFeature> {
        val definition = rules.catalog.classes[summary.classId]
        val subclass = summary.subclassId?.let { rules.catalog.subclasses[it] }
        val bySubclass = subclass?.progression.orEmpty().filterValues { it.features.isNotEmpty() }
        val lines =
            (1..summary.level).flatMap { level ->
                val own =
                    definition?.progression.featuresAt(level).filterNot {
                        FeatureListings.isOptionList(it) ||
                            (level in bySubclass && FeatureListings.standsForSubclass(it))
                    }
                (own + bySubclass.featuresAt(level)).map { level to it }
            }
        val gained =
            lines
                .groupBy { (_, id) -> labelOf(id) }
                .map { (name, gains) ->
                    val id = gains.first().second
                    val detail =
                        gains
                            .flatMap {
                                picks.ofFeature(
                                    it.second.value,
                                )
                            }.map(::optionName)
                            .distinct()
                            .joinToString(", ")
                    val entryId = rules.featureLabels[id]?.entryId
                    SheetFeature(name, entryId, gains.map { it.first }.distinct(), detail.ifEmpty { null })
                }
        return gained + options(listOfNotNull(summary.classId, summary.subclassId))
    }

    /** Invocations, metamagic, 2014 fighting styles: what was picked for the option slots of [sources]. */
    private fun options(sources: List<String>): List<SheetFeature> =
        sources.map(::EntryId).flatMap(picks::optionChoices).flatMap { spec ->
            // Feats (the 2024 fighting styles) are listed with the feats.
            picks.of(spec.id).filterNot { it.startsWith(FEAT) }.map { option ->
                shownInClasses += option
                SheetFeature(nameOf(EntryId(option)), EntryId(option), detail = spec.label)
            }
        }

    private fun Map<Int, Grants>?.featuresAt(level: Int): List<FeatureId> = this?.get(level)?.features.orEmpty()

    /** An option of a feature: a word of its text, or an entry (a spell of Spell Mastery). */
    private fun optionName(option: String): String =
        if (':' in option) nameOf(EntryId(option)) else option.replaceFirstChar { it.titlecase() }

    private fun labelOf(id: FeatureId): String = rules.featureLabels[id]?.name ?: Keywords.nameOf(id.value)

    /** The traits the species' text has a section for; what the sheet already says elsewhere is left out. */
    private fun speciesTraits(species: EntryId): List<SheetFeature> {
        val computed =
            sheet.features
                .filter {
                    it.value.startsWith(
                        SPECIES,
                    )
                }.mapNotNull { rules.featureLabels[it]?.name }
        return (facts.speciesSections + computed)
            .distinct()
            .filterNot { it.lowercase() in descriptiveSections }
            .map { SheetFeature(it, species) }
    }

    /** Feats, and the options they give (a fighting style), that no class lists. */
    private fun feats(): List<SheetFeature> =
        sheet.features
            .filter { it.value.startsWith(FEAT) || it.value.startsWith(OPTION) }
            .filterNot { it.value in shownInClasses }
            // One line for a feat taken twice, with what was picked each time.
            .distinct()
            .map { id ->
                val picked = picks.ofFeat(id.value).map(::optionName).distinct()
                SheetFeature(labelOf(id), EntryId(id.value), detail = picked.joinToString(", ").ifEmpty { null })
            }

    private companion object {
        const val FEAT = "feat:"
        const val OPTION = "optfeature:"
        const val SPECIES = "species:"
        const val BACKGROUND_FEATURE = "Feature:"
        const val RITUAL_TIME = " or Ritual"
        const val CONCENTRATION = "Concentration, up to "

        /** Sections of a species' text that are no trait, or that the sheet shows as numbers. */
        val descriptiveSections =
            setOf("age", "alignment", "size", "speed", "language", "languages", "creature type", "darkvision")
    }
}

/** The fact [key] of an entry in words, if it has it. */
internal fun Header.field(key: String): String? =
    fields
        .firstOrNull { it.key == key }
        ?.value
        ?.plainText()
        ?.trim()
        ?.ifEmpty { null }

/** Class features that are no feature of their own, recognised by name. */
object FeatureListings {
    /** The choice a 2014 class calls its subclass. */
    private val subclassChoices =
        setOf(
            "primal path",
            "bard college",
            "divine domain",
            "druid circle",
            "martial archetype",
            "monastic tradition",
            "sacred oath",
            "ranger archetype",
            "roguish archetype",
            "sorcerous origin",
            "otherworldly patron",
            "arcane tradition",
            "artificer specialist",
        )

    /**
     * True for what only announces the subclass's own features: "Wizard Subclass" and "Subclass Feature" in
     * 2024, "Arcane Tradition" and "Arcane Tradition Feature" in 2014.
     */
    fun standsForSubclass(feature: FeatureId): Boolean {
        val name = nameOf(feature)
        return name in subclassChoices || name.endsWith(" subclass") || name.endsWith(" feature")
    }

    /** True for the text that only lists what can be picked ("Eldritch Invocation Options"). */
    fun isOptionList(feature: FeatureId): Boolean = nameOf(feature).endsWith(" options")

    private fun nameOf(feature: FeatureId): String =
        feature.value
            .substringAfter(':')
            .substringBefore('|')
            .lowercase()
}
