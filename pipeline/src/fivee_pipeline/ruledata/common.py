"""Vocabularies, references and filters shared by every kind's rules (data-format §11.2)."""

import re
from dataclasses import dataclass
from typing import TYPE_CHECKING, Final
lazy from collections.abc import Callable

from fivee_pipeline.inline import parse_inline
from fivee_pipeline.jsonutil import Json, JsonObj, get_text, list_of, obj_or_none
from fivee_pipeline.kinds import make_ref
from fivee_pipeline.plaintext import inl_text
from fivee_pipeline.ruledata.model import Notes, RuleObj, RuleRef, RuleValue

if TYPE_CHECKING:
    from fivee_pipeline.model import Edition, Finding

ABILITIES: Final = ("str", "dex", "con", "int", "wis", "cha")
SKILLS: Final = (
    "acrobatics",
    "animal handling",
    "arcana",
    "athletics",
    "deception",
    "history",
    "insight",
    "intimidation",
    "investigation",
    "medicine",
    "nature",
    "perception",
    "performance",
    "persuasion",
    "religion",
    "sleight of hand",
    "stealth",
    "survival",
)
SIZES: Final = {
    "T": "tiny",
    "S": "small",
    "M": "medium",
    "L": "large",
    "H": "huge",
    "G": "gargantuan",
}
SCHOOLS: Final = {
    "A": "abjuration",
    "C": "conjuration",
    "D": "divination",
    "E": "enchantment",
    "V": "evocation",
    "I": "illusion",
    "N": "necromancy",
    "T": "transmutation",
}
WEAPON_PROPERTIES: Final = {
    "ammunition": "A",
    "finesse": "F",
    "heavy": "H",
    "light": "L",
    "loading": "LD",
    "reach": "R",
    "thrown": "T",
    "two-handed": "2H",
    "versatile": "V",
}
"""Weapon property names used in upstream filters → item property abbreviations."""
CORE_SOURCE: Final[dict[Edition, str]] = {"2014": "PHB", "2024": "XPHB"}
MAX_LEVEL: Final = 20

TOOL_POOL_TYPES: Final = {
    "any": ("AT", "GS", "INS", "T"),
    "anyTool": ("AT", "GS", "INS", "T"),
    "anyArtisansTool": ("AT",),
    "anyMusicalInstrument": ("INS",),
    "anyGamingSet": ("GS",),
}
"""Upstream "any …" tool keys → item type codes of the pool."""
VEHICLE_TOOLS: Final = frozenset(
    {"vehicles (land)", "vehicles (water)", "vehicles (air)", "vehicles (space)"}
)
"""Tool proficiencies that are not items: kept as keywords."""

MUNDANE: Final[dict[str, list[RuleValue]]] = {"origin": ["base", "item"], "magic": [False]}
"""Pool filters of mundane gear: base items and items, not groups, variants or magic items."""

_LEVEL_RANGE: Final = re.compile(r"^(\d+)-(\d+)$")
_TAG: Final = re.compile(r"\{@(\w+) ([^{}]*)\}")


@dataclass(frozen=True, slots=True)
class Scope:
    """Where a record comes from: used to complete references that omit their source."""

    source: str
    edition: Edition
    notes: Notes

    def ref(self, kind: str, uid: str, default_source: str | None = None) -> RuleRef:
        """A reference from an upstream `name|source|…` uid (the source may be missing).

        Without a source the candidates are the record's own source, `default_source` (the
        upstream default for that kind), then the core book of the record's edition and of the
        other edition; the fallback is `default_source`, else the edition's core book. A `#…`
        suffix (upstream markers such as `#c` for cantrips) is ignored.
        """
        name, _, rest = uid.split("#", maxsplit=1)[0].partition("|")
        name = name.strip()
        source = rest.split("|")[0].strip()
        if source:
            return RuleRef((make_ref(kind, name, source),))
        core = CORE_SOURCE[self.edition]
        other: Edition = "2014" if self.edition == "2024" else "2024"
        sources = [
            self.source,
            *([default_source] if default_source is not None else []),
            core,
            CORE_SOURCE[other],
        ]
        unique = dict.fromkeys(s.lower() for s in sources)
        fallback = make_ref(kind, name, default_source or core)
        return RuleRef(tuple(make_ref(kind, name, s) for s in unique), fallback)


def plain(markup: str) -> str:
    """Plain text of a string with upstream `{@tag}` markup."""
    return inl_text(parse_inline(markup)[0]).strip()


def pool(name: str, **filters: list[RuleValue]) -> RuleObj:
    """A pool (§11.2): `{"pool": name, <facet key>: [accepted values], …}`."""
    out: RuleObj = {"pool": name}
    for key, values in filters.items():
        if values:
            out[key] = values
    return out


def choice(
    count: int, values: list[RuleValue] | None = None, pools: list[RuleValue] | None = None
) -> RuleObj:
    """A choice (§11.2): pick `count` distinct options among `from` and the pools' members."""
    out: RuleObj = {"count": count}
    if values is not None and values:
        out["from"] = values
    if pools is not None and pools:
        out["pools"] = pools
    return out


def positive_int(value: Json, default: int = 1) -> int:
    """`value` as a count ≥ 1 (`default` when absent or not a positive integer)."""
    if isinstance(value, int) and not isinstance(value, bool) and value > 0:
        return value
    return default


