"""Class sidebar wording ported from `Renderer.class` (`js/render.js:7573`) and `js/parser.js`.

Every function returns 5etools markup, parsed into spans by the caller.
"""

from fivee_pipeline.categories.spells import join_conjunct
from fivee_pipeline.inline import ABILITY_FULL
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_text,
    obj_or_none,
    objects,
    strings,
    truthy,
)
lazy from fivee_pipeline.model import Edition

ABILITIES = ("str", "dex", "con", "int", "wis", "cha")
SKILL_COUNT = 18
"""Number of skills; a choice from all of them is rendered as "any"."""


def _title_case(value: str) -> str:
    return " ".join(w[:1].upper() + w[1:] for w in value.split(" "))


def _upper_first(value: str) -> str:
    return value[:1].upper() + value[1:]


def hit_die(hd: JsonObj, style: Edition) -> str:
    """Port of `Renderer.class.getHitDiceEntry`."""
    number, faces = get_int(hd, "number") or 1, get_int(hd, "faces") or 0
    if style == "2014":
        return f"{{@dice {number}d{faces}||Hit die}}"
    return f"{{@dice {number}d{faces}|{'' if number == 1 else number}D{faces}|Hit die}}"


def hit_die_field(hd: JsonObj, class_name: str, style: Edition) -> str:
    """The `hitDie` header field: the die, plus "per <Class> level" in 2024 wording."""
    die = hit_die(hd, style)
    return die if style == "2014" else f"{die} per {class_name} level"


def _average(hd: JsonObj) -> int | float:
    total = (get_int(hd, "number") or 1) * (get_int(hd, "faces") or 0)
    half = total / 2 + 1
    return int(half) if half.is_integer() else half


def hit_points_lines(hd: JsonObj, class_name: str, style: Edition) -> list[tuple[str, str]]:
    """(label, markup) pairs of the hit point rules (`getHitPointsAt…`)."""
    total = (get_int(hd, "number") or 1) * (get_int(hd, "faces") or 0)
    die = hit_die(hd, style)
    if style == "2014":
        return [
            ("Hit Dice:", f"{die} per {class_name.lower()} level"),
            ("Hit Points at 1st Level:", f"{total} + your Constitution modifier"),
            (
                "Hit Points at Higher Levels:",
                f"{die} (or {_average(hd)}) + your Constitution modifier"
                f" per {class_name} level after 1st",
            ),
        ]
    return [
        ("Hit Point Die:", f"{die} per {class_name} level"),
        ("Hit Points at Level 1:", f"{total} + Con. modifier"),
        (
            f"Hit Points per additional {class_name} Level:",
            f"{die} + your Con. modifier, or, {_average(hd)} + your Con. modifier",
        ),
    ]


def primary_ability(value: Json) -> str:
    """Port of `Renderer.class.getHtmlPtPrimaryAbility` (without the label)."""
    groups = [
        join_conjunct([ABILITY_FULL.get(k, k) for k in group if truthy(group, k)], ", ", " and ")
        for group in objects(value)
    ]
    return join_conjunct([g for g in groups if g], ", ", " or ")


def primary_abilities(value: Json) -> tuple[str, ...]:
    """Ability codes named anywhere in `primaryAbility`, in ability order."""
    named = {k for group in objects(value) for k in group if truthy(group, k)}
    return tuple(a for a in ABILITIES if a in named)


def saves(value: Json) -> str:
    """Saving throw proficiencies (`Parser.attAbvToFull`, joined by `, `)."""
    return ", ".join(ABILITY_FULL.get(a, a) for a in strings(value))


def armor(value: Json, style: Edition) -> str:
    """Port of `Renderer.class.getRenderedArmorProfs`."""
    items = list(value) if isinstance(value, list) else []
    kinds = [a for a in items if a in ("light", "medium", "heavy") and isinstance(a, str)]
    others = [a for a in items if a not in kinds]
    if style == "2014":
        pts_armor = [f"{a} armor" for a in kinds]
    else:
        pts_armor = [
            _title_case(a) + (" armor" if i == len(kinds) - 1 else "") for i, a in enumerate(kinds)
        ]
    pts_other: list[str] = []
    for item in others:
        obj = obj_or_none(item)
        if obj is not None:
            if full := get_text(obj, "full"):
                pts_other.append(full)
        elif item == "shield":
            pts_other.append(
                "{@item shield|PHB|shields}" if style == "2014" else "{@item shield|XPHB|Shields}"
            )
        elif isinstance(item, str):
            pts_other.append(item)
    if style == "2014":
        return ", ".join([*pts_armor, *pts_other])
    joined_armor = join_conjunct(pts_armor, ", ", " and ")
    return join_conjunct([p for p in (joined_armor, *pts_other) if p], ", ", " and ")


