"""Proficiency, ability, defence and feat grants (data-format §11.3).

Upstream writes each of these as a list of alternative sets (the player gets exactly one);
inside a set, keys add up. Every set becomes `{"fixed": [...], "all": [Pool], "choices":
[Choice]}` (§11.2) with the values of its category.
"""

import re
from collections.abc import Callable
from typing import Final

from fivee_pipeline.jsonutil import Json, JsonObj, get_int, list_of, obj_or_none, objects
from fivee_pipeline.ruledata.common import (
    ABILITIES,
    MUNDANE,
    SKILLS,
    TOOL_POOL_TYPES,
    VEHICLE_TOOLS,
    Scope,
    choice,
    plain,
    pool,
    positive_int,
    strings_of,
    weapon_pool,
)
from fivee_pipeline.ruledata.model import RuleObj, RuleValue, compact

type SetParser = Callable[[JsonObj, Scope, str], RuleObj | None]

WEAPON_KEYWORDS: Final = ("simple", "martial", "firearms", "improvised")
ARMOR_KEYWORDS: Final = ("light", "medium", "heavy", "shield")
_ITEM_TAG: Final = re.compile(r"^\{@item ([^}|]+)(?:\|([^}|]*))?[^}]*\}$", re.IGNORECASE)
_LANGUAGE_POOLS: Final = {
    "any": (),
    "anyStandard": ("standard",),
    "anyExotic": ("exotic",),
    "anyRare": ("rare",),
}


class _SetBuilder:
    """Accumulates one alternative set."""

    def __init__(self) -> None:
        self.fixed: list[RuleValue] = []
        self.all: list[RuleValue] = []
        self.choices: list[RuleValue] = []

    def build(self) -> RuleObj:
        return compact({"fixed": self.fixed, "all": self.all, "choices": self.choices})


def _count(value: Json) -> int | None:
    """The count of an `"anyX": n` key (`true` counts as 1)."""
    if value is True:
        return 1
    if isinstance(value, int) and not isinstance(value, bool) and value > 0:
        return value
    return None


def _skill_value(name: str, scope: Scope, what: str) -> str | None:
    key = name.lower()
    if key in SKILLS:
        return key
    scope.notes.unparsed(f"{what}: unknown skill {name!r}")
    return None


def _skill_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        match key:
            case "choose":
                options = obj_or_none(value) or {}
                values = [
                    s
                    for o in strings_of(options.get("from"))
                    if (s := _skill_value(o, scope, what)) is not None
                ]
                if values:
                    out.choices.append(choice(positive_int(options.get("count")), list(values)))
            case "any" if (n := _count(value)) is not None:
                out.choices.append(choice(n, pools=[pool("skill")]))
            case _ if value is True and (skill := _skill_value(key, scope, what)) is not None:
                out.fixed.append(skill)
            case _:
                scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


def _tool_value(name: str, scope: Scope) -> RuleValue:
    key = name.lower()
    return key if key in VEHICLE_TOOLS else scope.ref("item", key)


def _tool_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        if key in TOOL_POOL_TYPES and (n := _count(value)) is not None:
            types: list[RuleValue] = [*TOOL_POOL_TYPES[key]]
            out.choices.append(choice(n, pools=[_tool_pool(types)]))
        elif key == "choose":
            options = obj_or_none(value) or {}
            values: list[RuleValue] = []
            pools: list[RuleValue] = []
            for option in strings_of(options.get("from")):
                if option in TOOL_POOL_TYPES:
                    pools.append(_tool_pool([*TOOL_POOL_TYPES[option]]))
                else:
                    values.append(_tool_value(option, scope))
            out.choices.append(choice(positive_int(options.get("count")), values, pools))
        elif value is True:
            out.fixed.append(_tool_value(key, scope))
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


def _tool_pool(types: list[RuleValue]) -> RuleObj:
    return pool("item", type=types, **MUNDANE)


def _language_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        if key in _LANGUAGE_POOLS and (n := _count(value)) is not None:
            types: list[RuleValue] = [*_LANGUAGE_POOLS[key]]
            out.choices.append(choice(n, pools=[pool("language", type=types)]))
        elif key == "other" and value is True:
            out.choices.append(choice(1, pools=[pool("language")]))
        elif key == "choose":
            options = obj_or_none(value) or {}
            names = strings_of(options.get("from"))
            values: list[RuleValue] = [scope.ref("language", o) for o in names if o != "other"]
            # "other" offers any other language besides the listed ones.
            pools: list[RuleValue] = [pool("language")] if "other" in names else []
            out.choices.append(choice(positive_int(options.get("count")), values, pools))
        elif value is True:
            out.fixed.append(scope.ref("language", key))
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


