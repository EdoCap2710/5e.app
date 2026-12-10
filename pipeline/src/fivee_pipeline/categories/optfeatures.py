"""Optional features (kind `optfeature`): invocations, maneuvers, metamagic and the like."""

from fivee_pipeline.body import Block, Field, Header, Para, Styled, merge_text, text
from fivee_pipeline.categories.spells import join_conjunct
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.inline import ordinal_suffix
from fivee_pipeline.jsonutil import Json, JsonObj, get_int, get_text, obj_or_none, objects, strings
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Edition, Entry, FacetValue

KIND = "optfeature"
DATA_PATH = "data/optionalfeatures.json"
FLUFF_PATH = "data/fluff-optionalfeatures.json"
BODY_DEPTH = 1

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

_PACTS = {
    "Chain": "Pact of the Chain",
    "Tome": "Pact of the Tome",
    "Blade": "Pact of the Blade",
    "Talisman": "Pact of the Talisman",
}
_PREREQ_ORDER = (
    "level",
    "pact",
    "patron",
    "spell",
    "feature",
    "feat",
    "optionalfeature",
    "item",
    "other",
    "otherSummary",
)
"""Subset of upstream `Renderer.utils.prerequisite._WEIGHTS` used by optional features."""


def _title_case(value: str) -> str:
    return " ".join(w[:1].upper() + w[1:] for w in value.split(" "))


def _prereq_level(value: Json, style: Edition) -> str:
    if isinstance(value, int) and not isinstance(value, bool):
        return f"{ordinal_suffix(value)} level" if style == "2014" else f"Level {value}+"
    obj = obj_or_none(value) or {}
    level = get_int(obj, "level") or 0
    cls = obj_or_none(obj.get("class"))
    sub = obj_or_none(obj.get("subclass"))
    level_text = f"{ordinal_suffix(level)} level" if style == "2014" else f"Level {level}+"
    if cls is None and sub is None:
        return level_text
    sub_name = get_text(sub, "name") if sub is not None else ""
    sub_visible = sub is not None and bool(sub.get("visible") or sub.get("visibleStats"))
    class_name = get_text(cls, "name") if cls is not None else ""
    class_visible = cls is not None and bool(
        cls.get("visible") or sub_visible or cls.get("visibleStats")
    )
    class_part = ""
    if class_visible:
        class_part = f"{class_name} ({sub_name})" if sub_visible else class_name
    return " ".join(p for p in (level_text if level != 1 else "", class_part) if p)


def _prereq_spell(value: Json) -> str:
    parts: list[str] = []
    for spell in value if isinstance(value, list) else []:
        if isinstance(spell, dict):
            parts.append(
                f"{{@filter {get_text(spell, 'entry')}|spells|{get_text(spell, 'choose')}}}"
            )
            continue
        if not isinstance(spell, str):
            continue
        name, _, suffix = spell.partition("#")
        match suffix:
            case "":
                parts.append(f"{{@spell {spell}}}")
            case "c":
                parts.append(f"{{@spell {name}}} cantrip")
            case "x":
                parts.append("{@spell hex} spell or a warlock feature that curses")
            case _:
                parts.append(spell)
    return join_conjunct(parts, ", ", " or ")


def _prereq_uids(value: Json, tag: str, style: Edition) -> str:
    links: list[str] = []
    for uid in strings(value):
        name, sep, rest = uid.partition("|")
        shown = uid if style == "2014" else f"{_title_case(name)}{sep}{rest}"
        links.append(f"{{@{tag} {shown}}}")
    return join_conjunct(links, ", ", " or ")


def _prereq_part(key: str, value: Json, style: Edition) -> str | None:  # noqa: PLR0911 - per key
    match key:
        case "level":
            return _prereq_level(value, style)
        case "pact":
            return _PACTS.get(value, value) if isinstance(value, str) else None
        case "patron":
            return f"{value} patron" if isinstance(value, str) else None
        case "spell":
            return _prereq_spell(value)
        case "feat":
            return _prereq_uids(value, "feat", style)
        case "optionalfeature":
            return _prereq_uids(value, "optfeature", style)
        case "feature":
            names = join_conjunct(strings(value), ", ", " or ")
            plural = "" if len(strings(value)) == 1 else "s"
            return names if style == "2014" else f"{names} Feature{plural}"
        case "item":
            return join_conjunct(strings(value), ", ", " or ")
        case "other":
            return value if isinstance(value, str) else None
        case "otherSummary":
            return get_text(obj_or_none(value) or {}, "entry")
        case _:
            return None


def prerequisite_markup(prerequisites: Json, style: Edition) -> tuple[str, tuple[str, ...]]:
    """Port of `Renderer.utils.prerequisite.getEntry` for the keys optional features use.

    Returns the markup (without the `Prerequisite:` prefix) and the keys it could not render.
    """
    choices: list[str] = []
    unknown: list[str] = []
    for prereq in objects(prerequisites):
        keys = sorted(
            (k for k in prereq if k != "note"),
            key=lambda k: _PREREQ_ORDER.index(k) if k in _PREREQ_ORDER else len(_PREREQ_ORDER),
        )
        parts: list[str] = []
        for key in keys:
            part = _prereq_part(key, prereq[key], style)
            if part is None:
                unknown.append(key)
            elif part:
                parts.append(part)
        joined = ("; " if any(" or " in p for p in parts) else ", ").join(parts)
        note = get_text(prereq, "note")
        choice = ". ".join(p for p in (joined, note) if p)
        if choice:
            choices.append(choice)
    joiner = "; " if any(" or " in c for c in choices) else ", "
    return join_conjunct(choices, joiner, " or "), tuple(unknown)


def prereq_level(prerequisites: Json) -> int | None:
    """The level of the first `level` prerequisite (number or `{level}` object)."""
    for prereq in objects(prerequisites):
        value = prereq.get("level")
        if isinstance(value, int) and not isinstance(value, bool):
            return value
        obj = obj_or_none(value)
        level = None if obj is None else get_int(obj, "level")
        if level is not None:
            return level
    return None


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
    parts = EntryParts(
        header=Header(text(subtitle_text(record)), tuple(fields)),
        blocks=tuple(body_blocks(record, normalizer, BODY_DEPTH, with_prerequisite=False)),
        facets=facets(record),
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
