"""Species header wording ported from `js/render.js` and `js/parser.js`.

Every function returns 5etools markup, parsed into spans by the caller.
"""

from collections.abc import Callable

from fivee_pipeline.categories.spells import join_conjunct
from fivee_pipeline.inline import ABILITY_FULL
from fivee_pipeline.jsonutil import Json, JsonObj, get_int, get_text, obj_or_none, objects, strings
from fivee_pipeline.prerequisites import number_to_text
lazy from fivee_pipeline.model import Edition

ABILITIES = tuple(ABILITY_FULL)
SIZES = {
    "F": "Fine",
    "D": "Diminutive",
    "T": "Tiny",
    "S": "Small",
    "M": "Medium",
    "L": "Large",
    "H": "Huge",
    "G": "Gargantuan",
    "C": "Colossal",
    "V": "Varies",
}
"""`Parser.SIZE_ABV_TO_FULL`; the order is `SortUtil.ascSortSize`."""
SIZE_NAMES = [name.lower() for name in SIZES.values()]
SPEED_MODES = ("walk", "burrow", "climb", "fly", "swim")
_MINUS = chr(0x2212)
_TIMES = chr(0xD7)
_ALL_ABILITIES = len(ABILITIES)


def _bonus(value: int) -> str:
    """`UiUtil.intToBonus(value, {isPretty: true})`."""
    return f"+{value}" if value >= 0 else f"{_MINUS}{abs(value)}"


def _is_int(value: Json) -> bool:
    return isinstance(value, int) and not isinstance(value, bool)


def int_list(value: Json) -> list[int]:
    """The integers of a JSON list (empty for anything else)."""
    return (
        [v for v in value if isinstance(v, int) and not isinstance(v, bool)]
        if isinstance(value, list)
        else []
    )


# --- ability scores -------------------------------------------------------------------------


def _weighted_text(weighted: JsonObj) -> str:
    from_ = strings(weighted.get("from"))
    weights = int_list(weighted.get("weights"))
    is_any = len(from_) == _ALL_ABILITIES
    all_equal = len(set(weights)) == 1
    increases = sorted((w for w in weights if w >= 0), reverse=True)
    reductions = sorted((w for w in weights if w < 0), reverse=True)
    processed = 0

    def bump() -> int:
        nonlocal processed
        processed += 1
        return processed - 1

    def one_each(values: list[int], verb: str) -> list[str]:
        out: list[str] = []
        for value in values:
            choose = "choose " if processed else ""
            if is_any:
                out.append(f"{choose}any {'other ' if bump() else ''}{_bonus(value)}")
            else:
                other = "other " if bump() else ""
                out.append(f"one {other}ability to {verb} by {abs(value)}")
        return out

    many = is_any and all_equal and len(weights) > 1
    if many and weights[0] >= 0:
        raise_parts = [f"{number_to_text(len(weights))} different {_bonus(increases[0])}"]
    else:
        raise_parts = one_each(increases, "increase")
    if many and weights[0] < 0:
        choose = "choose " if processed else ""
        lower_parts = [f"{choose}{number_to_text(len(weights))} different {_bonus(reductions[0])}"]
    else:
        lower_parts = one_each(reductions, "decrease")
    parts = [*raise_parts, *lower_parts]
    if is_any:
        return f"Choose {'; '.join(parts)}"
    names = join_conjunct([ABILITY_FULL[a] for a in from_], ", ", " and ")
    return f"From {names} choose {join_conjunct(parts, ', ', ' and ')}"


def _choose_from_text(choose: JsonObj, fixed: list[str]) -> str:
    from_ = strings(choose.get("from"))
    count = get_int(choose, "count") or 0
    raw_amount = get_int(choose, "amount")
    amount = _bonus(1 if raw_amount is None else raw_amount)
    combined = {*fixed, *from_}
    any_ability = len(from_) == _ALL_ABILITIES
    any_other = len(combined) == _ALL_ABILITIES
    pieces: list[str] = []
    if any_ability:
        pieces.append("any")
    elif any_other:
        pieces.append("any other")
    if count > 1:
        pieces.append(number_to_text(count))
    if any_ability or any_other:
        pieces.append(f"{'unique ' if count > 1 else ''}{amount}")
    else:
        names = join_conjunct([ABILITY_FULL[a] for a in from_], ", ", " or ")
        pieces.append(f"{names} {amount}")
    return f"Choose {' '.join(pieces)}"


