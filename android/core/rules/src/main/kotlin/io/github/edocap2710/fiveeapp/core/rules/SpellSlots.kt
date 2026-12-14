package io.github.edocap2710.fiveeapp.core.rules

/** Levels in one class whose Spellcasting (or Pact Magic) feature is active. */
data class CasterClassLevel(
    val progression: CasterProgression,
    val level: Int,
)

/** Pact Magic slots: [slots] slots, all of [slotLevel]. */
data class PactMagicSlots(
    val slots: Int,
    val slotLevel: Int,
)

/** Spell slot tables of both editions (they are identical) and the multiclass spellcaster rules. */
object SpellSlots {
    /** Highest spell slot level. */
    const val MAX_SLOT_LEVEL = 9

    // Slots per spell level (1st first) for each full caster level 1-20; also the multiclass table.
    private val fullCasterTable: List<List<Int>> =
        listOf(
            listOf(2),
            listOf(3),
            listOf(4, 2),
            listOf(4, 3),
            listOf(4, 3, 2),
            listOf(4, 3, 3),
            listOf(4, 3, 3, 1),
            listOf(4, 3, 3, 2),
            listOf(4, 3, 3, 3, 1),
            listOf(4, 3, 3, 3, 2),
            listOf(4, 3, 3, 3, 2, 1),
            listOf(4, 3, 3, 3, 2, 1),
            listOf(4, 3, 3, 3, 2, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1, 1),
            listOf(4, 3, 3, 3, 2, 1, 1, 1, 1),
            listOf(4, 3, 3, 3, 3, 1, 1, 1, 1),
            listOf(4, 3, 3, 3, 3, 2, 1, 1, 1),
            listOf(4, 3, 3, 3, 3, 2, 2, 1, 1),
        )

    /** Slots per spell level (index 0 is 1st level, always [MAX_SLOT_LEVEL] entries) for a caster level. */
    fun forCasterLevel(casterLevel: Int): List<Int> {
        val row =
            if (casterLevel <=
                0
            ) {
                emptyList()
            } else {
                fullCasterTable[casterLevel.coerceAtMost(MAX_CHARACTER_LEVEL) - 1]
            }
        return List(MAX_SLOT_LEVEL) { row.getOrElse(it) { 0 } }
    }

    /**
     * The caster level that indexes the slot table. With one casting class it follows that class's own
     * table; with several, the multiclass spellcaster rules of [edition]. Pact Magic is ignored.
     */
    fun casterLevel(
        edition: RulesEdition,
        casters: List<CasterClassLevel>,
    ): Int {
        val slotCasters = casters.filter { it.progression != CasterProgression.Pact && it.level > 0 }
        val single = slotCasters.singleOrNull()
        if (single != null) {
            return when (single.progression) {
                CasterProgression.Full -> single.level
                CasterProgression.Half, CasterProgression.Artificer -> ceilDiv(single.level, 2)
                CasterProgression.Third -> ceilDiv(single.level, 3)
                CasterProgression.Pact -> 0
            }
        }
        return slotCasters.sumOf { caster ->
            when (caster.progression) {
                CasterProgression.Full -> {
                    caster.level
                }

                CasterProgression.Half -> {
                    when (edition) {
                        RulesEdition.Edition2014 -> caster.level / 2
                        RulesEdition.Edition2024 -> ceilDiv(caster.level, 2)
                    }
                }

                CasterProgression.Artificer -> {
                    ceilDiv(caster.level, 2)
                }

                CasterProgression.Third -> {
                    caster.level / 3
                }

                CasterProgression.Pact -> {
                    0
                }
            }
        }
    }

    /** Spell slots (index 0 is 1st level) of [casters], Pact Magic excluded. */
    fun slots(
        edition: RulesEdition,
        casters: List<CasterClassLevel>,
    ): List<Int> = forCasterLevel(casterLevel(edition, casters))

    /** Pact Magic slots at a total of [pactLevels] warlock levels, or null below level 1. */
    fun pactMagic(pactLevels: Int): PactMagicSlots? {
        if (pactLevels <= 0) return null
        val level = pactLevels.coerceAtMost(MAX_CHARACTER_LEVEL)
        val slots =
            when {
                level == 1 -> 1
                level <= 10 -> 2
                level <= 16 -> 3
                else -> 4
            }
        val slotLevel = ((level + 1) / 2).coerceAtMost(5)
        return PactMagicSlots(slots, slotLevel)
    }

    private fun ceilDiv(
        value: Int,
        divisor: Int,
    ): Int = (value + divisor - 1) / divisor
}
