package io.github.edocap2710.fiveeapp.feature.browse.filter

import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.feature.browse.R

/**
 * String resources of facet titles and of the facet values the app translates (contract §6.2).
 * Values without a resource (class names of other games, damage types, environments, …) are shown
 * as stored, capitalised.
 */
internal object FacetLabelRes {
    val titles: Map<String, Int> =
        mapOf(
            "level" to R.string.browse_facet_level,
            "school" to R.string.browse_facet_school,
            "classes" to R.string.browse_facet_classes,
            "concentration" to R.string.browse_facet_concentration,
            "ritual" to R.string.browse_facet_ritual,
            "castingTime" to R.string.browse_facet_casting_time,
            "rangeType" to R.string.browse_facet_range_type,
            "rangeFeet" to R.string.browse_facet_range_feet,
            "area" to R.string.browse_facet_area,
            "components" to R.string.browse_facet_components,
            "materialCost" to R.string.browse_facet_material_cost,
            "materialConsumed" to R.string.browse_facet_material_consumed,
            "duration" to R.string.browse_facet_duration,
            "classesOptional" to R.string.browse_facet_classes_optional,
            "subclasses" to R.string.browse_facet_subclasses,
            "damage" to R.string.browse_facet_damage,
            "saves" to R.string.browse_facet_saves,
            "conditions" to R.string.browse_facet_conditions,
            "attack" to R.string.browse_facet_attack,
            "crValue" to R.string.browse_facet_cr_value,
            "type" to R.string.browse_facet_type,
            "size" to R.string.browse_facet_size,
            "typeTags" to R.string.browse_facet_type_tags,
            "alignment" to R.string.browse_facet_alignment,
            "environment" to R.string.browse_facet_environment,
            "speeds" to R.string.browse_facet_speeds,
            "senses" to R.string.browse_facet_senses,
            "resist" to R.string.browse_facet_resist,
            "immune" to R.string.browse_facet_immune,
            "vulnerable" to R.string.browse_facet_vulnerable,
            "conditionImmune" to R.string.browse_facet_condition_immune,
            "legendary" to R.string.browse_facet_legendary,
            "mythic" to R.string.browse_facet_mythic,
            "lair" to R.string.browse_facet_lair,
            "spellcaster" to R.string.browse_facet_spellcaster,
            "npc" to R.string.browse_facet_npc,
            "named" to R.string.browse_facet_named,
            "languages" to R.string.browse_facet_languages,
            "rarity" to R.string.browse_facet_rarity,
            "attunement" to R.string.browse_facet_attunement,
            "magic" to R.string.browse_facet_magic,
            "origin" to R.string.browse_facet_origin,
            "wondrous" to R.string.browse_facet_wondrous,
            "weapon" to R.string.browse_facet_weapon,
            "armor" to R.string.browse_facet_armor,
            "shield" to R.string.browse_facet_shield,
            "tattoo" to R.string.browse_facet_tattoo,
            "sentient" to R.string.browse_facet_sentient,
            "curse" to R.string.browse_facet_curse,
            "poison" to R.string.browse_facet_poison,
            "firearm" to R.string.browse_facet_firearm,
            "charges" to R.string.browse_facet_charges,
            "attunementBy" to R.string.browse_facet_attunement_by,
            "weaponCategory" to R.string.browse_facet_weapon_category,
            "properties" to R.string.browse_facet_properties,
            "mastery" to R.string.browse_facet_mastery,
            "tier" to R.string.browse_facet_tier,
            "valueCp" to R.string.browse_facet_value_cp,
            "weightLb" to R.string.browse_facet_weight_lb,
            "focus" to R.string.browse_facet_focus,
            "casterProgression" to R.string.browse_facet_caster_progression,
            "hitDie" to R.string.browse_facet_hit_die,
            "primaryAbility" to R.string.browse_facet_primary_ability,
            "spellcastingAbility" to R.string.browse_facet_spellcasting_ability,
            "class" to R.string.browse_facet_class,
            "subclass" to R.string.browse_facet_subclass,
            "creatureType" to R.string.browse_facet_creature_type,
            "lineage" to R.string.browse_facet_lineage,
            "speed" to R.string.browse_facet_speed,
            "darkvision" to R.string.browse_facet_darkvision,
            "abilityBonus" to R.string.browse_facet_ability_bonus,
            "skills" to R.string.browse_facet_skills,
            "abilities" to R.string.browse_facet_abilities,
            "feats" to R.string.browse_facet_feats,
            "category" to R.string.browse_facet_category,
            "abilityIncrease" to R.string.browse_facet_ability_increase,
            "hasPrerequisite" to R.string.browse_facet_has_prerequisite,
            "prereqLevel" to R.string.browse_facet_prereq_level,
            "repeatable" to R.string.browse_facet_repeatable,
            "featureType" to R.string.browse_facet_feature_type,
            "ruleType" to R.string.browse_facet_rule_type,
            "time" to R.string.browse_facet_time,
            "ability" to R.string.browse_facet_ability,
            "trapHazType" to R.string.browse_facet_trap_haz_type,
            "script" to R.string.browse_facet_script,
            "pantheon" to R.string.browse_facet_pantheon,
            "domains" to R.string.browse_facet_domains,
        )

