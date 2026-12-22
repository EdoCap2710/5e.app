package io.github.edocap2710.fiveeapp.core.model.rules

import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.serializer

/*
 * The rules data of an entry, `header.rules` (contract §11). Its shape depends on the entry's kind, so
 * the object is kept as JSON and decoded on demand into the view of that kind ([ClassRules], [RaceRules],
 * …); the grant keys shared by several kinds are read with [GrantRules] from the same object. Every
 * field is optional and unknown keys are ignored, as the contract requires.
 */

/** Only the `rules` key of a header JSON (contract §5), so the rest of the header is not decoded. */
@Serializable
data class RulesHeader(
    val rules: JsonObject? = null,
)

/** Decodes [rules] as the view [T] of its kind. */
inline fun <reified T> decodeRules(rules: JsonObject): T = FiveeJson.decodeFromJsonElement(serializer<T>(), rules)

/**
 * A pool (contract §11.2): the members of kind [pool] whose facets match [filters] (values of a key are
 * alternatives, keys must all match). Facet values are kept as their `entry_facet.value` text: numbers
 * in their shortest form, booleans as `"true"` / `"false"`.
 */
@Serializable(with = PoolSerializer::class)
data class Pool(
    val pool: String,
    val filters: Map<String, List<String>> = emptyMap(),
    /** Facet values a member must have none of. */
    val not: Map<String, List<String>> = emptyMap(),
)

internal object PoolSerializer : KSerializer<Pool> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun deserialize(decoder: Decoder): Pool {
        val json = (decoder as JsonDecoder).decodeJsonElement() as JsonObject
        val pool = requireNotNull(json["pool"]?.jsonPrimitive?.contentOrNull) { "A pool needs a 'pool' key" }
        val filters =
            json
                .filterKeys { it != "pool" && it != "not" }
                .mapValues { (_, value) -> facetTexts(value) }
        val not = (json["not"] as? JsonObject).orEmpty().mapValues { (_, value) -> facetTexts(value) }
        return Pool(pool, filters, not)
    }

    override fun serialize(
        encoder: Encoder,
        value: Pool,
    ) {
        val json =
            buildJsonObject {
                put("pool", value.pool)
                value.filters.forEach { (key, values) -> put(key, JsonArray(values.map(::JsonPrimitive))) }
                if (value.not.isNotEmpty()) {
                    put("not", JsonObject(value.not.mapValues { JsonArray(it.value.map(::JsonPrimitive)) }))
                }
            }
        (encoder as JsonEncoder).encodeJsonElement(json)
    }

    private fun facetTexts(values: JsonElement): List<String> = (values as? JsonArray).orEmpty().mapNotNull(::facetText)

    private fun facetText(element: JsonElement): String? = (element as? JsonPrimitive)?.contentOrNull
}

/** Pick [count] distinct options among [from] and the members of [pools] (contract §11.2 Choice). */
@Serializable
data class RulesChoice(
    val count: Int = 1,
    val from: List<String> = emptyList(),
    val pools: List<Pool> = emptyList(),
)

/** What one alternative of a grant gives: [fixed] values, every member of [all], and [choices]. */
@Serializable
data class GrantSet(
    val fixed: List<String> = emptyList(),
    val all: List<Pool> = emptyList(),
    val choices: List<RulesChoice> = emptyList(),
)

/**
 * The grant keys of contract §11.2. Each is a list of alternatives; the character gets exactly one of
 * them (the player picks when there is more than one).
 */
@Serializable
data class GrantRules(
    val skills: List<GrantSet> = emptyList(),
    val expertise: List<GrantSet> = emptyList(),
    val tools: List<GrantSet> = emptyList(),
    val languages: List<GrantSet> = emptyList(),
    val weapons: List<GrantSet> = emptyList(),
    val armor: List<GrantSet> = emptyList(),
    val saves: List<GrantSet> = emptyList(),
    val skillsToolsLanguages: List<GrantSet> = emptyList(),
    val feats: List<GrantSet> = emptyList(),
    val resist: List<GrantSet> = emptyList(),
    val immune: List<GrantSet> = emptyList(),
    val vulnerable: List<GrantSet> = emptyList(),
    val conditionImmune: List<GrantSet> = emptyList(),
)

