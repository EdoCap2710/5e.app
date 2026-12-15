package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.rules.Pool
import io.github.edocap2710.fiveeapp.core.model.rules.Prerequisite
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining

/**
 * The prerequisites (contract §11.2) the builder checks for the options of feats and optional features.
 * Free text and campaigns count as met (the entry shows them).
 */
internal object Prerequisites {
    /** The character at the level of a choice. */
    data class Context(
        val level: Int,
        /** Levels by lowercase class name. */
        val classLevels: Map<String, Int>,
        val scores: AbilityScores?,
        val speciesName: String?,
        val armor: Set<ArmorTraining>,
        val martialWeapons: Boolean,
        /** Has a Spellcasting or Pact Magic feature. */
        val caster: Boolean,
        /** Lowercase names of the features the character has. */
        val featureNames: Set<String>,
        /** Can cast at least one spell, from any source. */
        val canCast: Boolean = caster,
        /** Class levels by the lowercase short name of the subclass (`four elements`, `fiend`). */
        val subclassLevels: Map<String, Int> = emptyMap(),
        val backgroundName: String? = null,
        /** Ids of the feats and optional features the character has. */
        val features: Set<String> = emptySet(),
        /** Category codes of those feats, by id. */
        val featCategories: Map<String, String> = emptyMap(),
        /** Ids of the spells the character knows. */
        val spells: Set<String> = emptySet(),
        /** The members of the spell pools the prerequisites name. */
        val pools: Map<Pool, Set<String>> = emptyMap(),
    ) {
        /** The context to check [option] in: having it already must not change whether it can be had. */
        fun without(option: String): Context =
            if (option in
                features
            ) {
                copy(features = features - option, featCategories = featCategories - option)
            } else {
                this
            }
    }

    /** True if any alternative holds; no prerequisites always hold. */
    fun met(
        alternatives: List<Prerequisite>,
        context: Context,
    ): Boolean = alternatives.isEmpty() || alternatives.any { met(it, context) }

    private fun met(
        prerequisite: Prerequisite,
        context: Context,
    ): Boolean =
        levels(prerequisite, context) &&
            character(prerequisite, context) &&
            training(prerequisite, context) &&
            features(prerequisite, context) &&
            spells(prerequisite, context)

    /** True if [prerequisite] asks for the optional feature [id], by id or (2014) as a pact boon. */
    fun needs(
        prerequisite: Prerequisite,
        id: String,
    ): Boolean = id in prerequisite.optionalFeatures || prerequisite.pact?.let { isPact(id, it) } == true

    private fun isPact(
        id: String,
        pact: String,
    ): Boolean = nameOf(id) == "pact of the $pact"

    private fun nameOf(id: String): String = id.substringAfter(':').substringBefore('|')

    private fun levels(
        prerequisite: Prerequisite,
        context: Context,
    ): Boolean {
        val className = prerequisite.className
        val subclass = prerequisite.subclass
        val reached =
            when {
                subclass != null -> context.subclassLevels[subclass] ?: 0
                className != null -> context.classLevels[className] ?: 0
                else -> context.level
            }
        return reached >= (prerequisite.level ?: 1)
    }

    private fun character(
        prerequisite: Prerequisite,
        context: Context,
    ): Boolean {
        val scores = context.scores
        val abilities =
            prerequisite.abilities.isEmpty() ||
                scores == null ||
                prerequisite.abilities.any { minimums ->
                    minimums.all { (key, minimum) -> Ability.fromId(key)?.let { scores[it] >= minimum } ?: true }
                }
        val races =
            prerequisite.races.isEmpty() ||
                prerequisite.races.any { race ->
                    val name = context.speciesName ?: return@any false
                    name.startsWith(race.name) && race.subrace?.let { it in name } ?: true
                }
        val backgrounds = prerequisite.backgrounds.isEmpty() || context.backgroundName in prerequisite.backgrounds
        return abilities && races && backgrounds
    }

    private fun training(
        prerequisite: Prerequisite,
        context: Context,
    ): Boolean =
        prerequisite.proficiencies.isEmpty() ||
            prerequisite.proficiencies.any { proficiency ->
                val armor = proficiency["armor"]?.toString()?.trim('"')?.let(Keywords::armorTraining)
                val weapon = proficiency["weapon"]?.toString()?.trim('"')
                (armor == null || armor in context.armor) && (weapon != "martial" || context.martialWeapons)
            }

    private fun features(
        prerequisite: Prerequisite,
        context: Context,
    ): Boolean {
        // Several names of a list are alternatives: "Spellcasting or Pact Magic", one of two feats.
        val names =
            prerequisite.features.isEmpty() ||
                prerequisite.features.any { name ->
                    name in context.featureNames || (name in CASTING_FEATURES && context.caster)
                }
        val ids =
            listOf(prerequisite.feats, prerequisite.optionalFeatures).all { needed ->
                needed.isEmpty() || needed.any { it in context.features }
            }
        val pact = prerequisite.pact?.let { pact -> context.features.any { isPact(it, pact) } } ?: true
        val patron = prerequisite.patron?.let { patron -> context.subclassLevels.keys.any { patron in it } } ?: true
        val categories = context.featCategories.values
        val feats = prerequisite.featCategories.isEmpty() || prerequisite.featCategories.any { it in categories }
        return names && ids && pact && patron && feats && prerequisite.exclusiveFeatCategories.none { it in categories }
    }

    private fun spells(
        prerequisite: Prerequisite,
        context: Context,
    ): Boolean {
        val casting =
            prerequisite.spellcasting.isEmpty() ||
                prerequisite.spellcasting.any { if (it == "spell") context.canCast else context.caster }
        // Either version of a spell will do: books of both editions are played together.
        val names = context.spells.map(::nameOf)
        val known = prerequisite.spells.all { nameOf(it) in names }
        return casting && known &&
            prerequisite.spellPools.all { pool -> context.pools[pool].orEmpty().any { it in context.spells } }
    }

    private val CASTING_FEATURES = setOf("spellcasting", "pact magic")
}