    private val school: Map<String, Int> =
        mapOf(
            "abjuration" to R.string.browse_value_school_abjuration,
            "conjuration" to R.string.browse_value_school_conjuration,
            "divination" to R.string.browse_value_school_divination,
            "enchantment" to R.string.browse_value_school_enchantment,
            "evocation" to R.string.browse_value_school_evocation,
            "illusion" to R.string.browse_value_school_illusion,
            "necromancy" to R.string.browse_value_school_necromancy,
            "transmutation" to R.string.browse_value_school_transmutation,
            "psionic" to R.string.browse_value_school_psionic,
        )

    private val size: Map<String, Int> =
        mapOf(
            "tiny" to R.string.browse_value_size_tiny,
            "small" to R.string.browse_value_size_small,
            "medium" to R.string.browse_value_size_medium,
            "large" to R.string.browse_value_size_large,
            "huge" to R.string.browse_value_size_huge,
            "gargantuan" to R.string.browse_value_size_gargantuan,
            "varies" to R.string.browse_value_size_varies,
        )

    private val rarity: Map<String, Int> =
        mapOf(
            "none" to R.string.browse_value_rarity_none,
            "common" to R.string.browse_value_rarity_common,
            "uncommon" to R.string.browse_value_rarity_uncommon,
            "rare" to R.string.browse_value_rarity_rare,
            "very rare" to R.string.browse_value_rarity_very_rare,
            "legendary" to R.string.browse_value_rarity_legendary,
            "artifact" to R.string.browse_value_rarity_artifact,
            "varies" to R.string.browse_value_rarity_varies,
            "unknown" to R.string.browse_value_rarity_unknown,
            "unknown (magic)" to R.string.browse_value_rarity_unknown_magic,
        )

    private val itemType: Map<String, Int> =
        mapOf(
            "\$A" to R.string.browse_value_item_type_treasure_art,
            "\$C" to R.string.browse_value_item_type_treasure_coin,
            "\$G" to R.string.browse_value_item_type_treasure_gem,
            "A" to R.string.browse_value_item_type_a,
            "AF" to R.string.browse_value_item_type_af,
            "AIR" to R.string.browse_value_item_type_air,
            "AT" to R.string.browse_value_item_type_at,
            "EXP" to R.string.browse_value_item_type_exp,
            "FD" to R.string.browse_value_item_type_fd,
            "G" to R.string.browse_value_item_type_g,
            "GS" to R.string.browse_value_item_type_gs,
            "GV" to R.string.browse_value_item_type_gv,
            "HA" to R.string.browse_value_item_type_ha,
            "INS" to R.string.browse_value_item_type_ins,
            "LA" to R.string.browse_value_item_type_la,
            "M" to R.string.browse_value_item_type_m,
            "MA" to R.string.browse_value_item_type_ma,
            "MNT" to R.string.browse_value_item_type_mnt,
            "OTH" to R.string.browse_value_item_type_oth,
            "P" to R.string.browse_value_item_type_p,
            "R" to R.string.browse_value_item_type_r,
            "RD" to R.string.browse_value_item_type_rd,
            "RG" to R.string.browse_value_item_type_rg,
            "S" to R.string.browse_value_item_type_s,
            "SC" to R.string.browse_value_item_type_sc,
            "SCF" to R.string.browse_value_item_type_scf,
            "SHP" to R.string.browse_value_item_type_shp,
            "SPC" to R.string.browse_value_item_type_spc,
            "T" to R.string.browse_value_item_type_t,
            "TAH" to R.string.browse_value_item_type_tah,
            "TB" to R.string.browse_value_item_type_tb,
            "TG" to R.string.browse_value_item_type_tg,
            "VEH" to R.string.browse_value_item_type_veh,
            "WD" to R.string.browse_value_item_type_wd,
        )