/** One alternative of ability increases: [fixed] amounts and [choices] over distinct abilities, up to [max]. */
@Serializable
data class AbilityGrant(
    val fixed: Map<String, Int> = emptyMap(),
    val choices: List<AbilityChoice> = emptyList(),
    val max: Int? = null,
)

/** Assign [amounts] to as many distinct abilities of [from]. */
@Serializable
data class AbilityChoice(
    val from: List<String>,
    val amounts: List<Int>,
)

/** One alternative of spell grants, labelled by [name] when there are several. */
@Serializable
data class SpellAlternative(
    val name: String? = null,
    val ability: SpellAbility? = null,
    val resource: String? = null,
    val grants: List<SpellGrant> = emptyList(),
)

/** The ability the granted spells use: [fixed], one of [choose], or the granting class's ([inherit]). */
@Serializable
data class SpellAbility(
    val fixed: String? = null,
    val choose: List<String> = emptyList(),
    val inherit: Boolean = false,
)

/** One spell grant (contract §11.2): exactly one of [spell], [choose] and [all] is set. */
@Serializable
data class SpellGrant(
    /** `known`, `prepared`, `innate` or `expanded`. */
    val type: String,
    val level: Int? = null,
    val spellLevel: Int? = null,
    val uses: SpellUses? = null,
    val spell: String? = null,
    val choose: RulesChoice? = null,
    val all: Pool? = null,
    val castLevel: Int? = null,
)

@Serializable
data class SpellUses(
    val per: String,
    val count: Int? = null,
    val countFrom: String? = null,
    val each: Boolean = false,
)

/** Optional features or feats to pick: [known] per class level (classes) or a flat [count] (feats, features). */
@Serializable
data class OptionSlot(
    val name: String,
    val pool: Pool,
    val known: List<Int> = emptyList(),
    val count: Int? = null,
    val required: List<RequiredOption> = emptyList(),
)

@Serializable
data class RequiredOption(
    val level: Int? = null,
    val id: String,
)

/** One alternative of prerequisites (contract §11.2); every key present must hold. */
@Serializable
data class Prerequisite(
    val level: Int? = null,
    @SerialName("class") val className: String? = null,
    val subclass: String? = null,
    val abilities: List<Map<String, Int>> = emptyList(),
    val spellcasting: List<String> = emptyList(),
    val pact: String? = null,
    val patron: String? = null,
    val races: List<RacePrerequisite> = emptyList(),
    val backgrounds: List<String> = emptyList(),
    val feats: List<String> = emptyList(),
    val optionalFeatures: List<String> = emptyList(),
    val features: List<String> = emptyList(),
    val spells: List<String> = emptyList(),
    val spellPools: List<Pool> = emptyList(),
    val proficiencies: List<JsonObject> = emptyList(),
    val campaigns: List<String> = emptyList(),
    val featCategories: List<String> = emptyList(),
    val exclusiveFeatCategories: List<String> = emptyList(),
    val text: List<String> = emptyList(),
)

@Serializable
data class RacePrerequisite(
    val name: String,
    val subrace: String? = null,
)

/** One group of starting equipment: everybody gets [fixed]; the player takes one of [options]. */
@Serializable
data class EquipmentGroup(
    val fixed: List<EquipmentItem> = emptyList(),
    val options: List<EquipmentOption> = emptyList(),
)

@Serializable
data class EquipmentOption(
    val label: String,
    val items: List<EquipmentItem> = emptyList(),
)

/** An item, one item of [pools], money ([valueCp]) or something that is no entry ([special]). */
@Serializable
data class EquipmentItem(
    val item: String? = null,
    val quantity: Int = 1,
    val name: String? = null,
    val containsCp: Int? = null,
    val pools: List<Pool> = emptyList(),
    val valueCp: Int? = null,
    val special: String? = null,
    val worthCp: Int? = null,
)

