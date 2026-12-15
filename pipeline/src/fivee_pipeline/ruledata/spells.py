"""Spell grants: upstream `additionalSpells` flattened into one list per alternative (§11.3)."""

import re
from typing import Final

from fivee_pipeline.jsonutil import Json, JsonObj, obj_or_none, objects
from fivee_pipeline.ruledata.common import (
    ABILITIES,
    Scope,
    choice,
    positive_int,
    spell_pool,
    strings_of,
)
from fivee_pipeline.ruledata.model import RuleObj, RuleValue, compact

GRANT_TYPES: Final = ("innate", "known", "prepared", "expanded")
FREQUENCIES: Final = ("daily", "rest", "will", "ritual", "resource", "limited", "charges")
"""Upstream use frequencies kept as `uses.per`."""
_COUNT_KEY: Final = re.compile(r"^(\d+|pb|str|dex|con|int|wis|cha)(e?)$")
"""`1`, `1e` (each), `pb` (proficiency bonus times), `int` (Intelligence modifier times)…"""
_SPELL_LEVEL_KEY: Final = re.compile(r"^s(\d)$")
_CAST_LEVEL: Final = re.compile(r"#(\d)$")


def _ability(value: Json, scope: Scope) -> RuleObj | None:
    match value:
        case str() if value in ABILITIES:
            return {"fixed": value}
        case "inherit":
            return {"inherit": True}
        case {"choose": list() as options}:
            abilities: list[RuleValue] = [
                a for a in options if isinstance(a, str) and a in ABILITIES
            ]
            return {"choose": abilities}
        case None:
            return None
        case _:
            scope.notes.unparsed(f"additionalSpells ability {value!r}")
            return None


def _spell_items(value: Json, base: RuleObj, scope: Scope) -> list[RuleValue]:
    """One grant per element of an upstream spell list."""
    out: list[RuleValue] = []
    for item in value if isinstance(value, list) else []:
        obj = obj_or_none(item) or {}
        if isinstance(item, str):
            grant: RuleObj = {**base, "spell": scope.ref("spell", item)}
            if match := _CAST_LEVEL.search(item):
                grant["castLevel"] = int(match[1])
            out.append(grant)
        elif isinstance(expression := obj.get("choose"), str):
            if (found := spell_pool(expression, scope.notes)) is not None:
                count = positive_int(obj.get("count"))
                out.append({**base, "choose": choice(count, pools=[found])})
        elif (listed := obj_or_none(obj.get("choose"))) is not None:
            options: list[RuleValue] = [
                scope.ref("spell", name) for name in strings_of(listed.get("from"))
            ]
            count = positive_int(listed.get("count"))
            out.append({**base, "choose": choice(count, options)})
        elif isinstance(expression := obj.get("all"), str):
            if (found := spell_pool(expression, scope.notes)) is not None:
                out.append({**base, "all": found})
        else:
            scope.notes.unparsed(f"additionalSpells item {item!r}")
    return out


def _by_frequency(value: JsonObj, base: RuleObj, scope: Scope) -> list[RuleValue]:
    """`{"daily": {"1e": [...]}, "will": [...], "_": [...]}` → grants with `uses`."""
    out: list[RuleValue] = []
    for frequency, spells in value.items():
        if frequency == "_":
            out.extend(_spell_items(spells, base, scope))
        elif frequency not in FREQUENCIES:
            scope.notes.unparsed(f"additionalSpells frequency {frequency!r}")
        elif isinstance(spells, list):
            out.extend(_spell_items(spells, {**base, "uses": {"per": frequency}}, scope))
        else:
            for count_key, listed in (obj_or_none(spells) or {}).items():
                match = _COUNT_KEY.match(count_key)
                if match is None:
                    scope.notes.unparsed(f"additionalSpells count {count_key!r}")
                    continue
                count = match[1]
                uses: RuleObj = {"per": frequency}
                if count.isdigit():
                    uses["count"] = int(count)
                else:
                    uses["countFrom"] = count
                if match[2]:
                    uses["each"] = True
                out.extend(_spell_items(listed, {**base, "uses": uses}, scope))
    return out


def _level_part(key: str, scope: Scope) -> RuleObj | None:
    if key == "_":
        return {}
    if key.isdigit():
        return {"level": int(key)}
    if match := _SPELL_LEVEL_KEY.match(key):
        return {"spellLevel": int(match[1])}
    scope.notes.unparsed(f"additionalSpells level {key!r}")
    return None


def spell_set(group: JsonObj, scope: Scope) -> RuleObj | None:
    """One alternative of `additionalSpells`."""
    grants: list[RuleValue] = []
    for grant_type in GRANT_TYPES:
        for level_key, value in (obj_or_none(group.get(grant_type)) or {}).items():
            level = _level_part(level_key, scope)
            if level is None:
                continue
            base: RuleObj = {"type": grant_type, **level}
            if isinstance(value, list):
                grants.extend(_spell_items(value, base, scope))
            elif (by_frequency := obj_or_none(value)) is not None:
                grants.extend(_by_frequency(by_frequency, base, scope))
    for key in group:
        if key not in {*GRANT_TYPES, "name", "ability", "resourceName"}:
            scope.notes.unparsed(f"additionalSpells key {key!r}")
    name = group.get("name")
    resource = group.get("resourceName")
    built = compact(
        {
            "name": name if isinstance(name, str) else None,
            "ability": _ability(group.get("ability"), scope),
            "resource": resource if isinstance(resource, str) else None,
            "grants": grants,
        }
    )
    return built if "grants" in built else None


def spell_grants(value: Json, scope: Scope) -> list[RuleValue]:
    """Alternative spell grant sets of a record's `additionalSpells`."""
    return [s for group in objects(value) if (s := spell_set(group, scope)) is not None]


def without_spellbook_cantrips(grants: list[RuleValue]) -> list[RuleValue]:
    """The grants of a subclass whose class keeps a spellbook, where no cantrip can be written.

    Upstream filters the spells a wizard adds for free as "level 0 to n" ("no higher than level
    2"): level 0 leaves the pools of `known` choices that also have higher levels.
    """
    return [_spellbook_levels(alternative) for alternative in grants]


def _spellbook_levels(value: RuleValue) -> RuleValue:
    if isinstance(value, list):
        return [_spellbook_levels(item) for item in value]
    if not isinstance(value, dict) or value.get("type", "known") != "known":
        return value
    levels = value.get("level")
    if value.get("pool") == "spell" and isinstance(levels, list) and levels[:1] == [0]:
        return {**value, "level": levels[1:] or levels}
    return {key: _spellbook_levels(item) for key, item in value.items()}
