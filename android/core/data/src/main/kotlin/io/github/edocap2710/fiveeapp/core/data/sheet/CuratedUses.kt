package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability

/**
 * The uses that grow with the class level, by the name of the feature: the numbers are in class tables or in the
 * text of later features, so [UsesText] cannot read them. Game facts of both editions.
 */
internal object CuratedUses {
    /** A resource by the name it is known by. */
    class Named(
        val name: String,
        val uses: Uses,
        /** True when the sections of the feature have uses of their own. */
        val hasOthers: Boolean = false,
    )

    /** Who has the feature. */
    class Owner(
        /** `fighter`; empty for species, background and feats. */
        val className: String,
        /** Levels in that class. */
        val level: Int,
        /** True for the rules of 2024. */
        val modern: Boolean,
        val numbers: UsesNumbers,
    )

    /** The resources of [feature], empty when it has no limit any more; null when it is not known here. */
    fun of(
        feature: String,
        owner: Owner,
    ): List<Named>? =
        with(owner) {
            // One feat for each giant, `Strike of the Giants; Cloud`, and one that lists the strikes of them all.
            val name = feature.lowercase().let { if (it.startsWith(STRIKE_OF_THE_GIANTS)) STRIKE_OF_THE_GIANTS else it }
            when (name) {
                "combat superiority" -> {
                    val die = level.steps("d8", 10 to "d10", 18 to "d12")
                    listOf(Named("Superiority Dice", Uses(level.steps(4, 7 to 5, 15 to 6), Uses.ALL, die)))
                }

                "psionic power" -> {
                    val die = level.steps("d6", 5 to "d8", 11 to "d10", 17 to "d12")
                    val dice = level.steps(4, 5 to 6, 9 to 8, 13 to 10, 17 to 12)
                    listOf(Named("Psionic Energy Dice", Uses(dice, if (modern) 1 else 0, die), hasOthers = true))
                }

                "mystic arcanum" -> {
                    listOf(11 to 6, 13 to 7, 15 to 8, 17 to 9)
                        .filter { (from, _) -> level >= from }
                        .map { (_, spellLevel) -> Named("Mystic Arcanum ($spellLevel)", Uses(1)) }
                }

                "ki" -> {
                    listOf(Named("Ki Points", Uses(level, Uses.ALL)))
                }

                "monk's focus" -> {
                    listOf(Named("Focus Points", Uses(level, Uses.ALL)))
                }

                "font of magic" -> {
                    val restored = if (!modern && level == MAX_LEVEL) SORCEROUS_RESTORATION else 0
                    listOf(Named("Sorcery Points", Uses(level, restored)))
                }

                "lucky" -> {
                    // Halflings have a trait of the same name, without points.
                    if (className.isNotEmpty() || level == 0) return null
                    listOf(Named("Luck Points", Uses(if (modern) numbers.proficiencyBonus else 3)))
                }

                "arcane shot" -> {
                    listOf(Named(feature, Uses(2, Uses.ALL)))
                }

                "recover vitality" -> {
                    listOf(Named(feature, Uses(10, die = "d10")))
                }

                "master of runes" -> {
                    // Two uses of each rune, not of the feature.
                    emptyList()
                }

                "superior technique" -> {
                    listOf(Named("Superiority Dice (Superior Technique)", Uses(1, Uses.ALL, "d6")))
                }

                STRIKE_OF_THE_GIANTS -> {
                    listOf(Named(feature, Uses(numbers.proficiencyBonus)))
                }

                "martial adept" -> {
                    listOf(Named("Superiority Dice (Martial Adept)", Uses(1, Uses.ALL, "d6")))
                }

                else -> {
                    val uses = classUses(name, owner) ?: return null
                    listOfNotNull(uses.takeIf { it.max > 0 }?.let { Named(feature, it) })
                }
            }
        }

