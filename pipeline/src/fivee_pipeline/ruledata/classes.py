"""Class and subclass rules: proficiencies, features by level, progressions (data-format §11.4)."""

import re
from dataclasses import dataclass
from typing import TYPE_CHECKING, Final

from fivee_pipeline.dice import normalize_sum
from fivee_pipeline.inline import parse_inline
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_str,
    get_text,
    list_of,
    obj_or_none,
    objects,
)
from fivee_pipeline.kinds import link_target
from fivee_pipeline.plaintext import inl_text
from fivee_pipeline.ruledata.common import (
    ABILITIES,
    MAX_LEVEL,
    Scope,
    per_level,
    plain,
    pool,
    strings_of,
)
from fivee_pipeline.ruledata.equipment import class_equipment
from fivee_pipeline.ruledata.feature_tables import magic_item_plans, wild_shape, with_nested
from fivee_pipeline.ruledata.grants import class_proficiencies
from fivee_pipeline.ruledata.model import RuleObj, RuleRef, RuleValue, compact
from fivee_pipeline.ruledata.spells import spell_grants, without_spellbook_cantrips
lazy from fivee_pipeline.model import Ref

if TYPE_CHECKING:
    from collections.abc import Callable, Sequence

SLOT_LEVELS: Final = 9
ASI_FEATURE: Final = "ability score improvement"
MULTICLASS_MINIMUM: Final = 13
"""2024 rule: a score of at least 13 in the primary ability (the class body states it too)."""
SPELLBOOK_PROGRESSION: Final = "spellsKnownProgressionFixed"
"""Upstream key of the spells a class adds to its spellbook at each level."""
_PREPARED_FORMULA: Final = re.compile(
    r"^<\$level\$>\s*(?:/\s*(?P<divisor>\d+))?\s*\+\s*<\$(?P<ability>[a-z]{3})_mod\$>$"
)
_SPELL_COLUMN: Final = re.compile(r"\{@filter [^}]*\|spells\|", re.IGNORECASE)
_FILTER_LEVEL: Final = re.compile(r"\blevel=(\d)\b")
_PREPARED_CHANGE: Final = {"restLong": "longRest", "level": "levelUp"}
_SPELL_PROGRESSIONS: Final = (
    ("cantripProgression", "cantrips"),
    ("spellsKnownProgression", "known"),
    ("preparedSpellsProgression", "prepared"),
)


@dataclass(frozen=True, slots=True)
class FeatureItem:
    """One element of a class's `classFeatures` or a subclass's `subclassFeatures`."""

    ref: Ref
    name: str
    level: int
    gains_subclass: bool


def feature_items(items: Json, tag: str) -> list[FeatureItem]:
    """Parse `classFeatures` (tag `classFeature`) or `subclassFeatures` (`subclassFeature`)."""
    level_index = 3 if tag == "classFeature" else 5
    out: list[FeatureItem] = []
    for item in list_of(items):
        obj = obj_or_none(item) or {}
        uid = item if isinstance(item, str) else get_text(obj, tag)
        args = [a.strip() for a in uid.split("|")]
        target = link_target(tag, args)
        if target is None or len(args) <= level_index or not args[level_index].isdigit():
            continue
        gains = obj.get("gainSubclassFeature") is True
        out.append(FeatureItem(target.ref, args[0], int(args[level_index]), gains))
    return out


type FeatureLookup = Callable[[Ref], JsonObj | None]
"""The upstream record of a class or subclass feature, None when it is unknown."""


def _features(items: Sequence[FeatureItem], lookup: FeatureLookup) -> list[RuleValue]:
    out: list[RuleValue] = []
    for item in items:
        feature: RuleObj = {"level": item.level, "id": RuleRef((item.ref,))}
        if (lookup(item.ref) or {}).get("isClassFeatureVariant") is True:
            feature["optional"] = True
        out.append(feature)
    return out


# --- progression tables -----------------------------------------------------------------------


def _cell(value: Json) -> tuple[str, RuleValue]:  # noqa: PLR0911 - one return per cell shape
    """A table cell as `(kind, value)`; kind is `number`, `dice`, `bonus`, `speed` or `text`."""
    match value:
        case bool():
            return "text", str(value).lower()
        case int():
            return "number", value
        case {"type": "dice", "toRoll": list() as rolls}:
            terms = [
                f"{get_int(r, 'number') or 1}d{get_int(r, 'faces') or 0}" for r in objects(rolls)
            ]
            return "dice", "+".join(terms)
        case {"type": "bonus", "value": int() as bonus}:
            return "bonus", bonus
        case {"type": "bonusSpeed", "value": int() as bonus}:
            return "speed", bonus
        case str():
            text = plain(value)
            if text in {"\u2014", "-", "\u2013", ""}:
                return "number", 0
            if text.isdigit():
                return "number", int(text)
            if (dice := normalize_sum(text)) is not None and "d" in dice:
                return "dice", dice
            return "text", text
        case _:
            return "text", plain(str(value))


