package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterBooks
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitDie
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * The stored form of a character (`character.document`): its decision log and the names of the entries
 * it refers to when it was saved, so an entry removed by a content update can still be named.
 *
 * The format is versioned and never changes meaning: a new field is optional, and a change of meaning
 * bumps [CURRENT_VERSION] with a conversion from the older versions in [decode]. Version 2 adds the [profile] and
 * the decisions `inventory` and `attacks`: an app that only knows version 1 refuses the document instead of dropping
 * them. A version 1 document reads as it is: without an inventory the character carries its starting equipment.
 * Enum values are stored as stable lowercase ids, never as Kotlin names, so renaming a constant cannot break saved characters.
 */
@Serializable
data class CharacterDocument(
    /** Absent from the documents of version 1, whose writers left it out. */
    val version: Int = 1,
    /** `2014` or `2024`. */
    val edition: String,
    val decisions: List<StoredDecision> = emptyList(),
    /** Entry id → name, for the entries the decisions refer to. */
    val names: Map<String, String> = emptyMap(),
    /** Since version 2. */
    val profile: CharacterProfile = CharacterProfile(),
    /** The books it is built from; absent for those of the settings. An app that does not know it just ignores it. */
    val books: StoredBooks? = null,
    /** Uses spent since the last rest, by the key of the resource. An app that does not know it just ignores it. */
    val spent: Map<String, Int> = emptyMap(),
) {
    /** The decision log, as the rules engine takes it. */
    fun toLog(): CharacterLog =
        CharacterLog(
            edition = if (edition == EDITION_2014) RulesEdition.Edition2014 else RulesEdition.Edition2024,
            decisions = decisions.mapNotNull(StoredDecision::toDecision),
            books = books?.let { CharacterBooks(it.preset, it.sources.toSet()) },
        )

    /** [names] by entry. */
    fun entryNames(): Map<EntryId, String> = names.mapKeys { EntryId(it.key) }

    fun encode(): String = format.encodeToString(serializer(), this)

    companion object {
        /**
         * 2 (app 1.2.1) adds decisions that version 1 does not know (`inventory`, `attacks`). A version 1 document
         * reads as it is: without an inventory the character carries its starting equipment, as before.
         */
        const val CURRENT_VERSION = 2
        private const val EDITION_2014 = "2014"
        private const val EDITION_2024 = "2024"

        /** Every value of [edition]. */
        val EDITIONS = setOf(EDITION_2014, EDITION_2024)

        private val format =
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = false
                classDiscriminator = "type"
            }

        /** The document of [log], with the [names] of its entries. */
        fun of(
            log: CharacterLog,
            names: Map<EntryId, String>,
            profile: CharacterProfile = CharacterProfile(),
        ): CharacterDocument =
            CharacterDocument(
                version = CURRENT_VERSION,
                edition = if (log.edition == RulesEdition.Edition2014) EDITION_2014 else EDITION_2024,
                decisions = log.decisions.map(StoredDecision::of),
                names = names.mapKeys { it.key.value },
                profile = profile,
                books = log.books?.let { StoredBooks(it.preset, it.sources.sorted()) },
            )

        /** Parses a stored document; null when it is unreadable or written by a newer format version. */
        fun decode(json: String): CharacterDocument? = decode { format.decodeFromString(serializer(), json) }

        /** [decode] of JSON that is already parsed. */
        fun decode(json: JsonObject): CharacterDocument? = decode { format.decodeFromJsonElement(serializer(), json) }

        private inline fun decode(read: () -> CharacterDocument): CharacterDocument? =
            try {
                read().takeIf { it.version <= CURRENT_VERSION }
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
    }
}

/** Stored [CharacterBooks]. */
@Serializable
data class StoredBooks(
    val preset: String? = null,
    val sources: List<String> = emptyList(),
)

/** One stored [Decision]; `type` names the kind of decision. */
@Serializable
sealed interface StoredDecision {
    /** The decision, or null when a stored value is not known to this app version. */
    fun toDecision(): Decision?

    @Serializable
    @SerialName("abilityScores")
    data class AbilityScoresSet(
        /** `standardArray`, `pointBuy`, `rolled` or `manual`. */
        val method: String,
        /** In ability order: Str, Dex, Con, Int, Wis, Cha. */
        val scores: List<Int>,
    ) : StoredDecision {
        override fun toDecision(): Decision? {
            val method = methods.entries.firstOrNull { it.value == method }?.key ?: return null
            if (scores.size != Ability.entries.size) return null
            return Decision.SetAbilityScores(method, AbilityScores.of(*scores.toIntArray()))
        }
    }

    @Serializable
    @SerialName("species")
    data class SpeciesChosen(
        val id: String,
        /** Lowercase size name. */
        val size: String? = null,
    ) : StoredDecision {
        override fun toDecision(): Decision =
            Decision.ChooseSpecies(id, size?.let { name -> Size.entries.firstOrNull { it.name.lowercase() == name } })
    }

