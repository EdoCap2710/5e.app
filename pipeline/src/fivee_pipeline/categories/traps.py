"""Traps and hazards (kinds `trap`, `hazard`), with their fluff images (data-format §5.1, §6.2).

Body layout follows `Renderer.trap` / `Renderer.hazard` (`js/render.js:9857`): classic trap types
(mechanical, magical, simple-trap, haunted) start with a list of trigger, duration and haunt data;
the others show their entries first, then trigger, effect, initiative, elements and
countermeasures as run-in sections. Records with `_copy` are skipped until the generic resolver
exists (none at v2.42.0).
"""

from fivee_pipeline.body import Block, Field, Header, Inl, text
from fivee_pipeline.categories.spells import duration, join_conjunct
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.inline import ordinal_suffix
from fivee_pipeline.jsonutil import Json, JsonObj, get_int, get_text, obj_or_none, objects
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Edition, Entry, FacetValue

KINDS = ("trap", "hazard")
DATA_PATH = "data/trapshazards.json"
FLUFF_PATH = "data/fluff-trapshazards.json"
BODY_DEPTH = 2
"""Upstream renders `entries` at depth 1, inside a wrapper."""

TYPES = {
    "MECH": "Mechanical Trap",
    "MAG": "Magical Trap",
    "SMPL": "Simple Trap",
    "CMPX": "Complex Trap",
    "HAZ": "Hazard",
    "WTH": "Weather",
    "ENV": "Environmental Hazard",
    "WLD": "Wilderness Hazard",
    "GEN": "Generic",
    "EST": "Eldritch Storm",
    "TRP": "Trap",
    "HAUNT": "Haunted Trap",
}
"""Port of `Parser.TRAP_HAZARD_TYPE_TO_FULL`."""

CLASSIC_TRAP_TYPES = frozenset({"MECH", "MAG", "TRP", "HAUNT"})
"""Port of `Renderer.trap.TRAP_TYPES_CLASSIC`."""

DEFAULT_TYPE = "HAZ"

_TIER_LEVELS = {"1": (1, 4), "2": (5, 10), "3": (11, 16), "4": (17, 20)}
"""Port of `Parser._TIER_TO_LEVEL_RANGE`."""

_INITIATIVE = {
    1: "initiative count 10",
    2: "initiative count 20",
    3: "initiative count 20 and initiative count 10",
}
"""Port of `Parser.TRAP_INIT_TO_FULL`."""

_EN_DASH = "\u2013"


def trap_type(record: JsonObj) -> str:
    """The upstream type code; records without one are plain hazards."""
    return get_text(record, "trapHazType") or DEFAULT_TYPE


def _level_range(low: int, high: int, edition: Edition) -> str:
    if edition == "2014":
        return f"{ordinal_suffix(low)}{_EN_DASH}{ordinal_suffix(high)} Level"
    return f"Levels {low}{_EN_DASH}{high}"


def _rating_levels(rating: JsonObj, edition: Edition) -> str:
    """Port of `Parser.tierToFullLevel` and `getRenderedTrapHazardRatingPart`."""
    tier = rating.get("tier")
    if tier is not None:
        key = str(tier)
        if key not in _TIER_LEVELS:
            return f"Tier {key}"
        return _level_range(*_TIER_LEVELS[key], edition)
    level = obj_or_none(rating.get("level")) or {}
    low, high = get_int(level, "min"), get_int(level, "max")
    if low is None or high is None:
        return ""
    label = "level" if edition == "2014" else "Levels"
    return f"{label} {low}{_EN_DASH + str(high) if low != high else ''}"


def threat_text(record: JsonObj, edition: Edition) -> str:
    """The ratings as `Nuisance (Levels 1-4)` with an en dash, several ones joined with `or`."""
    parts: list[str] = []
    for rating in objects(record.get("rating")):
        threat = get_text(rating, "threat")
        threat = threat[:1].upper() + threat[1:]
        levels = _rating_levels(rating, edition)
        if threat and levels:
            parts.append(f"{threat} ({levels})")
        elif threat or levels:
            parts.append(threat or levels)
    return join_conjunct(parts, ", ", " or ")


def subtitle_text(record: JsonObj) -> str:
    """The type in full (`Mechanical Trap`); empty for generic hazards (`GEN`)."""
    code = trap_type(record)
    return "" if code == "GEN" else TYPES.get(code, code)