def _rows(group: JsonObj) -> list[list[Json]]:
    rows = list_of(group.get("rowsSpellProgression")) or list_of(group.get("rows"))
    return [list(list_of(row)) for row in rows]


def _padded(values: list[RuleValue], fill: RuleValue) -> list[RuleValue]:
    out = values[:MAX_LEVEL]
    out.extend([out[-1] if out else fill] * (MAX_LEVEL - len(out)))
    return out


def _slot_rows(group: JsonObj) -> list[RuleValue]:
    out: list[RuleValue] = []
    for row in _rows(group):
        slots: list[RuleValue] = [v if isinstance(v, int) else 0 for v in row[:SLOT_LEVELS]]
        slots.extend([0] * (SLOT_LEVELS - len(slots)))
        out.append(slots)
    return _padded(out, [0] * SLOT_LEVELS)


def _label(label: Json) -> str:
    return inl_text(parse_inline(label)[0]).strip() if isinstance(label, str) else ""


def _slot_level(value: Json) -> int:
    if isinstance(value, int):
        return value
    if isinstance(value, str) and (match := _FILTER_LEVEL.search(value)):
        return int(match[1])
    text = plain(value) if isinstance(value, str) else ""
    digits = "".join(c for c in text if c.isdigit())
    return int(digits) if digits else 0


@dataclass(frozen=True, slots=True)
class Tables:
    """What a class or subclass table yields."""

    slots: list[RuleValue] | None
    pact_slots: list[RuleValue] | None
    columns: list[RuleValue]


def read_tables(groups: Sequence[JsonObj], *, has_spell_progressions: bool) -> Tables:
    """Spell slots, pact slots and the other columns of `classTableGroups`.

    Columns that count spells (labels filtering spells) are dropped when the record carries
    the dedicated progressions, which hold the same numbers.
    """
    slots: list[RuleValue] | None = None
    pact: list[RuleValue] | None = None
    columns: list[RuleValue] = []
    for group in groups:
        labels = list_of(group.get("colLabels"))
        plain_labels = [_label(label) for label in labels]
        if "rowsSpellProgression" in group or "Spell Slots" in get_text(group, "title"):
            slots = _slot_rows(group)
            continue
        rows = _rows(group)
        skip: set[int] = set()
        if "Spell Slots" in plain_labels and "Slot Level" in plain_labels:
            count_at, level_at = plain_labels.index("Spell Slots"), plain_labels.index("Slot Level")
            pact_rows: list[RuleValue] = []
            for row in rows:
                count = row[count_at] if count_at < len(row) else 0
                pact_rows.append(
                    {
                        "count": count if isinstance(count, int) else 0,
                        "level": _slot_level(row[level_at] if level_at < len(row) else 0),
                    }
                )
            pact = _padded(pact_rows, {"count": 0, "level": 0})
            skip = {count_at, level_at}
        for index, label in enumerate(labels):
            spell_column = isinstance(label, str) and _SPELL_COLUMN.search(label) is not None
            if index in skip or (spell_column and has_spell_progressions):
                continue
            kinds: list[str] = []
            values: list[RuleValue] = []
            for row in rows:
                kind, value = _cell(row[index] if index < len(row) else 0)
                kinds.append(kind)
                values.append(value)
            column_kind = next(
                (k for k in ("dice", "bonus", "speed") if k in kinds),
                "number",
            )
            columns.append(
                {"label": plain_labels[index], "kind": column_kind, "values": _padded(values, 0)}
            )
    return Tables(slots, pact, columns)


def _prepared_formula(value: Json, scope: Scope) -> RuleObj | None:
    if not isinstance(value, str):
        return None
    match = _PREPARED_FORMULA.match(value.strip())
    if match is None or match["ability"] not in ABILITIES:
        scope.notes.unparsed(f"preparedSpells {value!r}")
        return None
    return {"ability": match["ability"], "levelDivisor": int(match["divisor"] or 1)}