    private val creatureType: Map<String, Int> =
        mapOf(
            "aberration" to R.string.browse_value_creature_type_aberration,
            "beast" to R.string.browse_value_creature_type_beast,
            "celestial" to R.string.browse_value_creature_type_celestial,
            "construct" to R.string.browse_value_creature_type_construct,
            "dragon" to R.string.browse_value_creature_type_dragon,
            "elemental" to R.string.browse_value_creature_type_elemental,
            "fey" to R.string.browse_value_creature_type_fey,
            "fiend" to R.string.browse_value_creature_type_fiend,
            "giant" to R.string.browse_value_creature_type_giant,
            "humanoid" to R.string.browse_value_creature_type_humanoid,
            "monstrosity" to R.string.browse_value_creature_type_monstrosity,
            "ooze" to R.string.browse_value_creature_type_ooze,
            "plant" to R.string.browse_value_creature_type_plant,
            "undead" to R.string.browse_value_creature_type_undead,
            "special" to R.string.browse_value_creature_type_special,
        )

    private val languageType: Map<String, Int> =
        mapOf(
            "standard" to R.string.browse_value_language_type_standard,
            "exotic" to R.string.browse_value_language_type_exotic,
            "rare" to R.string.browse_value_language_type_rare,
            "secret" to R.string.browse_value_language_type_secret,
        )

    private val featCategory: Map<String, Int> =
        mapOf(
            "O" to R.string.browse_value_feat_category_o,
            "G" to R.string.browse_value_feat_category_g,
            "FS" to R.string.browse_value_feat_category_fs,
            "FS:P" to R.string.browse_value_feat_category_fs_p,
            "FS:R" to R.string.browse_value_feat_category_fs_r,
            "EB" to R.string.browse_value_feat_category_eb,
            "D" to R.string.browse_value_feat_category_d,
            "DG" to R.string.browse_value_feat_category_dg,
        )

    private val featureType: Map<String, Int> =
        mapOf(
            "AI" to R.string.browse_value_feature_type_ai,
            "AS" to R.string.browse_value_feature_type_as,
            "ED" to R.string.browse_value_feature_type_ed,
            "EI" to R.string.browse_value_feature_type_ei,
            "FS:B" to R.string.browse_value_feature_type_fs_b,
            "FS:F" to R.string.browse_value_feature_type_fs_f,
            "FS:P" to R.string.browse_value_feature_type_fs_p,
            "FS:R" to R.string.browse_value_feature_type_fs_r,
            "MM" to R.string.browse_value_feature_type_mm,
            "MV:B" to R.string.browse_value_feature_type_mv_b,
            "PB" to R.string.browse_value_feature_type_pb,
            "RN" to R.string.browse_value_feature_type_rn,
        )

    private val ruleType: Map<String, Int> =
        mapOf(
            "C" to R.string.browse_value_rule_type_c,
            "O" to R.string.browse_value_rule_type_o,
            "V" to R.string.browse_value_rule_type_v,
            "VO" to R.string.browse_value_rule_type_vo,
        )

