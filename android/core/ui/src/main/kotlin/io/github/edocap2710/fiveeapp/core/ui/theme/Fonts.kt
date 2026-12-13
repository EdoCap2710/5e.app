package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.edocap2710.fiveeapp.core.ui.R

/*
 * Heading faces of the extra themes, one bundled weight each (SIL OFL 1.1, see core/ui/fonts/). Body
 * text always stays in a system face, so long rules text keeps the platform's hinting and coverage.
 */

/** Roman inscriptional capitals: the engraved lettering of a treasure vault. */
internal val CinzelFamily: FontFamily = FontFamily(Font(R.font.cinzel_semibold, FontWeight.SemiBold))

/** A display Garamond with long, sharp serifs: the hand of an old spellbook. */
internal val CormorantFamily: FontFamily =
    FontFamily(Font(R.font.cormorant_garamond_semibold, FontWeight.SemiBold))

/** Gothic letters with thorn-sharp terminals that still read at a glance: lettering clawed into hide. */
internal val GrenzeGotischFamily: FontFamily =
    FontFamily(Font(R.font.grenze_gotisch_semibold, FontWeight.SemiBold))

/** Round uncial letters, half runic: an inscription cut into a cavern wall by someone not quite human. */
internal val UncialAntiquaFamily: FontFamily =
    FontFamily(Font(R.font.uncial_antiqua_regular, FontWeight.Normal))

/** Broad-pen letters, lettered by hand rather than set: a notice written out at the bar. */
internal val AlmendraFamily: FontFamily = FontFamily(Font(R.font.almendra_bold, FontWeight.Bold))
