package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size

/** Plays a character over real rules data: gains levels and makes every pending decision with the first options. */
internal class CharacterPlayer(
    private val edition: RulesEdition,
    private val subclasses: Map<String, String> = emptyMap(),
    scores: AbilityScores = AbilityScores.of(14, 14, 14, 14, 14, 14),
) {
    private val loader = CharacterRulesLoader(FixtureRulesSource())
    private val visibility =
        ContentVisibility(if (edition == RulesEdition.Edition2014) Edition.Classic else Edition.Modern)

    var log =
        CharacterLog(
            edition,
            listOf(
                Decision.SetAbilityScores(AbilityScoreMethod.Manual, scores),
                Decision.ChooseSpecies(
                    if (edition == RulesEdition.Edition2014) "race:dwarf (hill)|phb" else HUMAN,
                    if (edition ==
                        RulesEdition.Edition2014
                    ) {
                        null
                    } else {
                        Size.Medium
                    },
                ),
                Decision.ChooseBackground(
                    if (edition == RulesEdition.Edition2014) "background:criminal|phb" else "background:soldier|xphb",
                ),
            ) +
                if (edition == RulesEdition.Edition2014) {
                    emptyList()
                } else {
                    listOf(
                        Decision.SetBackgroundAbilityIncreases(mapOf(Ability.Strength to 2, Ability.Constitution to 1)),
                    )
                },
        )

    suspend fun rules(): CharacterRules = loader.load(log, visibility)

    suspend fun evaluation(): Evaluation = rules().evaluate(log)

    suspend fun nextClasses(candidates: List<String>) =
        loader.nextClasses(
            log,
            candidates.map {
                io.github.edocap2710.fiveeapp.core.model
                    .EntryId(it)
            },
            visibility,
        )

    /** Gains a level in each of [classIds], leaving its decisions open. */
    fun gain(vararg classIds: String): CharacterPlayer {
        classIds.forEach { log += Decision.GainClassLevel(it) }
        return this
    }

    fun choose(
        id: String,
        vararg options: String,
    ): CharacterPlayer {
        log =
            log.copy(decisions = log.decisions.filterNot { it is Decision.MakeChoice && it.choiceId.value == id }) +
            Decision.MakeChoice(ChoiceId(id), options.toList())
        return this
    }

    fun decide(decision: Decision): CharacterPlayer {
        log += decision
        return this
    }

    /** Makes every decision still pending, taking the first options the character does not have yet. */
    suspend fun complete(): CharacterPlayer {
        repeat(MAX_ROUNDS) {
            val rules = rules()
            val pending = rules.evaluate(log).pending
            val before = log
            pending.forEach { decide(it, rules) }
            if (log == before) return this
        }
        error("The character never settles: ${evaluation().pending}")
    }

    private fun decide(
        pending: PendingDecision,
        rules: CharacterRules,
    ) {
        when (pending) {
            is PendingDecision.Subclass -> {
                subclasses[pending.classId]?.let { log += Decision.ChooseSubclass(pending.classId, it) }
            }

            is PendingDecision.AbilityScoreImprovement -> {
                val scores = rules.evaluate(log).sheet.abilities
                val lowest = Ability.entries.minBy { scores.getValue(it).score.value }
                log +=
                    Decision.ImproveAbilities(
                        pending.classId,
                        pending.classLevel,
                        Improvement.Increase(mapOf(lowest to 2)),
                    )
            }

            is PendingDecision.Choice -> {
                val spec = rules.choices.single { it.id == pending.choiceId }
                pick(spec, rules)
            }

            else -> {
                return
            }
        }
    }

    private fun pick(
        spec: ChoiceSpec,
        rules: CharacterRules,
    ) {
        val picked = log.picks[spec.id].orEmpty()
        val sheet = rules.evaluate(log).sheet
        val proficient =
            sheet.skills
                .filterValues { it.proficiency == ProficiencyLevel.Proficient }
                .keys
                .map { it.id }
        // The highest spells first, as a player would.
        val listed = spec.options.sortedByDescending { it.spellLevel ?: 0 }.map { it.value }
        val offered =
            when (spec.topic) {
                ChoiceTopic.Gold -> listOf("100")
                ChoiceTopic.Expertise -> proficient.filter { spec.anyOption || it in listed }
                else -> listed
            }
        // Options taken in another choice about the same thing are skipped, as a player would.
        val elsewhere =
            rules.choices
                .filter { it.id != spec.id && sameSubject(it, spec) }
                .flatMap { rules.heldPicks(it, log) }
                .toSet()
        val free = offered.filter { it !in picked && it !in elsewhere }
        val next = (picked + free).take(spec.count)
        if (next != picked) choose(spec.id.value, *next.toTypedArray())
    }

    private fun sameSubject(
        one: ChoiceSpec,
        other: ChoiceSpec,
    ): Boolean {
        val subjects =
            listOf(
                CharacterRules.SPELL_TOPICS - ChoiceTopic.Spellbook,
                setOf(ChoiceTopic.Spellbook),
                setOf(ChoiceTopic.Feats, ChoiceTopic.OptionalFeatures),
                setOf(ChoiceTopic.Skills),
                setOf(ChoiceTopic.Expertise),
                setOf(ChoiceTopic.Tools),
                setOf(ChoiceTopic.Languages),
                setOf(ChoiceTopic.WeaponMastery),
                setOf(ChoiceTopic.FeatureWeapons),
                setOf(ChoiceTopic.Plans),
                setOf(ChoiceTopic.KnownForms),
            )
        val featurePicks =
            one.topic == ChoiceTopic.FeatureOption && one.topic == other.topic && one.label == other.label
        return featurePicks || subjects.any { one.topic in it && other.topic in it }
    }

    companion object {
        const val HUMAN = "race:human|xphb"
        private const val MAX_ROUNDS = 12
    }
}
