package io.github.edocap2710.fiveeapp.core.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun everyLanguageSurvivesItsTag() {
        AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromLanguageTags(it.tag.orEmpty())) }
    }

    @Test
    fun noAppLocaleMeansThePhoneLanguage() {
        assertEquals(AppLanguage.System, AppLanguage.fromLanguageTags(""))
    }

    @Test
    fun theFiveOptionsAreTheTranslatedLanguagesInOrder() {
        assertEquals(listOf(null, "en", "it", "fr", "de", "es"), AppLanguage.entries.map { it.tag })
    }

    @Test
    fun aRegionalVariantShowsAsItsLanguage() {
        mapOf(
            "it-CH" to AppLanguage.Italian,
            "en-GB" to AppLanguage.English,
            "fr-CA" to AppLanguage.French,
            "de-AT" to AppLanguage.German,
            "es-419" to AppLanguage.Spanish,
            "pt-BR" to AppLanguage.System,
        ).forEach { (tags, language) -> assertEquals(tags, language, AppLanguage.fromLanguageTags(tags)) }
    }

    @Test
    fun onlyTheFirstLocaleCounts() {
        assertEquals(AppLanguage.German, AppLanguage.fromLanguageTags("de-DE,it-IT"))
    }

    @Test
    fun anUnofferedLanguageShowsAsThePhoneLanguage() {
        assertEquals(AppLanguage.System, AppLanguage.fromLanguageTags("ja"))
    }
}
