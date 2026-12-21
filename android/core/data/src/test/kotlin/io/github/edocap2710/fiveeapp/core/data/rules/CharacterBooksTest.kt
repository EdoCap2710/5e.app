package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CharacterBooksTest {
    private val log =
        CharacterLog(
            RulesEdition.Edition2024,
            listOf(
                Decision.ChooseSpecies("race:human|xphb"),
                Decision.GainClassLevel("class:artificer|efa"),
                Decision.MakeChoice(ChoiceId("skills"), listOf("arcana", "spell:toll the dead|xge")),
                Decision.Equip(armorId = "item:plate armor|dmg", shieldId = null, weaponIds = emptyList()),
            ),
        )

    @Test
    fun aCharacterKeepsTheBooksItIsBuiltFromButNotThoseOfItsEquipment() {
        val visibility = ContentVisibility(disabledSources = setOf("XPHB", "EFA", "XGE", "DMG", "WoW"))

        assertEquals(setOf("DMG", "WoW"), visibility.withBooksOf(log).disabledSources)
    }

    @Test
    fun booksThatAreOnChangeNothing() {
        val visibility = ContentVisibility(disabledSources = setOf("WoW"))

        assertSame(visibility, visibility.withBooksOf(log))
    }
}
