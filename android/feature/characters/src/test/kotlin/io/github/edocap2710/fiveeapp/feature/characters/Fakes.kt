package io.github.edocap2710.fiveeapp.feature.characters

import android.graphics.Bitmap
import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCodec
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import io.github.edocap2710.fiveeapp.core.data.character.SavedCharacter
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.RulesEntry
import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.jsonObject

internal class FakeCharacterRepository : CharacterRepository {
    val saved = MutableStateFlow<Map<Long, SavedCharacter>>(emptyMap())
    private var nextId = 1L

    override fun characters(): Flow<List<SavedCharacter>> = saved.map { it.values.toList() }

    override fun character(id: Long): Flow<SavedCharacter?> = saved.map { it[id] }

    override suspend fun create(
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
        profile: CharacterProfile,
        portrait: Portrait?,
    ): Long {
        val id = nextId++
        saved.value += id to SavedCharacter(id, name, log, names, createdAt = 1, updatedAt = 1, profile = profile)
        setPortrait(id, portrait)
        return id
    }

    val portraits = mutableMapOf<Long, Portrait>()
    private var portraitChanges = 0L

    override suspend fun portrait(id: Long): Portrait? = portraits[id]

    override suspend fun setPortrait(
        id: Long,
        portrait: Portrait?,
    ) {
        if (portrait == null) portraits -= id else portraits[id] = portrait
        val ref = portrait?.let { PortraitRef(id, ++portraitChanges) }
        saved.value += id to saved.value.getValue(id).copy(portrait = ref)
    }

    override suspend fun updateProfile(
        id: Long,
        profile: CharacterProfile,
    ) {
        saved.value[id]?.let { saved.value += id to it.copy(profile = profile) }
    }

    override suspend fun updateSpent(
        id: Long,
        change: (Map<String, Int>) -> Map<String, Int>,
    ) {
        saved.value[id]?.let { saved.value += id to it.copy(spent = change(it.spent)) }
    }

    override suspend fun update(
        id: Long,
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
    ) {
        saved.value += id to saved.value.getValue(id).copy(name = name, log = log, names = names)
    }

    override suspend fun rename(
        id: Long,
        name: String,
    ) {
        saved.value += id to saved.value.getValue(id).copy(name = name)
    }

    override suspend fun delete(id: Long): SavedCharacter? = saved.value[id]?.also { saved.value -= id }

    override suspend fun restore(character: SavedCharacter) {
        saved.value += character.id to character
    }
}

/** Takes any bytes for a picture. */
internal object FakePortraitCodec : PortraitCodec {
    override suspend fun crop(
        picture: Bitmap,
        crop: PortraitCrop,
    ): Portrait = error("pictures need a device")

    override suspend fun read(bytes: ByteArray): Portrait = Portrait(bytes)
}

internal class FakePreferences(
    edition: Edition,
) : UserPreferencesRepository {
    override val preferences = MutableStateFlow(UserPreferences(edition))

    override suspend fun setEdition(edition: Edition) {
        preferences.value = preferences.value.copy(edition = edition)
    }

    override suspend fun updateDisabledSources(transform: (Set<String>) -> Set<String>) = Unit
}

/**
 * A few entries with rules cut down from the real ones: enough for a 2024 fighter and wizard and a 2014
 * cleric to go through the builder, the wizard up to level 5. Pools answer by kind and spell level only.
 */