    @Serializable
    @SerialName("background")
    data class BackgroundChosen(
        val id: String,
    ) : StoredDecision {
        override fun toDecision(): Decision = Decision.ChooseBackground(id)
    }

    @Serializable
    @SerialName("backgroundIncreases")
    data class BackgroundIncreases(
        /** Ability id → amount. */
        val increases: Map<String, Int>,
    ) : StoredDecision {
        override fun toDecision(): Decision = Decision.SetBackgroundAbilityIncreases(abilities(increases))
    }

    @Serializable
    @SerialName("classLevel")
    data class ClassLevel(
        val classId: String,
        /** The rolled hit points; absent for the fixed average. */
        val rolledHitPoints: Int? = null,
    ) : StoredDecision {
        override fun toDecision(): Decision =
            Decision.GainClassLevel(classId, rolledHitPoints?.let(HitPointGain::Rolled) ?: HitPointGain.Average)
    }

    @Serializable
    @SerialName("subclass")
    data class SubclassChosen(
        val classId: String,
        val subclassId: String,
    ) : StoredDecision {
        override fun toDecision(): Decision = Decision.ChooseSubclass(classId, subclassId)
    }

    /** An Ability Score Improvement: [increases], or a [featId] with the [choices] it offers. */
    @Serializable
    @SerialName("improvement")
    data class AbilityImprovement(
        val classId: String,
        val classLevel: Int,
        val increases: Map<String, Int>? = null,
        val featId: String? = null,
        val choices: Map<String, List<String>> = emptyMap(),
    ) : StoredDecision {
        override fun toDecision(): Decision? {
            val improvement =
                when {
                    featId != null -> Improvement.Feat(FeatureId(featId), choices.mapKeys { choiceId(it.key, featId) })
                    increases != null -> Improvement.Increase(abilities(increases))
                    else -> return null
                }
            return Decision.ImproveAbilities(classId, classLevel, improvement)
        }

        /**
         * The id of a choice of the feat as the rules offer it: named after the class level, because a feat
         * can be taken again. A document may still name it after the feat ("<feat id>#<path>").
         */
        private fun choiceId(
            stored: String,
            feat: String,
        ): ChoiceId = ChoiceId(stored.replaceFirst("$feat#", "$classId#feat:$classLevel:"))
    }

    @Serializable
    @SerialName("choice")
    data class Choice(
        val id: String,
        val options: List<String>,
    ) : StoredDecision {
        override fun toDecision(): Decision = Decision.MakeChoice(ChoiceId(id), options)
    }

    @Serializable
    @SerialName("equip")
    data class Equip(
        val armor: String? = null,
        val shield: String? = null,
        val weapons: List<String> = emptyList(),
    ) : StoredDecision {
        override fun toDecision(): Decision = Decision.Equip(armor, shield, weapons)
    }

    /** What the character carries, once the player changed it. */
    @Serializable
    @SerialName("inventory")
    data class Inventory(
        val items: List<StoredItem> = emptyList(),
        val coins: StoredCoins = StoredCoins(),
    ) : StoredDecision {
        override fun toDecision(): Decision = Decision.SetInventory(toInventory(this))
    }

    /** Attacks written by hand: corrections by the key of the attack, and added ones. */
    @Serializable
    @SerialName("attacks")
    data class Attacks(
        val corrections: Map<String, StoredAttack> = emptyMap(),
        val added: List<StoredAttack> = emptyList(),
    ) : StoredDecision {
        override fun toDecision(): Decision =
            Decision.SetAttacks(corrections.mapValues { it.value.toText() }, added.map(StoredAttack::toText))
    }

    /** A manual override; [key] is a [StatKey] written as by [statKeyId]. */
    @Serializable
    @SerialName("override")
    data class Override(
        val key: String,
        val value: Int? = null,
    ) : StoredDecision {
        override fun toDecision(): Decision? = statKeyOf(key)?.let { Decision.Override(it, value) }
    }

