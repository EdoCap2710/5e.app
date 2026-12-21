package io.github.edocap2710.fiveeapp.core.data.explain

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.rules.RulesHeader
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Skill
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Digests of real entries, as the pipeline built them (`explain/entries.json`, long sections shortened). */
class DigestWriterTest {
    @Serializable
    private data class Fixture(
        val id: String,
        val kind: String,
        val name: String,
        val header: RulesHeader,
        val blocks: List<Block>,
    )

    private val entries: Map<String, Fixture> by lazy {
        val json =
            checkNotNull(javaClass.getResourceAsStream("/explain/entries.json")).bufferedReader().use { it.readText() }
        FiveeJson.decodeFromString(ListSerializer(Fixture.serializer()), json).associateBy { it.id }
    }

    private fun digest(
        id: String,
        names: Map<EntryId, String> = emptyMap(),
    ): EntryDigest {
        val entry = entries.getValue(id)
        return DigestWriter.write(Kind.fromId(entry.kind), entry.blocks, entry.header.rules, names)
    }

    @Test
    fun aFeatSaysWhatItGivesAndNotItsOpeningLine() {
        val alert2024 = digest("feat:alert|xphb")
        assertEquals(
            "When you roll Initiative, you can add your Proficiency Bonus to the roll. Immediately after you roll " +
                "Initiative, you can swap your Initiative with the Initiative of one willing ally in the same combat.",
            alert2024.summary,
        )
        assertEquals(emptyList<String>(), alert2024.more)

        // "Always on the lookout for danger, you gain the following benefits:" says nothing to choose by.
        val alert2014 = digest("feat:alert|phb").summary
        assertTrue(alert2014, alert2014.startsWith("You gain a +5 bonus to initiative. You can't be surprised"))

        val crusher = digest("feat:crusher|tce").summary
        assertTrue(crusher, crusher.startsWith("Once per turn, when you hit a creature"))
    }

    @Test
    fun theAbilityAFeatRaisesComesFromItsRules() {
        val athlete = digest("feat:athlete|xphb")
        assertEquals(
            listOf("str", "dex"),
            athlete.increases
                ?.choices
                ?.single()
                ?.from,
        )
        assertTrue(athlete.summary, athlete.summary.startsWith("You gain a Climb Speed equal to your Speed."))
        assertEquals(listOf("Jumping"), athlete.more)
        assertNull(digest("feat:alert|xphb").increases)
    }

    @Test
    fun magicInitiateTellsItsCantripsAndItsSpell() {
        val feat = digest("feat:magic initiate; wizard|xphb")
        assertEquals(
            "You learn two cantrips of your choice from the Wizard spell list. " +
                "Choose a level 1 spell from the Wizard spell list.",
            feat.summary,
        )
        assertEquals(listOf("Spell Change"), feat.more)
    }

    @Test
    fun aShortOrColourfulFirstSentenceGoesOn() {
        val savage = digest("feat:savage attacker|xphb").summary
        assertTrue(savage, savage.startsWith("You've trained to deal particularly damaging strikes. Once per turn"))
        val lucky = digest("feat:lucky|phb").summary
        assertTrue(lucky, "You have 3 luck points." in lucky)
        val musician = digest("feat:musician|xphb").summary
        assertTrue(musician, "three Musical Instruments of your choice. As you finish" in musician)
    }

    @Test
    fun aBackgroundListsWhatItGives() {
        assertEquals(
            BackgroundGifts(
                abilities = listOf(Ability.Intelligence, Ability.Wisdom, Ability.Charisma),
                feat = "Magic Initiate (Cleric)",
                skills = listOf(Skill.Insight, Skill.Religion),
                tools = "Calligrapher's Supplies",
            ),
            digest("background:acolyte|xphb").background,
        )
        assertEquals(
            BackgroundGifts(skills = listOf(Skill.Insight, Skill.Religion), languages = "Two of your choice"),
            digest("background:acolyte|phb").background,
        )
    }

    @Test
    fun aBackgroundWithSkillsToChooseKeepsTheWordsOfTheBook() {
        val scholar = checkNotNull(digest("background:cloistered scholar|scag").background)
        assertEquals(emptyList<Skill>(), scholar.skills)
        assertEquals("History, plus your choice of one from among Arcana, Nature, and Religion", scholar.skillText)
    }

