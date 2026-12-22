package io.github.edocap2710.fiveeapp.core.data.character

import android.graphics.Bitmap
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterTransferTest {
    private class Characters : CharacterRepository {
        val saved = MutableStateFlow<Map<Long, SavedCharacter>>(emptyMap())

        override fun characters(): Flow<List<SavedCharacter>> = saved.map { it.values.toList() }

        override fun character(id: Long): Flow<SavedCharacter?> = saved.map { it[id] }

        override suspend fun create(
            name: String,
            log: CharacterLog,
            names: Map<EntryId, String>,
            profile: CharacterProfile,
            portrait: Portrait?,
        ): Long {
            val id = saved.value.size + 1L
            val ref = portrait?.let { PortraitRef(id, changedAt = 1) }
            saved.value += id to SavedCharacter(id, name, log, names, 1, 1, profile, ref)
            portraits[id] = portrait
            return id
        }

        private val portraits = mutableMapOf<Long, Portrait?>()

        override suspend fun portrait(id: Long): Portrait? = portraits[id]

        override suspend fun setPortrait(
            id: Long,
            portrait: Portrait?,
        ) = error("an import changes no character")

        override suspend fun updateProfile(
            id: Long,
            profile: CharacterProfile,
        ) = error("an import changes no character")

        override suspend fun updateSpent(
            id: Long,
            change: (Map<String, Int>) -> Map<String, Int>,
        ) = error("an import changes no character")

        override suspend fun update(
            id: Long,
            name: String,
            log: CharacterLog,
            names: Map<EntryId, String>,
        ) = error("an import changes no character")

        override suspend fun rename(
            id: Long,
            name: String,
        ) = error("an import changes no character")

        override suspend fun delete(id: Long) = error("an import deletes no character")

        override suspend fun restore(character: SavedCharacter) = error("an import restores no character")
    }

    /** Takes whatever starts like a JPEG for a picture; what a device can decode is tested on one. */
    private val codec =
        object : PortraitCodec {
            override suspend fun crop(
                picture: Bitmap,
                crop: PortraitCrop,
            ) = error("an import crops no picture")

            override suspend fun read(bytes: ByteArray): Portrait? =
                Portrait(bytes).takeIf { bytes.take(2) == listOf<Byte>(-1, -40) }
        }

    private val repository = Characters()
    private val transfer = CharacterTransfer(repository, codec)

    private val log =
        CharacterLog(
            RulesEdition.Edition2014,
            listOf(
                Decision.SetAbilityScores(AbilityScoreMethod.Rolled, AbilityScores.of(8, 15, 14, 12, 13, 10)),
                Decision.ChooseSpecies("race:dwarf (hill)|phb", Size.Medium),
                Decision.GainClassLevel("class:rogue|phb"),
                Decision.GainClassLevel("class:rogue|phb", HitPointGain.Rolled(5)),
                Decision.MakeChoice(ChoiceId("class:rogue|phb#proficiencies:skills:0"), listOf("stealth")),
                Decision.Override(StatKey.ArmorClass, 17),
            ),
        )
    private val names = mapOf(EntryId("class:rogue|phb") to "Rogue")

    private suspend fun rejection(text: String): CharacterRejection {
        val before = repository.saved.value
        val result = transfer.import(text)
        assertEquals("a rejected file saves nothing", before, repository.saved.value)
        return (result as CharacterImport.Rejected).reason
    }

    @Test
    fun anExportedCharacterComesBackWhole() =
        runTest {
            val id = repository.create("Nìm \"the Quick\"", log, names)

            val file = checkNotNull(transfer.export(id))
            val phone = Characters()
            val result = CharacterTransfer(phone, codec).import(file)

            assertEquals(CharacterImport.Imported(1, "Nìm \"the Quick\""), result)
            val copy = phone.saved.value.getValue(1)
            assertEquals(log, copy.log)
            assertEquals(names, copy.names)
        }

    @Test
    fun theProfileAndThePortraitTravelWithTheCharacter() =
        runTest {
            val profile = CharacterProfile(ideals = "Change.\n(Chaotic)", backstory = "Né \"per caso\" \uD83D\uDC09")
            val portrait = Portrait(byteArrayOf(-1, -40, 0, 1, 2))
            val id = repository.create("Nim", log, names, profile, portrait)

            val phone = Characters()
            CharacterTransfer(phone, codec).import(checkNotNull(transfer.export(id)))

            assertEquals(
                profile,
                phone.saved.value
                    .getValue(1)
                    .profile,
            )
            assertEquals(portrait, phone.portrait(1))
        }

    @Test
    fun aFileOfTheFirstVersionIsStillRead() =
        runTest {
            assertEquals(CharacterImport.Imported(1, "Nim"), transfer.import(file()))
            assertEquals(
                CharacterProfile(),
                repository.saved.value
                    .getValue(1)
                    .profile,
            )
            assertNull(repository.portrait(1))
        }

    @Test
    fun aPortraitThatIsNoPictureMakesAFileDamaged() =
        runTest {
            fun withPortrait(json: String) = file().dropLast(1) + ""","portrait":$json}"""
            listOf("\"not base64!\"", "\"AAAA\"", "\"\"", "7", "[1,2]", "{}").forEach {
                assertEquals(it, CharacterRejection.Damaged, rejection(withPortrait(it)))
            }
        }

    @Test
    fun aProfileTheAppWouldNotWriteMakesAFileDamaged() =
        runTest {
            fun withProfile(json: String) = file(character = """{"version":2,"edition":"2024","profile":$json}""")
            val tooLong = "a".repeat(ProfileField.Age.maxLength + 1)
            listOf("""{"age":"$tooLong"}""", """{"age":[30]}""", """{"age":null}""", "[]", "\"x\"").forEach {
                assertEquals(CharacterRejection.Damaged, rejection(withProfile(it)))
            }
        }

    /** Deep enough to overflow the stack of whoever follows it. */
    @Test
    fun deeplyNestedFilesAreRefused() =
        runTest {
            val deep = "[".repeat(200_000) + "]".repeat(200_000)
            val objects = """{"a":""".repeat(200_000) + "1" + "}".repeat(200_000)
            listOf(deep, objects).forEach { nested ->
                val files =
                    listOf(
                        nested,
                        file(name = nested),
                        file(character = nested),
                        file(character = """{"edition":"2024","decisions":$nested}"""),
                        file(character = """{"edition":"2024","names":$nested}"""),
                        file(character = """{"edition":"2024","profile":$nested}"""),
                        file().dropLast(1) + ""","portrait":$nested}""",
                        file().dropLast(1) + ""","unknown":$nested}""",
                    )
                files.forEach { rejection(it) }
            }
        }

    @Test
    fun theLargestCharacterFitsInAFile() =
        runTest {
            // Control characters take six bytes each in JSON, the most there is.
            val profile =
                ProfileField.entries.fold(CharacterProfile()) { all, field ->
                    all.with(field, "\u0001".repeat(field.maxLength))
                }
            val portrait =
                Portrait(
                    ByteArray(AndroidPortraitCodec.MAX_BYTES).also {
                        it[0] = -1
                        it[1] = -40
                    },
                )
            val file = checkNotNull(transfer.export(repository.create("Nim", log, names, profile, portrait)))

            assertTrue(file.toByteArray().size < CharacterTransfer.MAX_FILE_BYTES)
            assertEquals(CharacterImport.Imported(2, "Nim (2)"), transfer.import(file))
        }

    @Test
    fun anImportNeverReplacesACharacter() =
        runTest {
            val id = repository.create("Nim", log, names)
            val file = checkNotNull(transfer.export(id))

            assertEquals(CharacterImport.Imported(2, "Nim (2)"), transfer.import(file))
            assertEquals(CharacterImport.Imported(3, "Nim (3)"), transfer.import(file))

            assertEquals(listOf("Nim", "Nim (2)", "Nim (3)"), repository.characters().first().map { it.name })
        }

    @Test
    fun aMissingCharacterHasNoFile() = runTest { assertNull(transfer.export(7)) }

    @Test
    fun aCutFileIsDamaged() =
        runTest {
            val file = checkNotNull(transfer.export(repository.create("Nim", log, names)))

            assertEquals(CharacterRejection.Damaged, rejection(file.take(file.length / 2)))
        }

    @Test
    fun aFileOfAnotherKindIsNotACharacter() =
        runTest {
            listOf("", "%PDF-1.7", "[1, 2]", "{}", """{"format":"something else","version":1}""").forEach {
                assertEquals(it, CharacterRejection.NotACharacter, rejection(it))
            }
        }

    private fun file(
        version: String = "1",
        name: String = "\"Nim\"",
        character: String = """{"edition":"2024","decisions":[{"type":"classLevel","classId":"class:rogue|xphb"}]}""",
    ) = """{"format":"5e.app character","version":$version,"name":$name,"character":$character}"""

    @Test
    fun aFileWithUnknownExtraFieldsIsRead() =
        runTest {
            val text =
                file(character = """{"edition":"2024","decisions":[],"mood":"good"}""").dropLast(1) + ""","x":1}"""
            assertEquals(CharacterImport.Imported(1, "Nim"), transfer.import("$text"))
        }

    @Test
    fun aNewerFileOrDocumentIsToldApart() =
        runTest {
            assertEquals(CharacterRejection.Newer, rejection(file(version = "2", character = "[]")))
            val document = """{"version":9,"edition":"2030","decisions":[{"type":"teleport"}]}"""
            assertEquals(CharacterRejection.Newer, rejection(file(character = document)))
        }

    @Test
    fun valuesTheAppDoesNotKnowMakeAFileDamaged() =
        runTest {
            val damaged =
                listOf(
                    file(version = "\"one\""),
                    file(version = "0"),
                    file(name = "\" \""),
                    file(name = "null"),
                    file(character = "null"),
                    file(character = """{"decisions":[]}"""),
                    file(character = """{"edition":"3.5","decisions":[]}"""),
                    file(character = """{"version":"x","edition":"2024"}"""),
                    file(character = """{"edition":"2024","decisions":[{"type":"teleport"}]}"""),
                    file(character = """{"edition":"2024","decisions":[{"type":"override","key":"luck","value":3}]}"""),
                    file(
                        character =
                            """{"edition":"2024","decisions":[{"type":"species","id":"race:elf|xphb","size":"vast"}]}""",
                    ),
                )
            damaged.forEach { assertEquals(it, CharacterRejection.Damaged, rejection(it)) }
        }
}
