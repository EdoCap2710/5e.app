"""Optional features (kind `optfeature`): invocations, maneuvers, metamagic and the like."""

from fivee_pipeline.body import Block, Field, Header, Para, Styled, merge_text, text
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.jsonutil import JsonObj, get_text, strings
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.prerequisites import prereq_level, prerequisite_markup
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.ruledata.common import rules_of
from fivee_pipeline.ruledata.options import optfeature_rules
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Entry, FacetValue

KIND = "optfeature"
DATA_PATH = "data/optionalfeatures.json"
FLUFF_PATH = "data/fluff-optionalfeatures.json"
BODY_DEPTH = 2
"""Upstream renders `{entries: ent.entries}` at depth 1: named children run in at depth 2."""

FEATURE_TYPES = {
    "AI": "Artificer Infusion",
    "ED": "Elemental Discipline",
    "EI": "Eldritch Invocation",
    "MM": "Metamagic",
    "MV": "Maneuver",
    "MV:B": "Maneuver, Battle Master",
    "MV:C2-UA": "Maneuver, Cavalier V2 (UA)",
    "AS:V1-UA": "Arcane Shot, V1 (UA)",
    "AS:V2-UA": "Arcane Shot, V2 (UA)",
    "AS": "Arcane Shot",
    "OTH": "Other",
    "FS:F": "Fighting Style; Fighter",
    "FS:B": "Fighting Style; Bard",
    "FS:P": "Fighting Style; Paladin",
    "FS:R": "Fighting Style; Ranger",
    "PB": "Pact Boon",
    "OR": "Onomancy Resonant",
    "RN": "Rune Knight Rune",
    "AF": "Alchemical Formula",
    "TT": "Traveler's Trick",
    "RP": "Renown Perk",
}
"""Port of `Parser.OPT_FEATURE_TYPE_TO_FULL`."""


def subtitle_text(record: JsonObj) -> str:
    """Every `featureType` as upstream full names, joined by `, `."""
    return ", ".join(FEATURE_TYPES.get(t, t) for t in strings(record.get("featureType")))


def body_blocks(
    record: JsonObj, normalizer: Normalizer, depth: int, *, with_prerequisite: bool
) -> list[Block]:
    """The entries of an optional feature; embedded copies start with the prerequisite line."""
    blocks: list[Block] = []
    if with_prerequisite:
        markup, unknown = prerequisite_markup(record.get("prerequisite"), normalizer.options.style)
        for key in unknown:
            normalizer.note("dropped_content", f"prerequisite {key}")
        if markup:
            line = merge_text(["Prerequisite: ", *normalizer.inline.parse(markup)])
            blocks.append(Para((Styled("i", line),)))
    blocks.extend(normalizer.blocks(record.get("entries"), depth))
    return blocks


def facets(record: JsonObj) -> dict[str, FacetValue]:
    """Optional feature facets (§6.2)."""
    out: dict[str, FacetValue] = {
        "featureType": tuple(dict.fromkeys(strings(record.get("featureType"))))
    }
    level = prereq_level(record.get("prerequisite"))
    if level is not None:
        out["prereqLevel"] = level
    return out


def build_optfeature(record: JsonObj, ctx: BuildContext, fluff: FluffIndex) -> Entry:
    """Build one optional feature entry."""
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    fields: list[Field] = []
    markup, unknown = prerequisite_markup(record.get("prerequisite"), edition)
    for key in unknown:
        normalizer.note("dropped_content", f"prerequisite {key}")
    if markup:
        fields.append(Field("prerequisite", normalizer.inline.parse(markup)))
    rules, rule_findings = rules_of(optfeature_rules, record, edition)
    parts = EntryParts(
        header=Header(text(subtitle_text(record)), tuple(fields)),
        blocks=tuple(body_blocks(record, normalizer, BODY_DEPTH, with_prerequisite=False)),
        facets=facets(record),
        rules=rules,
        findings=rule_findings,
    )
    return make_entry(
        KIND, record, edition=edition, parts=parts, normalizer=normalizer, fluff=fluff
    )


def optfeature_records(files: RawFiles) -> list[JsonObj]:
    """Every `optionalfeature` record of the loaded files (none of them uses `_copy`)."""
    return records(files, "optionalfeature", [DATA_PATH])


def load(reader: Reader) -> RawFiles:
    """Read the optional features and their fluff."""
    return read_files(reader, [DATA_PATH, FLUFF_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every optional feature entry."""
    fluff = FluffIndex.of(records(files, "optionalfeatureFluff", [FLUFF_PATH]))
    return [build_optfeature(r, ctx, fluff) for r in optfeature_records(files)]


CATEGORY = Category(name="optfeatures", kinds=(KIND,), load=load, build=build)
