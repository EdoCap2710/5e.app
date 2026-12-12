package io.github.edocap2710.fiveeapp.core.model.header

import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.fixture
import io.github.edocap2710.fiveeapp.core.model.fixtureElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeaderRoundTripTest {
    @Test
    fun spellHeaderFromTheContractEncodesBackToTheSameJson() {
        val header = FiveeJson.decodeFromString(Header.serializer(), fixture("header-spell.json"))

        assertEquals(fixtureElement("header-spell.json"), FiveeJson.encodeToJsonElement(Header.serializer(), header))
    }

    @Test
    fun spellHeaderFieldsKeepTheirOrderAndLinks() {
        val header = FiveeJson.decodeFromString(Header.serializer(), fixture("header-spell.json"))

        assertEquals(listOf("time", "range", "components", "duration", "classes"), header.fields.map { it.key })
        assertEquals("Level 3 Evocation", header.subtitle.plainText())
        val links =
            header.fields
                .last()
                .value
                .filterIsInstance<Inline.Link>()
        assertEquals(listOf("Sorcerer", "Wizard", "Evoker", "Mage"), links.map { it.content.plainText() })
        assertNull(header.abilities)
    }

    @Test
    fun monsterHeaderEncodesBackToTheSameJson() {
        val header = FiveeJson.decodeFromString(Header.serializer(), fixture("header-monster.json"))

        assertEquals(fixtureElement("header-monster.json"), FiveeJson.encodeToJsonElement(Header.serializer(), header))
    }

    @Test
    fun monsterTokenIsAnImagePath() {
        val header = FiveeJson.decodeFromString(Header.serializer(), fixture("header-monster.json"))

        assertEquals("bestiary/tokens/MM/Aboleth.webp", header.token)
    }

    @Test
    fun monsterAbilitiesSupportScoresSavesAndSpecialValues() {
        val abilities = FiveeJson.decodeFromString(Header.serializer(), fixture("header-monster.json")).abilities

        assertEquals(AbilityScore(score = 21, mod = 5, save = "+9"), abilities?.str)
        assertEquals(AbilityScore(score = 9, mod = -1), abilities?.dex)
        assertEquals("varies", abilities?.cha?.special?.plainText())
        assertNull(abilities?.cha?.score)
    }

    @Test
    fun emptyHeaderIsValid() {
        assertEquals(Header.Empty, FiveeJson.decodeFromString(Header.serializer(), "{}"))
    }
}