def _one_ability_text(ability: JsonObj) -> str:
    values = {a: v for a in ABILITIES if (v := get_int(ability, a)) is not None}
    ordered = sorted(ABILITIES, key=lambda a: -values.get(a, 0))
    texts = [f"{ABILITY_FULL[a]} {_bonus(values[a])}" for a in ordered if a in values]
    fixed = [a for a in ordered if a in values]
    choose = obj_or_none(ability.get("choose")) or {}
    weighted = obj_or_none(choose.get("weighted"))
    if weighted is not None:
        texts.append(_weighted_text(weighted))
    if "from" in choose:
        texts.append(_choose_from_text(choose, fixed))
    return "; ".join(texts)


def ability_text(abilities: Json) -> str:
    """Port of `Renderer.getAbilityData(...).asText`: `Dexterity +2; Wisdom +1`."""
    options = [_one_ability_text(o) for o in objects(abilities)]
    if len(options) <= 1:
        return options[0] if options else ""
    letters = "abcdefghijklmnopqrstuvwxyz"
    return f"Choose one of: {' '.join(f'({letters[i]}) {o}' for i, o in enumerate(options))}"


# --- size, creature type, speed -------------------------------------------------------------


def size_text(sizes: Json) -> str:
    """Port of `Renderer.utils.getRenderedSize`: `Small or Medium`."""
    codes = [s for s in strings(sizes) if s in SIZES]
    codes.sort(key=lambda s: list(SIZES).index(s))
    return join_conjunct([SIZES[c] for c in codes], ", ", " or ")


def creature_types_text(types: Json) -> str:
    """Port of `Parser.raceCreatureTypesToFull`."""
    items = list(types) if isinstance(types, list) else []
    has_choice = any(isinstance(t, dict) and "choose" in t for t in items)
    parts: list[str] = []
    for item in items:
        choose = obj_or_none(item.get("choose")) if isinstance(item, dict) else None
        if isinstance(item, dict) and "choose" in item:
            options = sorted(strings(item["choose"]), key=str.lower)
            parts.append(join_conjunct([o[:1].upper() + o[1:] for o in options], ", ", " or "))
        elif isinstance(item, str):
            parts.append(item[:1].upper() + item[1:])
        elif choose is not None:
            continue
    return join_conjunct(parts, "; " if has_choice else ", ", " and ")


def creature_type_list(types: Json) -> tuple[str, ...]:
    """Lowercase creature types, with every option of a `choose` expanded."""
    out: list[str] = []
    for item in types if isinstance(types, list) else []:
        if isinstance(item, str):
            out.append(item.lower())
        elif isinstance(item, dict):
            out.extend(c.lower() for c in strings(item.get("choose")))
    return tuple(dict.fromkeys(out))


def _speed_name(mode: str, style: Edition) -> str:
    if mode == "walk":
        return ""
    return f"{mode} " if style == "2014" else f"{mode.title()} "


def _speed_part(mode: str, speed: Json, unit: str, style: Edition) -> str:
    name = _speed_name(mode, style)
    if speed is True and mode != "walk":
        value = "equal to your walking speed"
    else:
        obj = obj_or_none(speed)
        number = (get_int(obj, "number") if obj is not None else None) or (
            0 if speed is True else speed
        )
        value = str(number)
    unit_text = "" if speed is True else f" {unit}"
    obj = obj_or_none(speed)
    condition = get_text(obj, "condition") if obj is not None else ""
    return f"{name}{value}{unit_text}{f' {condition}' if condition else ''}"


