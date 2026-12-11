package io.github.edocap2710.fiveeapp.core.model.dice

/** Most dice one term may roll; keeps a typo like `99999d6` from freezing the UI. */
const val MAX_DICE_PER_TERM = 200

/** Most faces a die may have (`d1000` tables exist upstream). */
const val MAX_FACES = 10_000

private const val MAX_CONSTANT = 1_000_000
private const val MAX_TERMS = 32

/** Recursive-descent parser behind [DiceExpression.parseOrNull]. */
internal class DiceParser(
    text: String,
) {
    private val source = text.lowercase().filterNot { it.isWhitespace() }
    private var pos = 0

    fun parse(): DiceExpression? {
        val terms = mutableListOf<DiceTerm>()
        var negative = false
        if (peek() == '-' || peek() == '+') negative = source[pos++] == '-'
        while (true) {
            terms += parseTerm(negative) ?: return null
            if (pos >= source.length) break
            val sign = source[pos++]
            if (sign != '+' && sign != '-') return null
            negative = sign == '-'
            if (terms.size >= MAX_TERMS) return null
        }
        return DiceExpression(terms)
    }

    private fun parseTerm(negative: Boolean): DiceTerm? {
        val number = readInt()
        if (peek() != 'd') {
            return number?.takeIf { it <= MAX_CONSTANT }?.let { DiceTerm.Constant(it, negative) }
        }
        pos++
        val count = number ?: 1
        val faces = readInt() ?: return null
        if (count !in 1..MAX_DICE_PER_TERM || faces !in 1..MAX_FACES) return null
        val keep = if (peek() == 'k' || peek() == 'd') parseKeep(count) ?: return null else null
        return DiceTerm.Dice(count, faces, keep, negative)
    }

    /** Parses `kh`, `kl`, `k`, `dh` or `dl` and its count; `null` when the modifier is invalid. */
    private fun parseKeep(count: Int): Keep? {
        val drop = source[pos] == 'd'
        val lowest = source.startsWith("l", pos + 1)
        val explicit = source.startsWith("h", pos + 1) || lowest
        pos += if (explicit) 2 else 1
        if (drop && !explicit) return null
        val amount = readInt() ?: 1
        val kept = if (drop) count - amount else amount
        // Dropping the highest dice keeps the lowest ones, and the other way round.
        val highest = if (drop) lowest else !lowest
        return if (kept in 1..count) Keep(highest = highest, count = kept) else null
    }

    /** Reads a run of digits; a run too long to be sensible gives [Int.MAX_VALUE], which every range check rejects. */
    private fun readInt(): Int? {
        val start = pos
        while (pos < source.length && source[pos] in '0'..'9') pos++
        if (pos == start) return null
        return if (pos - start > MAX_DIGITS) Int.MAX_VALUE else source.substring(start, pos).toInt()
    }

    private fun peek(): Char? = source.getOrNull(pos)

    private companion object {
        const val MAX_DIGITS = 7
    }
}