internal class FakeRulesSource : RulesSource {
    private val rules =
        mapOf(
            "class:fighter|xphb" to
                """{"hitDie":10,"saves":["str","con"],
                "proficiencies":{"skills":[{"choices":[{"count":2,"from":["athletics","history","perception"]}]}],
                 "armor":[{"fixed":["light","medium","heavy","shield"]}],"weapons":[{"fixed":["simple","martial"]}]},
                "equipment":{"groups":[{"options":[{"label":"A","items":[{"item":"item:chain mail|xphb"}]},
                 {"label":"B","items":[{"valueCp":15500}]}]}]},"subclassLevels":[3],
                "multiclass":{"requirements":[{"str":13},{"dex":13}]}}""",
            "class:wizard|xphb" to
                """{"hitDie":6,"saves":["int","wis"],"subclassLevels":[3],"asiLevels":[4],
                "multiclass":{"requirements":[{"int":13}]},
                "spellcasting":{"progression":"full","ability":"int","cantrips":[1,1,1,2,2],
                 "prepared":[1,1,2,2,3],"preparedChange":"longRest","spellbook":[2,1,1,1,1],
                 "slots":[[2,0,0,0,0,0,0,0,0],[3,0,0,0,0,0,0,0,0],[4,2,0,0,0,0,0,0,0],[4,3,0,0,0,0,0,0,0],
                  [4,3,2,0,0,0,0,0,0]]}}""",
            "subclass:evoker|wizard|xphb|xphb" to "{}",
            "feat:tough|xphb" to """{"category":"O"}""",
            "feat:athlete|xphb" to
                """{"category":"G","prerequisites":[{"level":4}],
                "abilities":[{"choices":[{"from":["str","dex"],"amounts":[1]}]}]}""",
            "feat:boon of fate|xphb" to """{"category":"EB","prerequisites":[{"level":19}]}""",
            "class:cleric|phb" to
                """{"hitDie":8,"saves":["wis","cha"],"subclassLevels":[1,2],
                "spellcasting":{"progression":"full","ability":"wis","cantrips":[1],
                 "preparedFormula":{"ability":"wis","levelDivisor":1},"slots":[[2,0,0,0,0,0,0,0,0]]}}""",
            "class:monk|phb" to
                """{"hitDie":8,"saves":["str","dex"],"subclassLevels":[3],"multiclass":{"requirements":[{"dex":13,"wis":13}]},
                "features":[{"level":1,"id":"classfeature:martial arts|monk|phb|1|phb"},
                 {"level":2,"id":"classfeature:ki|monk|phb|2|phb"},
                 {"level":2,"id":"classfeature:dedicated weapon|monk|phb|2|tce","optional":true}]}""",
            "race:elf (high)|phb" to
                """{"size":["medium"],"speed":{"walk":30},"abilities":[{"fixed":{"dex":2,"int":1}}],
                "skills":[{"fixed":["perception"]}]}""",
            "race:orc|xphb" to """{"size":["medium"],"speed":{"walk":30}}""",
            "race:human|xphb" to """{"size":["small","medium"],"speed":{"walk":30}}""",
            "background:soldier|xphb" to
                """{"feats":[{"fixed":["feat:savage attacker|xphb"]}],
                "abilities":[{"choices":[{"from":["str","dex","con"],"amounts":[2,1]}]},
                 {"choices":[{"from":["str","dex","con"],"amounts":[1,1,1]}]}]}""",
            "item:chain mail|xphb" to """{"armor":{"category":"heavy","ac":16,"dexCap":0,"strength":13}}""",
            "item:shield|xphb" to """{"shield":{"ac":2}}""",
            "item:longsword|xphb" to
                """{"weapon":{"category":"martial","damage":"1d8","damageType":"slashing","properties":["V"]}}""",
        ).mapKeys { EntryId(it.key) }

    private fun name(id: EntryId) = id.fallbackName()

    override suspend fun entries(ids: Collection<EntryId>): Map<EntryId, RulesEntry> =
        ids.associateWith { id ->
            val json = rules[id]?.let { FiveeJson.parseToJsonElement(it).jsonObject }
            val source = id.value.substringAfterLast('|').uppercase()
            val edition = if (source == "PHB") Edition.Classic else Edition.Modern
            RulesEntry(id, Kind.fromId(id.value.substringBefore(':')), name(id), source, edition, null, json)
        }

    override suspend fun members(
        kind: Kind,
        filter: EntryFilter,
        visibility: ContentVisibility,
    ): List<EntrySummary> {
        val ids =
            when (kind) {
                Kind.Spell -> {
                    when (filter.values["level"]) {
                        setOf("0") -> listOf("spell:light|xphb", "spell:fire bolt|xphb")
                        setOf("1") -> listOf("spell:shield|xphb", "spell:sleep|xphb", "spell:alarm|xphb")
                        setOf("2") -> listOf("spell:web|xphb", "spell:misty step|xphb")
                        setOf("3") -> listOf("spell:fireball|xphb", "spell:fly|xphb")
                        else -> emptyList()
                    }
                }

                Kind.Subclass -> {
                    when (filter.values["class"]) {
                        setOf("class:cleric|phb") -> listOf("subclass:life|cleric|phb|phb")
                        setOf("class:wizard|xphb") -> listOf("subclass:evoker|wizard|xphb|xphb")
                        else -> emptyList()
                    }
                }

                Kind.Language -> {
                    listOf("language:common|xphb", "language:orc|xphb", "language:elvish|xphb")
                }

                else -> {
                    rules.keys.map { it.value }.filter { it.startsWith("${kind.id}:") }
                }
            }
        return ids.map(::EntryId).map { EntrySummary(it, kind, name(it), "XPHB", null) }
    }

    override suspend fun parents(
        kind: Kind,
        visibility: ContentVisibility,
    ): Set<EntryId> = emptySet()

    override suspend fun sectionTitles(id: EntryId): List<String> = emptyList()
}