def weapons(value: Json, style: Edition) -> str:
    """Port of `Renderer.class.getRenderedWeaponProfs`."""
    items = list(value) if isinstance(value, list) else []
    kinds = [w for w in items if w in ("simple", "martial") and isinstance(w, str)]
    pts: list[str] = []
    for i, kind in enumerate(kinds):
        shown = kind if style == "2014" else _title_case(kind)
        suffix = " weapons" if style == "2014" or i == len(kinds) - 1 else ""
        pts.append(f"{shown}{suffix}")
    for item in items:
        if item in kinds:
            continue
        obj = obj_or_none(item)
        if obj is not None:
            if proficiency := get_text(obj, "proficiency"):
                pts.append(proficiency)
        elif isinstance(item, str):
            pts.append(item)
    return ", ".join(pts) if style == "2014" else join_conjunct(pts, ", ", " and ")


def tools(value: Json, style: Edition) -> str:
    """Port of `Renderer.class.getRenderedToolProfs`."""
    pts = strings(value)
    return ", ".join(pts) if style == "2014" else join_conjunct(pts, ", ", " and ")


def _skill_link(uid: str, style: Edition) -> str:
    name, sep, source = uid.partition("|")
    if not sep:
        source = "PHB" if style == "2014" else "XPHB"
    return f"{{@skill {_title_case(name)}|{source}}}"


def _skill_choice(skill: JsonObj, style: Edition, any_count: int | None) -> str:
    keys = sorted((k for k in skill if k not in ("choose", "any")), key=str.lower)
    base = [_skill_link(k, style) for k in keys if truthy(skill, k)]
    choose_part = ""
    choose = obj_or_none(skill.get("choose"))
    if choose is not None or any_count is not None:
        count = any_count or (get_int(choose, "count") if choose is not None else None) or 1
        options = strings(choose.get("from")) if choose is not None else []
        if any_count is not None or len(options) == SKILL_COUNT:
            noun = "skill" if count == 1 else "skills"
            choose_part = (
                f"choose any {'skill' if count == 1 else count}"
                if style == "2014"
                else f"{{@i Choose any {count} {noun}}} (see {{@book chapter 1|XPHB|1|Skill List}})"
            )
        else:
            links = [_skill_link(o, style) for o in options]
            choose_part = (
                f"choose {count} from {join_conjunct(links, ', ', ' and ')}"
                if style == "2014"
                else f"{{@i Choose {count}:}} {join_conjunct(links, ', ', ' or ')}"
            )
    base_part = join_conjunct(base, ", ", " and ")
    if base_part and choose_part:
        return f"{base_part}; and {choose_part}"
    return base_part or choose_part


def skills(value: Json, style: Edition) -> str:
    """Port of `Parser.skillProficienciesToFull` as used by `getRenderedSkillProfs`."""
    choices = (_skill_choice(s, style, get_int(s, "any")) for s in objects(value))
    parts = [p for p in choices if p]
    return f"{_upper_first(' {@i or} '.join(parts))}." if parts else ""


def ability_requirements(requirements: JsonObj) -> str:
    """Ability score part of `_getPtRequirements` (`Strength 13 or Dexterity 13; …`)."""

    def render(obj: JsonObj, joiner: str) -> str:
        return joiner.join(
            f"{ABILITY_FULL[a]} {get_int(obj, a)}" for a in ABILITIES if get_int(obj, a) is not None
        )

    or_part = "; ".join(render(o, " or ") for o in objects(requirements.get("or")))
    base_part = render(requirements, ", ")
    return "; ".join(p for p in (or_part, base_part) if p)