    @Test
    fun aFeatOnlyTheRulesDataHasIsNamed() {
        val rules = entries.getValue("background:ruined|bmt").header.rules
        val ids = DigestWriter.referenced(Kind.Background, rules)
        assertEquals(listOf("feat:alert|phb", "feat:skilled|phb", "feat:tough|phb"), ids.map { it.value })
        val names = ids.zip(listOf("Alert", "Skilled", "Tough")).toMap()
        assertEquals("Alert / Skilled / Tough", digest("background:ruined|bmt", names).background?.feat)
        assertNull(digest("background:ruined|bmt").background?.feat)
    }

    @Test
    fun aSubclassOpensWithItsMottoOrFirstLineThenItsFeatures() {
        assertEquals(
            EntryDigest(
                summary = "Create Explosive Elemental Effects.",
                more =
                    listOf(
                        "Evocation Savant",
                        "Potent Cantrip",
                        "Sculpt Spells",
                        "Empowered Evocation",
                        "Overchannel",
                    ),
            ),
            digest("subclass:evoker|wizard|xphb|xphb"),
        )
        val life = digest("subclass:life|cleric|phb|phb")
        assertTrue(life.summary, life.summary.startsWith("The Life domain focuses on") && life.summary.length <= 111)
        assertEquals(listOf("Bonus Proficiency", "Disciple of Life"), life.more.take(2))
        // Tasha's notes "1st-level Clockwork Soul feature" are no description.
        assertEquals(
            "The cosmic force of order has suffused you with magic.",
            digest("subclass:clockwork soul|sorcerer|phb|tce").summary,
        )
    }

    @Test
    fun anInvocationSaysWhatItDoes() {
        assertEquals(
            EntryDigest(
                "Choose one of your known Warlock cantrips that deals damage. " +
                    "You can add your Charisma modifier to that spell's damage rolls.",
            ),
            digest("optfeature:agonizing blast|xphb"),
        )
        assertEquals(
            EntryDigest("You gain proficiency in the Deception and Persuasion skills."),
            digest("optfeature:beguiling influence|phb"),
        )
    }

    @Test
    fun aFeatureTellsHowItWorksAndNamesItsOptions() {
        val order = digest("classfeature:divine order|cleric|xphb|1|xphb")
        assertEquals("You have dedicated yourself to one of the following sacred roles of your choice.", order.summary)
        assertEquals(listOf("Protector", "Thaumaturge"), order.more)
        val recovery = digest("classfeature:arcane recovery|wizard|phb|1|phb").summary
        assertTrue(recovery, "Once per day when you finish a short rest" in recovery)
    }

    @Test
    fun theOptionOfAFeatureIsTheSectionWithItsName() {
        val order = entries.getValue("classfeature:divine order|cleric|xphb|1|xphb").blocks
        val protector = checkNotNull(DigestWriter.section(order, "Protector"))
        assertEquals(
            "Trained for battle, you gain proficiency with Martial weapons and training with Heavy armor.",
            DigestWriter.write(Kind.OptFeature, protector, rules = null).summary,
        )
        assertNull(DigestWriter.section(order, "Acid"))
        // Titles of a subclass's features carry their level.
        val evoker = entries.getValue("subclass:evoker|wizard|xphb|xphb").blocks
        assertTrue(checkNotNull(DigestWriter.section(evoker, "Potent Cantrip")).plainText().isNotEmpty())
    }

    @Test
    fun aSpeciesIsItsTraits() {
        assertEquals(
            EntryDigest(more = listOf("Adrenaline Rush", "Darkvision", "Relentless Endurance")),
            digest("race:orc|xphb"),
        )
        val dwarf = digest("race:dwarf (hill)|phb")
        assertEquals(mapOf("con" to 2, "wis" to 1), dwarf.increases?.fixed)
        assertTrue(dwarf.more.toString(), "Dwarven Resilience" in dwarf.more && "Age" !in dwarf.more)
    }

    @Test
    fun aCreatureIsItsNumbers() {
        // Wolf (Monster Manual 2024), as the pipeline writes its header.
        val wolf =
            """{"subtitle":["Medium Beast, Unaligned"],"fields":[{"k":"ac","v":["12"]},
            {"k":"hp","v":["11 (",{"t":"dice","c":["2d8 + 2"],"e":"2d8+2"},")"]},{"k":"speed","v":["40 ft."]},
            {"k":"cr","v":["1/4 (XP 50; PB +2)"]}]}"""
        assertEquals(
            "CR 1/4 · AC 12 · HP 11 · Speed 40 ft.",
            DigestWriter.creature(FiveeJson.decodeFromString(Header.serializer(), wolf)).summary,
        )
    }
}
