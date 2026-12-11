package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Default = Typography()

/** Book-like headings in the platform serif (Noto Serif on most devices), so no font is bundled. */
private fun TextStyle.serif(weight: FontWeight = FontWeight.SemiBold): TextStyle =
    copy(fontFamily = FontFamily.Serif, fontWeight = weight)

/**
 * Typography tuned for long rules text: serif display, headline and large title styles give pages a
 * book feel, while body text keeps the default sans-serif (more legible at small sizes) with more
 * generous line heights than the Material defaults, so long paragraphs are easier to follow.
 */
internal val FiveeTypography: Typography =
    Default.copy(
        displayLarge = Default.displayLarge.serif(FontWeight.Normal),
        displayMedium = Default.displayMedium.serif(FontWeight.Normal),
        displaySmall = Default.displaySmall.serif(FontWeight.Normal),
        headlineLarge = Default.headlineLarge.serif(),
        headlineMedium = Default.headlineMedium.serif(),
        headlineSmall = Default.headlineSmall.serif(),
        titleLarge = Default.titleLarge.serif(),
        bodyLarge = Default.bodyLarge.copy(lineHeight = 26.sp, letterSpacing = 0.15.sp),
        bodyMedium = Default.bodyMedium.copy(lineHeight = 22.sp),
        bodySmall = Default.bodySmall.copy(lineHeight = 18.sp),
    )