def _fixed_by_level(value: Json, scope: Scope) -> list[RuleValue]:
    out: list[RuleValue] = []
    for level, by_spell_level in (obj_or_none(value) or {}).items():
        for spell_level, count in (obj_or_none(by_spell_level) or {}).items():
            if level.isdigit() and spell_level.isdigit() and isinstance(count, int):
                out.append({"level": int(level), "spellLevel": int(spell_level), "count": count})
            else:
                scope.notes.unparsed(f"spellsKnownProgressionFixedByLevel {value!r}")
    return out


def spellcasting(record: JsonObj, tables: Tables, scope: Scope) -> RuleObj:
    """The `spellcasting` block of a class or subclass (§11.4)."""
    out: dict[str, RuleValue | None] = {
        "progression": get_str(record, "casterProgression"),
        "ability": get_str(record, "spellcastingAbility"),
    }
    for prop, key in _SPELL_PROGRESSIONS:
        if prop in record:
            out[key] = per_level(record[prop], scope.notes, prop)
    out["preparedFormula"] = _prepared_formula(record.get("preparedSpells"), scope)
    change = get_str(record, "preparedSpellsChange")
    if change is not None and change not in _PREPARED_CHANGE:
        scope.notes.unparsed(f"preparedSpellsChange {change!r}")
    out["preparedChange"] = _PREPARED_CHANGE.get(change or "")
    if SPELLBOOK_PROGRESSION in record:
        out["spellbook"] = per_level(
            record[SPELLBOOK_PROGRESSION], scope.notes, SPELLBOOK_PROGRESSION
        )
        if record.get("spellsKnownProgressionFixedAllowLowerLevel") is True:
            out["spellbookAnyLevel"] = True
    out["fixedSpells"] = _fixed_by_level(record.get("spellsKnownProgressionFixedByLevel"), scope)
    out["slots"] = tables.slots
    out["pactSlots"] = tables.pact_slots
    return compact(out)


# --- option slots -----------------------------------------------------------------------------


def option_slots(
    value: Json, pool_kind: str, scope: Scope, *, per_class_level: bool
) -> list[RuleValue]:
    """`optionalfeatureProgression` (pool `optfeature`) or `featProgression` (pool `feat`).

    Classes and subclasses get `known`, the total per class level; feats and optional features
    (progression `{"*": n}`) get a flat `count`.
    """
    facet = "featureType" if pool_kind == "optfeature" else "category"
    source_key = "featureType" if pool_kind == "optfeature" else "category"
    out: list[RuleValue] = []
    for item in objects(value):
        name = get_text(item, "name")
        filters: list[RuleValue] = [*strings_of(item.get(source_key))]
        slot: RuleObj = {"name": name, "pool": pool(pool_kind, **{facet: filters})}
        progression = item.get("progression")
        flat = obj_or_none(progression)
        if flat is not None and set(flat) == {"*"} and isinstance(flat["*"], int):
            slot["count"] = flat["*"]
        elif per_class_level and (known := per_level(progression, scope.notes, name)) is not None:
            slot["known"] = known
        else:
            scope.notes.unparsed(f"{name}: progression {progression!r}")
            continue
        required: list[RuleValue] = []
        for level, uids in (obj_or_none(item.get("required")) or {}).items():
            if level.isdigit():
                required.extend(
                    {"level": int(level), "id": scope.ref(pool_kind, uid)}
                    for uid in strings_of(uids)
                )
        if required:
            slot["required"] = required
        out.append(slot)
    return out


# --- class ------------------------------------------------------------------------------------


def _requirements(requirements: JsonObj, scope: Scope) -> list[dict[str, int]]:
    """Multiclass ability minimums as alternatives (any one object must hold entirely)."""
    base: dict[str, int] = {}
    alternatives: list[dict[str, int]] = [{}]
    for key, value in requirements.items():
        if key in ABILITIES and isinstance(value, int):
            base[key] = value
        elif key == "or":
            options = [
                {k: v for k, v in group.items() if isinstance(v, int)} for group in objects(value)
            ]
            alternatives = [
                {**alt, ability: score}
                for alt in alternatives
                for group in options
                for ability, score in group.items()
            ]
        elif key != "entries":
            scope.notes.unparsed(f"multiclassing requirement {key}={value!r}")
    return [{**base, **alt} for alt in alternatives if base or alt]