def _item(name: str, entry: Json) -> JsonObj:
    return {"type": "item", "name": name, "entries": entry}


def _classic_header(record: JsonObj, edition: Edition) -> list[Json]:
    """The list that opens a classic trap (`getTrapRenderableEntriesMeta`)."""
    items: list[Json] = []
    if (trigger := record.get("trigger")) is not None and trigger != []:
        items.append(_item("Trigger:", trigger))
    if record.get("duration") not in (None, []):
        items.append(_item("Duration:", [duration(record, edition)]))
    haunt_bonus = get_text(record, "hauntBonus")
    if haunt_bonus:
        items.append({"type": "item", "name": "Haunt Bonus:", "entry": haunt_bonus})
        try:
            threshold = 10 + int(float(haunt_bonus))
        except ValueError:
            pass
        else:
            detection = (
                f"passive Wisdom ({{@skill Perception}}) score equals or exceeds {threshold}"
            )
            items.append({"type": "item", "name": "Detection:", "entry": detection})
    if not items:
        return []
    return [{"type": "list", "style": "list-hang-notitle", "items": items}]


def _initiative_entry(record: JsonObj) -> Json:
    initiative = get_int(record, "initiative")
    note = get_text(record, "initiativeNote")
    when = _INITIATIVE.get(initiative, str(initiative)) if initiative is not None else ""
    return [f"The trap acts on {when}{f' ({note})' if note else ''}."]


def _attributes(record: JsonObj) -> list[Json]:
    """Named sections shown after the entries of the other trap types."""
    has_initiative = get_int(record, "initiative") is not None
    sections: list[tuple[str, Json]] = [
        ("Trigger", record.get("trigger")),
        ("Effect", record.get("effect")),
        (
            "Initiative",
            _initiative_entry(record) if has_initiative else None,
        ),
        ("Active Elements", record.get("eActive")),
        ("Dynamic Elements", record.get("eDynamic")),
        ("Constant Elements", record.get("eConstant")),
        ("Countermeasures", record.get("countermeasures")),
    ]
    return [
        {"type": "entries", "name": name, "entries": entries}
        for name, entries in sections
        if entries is not None and entries != []
    ]


def body_blocks(
    kind: str, record: JsonObj, normalizer: Normalizer, edition: Edition
) -> list[Block]:
    """Entries plus the trap-specific parts, in upstream's order."""
    entries = normalizer.blocks(record.get("entries"), BODY_DEPTH)
    if kind != "trap":
        return entries
    if trap_type(record) in CLASSIC_TRAP_TYPES:
        return [*normalizer.blocks(_classic_header(record, edition), BODY_DEPTH), *entries]
    return [*entries, *normalizer.blocks(_attributes(record), BODY_DEPTH)]


def facets(record: JsonObj) -> dict[str, FacetValue]:
    """Trap and hazard facets (§6.2)."""
    return {"trapHazType": trap_type(record)}


def build_trap(kind: str, record: JsonObj, ctx: BuildContext, fluff: FluffIndex) -> Entry:
    """Build one trap or hazard entry."""
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    subtitle = subtitle_text(record)
    fields: list[Field] = []
    if threat := threat_text(record, edition):
        fields.append(Field("threat", normalizer.inline.parse(threat)))
    header_subtitle: Inl | None = text(subtitle) if subtitle else None
    parts = EntryParts(
        header=Header(header_subtitle, tuple(fields)),
        blocks=tuple(body_blocks(kind, record, normalizer, edition)),
        facets=facets(record),
    )
    return make_entry(
        kind, record, edition=edition, parts=parts, normalizer=normalizer, fluff=fluff
    )


def load(reader: Reader) -> RawFiles:
    """Read the traps and hazards and their fluff."""
    return read_files(reader, [DATA_PATH, FLUFF_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every trap and hazard entry."""
    entries: list[Entry] = []
    for kind in KINDS:
        fluff = FluffIndex.of(records(files, f"{kind}Fluff", [FLUFF_PATH]))
        entries.extend(
            build_trap(kind, r, ctx, fluff)
            for r in records(files, kind, [DATA_PATH])
            if "_copy" not in r
        )
    return entries


CATEGORY = Category(name="traps", kinds=KINDS, load=load, build=build)