/** A class feature or subclass feature gained at a [level]. */
@Serializable
data class FeatureRef(
    val level: Int,
    val id: String,
    val optional: Boolean = false,
)

/** `class` rules (contract §11.4). */
@Serializable
data class ClassRules(
    val hitDie: Int? = null,
    val saves: List<String> = emptyList(),
    val primaryAbility: List<List<String>> = emptyList(),
    val proficiencies: GrantRules = GrantRules(),
    val equipment: ClassEquipment? = null,
    val multiclass: MulticlassRules? = null,
    val features: List<FeatureRef> = emptyList(),
    val subclassLevels: List<Int> = emptyList(),
    val asiLevels: List<Int> = emptyList(),
    val spellcasting: SpellcastingRules? = null,
    val optionalFeatures: List<OptionSlot> = emptyList(),
    val featSlots: List<OptionSlot> = emptyList(),
    val weaponMasteries: List<Int> = emptyList(),
    val magicItemPlans: MagicItemPlans? = null,
    val wildShape: List<WildShapeStep> = emptyList(),
    val spells: List<SpellAlternative> = emptyList(),
)

/** The plans a 2024 artificer picks from (contract §11.4): [known] in total at each class level. */
@Serializable
data class MagicItemPlans(
    /** The class feature that gives them. */
    val id: String,
    val known: List<Int> = emptyList(),
    val tables: List<PlanTable> = emptyList(),
)

/** Plans open from class level [level] on: the items of [from] and the members of [pools]. */
@Serializable
data class PlanTable(
    val level: Int,
    val from: List<String> = emptyList(),
    val pools: List<Pool> = emptyList(),
)

/**
 * The creatures a druid turns into from class level [level] on (contract §11.4). [known] is absent in 2014, where
 * the druid knows every beast it has seen, and in the steps of a subclass, which only change the [pool].
 */
@Serializable
data class WildShapeStep(
    val level: Int,
    val known: Int? = null,
    val pool: Pool,
)

@Serializable
data class ClassEquipment(
    val groups: List<EquipmentGroup> = emptyList(),
    val goldAlternative: GoldAlternative? = null,
    val fromBackground: Boolean = false,
)

/** 2014: [dice] × [multiplier] gold pieces instead of the equipment groups. */
@Serializable
data class GoldAlternative(
    val dice: String,
    val multiplier: Int = 1,
)

@Serializable
data class MulticlassRules(
    val requirements: List<Map<String, Int>> = emptyList(),
    val requirementsText: String? = null,
    val proficiencies: GrantRules = GrantRules(),
)

/**
 * A class's or subclass's spellcasting (contract §11.4); per-level arrays have 20 elements. Some subclasses
 * only name the ability of their few spells, so every key may be missing.
 */
@Serializable
data class SpellcastingRules(
    val progression: String = "",
    val ability: String = "",
    val cantrips: List<Int> = emptyList(),
    val known: List<Int> = emptyList(),
    val prepared: List<Int> = emptyList(),
    val preparedFormula: PreparedFormula? = null,
    val preparedChange: String? = null,
    val spellbook: List<Int> = emptyList(),
    val spellbookAnyLevel: Boolean = false,
    val fixedSpells: List<FixedSpells> = emptyList(),
    val slots: List<List<Int>> = emptyList(),
    val pactSlots: List<PactSlots> = emptyList(),
)

/** 2014 prepared casters: `floor(level / levelDivisor)` + the modifier of [ability], at least one. */
@Serializable
data class PreparedFormula(
    val ability: String,
    val levelDivisor: Int = 1,
)

/** [count] spells of level [spellLevel] learned at class level [level] (Mystic Arcanum). */
@Serializable
data class FixedSpells(
    val level: Int,
    val spellLevel: Int,
    val count: Int = 1,
)

@Serializable
data class PactSlots(
    val count: Int,
    val level: Int,
)

/** `subclass` rules (contract §11.4). */
@Serializable
data class SubclassRules(
    val features: List<FeatureRef> = emptyList(),
    val spellcasting: SpellcastingRules? = null,
    val optionalFeatures: List<OptionSlot> = emptyList(),
    val featSlots: List<OptionSlot> = emptyList(),
    val wildShape: List<WildShapeStep> = emptyList(),
    val spells: List<SpellAlternative> = emptyList(),
)