def speed_text(speed: Json, style: Edition) -> str:
    """Port of `Parser.getSpeedString(race, {isLongForm: true})`."""
    unit = "feet"
    obj = obj_or_none(speed)
    if obj is None:
        return f"{speed} {unit}" if speed != "Varies" else str(speed)
    hidden = strings(obj.get("hidden"))
    parts: list[str] = []
    joiner = ", "
    alternate = obj_or_none(obj.get("alternate")) or {}
    for mode in (m for m in SPEED_MODES if m not in hidden):
        value = obj.get(mode)
        if (value is not None and value is not False and value != 0) or mode == "walk":
            parts.append(_speed_part(mode, value or 0, unit, style))
        parts.extend(_speed_part(mode, alt, unit, style) for alt in _alternates(alternate, mode))
    choose = obj_or_none(obj.get("choose"))
    if choose is not None and "choose" not in hidden:
        joiner = "; "
        names = [_speed_name(m, style).strip() for m in sorted(strings(choose.get("from")))]
        note = get_text(choose, "note")
        parts.append(
            f"{join_conjunct(names, ', ', ' or ')} {choose.get('amount')} {unit}"
            f"{f' {note}' if note else ''}"
        )
    note = get_text(obj, "note")
    return joiner.join(parts) + (f" {note}" if note else "")


def _alternates(alternate: JsonObj, mode: str) -> list[Json]:
    value = alternate.get(mode)
    return list(value) if isinstance(value, list) else []


def walk_speed(speed: Json) -> int | None:
    """The walking speed in feet, if there is a numeric one."""
    if _is_int(speed):
        return int(speed) if isinstance(speed, int) else None
    obj = obj_or_none(speed)
    if obj is None:
        return None
    walk = obj.get("walk")
    if _is_int(walk):
        return int(walk) if isinstance(walk, int) else None
    return get_int(obj_or_none(walk) or {}, "number")


# --- height and weight ----------------------------------------------------------------------


def _round_text(value: float) -> str:
    rounded = round(value, 3)
    return str(int(rounded)) if rounded == int(rounded) else str(rounded)


def height_text(inches: float) -> str:
    """Port of `Renderer.race.getRenderedHeight`: `4'8"`."""
    feet = int(inches // 12)
    rest = inches % 12
    feet_part = f"{feet}'" if feet else ""
    inch_part = f'{_round_text(rest)}"' if rest else ""
    return feet_part + inch_part


def height_weight_entries(height_weight: JsonObj) -> list[Json]:
    """Port of `Renderer.race.getHeightAndWeightEntries` (static form, without the roller)."""
    base_height = height_weight.get("baseHeight")
    base_weight = height_weight.get("baseWeight")
    weight_mod = height_weight.get("weightMod") or "1"
    row: list[Json] = [
        height_text(base_height) if isinstance(base_height, int | float) else "",
        f"{_round_text(base_weight) if isinstance(base_weight, int | float) else ''} lb.",
        f"+{height_weight.get('heightMod')}",
        f"{_TIMES} {weight_mod} lb.",
    ]
    intro = (
        "You may roll for your character's height and weight on the Random Height and Weight"
        " table. The roll in the Height Modifier column adds a number (in inches) to the"
        " character's base height. To get a weight, multiply the number you rolled for height by"
        " the roll in the Weight Modifier column and add the result (in pounds) to the base"
        " weight."
    )
    return [
        intro,
        {
            "type": "table",
            "caption": "Random Height and Weight",
            "colLabels": ["Base Height", "Base Weight", "Height Modifier", "Weight Modifier"],
            "colStyles": [
                "col-2-3 text-center",
                "col-2-3 text-center",
                "col-2-3 text-center",
                "col-2 text-center",
            ],
            "rows": [row],
        },
    ]


def entry_text(entry: Json) -> str:
    """The text of an `*Entry` override (`sizeEntry`, `abilityEntry`, …): its `entry`/`entries`."""
    obj = obj_or_none(entry)
    if obj is None:
        return entry if isinstance(entry, str) else ""
    if isinstance(obj.get("entry"), str):
        return get_text(obj, "entry")
    return " ".join(s for s in strings(obj.get("entries")))


type TextFn = Callable[[Json], str]
