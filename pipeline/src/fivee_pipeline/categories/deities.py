"""Deities (kind `deity`, id `deity:name|pantheon|source`; data-format §2.3, §5.1, §6.2).

The pantheon is part of the id because the same god appears in several pantheons. Records with
`_copy` (the six *VGM* orc gods extending *SCAG*) are resolved by the generic `_copy` resolver.
Upstream's `symbolImg` and `piety` are not rendered.
"""

import re
from dataclasses import replace

from fivee_pipeline.body import Block, Field, Header, Inl, Para, Styled, join_inl, merge_text, text
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.copy_resolver import resolve_copies
from fivee_pipeline.jsonutil import JsonObj, get_text, require_str, strings
from fivee_pipeline.kinds import make_id
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Entry, FacetValue

KIND = "deity"
DATA_PATH = "data/deities.json"
BODY_DEPTH = 2
"""Upstream renders `entries` at depth 1, inside a wrapper."""

ALIGNMENT_FULL = {
    "L": "lawful",
    "N": "neutral",
    "NX": "neutral (law/chaos axis)",
    "NY": "neutral (good/evil axis)",
    "C": "chaotic",
    "G": "good",
    "E": "evil",
    "U": "unaligned",
    "A": "any alignment",
}
"""Port of `Parser._ALIGNMENT_ABV_TO_FULL`."""

ALIGNMENT_FACET = {
    "L": "lawful",
    "N": "neutral",
    "NX": "neutral",
    "NY": "neutral",
    "C": "chaotic",
    "G": "good",
    "E": "evil",
    "U": "unaligned",
    "A": "any",
}
"""Alignment code → facet value (§6.2, same set as monsters)."""

_TITLE_WORD = re.compile(r"[^\W_]+[^\s-]*")

_EXTRA_ATTRIBUTES = (
    ("altNames", "Alternate Names"),
    ("category", "Category"),
    ("plane", "Home Plane"),
    ("worshipers", "Typical Worshipers"),
)
"""Upstream attributes that have no header field, in upstream's alphabetical order."""


def _title_case(value: str) -> str:
    """`StrUtil.toTitleCase` without its small-word exceptions (not needed for alignments)."""
    return _TITLE_WORD.sub(lambda m: m[0][:1].upper() + m[0][1:], value)


def alignment_text(record: JsonObj) -> str:
    """The alignment as upstream shows it (`Chaotic Good`); empty when unknown."""
    codes = strings(record.get("alignment"))
    return _title_case(" ".join(ALIGNMENT_FULL.get(c.upper(), c) for c in codes))


def facets(record: JsonObj) -> dict[str, FacetValue]:
    """Deity facets (§6.2)."""
    out: dict[str, FacetValue] = {"pantheon": get_text(record, "pantheon")}
    if domains := strings(record.get("domains")):
        out["domains"] = tuple(dict.fromkeys(d.lower() for d in domains))
    if alignments := strings(record.get("alignment")):
        values = (ALIGNMENT_FACET[c.upper()] for c in alignments if c.upper() in ALIGNMENT_FACET)
        out["alignment"] = tuple(dict.fromkeys(values))
    if category := get_text(record, "category"):
        out["category"] = category
    return out


def _extra_blocks(record: JsonObj, normalizer: Normalizer) -> list[Block]:
    blocks: list[Block] = []
    for key, label in _EXTRA_ATTRIBUTES:
        value = record.get(key)
        markup = ", ".join(strings(value)) if isinstance(value, list) else get_text(record, key)
        if markup:
            blocks.append(
                Para((Styled("b", text(f"{label}:")), " ", *normalizer.inline.parse(markup)))
            )
    return blocks


def _fields(record: JsonObj, normalizer: Normalizer) -> list[Field]:
    parse = normalizer.inline.parse
    values: list[tuple[str, Inl]] = [
        ("pantheon", parse(get_text(record, "pantheon"))),
        ("alignment", text(alignment_text(record))),
        ("domains", join_inl([parse(d) for d in strings(record.get("domains"))], ", ")),
        ("province", parse(get_text(record, "province"))),
        ("symbol", parse(get_text(record, "symbol"))),
    ]
    return [Field(key, merge_text(value)) for key, value in values if value]


def build_deity(record: JsonObj, ctx: BuildContext) -> Entry:
    """Build one deity entry."""
    name = require_str(record, "name", KIND)
    source = require_str(record, "source", f"{KIND} {name}")
    pantheon = require_str(record, "pantheon", f"{KIND} {name}|{source}")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    title = get_text(record, "title")
    parts = EntryParts(
        header=Header(
            normalizer.inline.parse(title) if title else None, tuple(_fields(record, normalizer))
        ),
        blocks=(
            *_extra_blocks(record, normalizer),
            *normalizer.blocks(record.get("entries"), BODY_DEPTH),
        ),
        facets=facets(record),
    )
    entry = make_entry(
        KIND, record, edition=edition, parts=parts, normalizer=normalizer, fluff=None
    )
    return replace(entry, id=make_id(KIND, name, pantheon, source))


def load(reader: Reader) -> RawFiles:
    """Read the deities."""
    return read_files(reader, [DATA_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every deity entry."""
    result = resolve_copies(records(files, KIND, [DATA_PATH]), KIND)
    result.raise_on_fatal()
    out: list[Entry] = []
    for record in result.records:
        entry = build_deity(record, ctx)
        out.append(replace(entry, findings=(*entry.findings, *result.findings_for(record))))
    return out


CATEGORY = Category(name="deities", kinds=(KIND,), load=load, build=build)