    /** Uses with [UNLIMITED] for none to count. */
    private fun classUses(
        name: String,
        owner: Owner,
    ): Uses? =
        with(owner) {
            when ("$className/$name") {
                "barbarian/rage" -> {
                    val rages = level.steps(2, 3 to 3, 6 to 4, 12 to 5, 17 to 6)
                    if (modern) Uses(rages, 1) else Uses(if (level == MAX_LEVEL) UNLIMITED else rages)
                }

                "barbarian/warrior of the gods" -> {
                    Uses(level.steps(4, 6 to 5, 12 to 6, 17 to 7), die = "d12").takeIf { modern }
                }

                "bard/bardic inspiration" -> {
                    val die = level.steps("d6", 5 to "d8", 10 to "d10", 15 to "d12")
                    Uses(numbers.atLeastOnce(Ability.Charisma), if (level >= FONT_OF_INSPIRATION) Uses.ALL else 0, die)
                }

                "cleric/channel divinity" -> {
                    if (modern) {
                        Uses(
                            level.steps(2, 6 to 3, 18 to 4),
                            1,
                        )
                    } else {
                        Uses(level.steps(1, 6 to 2, 18 to 3), Uses.ALL)
                    }
                }

                "cleric/channel divinity: harness divine power" -> {
                    Uses(level.steps(1, 6 to 2, 18 to 3))
                }

                "paladin/channel divinity: harness divine power" -> {
                    Uses(level.steps(1, 7 to 2, 15 to 3))
                }

                "cleric/divine intervention" -> {
                    Uses(1)
                }

                "cleric/warding flare" -> {
                    Uses(numbers.atLeastOnce(Ability.Wisdom), if (modern && level >= 6) Uses.ALL else 0)
                }

                "druid/wild shape" -> {
                    when {
                        modern -> Uses(level.steps(2, 6 to 3, 17 to 4), 1)
                        level == MAX_LEVEL -> Uses(UNLIMITED)
                        else -> Uses(2, Uses.ALL)
                    }
                }

                "druid/balm of the summer court" -> {
                    Uses(level, die = "d6")
                }

                "fighter/second wind" -> {
                    if (modern) Uses(level.steps(2, 4 to 3, 10 to 4), 1) else Uses(1, Uses.ALL)
                }

                "fighter/action surge" -> {
                    Uses(level.steps(1, 17 to 2), Uses.ALL)
                }

                "fighter/indomitable" -> {
                    Uses(level.steps(1, 13 to 2, 17 to 3))
                }

                "paladin/lay on hands" -> {
                    Uses(level * LAY_ON_HANDS)
                }

                "paladin/divine sense" -> {
                    Uses(maxOf(1, 1 + numbers.modifier(Ability.Charisma))).takeIf { !modern }
                }

                "paladin/cleansing touch" -> {
                    Uses(numbers.atLeastOnce(Ability.Charisma))
                }

                "paladin/channel divinity" -> {
                    if (modern) Uses(level.steps(2, 11 to 3), 1) else Uses(1, Uses.ALL)
                }

                "ranger/favored enemy" -> {
                    Uses(level.steps(2, 5 to 3, 9 to 4, 13 to 5, 17 to 6)).takeIf { modern }
                }

                "sorcerer/innate sorcery" -> {
                    Uses(2)
                }

                "warlock/healing light" -> {
                    Uses(1 + level, die = "d6")
                }

                "wizard/arcane recovery" -> {
                    Uses(1)
                }

                "wizard/portent" -> {
                    Uses(level.steps(2, 14 to 3))
                }

                "artificer/flash of genius" -> {
                    val all = modern && level == MAX_LEVEL
                    val shortRest =
                        if (all) {
                            Uses.ALL
                        } else if (modern && level >= ADVANCED_ARTIFICE) {
                            1
                        } else {
                            0
                        }
                    Uses(numbers.atLeastOnce(Ability.Intelligence), shortRest)
                }

                else -> {
                    null
                }
            }
        }

    /** The value at this level: that of the last of [later] reached, or [first]. */
    private fun <T> Int.steps(
        first: T,
        vararg later: Pair<Int, T>,
    ): T = later.lastOrNull { (level, _) -> this >= level }?.second ?: first

    private const val STRIKE_OF_THE_GIANTS = "strike of the giants"
    private const val UNLIMITED = 0
    private const val MAX_LEVEL = 20
    private const val FONT_OF_INSPIRATION = 5
    private const val ADVANCED_ARTIFICE = 14
    private const val SORCEROUS_RESTORATION = 4
    private const val LAY_ON_HANDS = 5
}
