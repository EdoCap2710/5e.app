package io.github.edocap2710.fiveeapp.core.data.officialsheet

import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.FeatureSource
import io.github.edocap2710.fiveeapp.core.data.sheet.ResourceKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetCasting
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetEntry
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeature
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeatureGroup
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItem
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItemKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetResource
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSpell
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetWeaponTraining
import io.github.edocap2710.fiveeapp.core.data.sheet.signed
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.WeaponCategory
import io.github.edocap2710.fiveeapp.core.rules.WeaponProperty
import io.github.edocap2710.fiveeapp.core.sheet.AbilityModifier
import io.github.edocap2710.fiveeapp.core.sheet.AbilityScore
import io.github.edocap2710.fiveeapp.core.sheet.ArmorTrainingMark
import io.github.edocap2710.fiveeapp.core.sheet.AttackCell
import io.github.edocap2710.fiveeapp.core.sheet.AttackColumn
import io.github.edocap2710.fiveeapp.core.sheet.AttunedItem
import io.github.edocap2710.fiveeapp.core.sheet.AttunedItemMark
import io.github.edocap2710.fiveeapp.core.sheet.SavingThrowBonus
import io.github.edocap2710.fiveeapp.core.sheet.SavingThrowProficiency
import io.github.edocap2710.fiveeapp.core.sheet.SheetEdition
import io.github.edocap2710.fiveeapp.core.sheet.SheetField
import io.github.edocap2710.fiveeapp.core.sheet.SheetLine
import io.github.edocap2710.fiveeapp.core.sheet.SheetList
import io.github.edocap2710.fiveeapp.core.sheet.SheetMark
import io.github.edocap2710.fiveeapp.core.sheet.SheetPicture
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplate
import io.github.edocap2710.fiveeapp.core.sheet.SheetText
import io.github.edocap2710.fiveeapp.core.sheet.SheetValues
import io.github.edocap2710.fiveeapp.core.sheet.SkillBonus
import io.github.edocap2710.fiveeapp.core.sheet.SkillProficiency
import io.github.edocap2710.fiveeapp.core.sheet.SpellByLevelName
import io.github.edocap2710.fiveeapp.core.sheet.SpellByLevelPrepared
import io.github.edocap2710.fiveeapp.core.sheet.SpellColumn
import io.github.edocap2710.fiveeapp.core.sheet.SpellListCell
import io.github.edocap2710.fiveeapp.core.sheet.SpellListTag
import io.github.edocap2710.fiveeapp.core.sheet.SpellSlotsTotal
import io.github.edocap2710.fiveeapp.core.sheet.SpellTag

/** The values of a character for one official sheet, and how many rows went on in its free text. */
internal class MappedSheet(
    val values: SheetValues,
    /** Attacks beyond the rows of the attack table. */
    val attacksInText: Int,
    /** Spells beyond the rows of the spell lists. */
    val spellsInText: Int,
)

/**
 * Writes a [CharacterSheetModel] into the boxes of an official sheet, with the words of the printed sheet: English,
 * like the names of the content.
 *
 * The tables have a fixed number of rows. What does not fit goes on as text in the box for class features, which on
 * both sheets is the largest and runs through two fields; so do the notes the sheet has no box for. Features are
 * listed by name, after those with limited uses, which have a box to tick for each. Values that change in play (current hit points, spent slots, death saves) are left to the player.
 */
