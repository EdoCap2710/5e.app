"""Helpers shared by category modules: record lookup, flags, fluff."""

from dataclasses import dataclass, field
lazy from collections.abc import Iterable, Mapping

from fivee_pipeline.body import Blocks, Body, Header, Img
from fivee_pipeline.jsonutil import Json, JsonObj, get_int, get_text, objects, require_str, truthy
from fivee_pipeline.kinds import make_id
from fivee_pipeline.model import (
    FLAG_BASIC_RULES,
    FLAG_BASIC_RULES_2024,
    FLAG_FLUFF_IMAGES,
    FLAG_SRD,
    FLAG_SRD52,
    Edition,
    Entry,
    FacetValue,
    Finding,
    Ref,
)
from fivee_pipeline.reprints import parse_reprinted_as
lazy from fivee_pipeline.normalize import Normalizer
lazy from fivee_pipeline.ruledata.model import RuleObj


def records(
    files: Mapping[str, Json], prop: str, paths: Iterable[str] | None = None
) -> list[JsonObj]:
    """Concatenate the `prop` arrays of the given files (all files when `paths` is None)."""
    selected = files.keys() if paths is None else paths
    out: list[JsonObj] = []
    for path in sorted(selected):
        content = files.get(path)
        if isinstance(content, dict):
            out.extend(objects(content.get(prop)))
    return out


def files_under(files: Mapping[str, Json], prefix: str) -> list[str]:
    """Paths of the loaded files whose name starts with `prefix`."""
    return sorted(p for p in files if p.startswith(prefix))


def source_flags(record: JsonObj) -> int:
    """`entry.flags` bits from the SRD / basic-rules markers (§3.2)."""
    flags = 0
    for key, bit in (
        ("srd", FLAG_SRD),
        ("srd52", FLAG_SRD52),
        ("basicRules", FLAG_BASIC_RULES),
        ("basicRules2024", FLAG_BASIC_RULES_2024),
    ):
        if truthy(record, key):
            flags |= bit
    return flags


def aliases(record: JsonObj) -> tuple[str, ...]:
    """Alternative names of a record (`alias`, `altNames`)."""
    names: list[str] = []
    for key in ("alias", "altNames"):
        value = record.get(key)
        if isinstance(value, list):
            names.extend(v for v in value if isinstance(v, str))
    return tuple(dict.fromkeys(names))


@dataclass(frozen=True, slots=True)
class FluffIndex:
    """Fluff records keyed by lowercase (name, source)."""

    by_key: Mapping[tuple[str, str], JsonObj]

    @staticmethod
    def of(fluff_records: Iterable[JsonObj]) -> FluffIndex:
        """Index fluff records by name and source."""
        index: dict[tuple[str, str], JsonObj] = {}
        for record in fluff_records:
            name, source = get_text(record, "name"), get_text(record, "source")
            if name and source:
                index[name.lower(), source.lower()] = record
        return FluffIndex(index)

    def find(self, name: str, source: str) -> JsonObj | None:
        """The fluff record of an entity."""
        return self.by_key.get((name.lower(), source.lower()))


@dataclass(frozen=True, slots=True)
class Fluff:
    """Normalized fluff of one entity."""

    blocks: Blocks = ()
    images: tuple[Img, ...] = ()
    findings: tuple[Finding, ...] = ()


def fluff_of(record: JsonObj, index: FluffIndex, normalizer: Normalizer) -> Fluff:
    """Fluff blocks and images for a record with `hasFluff`/`hasFluffImages` (§2.5)."""
    if not (truthy(record, "hasFluff") or truthy(record, "hasFluffImages")):
        return Fluff()
    name, source = get_text(record, "name"), get_text(record, "source")
    found = index.find(name, source)
    if found is None:
        return Fluff(findings=(Finding("fluff_not_found", f"{name}|{source}"),))
    blocks = tuple(normalizer.blocks(found.get("entries"), 1))
    images = tuple(img for i in objects(found.get("images")) if (img := normalizer.image(i)))
    return Fluff(blocks, images)


@dataclass(frozen=True, slots=True)
class EntryParts:
    """Kind-specific content of an entry; the rest comes from the record (see `make_entry`)."""

    header: Header
    blocks: Blocks
    facets: Mapping[str, FacetValue] = field(default_factory=dict)
    facet_refs: Mapping[str, tuple[Ref, ...]] = field(default_factory=dict)
    rules: RuleObj | None = None
    """Rules data (data-format §11)."""
    findings: tuple[Finding, ...] = ()
    """Findings of the kind-specific parts (e.g. of the rules data)."""


def make_entry(  # noqa: PLR0913 - the record plus everything the kind computed
    kind: str,
    record: JsonObj,
    *,
    edition: Edition,
    parts: EntryParts,
    normalizer: Normalizer,
    fluff: FluffIndex | None,
) -> Entry:
    """Assemble a default-id entry (`kind:name|source`) from a record and its parts.

    Fluff is normalized with the same normalizer, so all findings end up on the entry.
    """
    name = require_str(record, "name", kind)
    source = require_str(record, "source", f"{kind} {name}")
    entry_fluff = fluff_of(record, fluff or FluffIndex({}), normalizer)
    reprinted_as, reprint_findings = parse_reprinted_as(record.get("reprintedAs"), kind)
    flags = source_flags(record) | (FLAG_FLUFF_IMAGES if entry_fluff.images else 0)
    return Entry(
        id=make_id(kind, name, source),
        kind=kind,
        name=name,
        source=source,
        page=get_int(record, "page"),
        edition=edition,
        header=parts.header,
        body=Body(parts.blocks, entry_fluff.blocks, entry_fluff.images),
        flags=flags,
        facets=parts.facets,
        facet_refs=parts.facet_refs,
        aliases=aliases(record),
        reprinted_as=reprinted_as,
        findings=(*normalizer.findings, *entry_fluff.findings, *reprint_findings, *parts.findings),
        rules=parts.rules,
    )
