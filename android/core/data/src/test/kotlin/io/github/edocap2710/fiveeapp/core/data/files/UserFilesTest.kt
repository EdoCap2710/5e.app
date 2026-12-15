package io.github.edocap2710.fiveeapp.core.data.files

import org.junit.Assert.assertEquals
import org.junit.Test

class UserFilesTest {
    @Test
    fun aFileIsNamedAfterItsCharacter() {
        assertEquals("Élodie Dürrenmatt.pdf", UserFiles.nameFor("Élodie Dürrenmatt", "pdf"))
        assertEquals("AC DC Sneak.json", UserFiles.nameFor(" AC/DC\n\"Sneak\" ", "json"))
        assertEquals("Character.pdf", UserFiles.nameFor("../", "pdf"))
        assertEquals(84, UserFiles.nameFor("a".repeat(300), "pdf").length)
    }
}
