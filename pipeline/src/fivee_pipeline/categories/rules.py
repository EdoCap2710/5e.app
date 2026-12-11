"""Rules reference kinds: `variantrule`, `action`, `skill` and `sense` (data-format §5.1, §6.2).

None of these files uses `_copy`; a record that does is skipped until the generic resolver exists.
"""

from dataclasses import dataclass
lazy from collections.abc import Callable

from fivee_pipeline.body import Field, Header, text
from fivee_pipeline.categories.spells import time_to_full
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.inline import ABILITY_FULL
from fivee_pipeline.jsonutil import JsonObj, get_text, list_of
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Edition, Entry, FacetValue

BODY_DEPTH = 1
"""Upstream renders these entries inside a depth-0 wrapper."""

RULE_TYPES = {
    "C": "Core",
    "O": "Optional",
    "P": "Prerelease",
    "V": "Variant",
    "VO": "Variant Optional",
    "VV": "Variant Variant",
    "U": "Unknown",
}
"""Port of `Parser.RULE_TYPE_TO_FULL`."""


@dataclass(frozen=True, slots=True)
class RuleKind:
    """One kind of this category: its upstream prop and files."""

    kind: str
    paths: tuple[str, ...]
    parts: Callable[[JsonObj, Normalizer, Edition], EntryParts]


def _variantrule_parts(record: JsonObj, normalizer: Normalizer, _edition: Edition) -> EntryParts:
    rule_type = get_text(record, "ruleType")
    subtitle = text(f"{RULE_TYPES.get(rule_type, rule_type)} Rule") if rule_type else None
    return EntryParts(
        header=Header(subtitle=subtitle),
        blocks=tuple(normalizer.blocks(record.get("entries"), BODY_DEPTH)),
        facets={"ruleType": rule_type} if rule_type else {},
    )


def _action_times(record: JsonObj) -> list[str | JsonObj]:
    """The `time` entries of an action: free text (`Varies`) or `{number, unit}` objects."""
    return [t for t in list_of(record.get("time")) if isinstance(t, str | dict)]


def _action_parts(record: JsonObj, normalizer: Normalizer, edition: Edition) -> EntryParts:
    times = _action_times(record)
    full = [t if isinstance(t, str) else time_to_full(t, edition) for t in times]
    units = [(t if isinstance(t, str) else get_text(t, "unit")).lower() for t in times]
    fields = (Field("time", text("/".join(full))),) if full else ()
    facets: dict[str, FacetValue] = {"time": tuple(dict.fromkeys(u for u in units if u))}
    return EntryParts(
        header=Header(text("Action"), fields),
        blocks=tuple(normalizer.blocks(record.get("entries"), BODY_DEPTH)),
        facets=facets if facets["time"] else {},
    )


def _skill_parts(record: JsonObj, normalizer: Normalizer, _edition: Edition) -> EntryParts:
    ability = get_text(record, "ability")
    fields: list[Field] = []
    if ability:
        fields.append(Field("ability", text(ABILITY_FULL.get(ability, ability.title()))))
    return EntryParts(
        header=Header(text("Skill"), tuple(fields)),
        blocks=tuple(normalizer.blocks(record.get("entries"), BODY_DEPTH)),
        facets={"ability": ability} if ability else {},
    )


def _sense_parts(record: JsonObj, normalizer: Normalizer, _edition: Edition) -> EntryParts:
    return EntryParts(
        header=Header(text("Sense")),
        blocks=tuple(normalizer.blocks(record.get("entries"), BODY_DEPTH)),
    )


KINDS: tuple[RuleKind, ...] = (
    RuleKind(
        "variantrule",
        ("data/variantrules.json", "data/generated/gendata-variantrules.json"),
        _variantrule_parts,
    ),
    RuleKind("action", ("data/actions.json",), _action_parts),
    RuleKind("skill", ("data/skills.json",), _skill_parts),
    RuleKind("sense", ("data/senses.json",), _sense_parts),
)


def build_record(spec: RuleKind, record: JsonObj, ctx: BuildContext) -> Entry:
    """Build one entry of a rules kind."""
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    parts = spec.parts(record, normalizer, edition)
    return make_entry(
        spec.kind, record, edition=edition, parts=parts, normalizer=normalizer, fluff=None
    )


def load(reader: Reader) -> RawFiles:
    """Read the variant rules (book file and generated file), actions, skills and senses."""
    return read_files(reader, [path for spec in KINDS for path in spec.paths])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every variant rule, action, skill and sense entry."""
    return [
        build_record(spec, record, ctx)
        for spec in KINDS
        for record in records(files, spec.kind, spec.paths)
        if "_copy" not in record
    ]


CATEGORY = Category(name="rules", kinds=tuple(s.kind for s in KINDS), load=load, build=build)
