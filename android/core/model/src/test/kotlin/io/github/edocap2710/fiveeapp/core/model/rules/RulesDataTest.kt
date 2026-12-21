package io.github.edocap2710.fiveeapp.core.model.rules

import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.fixture
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Decodes real `header.rules` objects (pipeline output at v2.42.0) into the views of their kind. */
class RulesDataTest {
    private val samples = FiveeJson.parseToJsonElement(fixture("rules-samples.json")).jsonObject

    private fun rules(id: String): JsonObject = samples.getValue(id).jsonObject

    @Test
    fun aHeaderWithoutRulesHasNone() {
        assertNull(FiveeJson.decodeFromString(RulesHeader.serializer(), """{"subtitle": []}""").rules)
    }

    @Test
    fun classRulesCarryProficienciesCastingAndSlots() {
        val warlock = decodeRules<ClassRules>(rules("class:warlock|xphb"))

        assertEquals(8, warlock.hitDie)
        assertEquals(listOf("wis", "cha"), warlock.saves)
        assertEquals(
            2,
            warlock.proficiencies.skills
                .single()
                .choices
                .single()
                .count,
        )
        assertEquals(
            listOf("light"),
            warlock.proficiencies.armor
                .single()
                .fixed,
        )
        val casting = checkNotNull(warlock.spellcasting)
        assertEquals("pact", casting.progression)
        assertEquals(20, casting.cantrips.size)
        assertEquals(PactSlots(1, 1), casting.pactSlots.first())
        val invocations = warlock.optionalFeatures.single()
        assertEquals(Pool("optfeature", mapOf("featureType" to listOf("EI"))), invocations.pool)
        assertEquals(1, invocations.known.first())
        assertTrue(checkNotNull(warlock.equipment).fromBackground)
    }

    @Test
    fun aClassicClassHasEquipmentGroupsAGoldAlternativeAndAPreparedFormula() {
        val cleric = decodeRules<ClassRules>(rules("class:cleric|phb"))

        val equipment = checkNotNull(cleric.equipment)
        assertEquals(GoldAlternative("5d4", 10), equipment.goldAlternative)
        assertEquals(
            listOf("a", "b"),
            equipment.groups
                .first()
                .options
                .map { it.label },
        )
        val focus =
            equipment.groups
                .last()
                .fixed
                .single { it.pools.isNotEmpty() }
        assertEquals(listOf("holy"), focus.pools.single().filters["focus"])
        assertEquals(listOf("false"), focus.pools.single().filters["magic"])
        assertEquals(PreparedFormula("wis", 1), cleric.spellcasting?.preparedFormula)
        assertEquals(listOf(1, 2, 6, 8, 17), cleric.subclassLevels)
    }

    @Test
    fun speciesRulesHaveSizeSpeedSensesGrantsAndNamedSpellAlternatives() {
        val json = rules("race:elf|xphb")
        val elf = decodeRules<RaceRules>(json)
        val grants = decodeRules<GrantRules>(json)

        assertEquals(listOf("medium"), elf.size)
        assertEquals(30, elf.speed["walk"])
        assertEquals(60, elf.senses["darkvision"])
        assertEquals(listOf("Drow", "High Elf", "Wood Elf"), elf.spells.map { it.name })
        val cantrip = elf.spells[1].grants.single { it.choose != null }
        assertEquals(
            listOf("0"),
            cantrip.choose
                ?.pools
                ?.single()
                ?.filters
                ?.get("level"),
        )
        assertEquals(
            listOf("insight", "perception", "survival"),
            grants.skills
                .single()
                .choices
                .single()
                .from,
        )
    }

    @Test
    fun backgroundRulesHaveWeightedAbilitiesFeatsAndEquipment() {
        val json = rules("background:sage|xphb")
        val sage = decodeRules<BackgroundRules>(json)
        val grants = decodeRules<GrantRules>(json)

        assertEquals(listOf(listOf(2, 1), listOf(1, 1, 1)), sage.abilities.map { it.choices.single().amounts })
        assertEquals(listOf("feat:magic initiate; wizard|xphb"), grants.feats.single().fixed)
        val options = sage.equipment.single().options
        assertEquals(
            8,
            options
                .first()
                .items
                .single { it.item == "item:parchment|xphb" }
                .quantity,
        )
        assertEquals(
            5000,
            options
                .last()
                .items
                .single()
                .valueCp,
        )
    }

    @Test
    fun featAndOptionalFeatureRulesHavePrerequisitesAndSpellChoices() {
        val initiate = decodeRules<FeatRules>(rules("feat:magic initiate; wizard|xphb"))
        val blast = decodeRules<OptFeatureRules>(rules("optfeature:agonizing blast|xphb"))
        val skilled = decodeRules<GrantRules>(rules("feat:skilled|xphb"))

        assertEquals("O", initiate.category)
        assertTrue(initiate.repeatable)
        assertEquals(
            listOf("int", "wis", "cha"),
            initiate.spells
                .single()
                .ability
                ?.choose,
        )
        assertEquals(
            2,
            initiate.spells
                .single()
                .grants
                .single { it.type == "known" }
                .choose
                ?.count,
        )
        val prerequisite = blast.prerequisites.single()
        assertEquals(2, prerequisite.level)
        assertEquals("warlock", prerequisite.className)
        assertEquals(
            listOf("skill", "item"),
            skilled.skillsToolsLanguages
                .single()
                .choices
                .single()
                .pools
                .map { it.pool },
        )
    }

    @Test
    fun itemRulesDescribeArmorShieldsAndWeapons() {
        val mail = decodeRules<ItemRules>(rules("item:chain mail|xphb"))
        val sword = decodeRules<ItemRules>(rules("item:longsword|xphb"))
        val shield = decodeRules<ItemRules>(rules("item:shield|xphb"))

        assertEquals(ArmorRules("heavy", 16, dexCap = 0, strength = 13, stealthDisadvantage = true), mail.armor)
        assertEquals("1d8", sword.weapon?.damage)
        assertEquals(listOf("V"), sword.weapon?.properties)
        assertEquals("martial", sword.weapon?.category)
        assertEquals(2, shield.shield?.ac)
    }

    @Test
    fun plansAndFormsHavePoolsThatLeaveSomethingOut() {
        val plans = checkNotNull(decodeRules<ClassRules>(rules("class:artificer|efa")).magicItemPlans)
        assertEquals(listOf(0, 4), plans.known.take(2))
        assertEquals(listOf(2, 6, 10, 14), plans.tables.map { it.level })
        val common =
            plans.tables
                .first()
                .pools
                .single()
        assertEquals(mapOf("type" to listOf("P", "SC")), common.not)
        assertEquals(listOf("false"), common.filters["curse"])
        assertEquals(common, FiveeJson.decodeFromString<Pool>(FiveeJson.encodeToString(common)))

        val forms = decodeRules<ClassRules>(rules("class:druid|xphb")).wildShape
        assertEquals(listOf(4, 6, 8), forms.map { it.known })
        assertEquals(listOf("fly"), forms.first().pool.not["speeds"])
        assertEquals(null, forms.last().pool.not["speeds"])
    }
}