def primary_ability(value: Json) -> list[list[str]]:
    """`[{"str": true}, {"dex": true}]` → `[["str"], ["dex"]]` (any one group, all of it)."""
    return [
        [ability for ability, flag in group.items() if flag is True and ability in ABILITIES]
        for group in objects(value)
    ]


def _multiclass(record: JsonObj, scope: Scope) -> RuleObj:
    mc = obj_or_none(record.get("multiclassing"))
    if mc is None:
        return {}
    requirements = obj_or_none(mc.get("requirements"))
    groups = (
        _requirements(requirements, scope)
        if requirements is not None
        else [
            dict.fromkeys(group, MULTICLASS_MINIMUM)
            for group in primary_ability(record.get("primaryAbility"))
            if group
        ]
    )
    minimums: list[RuleValue] = [{**group} for group in groups]
    special = get_str(mc, "requirementsSpecial")
    gained = obj_or_none(mc.get("proficienciesGained")) or {}
    return compact(
        {
            "requirements": minimums,
            "requirementsText": plain(special) if special is not None else None,
            "proficiencies": class_proficiencies(gained, scope),
        }
    )


def _levels(items: Sequence[FeatureItem], keep: Callable[[FeatureItem], bool]) -> list[RuleValue]:
    return [*sorted({i.level for i in items if keep(i)})]


def class_rules(record: JsonObj, scope: Scope, lookup: FeatureLookup) -> RuleObj:
    """Rules of a class entry (§11.4)."""
    items = feature_items(record.get("classFeatures"), "classFeature")
    hd = obj_or_none(record.get("hd")) or {}
    has_spell_progressions = any(prop in record for prop, _ in _SPELL_PROGRESSIONS)
    tables = read_tables(
        objects(record.get("classTableGroups")), has_spell_progressions=has_spell_progressions
    )
    primary: list[RuleValue] = [[*group] for group in primary_ability(record.get("primaryAbility"))]
    saves: list[RuleValue] = [a for a in strings_of(record.get("proficiency")) if a in ABILITIES]
    masteries = record.get("itemMasteriesProgression")
    texts = with_nested((item.ref for item in items), lookup)
    return compact(
        {
            "hitDie": get_int(hd, "faces"),
            "saves": saves,
            "primaryAbility": primary,
            "proficiencies": class_proficiencies(
                obj_or_none(record.get("startingProficiencies")) or {}, scope
            ),
            "equipment": class_equipment(record.get("startingEquipment"), scope),
            "multiclass": _multiclass(record, scope),
            "features": _features(items, lookup),
            "subclassLevels": _levels(items, lambda i: i.gains_subclass),
            "asiLevels": _levels(items, lambda i: i.name.lower() == ASI_FEATURE),
            "spellcasting": spellcasting(record, tables, scope),
            "columns": tables.columns,
            "optionalFeatures": option_slots(
                record.get("optionalfeatureProgression"), "optfeature", scope, per_class_level=True
            ),
            "featSlots": option_slots(
                record.get("featProgression"), "feat", scope, per_class_level=True
            ),
            "weaponMasteries": per_level(masteries, scope.notes, "itemMasteriesProgression")
            if masteries is not None
            else None,
            "magicItemPlans": magic_item_plans(texts, tables.columns, scope),
            "wildShape": wild_shape(texts, scope),
            "spells": spell_grants(record.get("additionalSpells"), scope),
        }
    )


def subclass_rules(
    record: JsonObj, scope: Scope, lookup: FeatureLookup, parent: JsonObj | None
) -> RuleObj:
    """Rules of a subclass entry of the class `parent` (§11.4)."""
    items = feature_items(record.get("subclassFeatures"), "subclassFeature")
    has_spell_progressions = any(prop in record for prop, _ in _SPELL_PROGRESSIONS)
    tables = read_tables(
        objects(record.get("subclassTableGroups")), has_spell_progressions=has_spell_progressions
    )
    spells = spell_grants(record.get("additionalSpells"), scope)
    if SPELLBOOK_PROGRESSION in (parent or {}):
        spells = without_spellbook_cantrips(spells)
    return compact(
        {
            "features": _features(items, lookup),
            "spellcasting": spellcasting(record, tables, scope),
            "columns": tables.columns,
            "optionalFeatures": option_slots(
                record.get("optionalfeatureProgression"), "optfeature", scope, per_class_level=True
            ),
            "featSlots": option_slots(
                record.get("featProgression"), "feat", scope, per_class_level=True
            ),
            "wildShape": wild_shape(with_nested((i.ref for i in items), lookup), scope),
            "spells": spells,
        }
    )
