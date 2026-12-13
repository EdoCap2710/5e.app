package io.github.edocap2710.fiveeapp.core.ui

import io.github.edocap2710.fiveeapp.core.model.Kind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KindLabelsTest {
    @Test
    fun subtitlesThatOnlyNameTheKindArePlaceholders() {
        assertTrue(Kind.Class.isPlaceholderSubtitle("Class"))
        assertTrue(Kind.Race.isPlaceholderSubtitle("Race"))
        assertTrue(Kind.Race.isPlaceholderSubtitle("Species"))
        assertTrue(Kind.Language.isPlaceholderSubtitle("Language"))
    }

    @Test
    fun specificSubtitlesAreKept() {
        assertFalse(Kind.Feat.isPlaceholderSubtitle("Origin Feat"))
        assertFalse(Kind.Language.isPlaceholderSubtitle("Standard Language"))
        assertFalse(Kind.Spell.isPlaceholderSubtitle("Spell"))
        assertFalse("another kind's name is not a placeholder", Kind.Class.isPlaceholderSubtitle("Race"))
    }
}
