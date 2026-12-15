package io.github.edocap2710.fiveeapp.core.data.officialsheet

import io.github.edocap2710.fiveeapp.core.sheet.ArmorTrainingMark
import io.github.edocap2710.fiveeapp.core.sheet.AttackCell
import io.github.edocap2710.fiveeapp.core.sheet.AttunedItem
import io.github.edocap2710.fiveeapp.core.sheet.AttunedItemMark
import io.github.edocap2710.fiveeapp.core.sheet.SheetField
import io.github.edocap2710.fiveeapp.core.sheet.SheetText
import io.github.edocap2710.fiveeapp.core.sheet.SpellByLevelName
import io.github.edocap2710.fiveeapp.core.sheet.SpellByLevelPrepared
import io.github.edocap2710.fiveeapp.core.sheet.SpellListCell
import io.github.edocap2710.fiveeapp.core.sheet.SpellListTag
import io.github.edocap2710.fiveeapp.core.sheet.SpellSlotExpendedMark
import io.github.edocap2710.fiveeapp.core.sheet.SpellSlotsExpended
import io.github.edocap2710.fiveeapp.core.sheet.SpellSlotsTotal

/** The part of the sheet a box belongs to. */
internal val SheetField.section: SheetSection
    get() =
        when (this) {
            is AttackCell -> {
                SheetSection.Attacks
            }

            is SpellByLevelName, is SpellByLevelPrepared, is SpellListCell, is SpellListTag, is SpellSlotsTotal,
            is SpellSlotsExpended, is SpellSlotExpendedMark,
            -> {
                SheetSection.Spells
            }

            is AttunedItem, is AttunedItemMark -> {
                SheetSection.Equipment
            }

            is ArmorTrainingMark -> {
                SheetSection.Proficiencies
            }

            is SheetText -> {
                textSection
            }

            else -> {
                SheetSection.Numbers
            }
        }

private val SheetText.textSection: SheetSection
    get() =
        when (this) {
            SheetText.ArmorClass, SheetText.ShieldBonus, SheetText.Initiative, SheetText.Speed,
            SheetText.ProficiencyBonus, SheetText.PassivePerception, SheetText.HitPointMaximum,
            SheetText.HitPointsCurrent, SheetText.HitPointsTemporary, SheetText.HitDiceTotal,
            SheetText.HitDiceCurrent, SheetText.HitDiceSpent,
            -> SheetSection.Numbers

            SheetText.AttacksAndSpellcasting -> SheetSection.Attacks

            SheetText.SpellcastingClass, SheetText.SpellcastingAbility, SheetText.SpellcastingModifier,
            SheetText.SpellSaveDc, SheetText.SpellAttackBonus,
            -> SheetSection.Spells

            SheetText.OtherProficienciesAndLanguages, SheetText.WeaponProficiencies, SheetText.ToolProficiencies,
            SheetText.Languages,
            -> SheetSection.Proficiencies

            SheetText.FeaturesAndTraits, SheetText.ClassFeatures, SheetText.SpeciesTraits, SheetText.Feats,
            -> SheetSection.Features

            SheetText.Equipment, SheetText.Treasure, SheetText.CopperPieces, SheetText.SilverPieces,
            SheetText.ElectrumPieces, SheetText.GoldPieces, SheetText.PlatinumPieces,
            -> SheetSection.Equipment

            SheetText.PersonalityTraits, SheetText.Ideals, SheetText.Bonds, SheetText.Flaws, SheetText.Age,
            SheetText.Height, SheetText.Weight, SheetText.Eyes, SheetText.Skin, SheetText.Hair, SheetText.Appearance,
            SheetText.AlliesAndOrganizations, SheetText.FactionName, SheetText.Backstory,
            -> SheetSection.Roleplay

            else -> SheetSection.Identity
        }
