package io.github.edocap2710.fiveeapp.core.data.character

import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

/**
 * A character as a file of its own, for a backup or another phone: JSON with the name and the stored
 * [CharacterDocument].
 *
 * ```
 * { "format": "5e.app character", "version": 1, "name": "Nim", "character": { … } }
 * ```
 * [VERSION] covers this wrapper, the document has its own version. Both follow the rule of the document: new fields
 * are optional, a change of meaning takes a new version, and a newer version is refused rather than half read.
 */
internal object CharacterFile {
    const val VERSION = 1
    private const val FORMAT = "5e.app character"
    private val json = Json { prettyPrint = true }

    /** The outcome of [decode]. */
    sealed interface Content {
        data class Character(
            val name: String,
            val document: CharacterDocument,
        ) : Content

        data class Unusable(
            val reason: CharacterRejection,
        ) : Content
    }

    fun encode(
        name: String,
        document: CharacterDocument,
    ): String =
        json.encodeToString(
            JsonObject.serializer(),
            buildJsonObject {
                put("format", FORMAT)
                put("version", VERSION)
                put("name", name)
                put("character", json.parseToJsonElement(document.encode()))
            },
        )

    fun decode(text: String): Content {
        val file =
            try {
                json.parseToJsonElement(text.removePrefix(BYTE_ORDER_MARK)) as? JsonObject
            } catch (_: SerializationException) {
                // Cut short or edited by hand, or never JSON at all: the marker is all there is to tell them apart.
                val reason = if (FORMAT in text) CharacterRejection.Damaged else CharacterRejection.NotACharacter
                return Content.Unusable(reason)
            }
        if (file == null || file.text("format") != FORMAT) return Content.Unusable(CharacterRejection.NotACharacter)
        val character = file["character"] as? JsonObject
        val versions =
            listOf(
                file.number("version") to VERSION,
                character?.number("version", absent = 1) to DOCUMENT_VERSION,
            )
        if (versions.any { (version, known) -> version != null && version > known }) {
            return Content.Unusable(CharacterRejection.Newer)
        }
        val name = file.text("name")?.trim().orEmpty()
        val document = character?.let { CharacterDocument.decode(it.toString()) }
        val sound = versions.all { (version, _) -> version != null && version > 0 } && name.isNotEmpty()
        return if (sound && document != null && document.isSound) {
            Content.Character(name.take(MAX_NAME_LENGTH), document)
        } else {
            Content.Unusable(CharacterRejection.Damaged)
        }
    }

    /**
     * Every value is known to this version: reading a stored document drops unknown ones silently, which would show
     * as a decision that is not written back as it was. An import must not lose anything.
     */
    private val CharacterDocument.isSound: Boolean
        get() =
            edition in CharacterDocument.EDITIONS &&
                CharacterDocument.of(toLog(), entryNames()).decisions == decisions

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.number(
        key: String,
        absent: Int? = null,
    ): Int? = if (key in this) (get(key) as? JsonPrimitive)?.takeIf { it.contentOrNull != null }?.intOrNull else absent

    private const val DOCUMENT_VERSION = CharacterDocument.CURRENT_VERSION
    private const val BYTE_ORDER_MARK = ""
    private const val MAX_NAME_LENGTH = 200
}

/** Why a file cannot be imported as a character. */
enum class CharacterRejection {
    /** The file could not be read. */
    Unreadable,

    /** Not a file this app wrote. */
    NotACharacter,

    /** A character file that is cut short or was changed. */
    Damaged,

    /** Written by a newer version of the app. */
    Newer,
}

/** Outcome of [CharacterTransfer.import]. */
sealed interface CharacterImport {
    data class Imported(
        val id: Long,
        val name: String,
    ) : CharacterImport

    data class Rejected(
        val reason: CharacterRejection,
    ) : CharacterImport
}

/** Writes characters of the [repository] as files and reads them back. */
class CharacterTransfer(
    private val repository: CharacterRepository,
) {
    /** The file of the character [id]; null when it is gone or was saved by a newer app version. */
    suspend fun export(id: Long): String? {
        val saved = repository.character(id).first() ?: return null
        val log = saved.log ?: return null
        return CharacterFile.encode(saved.name, CharacterDocument.of(log, saved.names))
    }

    /**
     * Saves the character of a file as a new one. A character that is already there is never touched: one with the
     * same name makes the new one "Nim (2)".
     */
    suspend fun import(text: String): CharacterImport =
        when (val content = CharacterFile.decode(text)) {
            is CharacterFile.Content.Unusable -> {
                CharacterImport.Rejected(content.reason)
            }

            is CharacterFile.Content.Character -> {
                val taken = repository.characters().first().mapTo(HashSet()) { it.name }
                val name =
                    generateSequence(1) { it + 1 }
                        .map { if (it == 1) content.name else "${content.name} ($it)" }
                        .first { it !in taken }
                val id = repository.create(name, content.document.toLog(), content.document.entryNames())
                CharacterImport.Imported(id, name)
            }
        }
}
