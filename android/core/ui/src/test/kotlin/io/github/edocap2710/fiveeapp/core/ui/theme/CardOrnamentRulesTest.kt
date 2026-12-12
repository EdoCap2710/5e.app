package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** The rules of [CardOrnament] that keep ornaments off text, checked for every theme and variant. */
@RunWith(Parameterized::class)
class CardOrnamentRulesTest(
    private val style: ThemeStyle,
    private val dark: Boolean,
) {
    private val cards = style.decor(style.colorScheme(dark)).cards
    private val decorations =
        listOf("header" to cards.header, "inset" to cards.inset, "floating" to cards.floating, "group" to cards.group)
    private val name = "$style ${if (dark) "dark" else "light"}"

    @Test
    fun frontOrnamentsStayWithinTheSafeInset() {
        decorations.forEach { (card, decoration) ->
            decoration.ornaments.filter { it.layer == OrnamentLayer.Front }.forEach {
                assertTrue(
                    "$name $card: a front ornament reaches ${it.inwardReach} into the card",
                    it.inwardReach <= CardOrnament.MaxInwardReach,
                )
            }
        }
    }

    @Test
    fun outsetsAreNeverNegative() {
        decorations.forEach { (card, decoration) ->
            val o = decoration.outset
            listOf(o.start, o.top, o.end, o.bottom).forEach {
                assertTrue("$name $card: negative outset $o", it >= 0.dp)
            }
        }
    }

    @Test
    fun ambientPeriodsArePositiveOrStatic() {
        decorations.forEach { (card, decoration) ->
            decoration.ornaments.forEach {
                assertTrue("$name $card: ambient period ${it.ambientPeriodMillis}", it.ambientPeriodMillis >= 0)
            }
        }
    }

    @Test
    fun classicHasNoOrnaments() {
        if (style != ThemeStyle.Classic) return
        assertEquals(CardDecorations(), cards)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0} dark={1}")
        fun variants(): List<Array<Any>> =
            ThemeStyle.entries.flatMap { style -> listOf(false, true).map { dark -> arrayOf<Any>(style, dark) } }
    }
}