def _weapon_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        options = obj_or_none(value) or {}
        if key in WEAPON_KEYWORDS and value is True:
            out.fixed.append(key)
        elif key in {"choose", "all"} and isinstance(found := options.get("fromFilter"), str):
            filtered = weapon_pool(found, scope.notes)
            if filtered is None:
                continue
            if key == "all":
                out.all.append(filtered)
            else:
                out.choices.append(choice(positive_int(options.get("count")), pools=[filtered]))
        elif "|" in key and value is True:
            out.fixed.append(scope.ref("item", key))
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


def _armor_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        if key in ARMOR_KEYWORDS and value is True:
            out.fixed.append(key)
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


def _save_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        if key == "choose":
            options = obj_or_none(value) or {}
            values: list[RuleValue] = [a for a in strings_of(options.get("from")) if a in ABILITIES]
            out.choices.append(choice(positive_int(options.get("count")), values))
        elif key in ABILITIES and value is True:
            out.fixed.append(key)
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


def _expertise_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        if key == "anyProficientSkill" and (n := _count(value)) is not None:
            out.choices.append(choice(n, pools=[pool("skill", proficient=[True])]))
        elif value is True and (skill := _skill_value(key, scope, what)) is not None:
            out.fixed.append(skill)
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


_MIXED_POOLS: Final[dict[str, Callable[[], RuleObj]]] = {
    "anySkill": lambda: pool("skill"),
    "anyTool": lambda: _tool_pool([*TOOL_POOL_TYPES["anyTool"]]),
    "anyLanguage": lambda: pool("language"),
}


def _mixed_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        if key in _MIXED_POOLS and (n := _count(value)) is not None:
            out.choices.append(choice(n, pools=[_MIXED_POOLS[key]()]))
        elif key == "choose":
            for options in objects(value):
                names = strings_of(options.get("from"))
                if not all(name in _MIXED_POOLS for name in names):
                    scope.notes.unparsed(f"{what}: choose {options!r}")
                    continue
                pools: list[RuleValue] = [_MIXED_POOLS[name]() for name in names]
                out.choices.append(choice(positive_int(options.get("count")), pools=pools))
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


def _feat_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    out = _SetBuilder()
    for key, value in group.items():
        if key == "any" and (n := _count(value)) is not None:
            out.choices.append(choice(n, pools=[pool("feat")]))
        elif key == "anyFromCategory" and (options := obj_or_none(value)) is not None:
            categories: list[RuleValue] = [*strings_of(options.get("category"))]
            out.choices.append(
                choice(
                    positive_int(options.get("count")), pools=[pool("feat", category=categories)]
                )
            )
        elif "|" in key and value is True:
            out.fixed.append(scope.ref("feat", key))
        else:
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return out.build()


GRANT_KEYS: Final[tuple[tuple[str, str, SetParser], ...]] = (
    ("skillProficiencies", "skills", _skill_set),
    ("toolProficiencies", "tools", _tool_set),
    ("languageProficiencies", "languages", _language_set),
    ("weaponProficiencies", "weapons", _weapon_set),
    ("armorProficiencies", "armor", _armor_set),
    ("savingThrowProficiencies", "saves", _save_set),
    ("expertise", "expertise", _expertise_set),
    ("skillToolLanguageProficiencies", "skillsToolsLanguages", _mixed_set),
    ("feats", "feats", _feat_set),
)
"""Upstream prop → rules key → parser of one alternative set."""


def alternatives(value: Json, parse: SetParser, scope: Scope, what: str) -> list[RuleValue]:
    """The non-empty alternative sets of an upstream grant list."""
    sets = [parse(group, scope, what) for group in objects(value)]
    return [s for s in sets if s is not None and s]


def proficiency_grants(record: JsonObj, scope: Scope) -> RuleObj:
    """Every proficiency, expertise and feat grant of a record, by rules key."""
    out: RuleObj = {}
    for prop, key, parse in GRANT_KEYS:
        if prop in record and (sets := alternatives(record[prop], parse, scope, prop)):
            out[key] = sets
    return out


# --- class proficiency lists (strings) --------------------------------------------------------


