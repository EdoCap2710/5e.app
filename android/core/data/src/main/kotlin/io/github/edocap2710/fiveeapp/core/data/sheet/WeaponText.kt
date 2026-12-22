package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.rules.ExtraUse

/**
 * The extra damage of a magic weapon, read from its text: the data has only flat bonuses (contract §11.9). What the
 * text ties to a target, a charge or anything else to decide is told apart from what every hit deals, and keeps its
 * sentence for the player to judge.
 */
internal object WeaponText {
    private const val DICE = """(\d+d\d+)"""
    private const val TYPES =
        "acid|bludgeoning|cold|fire|force|lightning|necrotic|piercing|poison|psychic|radiant|slashing|thunder"

    /** "An extra 2d6 fire damage", "1d6 extra poison damage" and "or, if the target is a giant, 2d8 damage". */
    private val damage =
        Regex(
            "(?:extra|additional) $DICE(?: ($TYPES))? damage|" +
                "$DICE (?:extra|additional)(?: ($TYPES))? damage|" +
                "\\bor, if the target is [^,.]+, $DICE(?: ($TYPES))? damage",
            RegexOption.IGNORE_CASE,
        )
    private val sentenceEnd = Regex("""(?<=[.:!?])\s+""")
    private val alternative = Regex("""\b(?:or|and),? (?:an extra|an additional|if)\b""", RegexOption.IGNORE_CASE)

    /** Comments of the editors, and what is only for who is not attuned. */
    private val ignored = Regex("""\bSRD\b|\bnot attuned\b""")

    /** Said of every weapon in use, or words that only look like a condition. */
    private val noise =
        Regex(
            """while (?:you are |you're )?attuned to [^,]+,|dragon's breath weapon""",
            RegexOption.IGNORE_CASE,
        )
    private val cost = Regex("""\b(?:charges?|expend)\b""", RegexOption.IGNORE_CASE)
    private val state = Regex("""\bwhile\b""", RegexOption.IGNORE_CASE)
    private val rangedAttack = Regex("""\branged (?:weapon )?attack\b""", RegexOption.IGNORE_CASE)
    private val condition =
        Regex(
            """\b(?:if|until|unless|critical|fewer|less than|such an?|you can|whenever|for each|sworn|""" +
                """in the hands of|roll an? \d+|aligned|aberrations?|beasts?|celestials?|constructs?|dragons?|""" +
                """elementals?|fey|fiends?|giants?|humanoids?|humans?|monstrosit(?:y|ies)|oozes?|plants?|undead|objects?)\b""",
            RegexOption.IGNORE_CASE,
        )

    /** The extra damage told by [text]; [ranged] is for a weapon that only makes ranged attacks. */
    fun extrasOf(
        text: String,
        ranged: Boolean,
    ): List<SheetExtra> =
        text
            .lineSequence()
            // The rows of a table are properties the weapon may have.
            .filter { '\t' !in it }
            .flatMap { it.split(sentenceEnd) }
            .filter { ignored.find(it) == null }
            .flatMapIndexed { index, sentence -> extrasOf(sentence.trim(), "text:$index", ranged) }
            .distinctBy { listOf(it.damage, it.damageTypes, it.use) }
            .toList()

    private fun extrasOf(
        sentence: String,
        group: String,
        ranged: Boolean,
    ): List<SheetExtra> {
        val plain = noise.replace(sentence, "")
        val found = damage.findAll(plain).toList()
        // "Or, if the target is a giant, 2d8 damage" is extra only after something that is.
        if (found.isEmpty() || found.first().value.startsWith("or", ignoreCase = true)) return emptyList()
        val starts =
            found.mapIndexed { index, match ->
                if (index == 0) {
                    0
                } else {
                    alternative
                        .find(plain, found[index - 1].range.last)
                        ?.range
                        ?.first
                        ?.coerceAtMost(match.range.first)
                        ?: match.range.first
                }
            }
        val lead = useOf(clause(plain, starts.first(), found.first()), ranged)
        return found.mapIndexed { index, match ->
            val own = useOf(clause(plain, starts[index], match), ranged)
            val (dice, type) =
                match.groupValues
                    .drop(
                        1,
                    ).filter { it.isNotEmpty() }
                    .let { it.first() to it.getOrNull(1) }
            SheetExtra(
                name = null,
                damage = dice,
                damageTypes = listOfNotNull(type?.lowercase()),
                use = if (own == ExtraUse.EveryHit) lead else own,
                text = sentence,
                group = group.takeIf { found.size > 1 },
            )
        }
    }

    /** From [start] to the end of what is said of the damage itself; what else the hit does is no condition. */
    private fun clause(
        text: String,
        start: Int,
        match: MatchResult,
    ): String {
        val end = match.range.last + 1
        val tail =
            text
                .substring(end)
                .split(',', ';')
                .first()
                .split(" and ")
                .first()
        return text.substring(start, end) + tail
    }

    private fun useOf(
        clause: String,
        ranged: Boolean,
    ): ExtraUse =
        when {
            cost in clause -> ExtraUse.Limited

            condition in clause -> ExtraUse.Sometimes

            // Thrown.
            !ranged && rangedAttack in clause -> ExtraUse.Sometimes

            state in clause -> ExtraUse.WhileActive

            else -> ExtraUse.EveryHit
        }

    private operator fun String.contains(regex: Regex): Boolean = regex.containsMatchIn(this)
}