/** `race` rules (contract §11.5); its grant keys are read with [GrantRules]. */
@Serializable
data class RaceRules(
    val size: List<String> = emptyList(),
    val speed: Map<String, Int> = emptyMap(),
    val senses: Map<String, Int> = emptyMap(),
    val creatureTypes: List<String> = emptyList(),
    val abilities: List<AbilityGrant> = emptyList(),
    val spells: List<SpellAlternative> = emptyList(),
)

/** `background` rules (contract §11.6); its grant keys are read with [GrantRules]. */
@Serializable
data class BackgroundRules(
    val abilities: List<AbilityGrant> = emptyList(),
    val spells: List<SpellAlternative> = emptyList(),
    val equipment: List<EquipmentGroup> = emptyList(),
    val characteristics: CharacteristicTables? = null,
)

/**
 * What a background suggests for the roleplay details (contract §11.6), each list in die order; or, in [tablesOf]
 * alone, the background whose tables it uses.
 */
@Serializable
data class CharacteristicTables(
    val personalityTraits: List<String> = emptyList(),
    val ideals: List<IdealRow> = emptyList(),
    val bonds: List<String> = emptyList(),
    val flaws: List<String> = emptyList(),
    val tablesOf: String? = null,
)

/** A row of an ideals table; [alignment] (`lawful`, `any`, …) says which characters it suits. */
@Serializable
data class IdealRow(
    val text: String,
    val alignment: String? = null,
)

/** `feat` rules (contract §11.7); its grant keys are read with [GrantRules]. */
@Serializable
data class FeatRules(
    val category: String? = null,
    val repeatable: Boolean = false,
    val prerequisites: List<Prerequisite> = emptyList(),
    val abilities: List<AbilityGrant> = emptyList(),
    val spells: List<SpellAlternative> = emptyList(),
    val optionalFeatures: List<OptionSlot> = emptyList(),
    val featSlots: List<OptionSlot> = emptyList(),
)

/** `optfeature` rules (contract §11.8); its grant keys are read with [GrantRules]. */
@Serializable
data class OptFeatureRules(
    val featureType: List<String> = emptyList(),
    val prerequisites: List<Prerequisite> = emptyList(),
    val spells: List<SpellAlternative> = emptyList(),
    val optionalFeatures: List<OptionSlot> = emptyList(),
    val featSlots: List<OptionSlot> = emptyList(),
)

/** `item` rules (contract §11.9). */
@Serializable
data class ItemRules(
    val baseItem: String? = null,
    val armor: ArmorRules? = null,
    val shield: ShieldRules? = null,
    val weapon: WeaponRules? = null,
    val bonuses: Map<String, Int> = emptyMap(),
    /** Scores set to a value unless already higher. */
    val abilityScores: Map<String, Int> = emptyMap(),
    val abilities: List<AbilityGrant> = emptyList(),
    val speed: ItemSpeed = ItemSpeed(),
)

/** What an item does to speeds; only the part the app computes with. */
@Serializable
data class ItemSpeed(
    /** Mode → feet: the creature has that speed, unless its own is higher. */
    val static: Map<String, Int> = emptyMap(),
    /** Mode → mode: a speed equal to the other one. */
    val equal: Map<String, String> = emptyMap(),
)

@Serializable
data class ArmorRules(
    val category: String,
    val ac: Int,
    val dexCap: Int? = null,
    val strength: Int? = null,
    val stealthDisadvantage: Boolean = false,
)

@Serializable
data class ShieldRules(
    val ac: Int = 2,
)

@Serializable
data class WeaponRules(
    val category: String? = null,
    val ranged: Boolean = false,
    val damage: String? = null,
    val versatileDamage: String? = null,
    val damageType: String? = null,
    val properties: List<String> = emptyList(),
    val masteries: List<String> = emptyList(),
    /** The item it shoots. */
    val ammunition: String? = null,
)
