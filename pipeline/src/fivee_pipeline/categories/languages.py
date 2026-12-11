"""Languages (kind `language`), with their fluff images (data-format §5.1, §6.2).

`languageScript` records (fonts) are not read. Records with `_copy` are skipped until the generic
resolver exists (none at v2.42.0).
"""

from fivee_pipeline.body import Block, Field, Header, Para, Styled, join_inl, merge_text, text
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.jsonutil import JsonObj, get_text, strings
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Entry, FacetValue

KIND = "language"
DATA_PATH = "data/languages.json"
FLUFF_PATH = "data/fluff-languages.json"
BODY_DEPTH = 1
"""Upstream renders the entries inside a depth-0 wrapper."""


def _title(value: str) -> str:
    return value[:1].upper() + value[1:]


def subtitle_text(record: JsonObj) -> str:
    """`Standard Language`, `Exotic Language`, … (just `Language` when the type is unknown)."""
    language_type = get_text(record, "type")
    return f"{_title(language_type)} Language" if language_type else "Language"


def _labelled(label: str, value: str, normalizer: Normalizer) -> Block:
    return Para((Styled("b", text(f"{label}:")), " ", *normalizer.inline.parse(value)))


def body_blocks(record: JsonObj, normalizer: Normalizer) -> list[Block]:
    """Origin, entries and the dialect note, as upstream `getLanguageRenderableEntriesMeta`."""
    blocks: list[Block] = []
    if origin := get_text(record, "origin"):
        blocks.append(_labelled("Origin", origin, normalizer))
    entries = normalizer.blocks(record.get("entries"), BODY_DEPTH)
    blocks.extend(entries)
    dialects = sorted(strings(record.get("dialects")), key=str.lower)
    if dialects:
        note = (
            "This language is a family which includes the following dialects: "
            f"{', '.join(dialects)}. Creatures that speak different dialects of the same "
            "language can communicate with one another."
        )
        blocks.append(Para(normalizer.inline.parse(note)))
    has_meta = bool(record.get("typicalSpeakers") or record.get("script") or origin)
    if not blocks and not has_meta:
        blocks.append(Para((Styled("i", text("No information available.")),)))
    return blocks


def facets(record: JsonObj) -> dict[str, FacetValue]:
    """Language facets (§6.2)."""
    out: dict[str, FacetValue] = {}
    if language_type := get_text(record, "type"):
        out["type"] = language_type.lower()
    if script := get_text(record, "script"):
        out["script"] = script.lower()
    return out


def build_language(record: JsonObj, ctx: BuildContext, fluff: FluffIndex) -> Entry:
    """Build one language entry."""
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    fields: list[Field] = []
    if speakers := strings(record.get("typicalSpeakers")):
        parsed = [normalizer.inline.parse(s) for s in speakers]
        fields.append(Field("speakers", join_inl(parsed, ", ")))
    if script := get_text(record, "script"):
        fields.append(Field("script", merge_text(normalizer.inline.parse(script))))
    parts = EntryParts(
        header=Header(text(subtitle_text(record)), tuple(fields)),
        blocks=tuple(body_blocks(record, normalizer)),
        facets=facets(record),
    )
    return make_entry(
        KIND, record, edition=edition, parts=parts, normalizer=normalizer, fluff=fluff
    )


def load(reader: Reader) -> RawFiles:
    """Read the languages and their fluff."""
    return read_files(reader, [DATA_PATH, FLUFF_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every language entry."""
    fluff = FluffIndex.of(records(files, "languageFluff", [FLUFF_PATH]))
    return [
        build_language(r, ctx, fluff) for r in records(files, KIND, [DATA_PATH]) if "_copy" not in r
    ]


CATEGORY = Category(name="languages", kinds=(KIND,), load=load, build=build)