def per_level(progression: Json, notes: Notes, what: str) -> list[RuleValue] | None:
    """A 20-entry list of totals from an upstream progression.

    Upstream writes either a list (one total per level) or an object `{"<level>": total}`
    whose totals hold from that level on.
    """
    match progression:
        case list():
            values = [v for v in progression if isinstance(v, int) and not isinstance(v, bool)]
            if len(values) != len(progression) or not values:
                notes.unparsed(f"{what}: progression {progression!r}")
                return None
            padded: list[RuleValue] = [*values[:MAX_LEVEL]]
            padded.extend([values[-1]] * (MAX_LEVEL - len(padded)))
            return padded
        case dict():
            totals: dict[int, int] = {}
            for key, total in progression.items():
                if not key.isdigit() or not isinstance(total, int) or isinstance(total, bool):
                    notes.unparsed(f"{what}: progression {progression!r}")
                    return None
                totals[int(key)] = total
            out: list[RuleValue] = []
            current = 0
            for level in range(1, MAX_LEVEL + 1):
                current = totals.get(level, current)
                out.append(current)
            return out
        case _:
            notes.unparsed(f"{what}: progression {progression!r}")
            return None


# --- upstream filters -------------------------------------------------------------------------


def filter_parts(expression: str) -> dict[str, list[str]]:
    """`key=v1;v2|key2=v3` → `{"key": ["v1", "v2"], "key2": ["v3"]}` (keys lowercased)."""
    out: dict[str, list[str]] = {}
    for part in expression.split("|"):
        key, sep, values = part.partition("=")
        if not sep:
            continue
        out[key.strip().lower()] = [v.strip() for v in values.split(";") if v.strip()]
    return out


def _levels(values: list[str]) -> list[RuleValue] | None:
    out: list[RuleValue] = []
    for value in values:
        if value.isdigit():
            out.append(int(value))
        elif match := _LEVEL_RANGE.match(value):
            out.extend(range(int(match[1]), int(match[2]) + 1))
        else:
            return None
    return out


def spell_pool(expression: str, notes: Notes) -> RuleObj | None:
    """The spells an upstream spell filter (`level=0|class=Wizard`) selects, or None.

    Unknown keys and negated values are reported and make the whole filter unusable.
    """
    filters: dict[str, list[RuleValue]] = {}
    for key, values in filter_parts(expression).items():
        if any(v.startswith("!") for v in values):
            notes.unparsed(f"spell filter {expression!r}")
            return None
        match key:
            case "level":
                levels = _levels(values)
                if levels is None:
                    notes.unparsed(f"spell filter {expression!r}")
                    return None
                filters["level"] = levels
            case "class":
                filters["classes"] = [v.lower() for v in values]
            case "school":
                schools = [SCHOOLS.get(v.upper()) for v in values]
                if None in schools:
                    notes.unparsed(f"spell filter {expression!r}")
                    return None
                filters["school"] = [s for s in schools if s is not None]
            case "components & miscellaneous" if [v.lower() for v in values] == ["ritual"]:
                filters["ritual"] = [True]
            case "source":
                filters["source"] = [*values]
            case _:
                notes.unparsed(f"spell filter {expression!r}")
                return None
    return pool("spell", **filters)


def weapon_pool(expression: str, notes: Notes) -> RuleObj | None:
    """The weapons an upstream item filter (`type=martial weapon|property=light`) selects."""
    filters: dict[str, list[RuleValue]] = {"weapon": [True], "origin": ["base", "item"]}
    for key, values in filter_parts(expression).items():
        lowered = [v.lower() for v in values]
        match key:
            case "type" if all(v in {"simple weapon", "martial weapon"} for v in lowered):
                filters["weaponCategory"] = [v.split()[0] for v in lowered]
            case "property" if all(v in WEAPON_PROPERTIES for v in lowered):
                filters["properties"] = [WEAPON_PROPERTIES[v] for v in lowered]
            case "miscellaneous" if lowered == ["mundane"]:
                filters["magic"] = [False]
            case _:
                notes.unparsed(f"item filter {expression!r}")
                return None
    return pool("item", **filters)


def strings_of(value: Json) -> list[str]:
    """The strings of a JSON list."""
    return [v for v in list_of(value) if isinstance(v, str)]


def tables_in(value: Json) -> list[JsonObj]:
    """Every table of an upstream entry tree, in reading order."""
    if isinstance(value, list):
        return [table for item in value for table in tables_in(item)]
    obj = obj_or_none(value)
    if obj is None:
        return []
    if obj.get("type") == "table":
        return [obj]
    return [table for child in obj.values() for table in tables_in(child)]


def tags_in(markup: str, *names: str) -> list[tuple[str, str]]:
    """The `{@name arguments}` tags of a string called one of `names`, as (name, arguments)."""
    return [(m[1], m[2]) for m in _TAG.finditer(markup) if m[1] in names]


def rules_of(
    build: Callable[[JsonObj, Scope], RuleObj], record: JsonObj, edition: Edition
) -> tuple[RuleObj | None, tuple[Finding, ...]]:
    """Run a kind's rules builder on a record: the rules (None when empty) and the findings."""
    scope = Scope(get_text(record, "source"), edition, Notes())
    rules = build(record, scope)
    return rules or None, tuple(scope.notes.findings)
