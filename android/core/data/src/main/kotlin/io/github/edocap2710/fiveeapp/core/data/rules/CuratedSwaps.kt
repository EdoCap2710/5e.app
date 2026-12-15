package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.rules.SpellcastingRules

/** When gaining a class level lets the player replace one of the options picked before. */
internal enum class SwapTiming {
    EveryLevel,

    /** Only at the levels that also give new options. */
    WithNewOptions,
}

/**
 * Which picks a level up may replace: rules the data gives only as prose, checked against the text of the
 * classes, subclasses and features. What may change at every rest instead (a wizard's cantrips, prepared
 * spells, weapon masteries) is edited in place.
 */
internal object CuratedSwaps {
    /** The timing for the option slot [slotName] of the class or subclass [entry], null when its picks are final. */
    fun ofSlot(
        slotName: String,
        entry: RulesEntry,
    ): SwapTiming? =
        when (slotName) {
            "Eldritch Invocations", "Infusions", "Runes" -> {
                SwapTiming.EveryLevel
            }

            "Metamagic" -> {
                SwapTiming.EveryLevel.takeIf { entry.edition == Edition.Modern }
            }

            // 2024: only the fighter's own style; the Champion's second one, paladins and rangers keep theirs.
            "Fighting Style" -> {
                SwapTiming.EveryLevel.takeIf { entry.id.value.startsWith("class:fighter|xphb") }
            }

            "Maneuvers", "Elemental Disciplines" -> {
                SwapTiming.WithNewOptions
            }

            else -> {
                null
            }
        }

    /** True when a level lets a caster replace a cantrip: every 2024 class but those that do so at a rest. */
    fun cantrips(
        entry: RulesEntry,
        casting: SpellcastingRules,
    ): Boolean {
        val artificer = entry.id.value.startsWith("class:artificer|")
        return if (entry.edition == Edition.Modern) !artificer && casting.spellbook.isEmpty() else artificer
    }

    /** True when a level lets a caster replace a spell: casters with spells known, and 2024 bards and the like. */
    fun spells(casting: SpellcastingRules): Boolean = casting.known.isNotEmpty() || casting.preparedChange == "levelUp"

    /** True when a level lets a warlock replace a Mystic Arcanum spell. */
    fun arcanum(entry: RulesEntry): Boolean = entry.edition == Edition.Modern
}