def class_proficiencies(profs: JsonObj, scope: Scope) -> RuleObj:
    """Class `startingProficiencies` / `proficienciesGained` (§11.4).

    The structured `armorProficiencies`, `weaponProficiencies` and `toolProficiencies` win;
    without them, the display lists are read when every element is a keyword or an item link.
    """
    out: RuleObj = {}
    if skills := alternatives(profs.get("skills"), _skill_set, scope, "skills"):
        out["skills"] = skills
    for display, structured, key, parse in (
        ("armor", "armorProficiencies", "armor", _armor_set),
        ("weapons", "weaponProficiencies", "weapons", _weapon_set),
        ("tools", "toolProficiencies", "tools", _tool_set),
    ):
        if structured in profs:
            sets = alternatives(profs[structured], parse, scope, structured)
        else:
            sets = _display_list(profs.get(display), key, scope)
        if sets:
            out[key] = sets
    return out


def _display_list(value: Json, key: str, scope: Scope) -> list[RuleValue]:
    """A class display list (`["simple", "{@item dagger|phb|daggers}"]`) as one set."""
    keywords = {"armor": ARMOR_KEYWORDS, "weapons": WEAPON_KEYWORDS}.get(key, ())
    fixed: list[RuleValue] = []
    for item in value if isinstance(value, list) else []:
        # `{"proficiency": "shield", "full": "…"}` names the same keyword as a plain string.
        prof = item.get("proficiency") if isinstance(item, dict) else item
        if not isinstance(prof, str):
            scope.notes.unparsed(f"{key}: {item!r}")
            continue
        if prof.lower() in keywords:
            fixed.append(prof.lower())
        elif (match := _ITEM_TAG.match(prof)) is not None and key != "armor":
            uid = f"{match[1]}|{match[2] or ''}"
            fixed.append(scope.ref("item", uid))
        else:
            scope.notes.unparsed(f"{key}: {plain(prof)!r}")
    return [{"fixed": fixed}] if fixed else []


# --- abilities --------------------------------------------------------------------------------


def _ability_choice(options: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    weighted = obj_or_none(options.get("weighted"))
    source = weighted if weighted is not None else options
    abilities: list[RuleValue] = [a for a in strings_of(source.get("from")) if a in ABILITIES]
    if not abilities:
        scope.notes.unparsed(f"{what}: choose {options!r}")
        return None
    amounts: list[RuleValue] = []
    if weighted is not None:
        amounts.extend(w for w in list_of(weighted.get("weights")) if isinstance(w, int))
    else:
        amount = get_int(options, "amount") or 1
        amounts.extend([amount] * positive_int(options.get("count")))
    return {"from": abilities, "amounts": amounts}


def ability_set(group: JsonObj, scope: Scope, what: str) -> RuleObj | None:
    """One alternative of an upstream `ability` list (§11.3 AbilitySet)."""
    fixed: RuleObj = {}
    choices: list[RuleValue] = []
    maximum: int | None = None
    for key, value in group.items():
        if key in ABILITIES and isinstance(value, int) and not isinstance(value, bool):
            fixed[key] = value
        elif key == "choose" and (options := obj_or_none(value)) is not None:
            if (made := _ability_choice(options, scope, what)) is not None:
                choices.append(made)
        elif key == "max" and isinstance(value, int):
            maximum = value
        elif key != "hidden":
            scope.notes.unparsed(f"{what}: {key}={value!r}")
    return compact({"fixed": fixed, "choices": choices, "max": maximum})


def ability_grants(value: Json, scope: Scope) -> list[RuleValue]:
    """Alternative ability increases (`ability` of races, backgrounds and feats)."""
    return alternatives(value, ability_set, scope, "ability")


# --- defences ---------------------------------------------------------------------------------


def defence_set(value: Json, scope: Scope, what: str) -> list[RuleValue]:
    """`resist` / `immune` / `vulnerable` / `conditionImmune` as a one-alternative list."""
    out = _SetBuilder()
    for item in value if isinstance(value, list) else []:
        if isinstance(item, str):
            out.fixed.append(item.lower())
        elif (options := obj_or_none((obj_or_none(item) or {}).get("choose"))) is not None:
            values: list[RuleValue] = [v.lower() for v in strings_of(options.get("from"))]
            out.choices.append(choice(positive_int(options.get("count")), values))
        else:
            scope.notes.unparsed(f"{what}: {item!r}")
    built = out.build()
    return [built] if built else []


def defence_grants(record: JsonObj, scope: Scope) -> RuleObj:
    """Damage resistances, immunities, vulnerabilities and condition immunities."""
    out: RuleObj = {}
    for key in ("resist", "immune", "vulnerable", "conditionImmune"):
        if sets := defence_set(record.get(key), scope, key):
            out[key] = sets
    return out