    companion object {
        private val methods =
            mapOf(
                AbilityScoreMethod.StandardArray to "standardArray",
                AbilityScoreMethod.PointBuy to "pointBuy",
                AbilityScoreMethod.Rolled to "rolled",
                AbilityScoreMethod.Manual to "manual",
            )

        fun of(decision: Decision): StoredDecision =
            when (decision) {
                is Decision.SetAbilityScores -> {
                    AbilityScoresSet(methods.getValue(decision.method), decision.scores.toList())
                }

                is Decision.ChooseSpecies -> {
                    SpeciesChosen(decision.speciesId, decision.size?.name?.lowercase())
                }

                is Decision.ChooseBackground -> {
                    BackgroundChosen(decision.backgroundId)
                }

                is Decision.SetBackgroundAbilityIncreases -> {
                    BackgroundIncreases(decision.increases.mapKeys { it.key.id })
                }

                is Decision.GainClassLevel -> {
                    ClassLevel(decision.classId, (decision.hitPoints as? HitPointGain.Rolled)?.value)
                }

                is Decision.ChooseSubclass -> {
                    SubclassChosen(decision.classId, decision.subclassId)
                }

                is Decision.ImproveAbilities -> {
                    when (val improvement = decision.improvement) {
                        is Improvement.Increase -> {
                            AbilityImprovement(
                                decision.classId,
                                decision.classLevel,
                                increases = improvement.increases.mapKeys { it.key.id },
                            )
                        }

                        is Improvement.Feat -> {
                            AbilityImprovement(
                                decision.classId,
                                decision.classLevel,
                                featId = improvement.featId.value,
                                choices = improvement.choices.mapKeys { it.key.value },
                            )
                        }
                    }
                }

                is Decision.MakeChoice -> {
                    Choice(decision.choiceId.value, decision.options)
                }

                is Decision.Equip -> {
                    Equip(decision.armorId, decision.shieldId, decision.weaponIds)
                }

                is Decision.SetInventory -> {
                    stored(decision.inventory)
                }

                is Decision.SetAttacks -> {
                    Attacks(
                        decision.corrections.mapValues { StoredAttack.of(it.value) },
                        decision.added.map(StoredAttack::of),
                    )
                }

                is Decision.Override -> {
                    Override(statKeyId(decision.key), decision.value)
                }
            }

        private fun abilities(increases: Map<String, Int>): Map<Ability, Int> =
            increases.mapNotNull { (id, amount) -> Ability.fromId(id)?.let { it to amount } }.toMap()

        /** A stable text id of a [StatKey], e.g. `skill:stealth` or `spellSaveDc:class:wizard|xphb`. */
        fun statKeyId(key: StatKey): String =
            when (key) {
                is StatKey.AbilityScore -> "abilityScore:${key.ability.id}"

                StatKey.ProficiencyBonus -> "proficiencyBonus"

                is StatKey.SavingThrow -> "savingThrow:${key.ability.id}"

                is StatKey.SkillBonus -> "skill:${key.skill.id}"

                is StatKey.Passive -> "passive:${key.skill.id}"

                StatKey.Initiative -> "initiative"

                StatKey.MaxHitPoints -> "maxHitPoints"

                StatKey.ArmorClass -> "armorClass"

                StatKey.Speed -> "speed"

                // Not "speed:fly": versions without these speeds would take it for the walking speed.
                is StatKey.SpecialSpeed -> "specialSpeed:${key.mode.id}"

                is StatKey.HitDice -> "hitDice:d${key.die.sides}"

                is StatKey.SpellSaveDc -> "spellSaveDc:${key.classId}"

                is StatKey.SpellAttackBonus -> "spellAttackBonus:${key.classId}"

                is StatKey.SpellSlots -> "spellSlots:${key.slotLevel}"

                StatKey.PactSlots -> "pactSlots"

                StatKey.CarryingCapacity -> "carryingCapacity"

                StatKey.DragLiftPush -> "dragLiftPush"
            }

        /** The [StatKey] of [statKeyId]'s text, or null if this app version does not know it. */
        fun statKeyOf(id: String): StatKey? {
            val name = id.substringBefore(':')
            val argument = id.substringAfter(':', "")
            return when (name) {
                "abilityScore" -> Ability.fromId(argument)?.let(StatKey::AbilityScore)
                "proficiencyBonus" -> StatKey.ProficiencyBonus
                "savingThrow" -> Ability.fromId(argument)?.let(StatKey::SavingThrow)
                "skill" -> Skill.fromId(argument)?.let(StatKey::SkillBonus)
                "passive" -> Skill.fromId(argument)?.let(StatKey::Passive)
                "initiative" -> StatKey.Initiative
                "maxHitPoints" -> StatKey.MaxHitPoints
                "armorClass" -> StatKey.ArmorClass
                "speed" -> StatKey.Speed
                "specialSpeed" -> SpeedMode.fromId(argument)?.let(StatKey::SpecialSpeed)
                "hitDice" -> HitDie.entries.firstOrNull { "d${it.sides}" == argument }?.let(StatKey::HitDice)
                "spellSaveDc" -> argument.takeIf { it.isNotEmpty() }?.let(StatKey::SpellSaveDc)
                "spellAttackBonus" -> argument.takeIf { it.isNotEmpty() }?.let(StatKey::SpellAttackBonus)
                "spellSlots" -> argument.toIntOrNull()?.let(StatKey::SpellSlots)
                "pactSlots" -> StatKey.PactSlots
                "carryingCapacity" -> StatKey.CarryingCapacity
                "dragLiftPush" -> StatKey.DragLiftPush
                else -> null
            }
        }
    }
}
