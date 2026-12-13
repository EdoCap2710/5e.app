package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/**
 * Colours that set a subclass's features apart from the class's own on a class page: a lightly tinted
 * container with a side rule, and a chip naming the subclass. Derived from the scheme's tertiary roles,
 * so every theme (and device colours) gets its own accent; text keeps the scheme's usual colours,
 * which `ThemeContrastTest` checks on [container].
 */
@Immutable
data class SubclassAccent(
    /** Background of the subclass's features: [ColorScheme.tertiaryContainer] lightly over the surface. */
    val container: Color,
    /** The coloured rule along the start edge of the container. */
    val rule: Color,
    /** Background of the chip that names the subclass. */
    val chip: Color,
    /** Text of the chip. */
    val onChip: Color,
)

/** The [SubclassAccent] of this scheme. */
fun ColorScheme.subclassAccent(): SubclassAccent =
    SubclassAccent(
        container = tertiaryContainer.copy(alpha = SUBCLASS_TINT_ALPHA).compositeOver(surface),
        rule = tertiary,
        chip = tertiaryContainer,
        onChip = onTertiaryContainer,
    )

/** How strongly the tertiary container tints the subclass features' background. */
private const val SUBCLASS_TINT_ALPHA = 0.3f