    private val trapHazType: Map<String, Int> =
        mapOf(
            "MECH" to R.string.browse_value_trap_haz_type_mech,
            "MAG" to R.string.browse_value_trap_haz_type_mag,
            "SMPL" to R.string.browse_value_trap_haz_type_smpl,
            "CMPX" to R.string.browse_value_trap_haz_type_cmpx,
            "TRP" to R.string.browse_value_trap_haz_type_trp,
            "HAUNT" to R.string.browse_value_trap_haz_type_haunt,
            "HAZ" to R.string.browse_value_trap_haz_type_haz,
            "ENV" to R.string.browse_value_trap_haz_type_env,
            "WLD" to R.string.browse_value_trap_haz_type_wld,
            "WTH" to R.string.browse_value_trap_haz_type_wth,
            "EST" to R.string.browse_value_trap_haz_type_est,
            "GEN" to R.string.browse_value_trap_haz_type_gen,
        )

    private val origin: Map<String, Int> =
        mapOf(
            "base" to R.string.browse_value_origin_base,
            "item" to R.string.browse_value_origin_item,
            "group" to R.string.browse_value_origin_group,
            "generic" to R.string.browse_value_origin_generic,
            "variant" to R.string.browse_value_origin_variant,
        )

    private val casterProgression: Map<String, Int> =
        mapOf(
            "full" to R.string.browse_value_caster_progression_full,
            "1/2" to R.string.browse_value_caster_progression_half,
            "1/3" to R.string.browse_value_caster_progression_third,
            "pact" to R.string.browse_value_caster_progression_pact,
            "artificer" to R.string.browse_value_caster_progression_artificer,
        )

    private val ability: Map<String, Int> =
        mapOf(
            "str" to R.string.browse_value_ability_str,
            "dex" to R.string.browse_value_ability_dex,
            "con" to R.string.browse_value_ability_con,
            "int" to R.string.browse_value_ability_int,
            "wis" to R.string.browse_value_ability_wis,
            "cha" to R.string.browse_value_ability_cha,
        )

    private val time: Map<String, Int> =
        mapOf(
            "action" to R.string.browse_value_time_action,
            "bonus" to R.string.browse_value_time_bonus,
            "reaction" to R.string.browse_value_time_reaction,
            "minute" to R.string.browse_value_time_minute,
            "hour" to R.string.browse_value_time_hour,
            "round" to R.string.browse_value_time_round,
            "special" to R.string.browse_value_time_special,
        )

    private val duration: Map<String, Int> =
        mapOf(
            "instant" to R.string.browse_value_duration_instant,
            "timed" to R.string.browse_value_duration_timed,
            "permanent" to R.string.browse_value_duration_permanent,
            "special" to R.string.browse_value_duration_special,
        )

    private val rangeType: Map<String, Int> =
        mapOf(
            "self" to R.string.browse_value_range_type_self,
            "touch" to R.string.browse_value_range_type_touch,
            "feet" to R.string.browse_value_range_type_feet,
            "miles" to R.string.browse_value_range_type_miles,
            "sight" to R.string.browse_value_range_type_sight,
            "unlimited" to R.string.browse_value_range_type_unlimited,
            "special" to R.string.browse_value_range_type_special,
        )

    private val components: Map<String, Int> =
        mapOf(
            "v" to R.string.browse_value_components_v,
            "s" to R.string.browse_value_components_s,
            "m" to R.string.browse_value_components_m,
            "r" to R.string.browse_value_components_r,
        )

    private val alignment: Map<String, Int> =
        mapOf(
            "lawful" to R.string.browse_value_alignment_lawful,
            "neutral" to R.string.browse_value_alignment_neutral,
            "chaotic" to R.string.browse_value_alignment_chaotic,
            "good" to R.string.browse_value_alignment_good,
            "evil" to R.string.browse_value_alignment_evil,
            "unaligned" to R.string.browse_value_alignment_unaligned,
            "any" to R.string.browse_value_alignment_any,
        )