internal class OfficialSheetMapper(
    private val template: SheetTemplate,
) {
    fun map(
        sheet: CharacterSheetModel,
        portrait: Portrait? = null,
    ): MappedSheet = Mapping(sheet, portrait).run()

    private inner class Mapping(
        private val sheet: CharacterSheetModel,
        private val portrait: Portrait?,
    ) {
        private val texts = mutableMapOf<SheetField.Text, String>()
        private val lists = mutableMapOf<SheetField.Text, SheetList>()
        private val marks = mutableSetOf<SheetField.Mark>()

        /** What is added after the class features. */
        private val notes = mutableListOf<SheetLine>()
        private var attacksInText = 0
        private var spellsInText = 0

        fun run(): MappedSheet {
            identity()
            numbers()
            proficiencies()
            attacks()
            equipment()
            casting()
            if (template.spellListRows > 0) spellList() else spellsByLevel()
            profile()
            features()
            val pictures =
                portrait
                    ?.let {
                        mapOf<SheetField.Picture, ByteArray>(
                            SheetPicture.Portrait to it.jpeg,
                        )
                    }.orEmpty()
            val values = SheetValues(texts.filterValues(String::isNotBlank), marks, pictures, lists)
            return MappedSheet(values, attacksInText, spellsInText)
        }

        private fun put(
            field: SheetField.Text,
            text: String?,
        ) {
            if (!text.isNullOrBlank()) texts[field] = text
        }

        private fun put(
            field: SheetField.Text,
            lines: List<SheetLine>,
            compact: String? = null,
        ) {
            if (lines.isNotEmpty()) lists[field] = SheetList(lines, compact)
        }

        private fun identity() {
            put(SheetText.CharacterName, sheet.name)
            put(SheetText.Species, sheet.species?.name)
            put(SheetText.Background, sheet.background?.name)
            put(SheetText.Level, sheet.characterLevel.takeIf { it > 0 }?.toString())
            put(SheetText.Size, sheet.size.name)
            val single = sheet.classes.singleOrNull()
            val levels = sheet.classes.joinToString(SEPARATOR) { "${it.entry.name} ${it.level}" }
            put(SheetText.Class, single?.entry?.name ?: levels)
            put(SheetText.Subclass, sheet.classes.mapNotNull { it.subclass?.name }.joinToString(SEPARATOR))
            // The subclasses of a multiclass character would not fit: they head the lists of features.
            put(SheetText.ClassAndLevel, single?.run { "${entry.name}${subclass.inBrackets()} $level" } ?: levels)
        }

        /**
         * The player's words go in as they are. What one edition has no box for joins the closest one, under its name:
         * the 2024 sheet has a single box for backstory and personality and one for the appearance, the 2014 one shows
         * the appearance as a picture.
         */
        private fun profile() {
            val profile = sheet.profile

            fun text(field: ProfileField) = profile[field].trim()

            fun labelled(vararg fields: Pair<String, ProfileField>) =
                fields.map { (label, field) -> text(field).labelled(label) }.filter(String::isNotEmpty)
            put(SheetText.Alignment, text(ProfileField.Alignment))
            put(SheetText.PlayerName, text(ProfileField.PlayerName))
            put(SheetText.ExperiencePoints, text(ProfileField.ExperiencePoints))
            profileBoxes.forEach { (box, field) -> put(box, text(field)) }
            val figure = labelled(*figureLabels)
            val personality = labelled(*personalityLabels)
            val relations = labelled("Faction" to ProfileField.FactionName, "Allies" to ProfileField.Allies)
            val backstory = text(ProfileField.Backstory)
            if (template.supports(SheetText.Appearance)) {
                put(SheetText.Appearance, lines(figure.joinToString(), text(ProfileField.Appearance)))
                // The box is small: names tell the parts apart in less room than empty lines.
                val alone = personality.isEmpty() && relations.isEmpty()
                val story = if (alone) backstory else backstory.labelled("Backstory")
                put(SheetText.Backstory, lines(*personality.toTypedArray(), story, *relations.toTypedArray()))
            } else {
                put(SheetText.Backstory, lines(backstory, text(ProfileField.Appearance).labelled("Appearance")))
            }
            if (!template.supports(SheetText.Treasure)) {
                val treasure = text(ProfileField.Treasure)
                val carried = lists[SheetText.Equipment]
                put(
                    SheetText.Equipment,
                    carried?.lines.orEmpty() + listOfNotNull(item("Treasure", treasure)),
                    lines(carried?.compact.orEmpty(), treasure.labelled("Treasure")),
                )
            }
            if (!template.supports(SheetText.PlayerName)) {
                notes += listOfNotNull(item("Player", text(ProfileField.PlayerName)))
            }
            val own = listOf(text(ProfileField.Notes)).filter(String::isNotEmpty)
            notes += section("Notes", own.map(SheetLine::Paragraph))
        }

        private fun numbers() {
            put(SheetText.ArmorClass, sheet.armorClass.text)
            put(SheetText.HitPointMaximum, sheet.hitPoints.text)
            put(SheetText.HitDiceTotal, sheet.hitDice.joinToString("+") { it.text })
            put(SheetText.Initiative, sheet.initiative.text)
            // Each speed on a line of its own: the box is narrow.
            val speeds = sheet.specialSpeeds.map { "${it.mode.name} ${it.feet.text} ft." }
            put(SheetText.Speed, (listOf("${sheet.speed.text} ft.") + speeds).joinToString("\n"))
            put(SheetText.ProficiencyBonus, sheet.proficiencyBonus.text)
            put(
                SheetText.PassivePerception,
                sheet.passives
                    .firstOrNull { it.skill == Skill.Perception }
                    ?.score
                    ?.text,
            )
            sheet.abilities.forEach { line ->
                put(AbilityScore(line.ability), line.score.text)
                put(AbilityModifier(line.ability), line.modifier)
                put(SavingThrowBonus(line.ability), line.save.bonus.text)
                if (line.save.proficiency.isMarked) marks += SavingThrowProficiency(line.ability)
            }
            sheet.skills.forEach { line ->
                put(SkillBonus(line.skill), line.check.bonus.text)
                if (line.check.proficiency.isMarked) marks += SkillProficiency(line.skill)
            }
        }

        private fun proficiencies() {
            val known = sheet.proficiencies
            val weapons = known.weapons.joinToString { it.label() }
            val masteries = known.masteries.joinToString { it.name }
            val tools = known.tools.joinToString { it.tool.name + if (it.expertise) " (expertise)" else "" }
            val languages = known.languages.joinToString { it.name }
            put(
                SheetText.WeaponProficiencies,
                lines(weapons, masteries.labelled("Weapon Mastery")),
            )
            put(SheetText.ToolProficiencies, tools)
            put(SheetText.Languages, languages)
            put(
                SheetText.OtherProficienciesAndLanguages,
                listOfNotNull(
                    item("Armor", known.armor.joinToString { it.label }),
                    item("Weapons", weapons),
                    item("Tools", tools),
                    item("Languages", languages),
                ),
            )
            known.armor.forEach { marks += ArmorTrainingMark(it) }
            if (sheet.equipment.shieldWorn) marks += SheetMark.ShieldEquipped
        }

        private fun attacks() {
            val rows = sheet.attacks.take(template.attackRows)
            rows.forEachIndexed { row, attack ->
                put(AttackCell(row, AttackColumn.Name), attack.label)
                put(AttackCell(row, AttackColumn.AttackBonus), attack.toHitText)
                put(AttackCell(row, AttackColumn.Damage), attack.damageText)
                put(AttackCell(row, AttackColumn.Notes), attack.notes)
            }
            val rest = sheet.attacks.drop(template.attackRows)
            attacksInText = rest.size
            val lines =
                rest.mapNotNull { attack ->
                    val numbers = listOfNotNull(attack.toHitText, attack.damageText).joinToString()
                    item(attack.label, listOfNotNull(numbers, attack.notes).joinToString("; "))
                }
            if (hasAttackText) {
                // The 2014 rows have no column for what the weapon can do.
                val properties = rows.mapNotNull { attack -> item(attack.label, attack.notes.orEmpty()) }
                put(SheetText.AttacksAndSpellcasting, properties + lines + castingNotes())
            } else {
                notes += section("More attacks", lines)
            }
        }

        private val hasAttackText get() = template.supports(SheetText.AttacksAndSpellcasting)

        private fun equipment() {
            val slots = template.attunementSlots
            val attuned = sheet.equipment.items.filter { it.attuned }
            attuned.take(slots).forEachIndexed { slot, item ->
                put(AttunedItem(slot), item.name)
                marks += AttunedItemMark(slot)
            }
            // What has a box of its own for the attunement does not say it twice.
            val elsewhere = attuned.drop(slots).toSet()
            val items = sheet.equipment.items.map { it.label(sayAttuned = it in elsewhere) }
            put(SheetText.Equipment, items.map { SheetLine.Item(it) }, compact = items.joinToString())
            val coins = sheet.equipment.coins
            put(SheetText.PlatinumPieces, coins.platinum.orBlank())
            put(SheetText.ElectrumPieces, coins.electrum.orBlank())
            put(SheetText.GoldPieces, coins.gold.orBlank())
            put(SheetText.SilverPieces, coins.silver.orBlank())
            put(SheetText.CopperPieces, coins.copper.orBlank())
        }

        private fun Int.orBlank(): String = if (this == 0) "" else toString()

        /**
         * The sheets have one box each for the spellcasting ability, save DC and attack bonus. Several classes share
         * it in the same order, unless they all cast alike.
         */
        private fun casting() {
            val lines = sheet.casting
            put(SheetText.SpellcastingClass, lines.joinToString(SEPARATOR) { it.source.name })
            val alike = lines.distinctBy { listOf(it.ability, it.saveDc.text, it.attackBonus.text) }
            if (alike.size == 1) {
                put(SheetText.SpellcastingAbility, alike.single().ability.name)
            } else {
                val named = template.supports(SheetText.SpellcastingClass)
                put(
                    SheetText.SpellcastingAbility,
                    lines.joinToString(SEPARATOR) { it.abbreviation + if (named) "" else " (${it.source.name})" },
                )
            }
            put(SheetText.SpellcastingModifier, alike.joinToString("/") { it.modifier })
            put(SheetText.SpellSaveDc, alike.joinToString("/") { it.saveDc.text })
            put(SheetText.SpellAttackBonus, alike.joinToString("/") { it.attackBonus.text })
            slots()
            if (!hasAttackText) notes += section("Spellcasting", castingNotes())
        }

        private val SheetCasting.abbreviation get() = ability.name.take(ABBREVIATION_LENGTH)

        /** Pact Magic slots share the row of their level: "3+2" is three slots and two of Pact Magic. */
        private fun slots() {
            val pact = sheet.pactSlots
            sheet.spellSlots.forEach { put(SpellSlotsTotal(it.level), it.count.text) }
            if (pact != null) {
                val field = SpellSlotsTotal(pact.level)
                put(field, listOfNotNull(texts[field], pact.count.text).joinToString("+"))
            }
        }

        private fun castingNotes(): List<SheetLine> =
            buildList {
                // The boxes are for the classes: what else gives spells has its numbers here.
                sheet.grantedCasting.forEach { line ->
                    val numbers = "save DC ${line.saveDc.text}, spell attack ${line.attackBonus.text}"
                    add(SheetLine.Item(numbers, "${line.source.name} spells (${line.ability.name})"))
                }
                sheet.casting.forEach { line ->
                    line.preparedDaily?.let { add(SheetLine.Item("$it a day", "Prepared ${line.source.name} spells")) }
                }
                sheet.pactSlots?.takeIf { sheet.spellSlots.isNotEmpty() }?.let {
                    val slots = "${it.count.text} of the level ${it.level} slots, back after a Short Rest"
                    add(SheetLine.Item(slots, "Pact Magic"))
                }
            }

        /** 2014: a block of rows per spell level. Spells that can be cast come before those only in the spellbook. */
        private fun spellsByLevel() {
            val rest =
                sheet.spells.mapNotNull { group ->
                    val rows = template.spellRowsByLevel[group.level] ?: 0
                    val chosen = group.spells.sortedByDescending { it.ready }.take(rows)
                    val listed = group.spells.filter { it in chosen }
                    listed.forEachIndexed { row, spell ->
                        put(SpellByLevelName(group.level, row), spell.nameWithSource())
                        if (spell.ready && group.level > 0) marks += SpellByLevelPrepared(group.level, row)
                    }
                    (group.level to (group.spells - listed.toSet())).takeIf { it.second.isNotEmpty() }
                }
            continueSpells("More spells", rest)
        }

        /**
         * 2024: one list of cantrips and prepared spells; the rest of a spellbook is no part of it. An empty row
         * between the levels tells them apart, when there are rows to spare.
         */
        private fun spellList() {
            val ready = sheet.spells.flatMap { group -> group.spells.filter { it.ready }.map { group.level to it } }
            val levels = ready.map { it.first }.distinct()
            val spaced = ready.size + levels.size - 1 <= template.spellListRows
            ready.take(template.spellListRows).forEachIndexed { index, (level, spell) ->
                val row = if (spaced) index + levels.indexOf(level) else index
                put(SpellListCell(row, SpellColumn.Level), "$level")
                put(SpellListCell(row, SpellColumn.Name), spell.entry.name)
                put(
                    SpellListCell(row, SpellColumn.CastingTime),
                    spell.castingTime?.let(SheetAbbreviations::castingTime),
                )
                put(SpellListCell(row, SpellColumn.Range), spell.range?.let(SheetAbbreviations::range))
                put(SpellListCell(row, SpellColumn.Notes), spell.notes())
                if (spell.concentration) marks += SpellListTag(row, SpellTag.Concentration)
                if (spell.ritual) marks += SpellListTag(row, SpellTag.Ritual)
                if (spell.material) marks += SpellListTag(row, SpellTag.Material)
            }
            val rest = ready.drop(template.spellListRows).groupBy({ it.first }, { it.second })
            continueSpells("More prepared spells", rest.toList())
            val unprepared = sheet.spells.map { group -> group.level to group.spells.filterNot { it.ready } }
            // Only wizards have a spellbook: no need to name the class of each spell.
            notes += spellParagraph("In the spellbook, not prepared", unprepared) { it.entry.name }
        }

        private fun continueSpells(
            title: String,
            rest: List<Pair<Int, List<SheetSpell>>>,
        ) {
            spellsInText = rest.sumOf { it.second.size }
            notes += spellParagraph(title, rest)
        }

        private fun spellParagraph(
            title: String,
            groups: List<Pair<Int, List<SheetSpell>>>,
            label: (SheetSpell) -> String = { it.nameWithSource() },
        ): List<SheetLine> =
            section(
                title,
                groups.filter { it.second.isNotEmpty() }.map { (level, spells) ->
                    val heading = if (level == 0) "Cantrips" else "Level $level"
                    SheetLine.Item(spells.joinToString(transform = label), heading)
                },
            )

        /** A spell needs its source only when it is not cast like most others: with another class's numbers. */
        private fun SheetSpell.sourceLabel(): String? {
            val subclasses = sheet.classes.mapNotNull { line -> line.subclass?.let { it.name to line.entry.name } }
            val classOf = subclasses.toMap()
            val labels = sources.map { classOf[it] ?: it }.distinct()
            val only =
                sheet.casting
                    .singleOrNull()
                    ?.source
                    ?.name
            return labels.joinToString("/").takeUnless { labels.isEmpty() || only in labels }
        }

        private fun SheetSpell.nameWithSource(): String = entry.name + sourceLabel()?.let { " ($it)" }.orEmpty()

        private fun SheetSpell.notes(): String {
            // The list has a mark for the material components.
            val components =
                components
                    ?.split(", ")
                    .orEmpty()
                    .filter { it != "M" }
                    .joinToString()
            val time = duration?.let(SheetAbbreviations::duration)
            return listOfNotNull(components.ifEmpty { null }, time, sourceLabel()).joinToString("; ")
        }

        private fun features() {
            val bySource = sheet.features.groupBy { it.source }

            fun groups(vararg sources: FeatureSource) = sources.flatMap { bySource[it].orEmpty() }
            val senses =
                sheet.senses.map {
                    SheetLine.Item(
                        "${it.id.replaceFirstChar(Char::titlecase)} ${it.feet} ft.",
                    )
                }
            if (template.edition == SheetEdition.Sheet2014) {
                val lists =
                    groups(FeatureSource.Class, FeatureSource.Species, FeatureSource.Background, FeatureSource.Feats)
                        .flatMap { section(it.title(), it.featureItems()) }
                put(SheetText.FeaturesAndTraits, limitedUses() + lists + section("Senses", senses) + notes)
                return
            }
            val limited = limitedUses()
            val ofClasses = groups(FeatureSource.Class)
            val classLines =
                ofClasses.flatMap {
                    if (ofClasses.size == 1 &&
                        limited.isEmpty()
                    ) {
                        it.featureItems()
                    } else {
                        section(it.title(), it.featureItems())
                    }
                }
            put(SheetText.ClassFeatures, limited + classLines + notes)
            put(SheetText.SpeciesTraits, senses + groups(FeatureSource.Species).flatMap { it.featureItems() })
            val ofBackground =
                groups(FeatureSource.Background).flatMap { group ->
                    group.featureLines().map { SheetLine.Item("$it${group.entry.inBrackets()}") }
                }
            put(SheetText.Feats, groups(FeatureSource.Feats).flatMap { it.featureItems() } + ofBackground)
        }

        /** What runs out, except slots and hit dice, which have boxes of their own. */
        private fun limitedUses(): List<SheetLine> =
            section(
                "Limited uses",
                sheet.resources.filter { it.kind == ResourceKind.Feature }.map { resource ->
                    // Large pools, such as Lay on Hands, are kept as a number.
                    val boxes = if (resource.max <= MOST_BOXES) " " + USE_BOX.repeat(resource.max) else ""
                    SheetLine.Item(resource.usesText(resource.die.orEmpty()) + boxes, resource.name)
                },
            )

        private fun SheetFeatureGroup.title(): String =
            when (source) {
                FeatureSource.Class -> {
                    val line = sheet.classes.firstOrNull { it.entry.id == entry?.id }
                    listOfNotNull(entry?.name, line?.subclass?.name).joinToString(", ")
                }

                FeatureSource.Species, FeatureSource.Background -> {
                    entry?.name.orEmpty()
                }

                FeatureSource.Feats -> {
                    "Feats"
                }
            }

        /**
         * One line per feature with what was picked for it. Options that fill the slots of a feature (Eldritch
         * Invocations) go on its line.
         */
        private fun SheetFeatureGroup.featureLines(): List<String> {
            val (options, own) = features.partition { source == FeatureSource.Class && it.isOption }
            val picked = options.groupBy({ it.detail.orEmpty() }, { it.name }).toMutableMap()
            val lines =
                own.filterNot { it.name == SCORE_IMPROVEMENT }.map { feature ->
                    val details = listOfNotNull(feature.detail) + picked.remove(feature.name).orEmpty()
                    val again = if (feature.levels.size > 1) " (levels ${feature.levels.joinToString()})" else ""
                    feature.name + again + if (details.isEmpty()) "" else ": ${details.joinToString()}"
                }
            return lines + picked.map { (slot, names) -> "$slot: ${names.joinToString()}" }
        }

        private fun SheetFeatureGroup.featureItems() = featureLines().map { SheetLine.Item(it) }

        private val SheetFeature.isOption get() = levels.isEmpty() && detail != null

        private fun section(
            title: String,
            lines: List<SheetLine>,
        ): List<SheetLine> = if (lines.isEmpty()) emptyList() else listOf(SheetLine.Heading(title.uppercase())) + lines
    }

    private companion object {
        const val SEPARATOR = " / "
        const val ABBREVIATION_LENGTH = 3

        /** To tick by hand; without a space in it, which could end the line. */
        const val USE_BOX = "[_]"
        const val MOST_BOXES = 8

        /** The boxes only the 2014 sheet has; the mapper leaves out those of the other one. */
        val profileBoxes =
            mapOf(
                SheetText.PersonalityTraits to ProfileField.PersonalityTraits,
                SheetText.Ideals to ProfileField.Ideals,
                SheetText.Bonds to ProfileField.Bonds,
                SheetText.Flaws to ProfileField.Flaws,
                SheetText.Age to ProfileField.Age,
                SheetText.Height to ProfileField.Height,
                SheetText.Weight to ProfileField.Weight,
                SheetText.Eyes to ProfileField.Eyes,
                SheetText.Skin to ProfileField.Skin,
                SheetText.Hair to ProfileField.Hair,
                SheetText.AlliesAndOrganizations to ProfileField.Allies,
                SheetText.FactionName to ProfileField.FactionName,
                SheetText.Treasure to ProfileField.Treasure,
            )
        val figureLabels =
            arrayOf(
                "Age" to ProfileField.Age,
                "Height" to ProfileField.Height,
                "Weight" to ProfileField.Weight,
                "Eyes" to ProfileField.Eyes,
                "Skin" to ProfileField.Skin,
                "Hair" to ProfileField.Hair,
            )
        val personalityLabels =
            arrayOf(
                "Personality traits" to ProfileField.PersonalityTraits,
                "Ideals" to ProfileField.Ideals,
                "Bonds" to ProfileField.Bonds,
                "Flaws" to ProfileField.Flaws,
            )

        /** Already part of the scores, or listed as a feat. */
        const val SCORE_IMPROVEMENT = "Ability Score Improvement"

        /** The sheets have one mark for proficiency; expertise shows in the bonus. */
        val ProficiencyLevel.isMarked get() = this == ProficiencyLevel.Proficient || this == ProficiencyLevel.Expertise

        val ArmorTraining.label get() = if (this == ArmorTraining.Shield) "Shields" else name

        fun String.labelled(label: String): String = if (isEmpty()) "" else "$label: $this"

        /** An entry named [label], or null without a [text]. */
        fun item(
            label: String,
            text: String,
        ): SheetLine? = if (text.isEmpty()) null else SheetLine.Item(text, label)

        fun lines(vararg lines: String): String = lines.filter { it.isNotEmpty() }.joinToString("\n")

        fun SheetEntry?.inBrackets(): String = this?.let { " (${it.name})" }.orEmpty()

        /** `1d8+3 slashing + 2d6 fire`: with what every hit deals. */
        val SheetAttack.damageText
            get() =
                damage?.let { own ->
                    val always = extras.filter { it.use == ExtraUse.EveryHit }.map { it.damageText }
                    (listOf(listOfNotNull(own, damageType).joinToString(" ")) + always).joinToString(" + ")
                }

        val SheetExtra.damageText
            get() = listOf(damage, damageTypes.joinToString("/")).filter { it.isNotEmpty() }.joinToString(" ")

        /** `+3d6 Sneak Attack (once per turn)`. */
        val SheetExtra.note: String
            get() {
                val bonus = if (attackBonus == 0) "" else ", ${signed(attackBonus)} to hit"
                val moment =
                    when (use) {
                        ExtraUse.OncePerTurn -> "once per turn"
                        ExtraUse.WhileActive -> "while active"
                        ExtraUse.Limited -> resource?.usesText() ?: "limited uses"
                        ExtraUse.SpellSlot -> "spell slot"
                        ExtraUse.Sometimes -> "conditional"
                        ExtraUse.EveryHit -> "every hit"
                    }
                return listOfNotNull("+$damageText", name).joinToString(" ") + " ($moment$bonus)"
            }

        /** `4d8 per Short Rest`: how many there are, never how many are left. */
        fun SheetResource.usesText(die: String = ""): String =
            when {
                shortRest >= max -> "$max$die per Short Rest"
                shortRest > 0 -> "$max$die per Long Rest, $shortRest back per Short Rest"
                else -> "$max$die per Long Rest"
            }

        val SheetAttack.label
            get() =
                when {
                    offHand -> "$name (off hand)"
                    polearmStrike -> "$name (bonus action)"
                    else -> name
                }

        /** `+5`, or `DC 15` when the target rolls instead. */
        val SheetAttack.toHitText get() = if (save == null) attackBonus else "DC $attackBonus"

        val SheetAttack.notes
            get() =
                listOfNotNull(
                    save?.let { "${it.name.take(ABBREVIATION_LENGTH)} save" },
                    "$beams attacks".takeIf { beams > 1 },
                    "$attacksPerAction attacks".takeIf { attacksPerAction > 1 },
                    "not attuned".takeIf { unattuned },
                    twoHandedDamage?.let { "$it in two hands" },
                    thrownDamage?.let { "$it thrown" },
                    extras
                        // What a spell adds is with the spell.
                        .filter { it.use != ExtraUse.EveryHit && !it.fromSpell }
                        .joinToString("; ") { it.note }
                        .ifEmpty { null },
                    shots.joinToString("; ") { "${it.attackBonus}, ${it.damage} with ${it.name}" }.ifEmpty { null },
                    mastery,
                    properties,
                ).joinToString("; ").ifEmpty { null }

        fun SheetItem.label(sayAttuned: Boolean): String {
            val count = if (quantity > 1) "$quantity× " else ""
            val state =
                listOfNotNull(
                    // A weapon in use is in the attack table.
                    "worn".takeIf { inUse && kind != SheetItemKind.Weapon },
                    "attuned".takeIf { sayAttuned },
                )
            val states = if (state.isEmpty()) "" else " (${state.joinToString()})"
            return count + name + states + if (notes.isBlank()) "" else " [${notes.trim()}]"
        }

        fun SheetWeaponTraining.label(): String =
            when (this) {
                is SheetWeaponTraining.Kind -> {
                    weapon.name
                }

                is SheetWeaponTraining.MeleeWithout -> {
                    val without = properties.sorted().joinToString(" or ") { it.label }
                    "${category.name} melee weapons (not $without)"
                }

                is SheetWeaponTraining.Category -> {
                    val name = if (category == WeaponCategory.Simple) "Simple weapons" else "Martial weapons"
                    val with = properties.sorted().joinToString { it.label }
                    if (with.isEmpty()) name else "$name ($with)"
                }
            }

        val WeaponProperty.label get() = if (this == WeaponProperty.TwoHanded) "Two-Handed" else name
    }
}

/** Shortens the words of a spell for the narrow columns of the 2024 list. */
internal object SheetAbbreviations {
    private val brackets = Regex("""\s*\([^)]*\)""")
    private val count = Regex("""^1 (?=action|bonus|reaction)""")

    /** `Action`, `Bonus`, `Reaction`, `10 min`; two ways to cast are separated by a slash. */
    fun castingTime(time: String): String =
        time.replace(brackets, "").split(" or ").joinToString("/") { part ->
            units(part.trim().replace(count, "").replace(" action", ""))
                .replaceFirstChar(Char::titlecase)
        }

    fun range(range: String): String = units(range)

    /** Null for spells without a duration. */
    fun duration(duration: String): String? = units(duration).takeUnless { it == "Instantaneous" }

    private fun units(text: String): String =
        text
            .replace(Regex(" minutes?"), " min")
            .replace(Regex(" hours?"), " h")
            .replace(Regex("[ -](feet|foot)"), " ft")
            .replace(Regex(" miles?"), " mi")
}
