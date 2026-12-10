"""Conditions, diseases and statuses (kinds `condition`, `disease`, `status`)."""

from fivee_pipeline.body import Header, text
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.jsonutil import JsonObj, get_text
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Entry

DATA_PATH = "data/conditionsdiseases.json"
FLUFF_PATH = "data/fluff-conditionsdiseases.json"
BODY_DEPTH = 1
"""Upstream renders these entries inside a depth-0 wrapper."""

SUBTITLES = {"condition": "Condition", "disease": "Disease", "status": "Status"}
"""Upstream prop (= kind) → subtitle; a disease's own `type` overrides it."""


def build_record(kind: str, record: JsonObj, ctx: BuildContext, fluff: FluffIndex) -> Entry:
    """Build one condition, disease or status entry."""
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    own_type = get_text(record, "type")
    subtitle = normalizer.inline.parse(own_type) if own_type else text(SUBTITLES[kind])
    parts = EntryParts(
        header=Header(subtitle=subtitle),
        blocks=tuple(normalizer.blocks(record.get("entries"), BODY_DEPTH)),
    )
    return make_entry(
        kind, record, edition=edition, parts=parts, normalizer=normalizer, fluff=fluff
    )


def load(reader: Reader) -> RawFiles:
    """Read the conditions/diseases file and its fluff."""
    return read_files(reader, [DATA_PATH, FLUFF_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every condition, disease and status entry."""
    entries: list[Entry] = []
    for kind in SUBTITLES:
        fluff = FluffIndex.of(records(files, f"{kind}Fluff", [FLUFF_PATH]))
        entries.extend(build_record(kind, r, ctx, fluff) for r in records(files, kind, [DATA_PATH]))
    return entries


CATEGORY = Category(name="conditions", kinds=tuple(SUBTITLES), load=load, build=build)