    private val speed: Map<String, Int> =
        mapOf(
            "walk" to R.string.browse_value_speed_walk,
            "fly" to R.string.browse_value_speed_fly,
            "hover" to R.string.browse_value_speed_hover,
            "swim" to R.string.browse_value_speed_swim,
            "climb" to R.string.browse_value_speed_climb,
            "burrow" to R.string.browse_value_speed_burrow,
        )

    private val sense: Map<String, Int> =
        mapOf(
            "blindsight" to R.string.browse_value_sense_blindsight,
            "darkvision" to R.string.browse_value_sense_darkvision,
            "superior darkvision" to R.string.browse_value_sense_superior_darkvision,
            "tremorsense" to R.string.browse_value_sense_tremorsense,
            "truesight" to R.string.browse_value_sense_truesight,
        )

    private val weaponCategory: Map<String, Int> =
        mapOf(
            "simple" to R.string.browse_value_weapon_category_simple,
            "martial" to R.string.browse_value_weapon_category_martial,
        )

    private val tier: Map<String, Int> =
        mapOf(
            "minor" to R.string.browse_value_tier_minor,
            "major" to R.string.browse_value_tier_major,
        )

    private val attack: Map<String, Int> =
        mapOf(
            "melee" to R.string.browse_value_attack_melee,
            "ranged" to R.string.browse_value_attack_ranged,
        )

    private val `class`: Map<String, Int> =
        mapOf(
            "artificer" to R.string.browse_value_class_artificer,
            "barbarian" to R.string.browse_value_class_barbarian,
            "bard" to R.string.browse_value_class_bard,
            "cleric" to R.string.browse_value_class_cleric,
            "druid" to R.string.browse_value_class_druid,
            "fighter" to R.string.browse_value_class_fighter,
            "monk" to R.string.browse_value_class_monk,
            "paladin" to R.string.browse_value_class_paladin,
            "ranger" to R.string.browse_value_class_ranger,
            "rogue" to R.string.browse_value_class_rogue,
            "sorcerer" to R.string.browse_value_class_sorcerer,
            "warlock" to R.string.browse_value_class_warlock,
            "wizard" to R.string.browse_value_class_wizard,
        )

    private val saves: Map<String, Int> =
        mapOf(
            "strength" to R.string.browse_value_ability_str,
            "dexterity" to R.string.browse_value_ability_dex,
            "constitution" to R.string.browse_value_ability_con,
            "intelligence" to R.string.browse_value_ability_int,
            "wisdom" to R.string.browse_value_ability_wis,
            "charisma" to R.string.browse_value_ability_cha,
        )

    /** The value labels of [key] for entries of [kind], or `null` when values are shown as stored. */
    fun valuesOf(
        kind: Kind,
        key: String,
    ): Map<String, Int>? =
        when (key) {
            "school" -> {
                school
            }

            "size" -> {
                size
            }

            "rarity" -> {
                rarity
            }

            "type" -> {
                when (kind) {
                    Kind.Item -> itemType
                    Kind.Monster -> creatureType
                    Kind.Language -> languageType
                    else -> null
                }
            }

            "creatureType" -> {
                creatureType
            }

            "category" -> {
                if (kind == Kind.Feat) featCategory else null
            }

            "featureType" -> {
                featureType
            }

            "ruleType" -> {
                ruleType
            }

            "trapHazType" -> {
                trapHazType
            }

            "origin" -> {
                origin
            }

            "casterProgression" -> {
                casterProgression
            }

            "primaryAbility", "spellcastingAbility", "abilityBonus", "abilities", "abilityIncrease", "ability" -> {
                ability
            }

            "saves" -> {
                saves
            }

            "castingTime", "time" -> {
                time
            }

            "duration" -> {
                duration
            }

            "rangeType" -> {
                rangeType
            }

            "components" -> {
                components
            }

            "alignment" -> {
                alignment
            }

            "speeds" -> {
                speed
            }

            "senses" -> {
                sense
            }

            "weaponCategory" -> {
                weaponCategory
            }

            "tier" -> {
                tier
            }

            "attack" -> {
                attack
            }

            "classes", "classesOptional", "attunementBy", "focus" -> {
                `class`
            }

            else -> {
                null
            }
        }
}
