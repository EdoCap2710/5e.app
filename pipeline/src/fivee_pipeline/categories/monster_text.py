"""Monster stat block header text, ported from upstream `js/parser.js` and `js/render.js`.

Every function returns upstream markup (`{@tag …}` strings, no HTML); the caller parses it into
inline spans. `style` is the entry's edition: `"2014"` renders like upstream `styleHint`
`classic`, `"2024"` like `one`.
"""

import math
import re
lazy from collections.abc import Sequence

from fivee_pipeline.copy_resolver import proficiency_bonus, title_case
from fivee_pipeline.inline import ordinal_suffix
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_number,
    get_text,
    list_of,
    number_text,
    obj_or_none,
    objects,
    strings,
    truthy,
)
from fivee_pipeline.tags import split_by_tags
lazy from fivee_pipeline.model import Edition

ABILITIES = ("str", "dex", "con", "int", "wis", "cha")
SIZES = ("T", "S", "M", "L", "H", "G", "V")
"""`Parser.SIZE_ABVS` (sort order of sizes)."""
SIZE_FULL = {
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
"""`Parser.SIZE_ABV_TO_FULL`."""
MON_TYPE_PLURAL = {
    "aberration": "aberrations",
    "beast": "beasts",
    "celestial": "celestials",
    "construct": "constructs",
    "dragon": "dragons",
    "elemental": "elementals",
    "fey": "fey",
    "fiend": "fiends",
    "giant": "giants",
    "humanoid": "humanoids",
    "monstrosity": "monstrosities",
    "ooze": "oozes",
    "plant": "plants",
    "undead": "undead",
    "vehicle": "vehicles",
    "special": "special",
}
"""`Parser.MON_TYPE_TO_PLURAL`."""
ALIGNMENT_FULL = {
    "L": "lawful",
    "N": "neutral",
    "NX": "neutral (law/chaos axis)",
    "NY": "neutral (good/evil axis)",
    "C": "chaotic",
    "G": "good",
    "E": "evil",
    "U": "unaligned",
    "A": "any alignment",
}
"""`Parser._ALIGNMENT_ABV_TO_FULL`."""
DAMAGE_TYPES = (
    "acid",
    "bludgeoning",
    "cold",
    "fire",
    "force",
    "lightning",
    "necrotic",
    "piercing",
    "poison",
    "psychic",
    "radiant",
    "slashing",
    "thunder",
)
"""`Parser.DMG_TYPES`."""
SPEED_MODES = ("walk", "burrow", "climb", "fly", "swim")
"""`Parser.SPEED_MODES`."""
CR_CUSTOM = 100000.0
CR_UNKNOWN = 100001.0
"""`VeCt.CR_CUSTOM`, `VeCt.CR_UNKNOWN`."""
XP_BY_CR = {
    "0": 10,
    "1/8": 25,
    "1/4": 50,
    "1/2": 100,
    "1": 200,
    "2": 450,
    "3": 700,
    "4": 1100,
    "5": 1800,
    "6": 2300,
    "7": 2900,
    "8": 3900,
    "9": 5000,
    "10": 5900,
    "11": 7200,
    "12": 8400,
    "13": 10000,
    "14": 11500,
    "15": 13000,
    "16": 15000,
    "17": 18000,
    "18": 20000,
    "19": 22000,
    "20": 25000,
    "21": 33000,
    "22": 41000,
    "23": 50000,
    "24": 62000,
    "25": 75000,
    "26": 90000,
    "27": 105000,
    "28": 120000,
    "29": 135000,
    "30": 155000,
}
"""`Parser.XP_CHART_ALT`."""
_SENSES = {
    "2014": (
        ("blindsight", "PHB"),
        ("darkvision", "PHB"),
        ("tremorsense", "MM"),
        ("truesight", "PHB"),
    ),
    "2024": (
        ("blindsight", "XPHB"),
        ("darkvision", "XPHB"),
        ("tremorsense", "XPHB"),
        ("truesight", "XPHB"),
    ),
}
"""`Parser._SENSES_LEGACY` / `_SENSES_MODERN` (what `Parser.getSenses` returns per style)."""
_BLIND = re.compile(r"(^| |\()(blind|blinded)(\)| |$)", re.IGNORECASE)
_SKILL_CUSTOM_KEYS = frozenset({"other", "special"})
_TOOL_FAUX: dict[str, JsonObj | None] = {
    "vehicles": None,
    "vehicles (air)": None,
    "vehicles (land)": None,
    "vehicles (water)": None,
    "vehicles (space)": None,
    "playing card set": {"name": "Playing Cards"},
}
"""`Renderer.monster._TOOL_PROF_TO_SOURCE__CLASSIC` (None = not an item) and `__ONE`."""
_NUMBER_WORDS = (
    "zero",
    "one",
    "two",
    "three",
    "four",
    "five",
    "six",
    "seven",
    "eight",
    "nine",
    "ten",
    "eleven",
    "twelve",
    "thirteen",
    "fourteen",
    "fifteen",
    "sixteen",
    "seventeen",
    "eighteen",
    "nineteen",
)
_TENS_WORDS = ("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")
_IRREGULAR_PLURALS = {
    "aarakocra": "aarakocra",
    "cactus": "cacti",
    "child": "children",
    "dao": "dao",
    "die": "dice",
    "djinni": "djinn",
    "drow": "drow",
    "duergar": "duergar",
    "dwarf": "dwarves",
    "efreeti": "efreet",
    "el'tael": "el'tael",
    "eladrin": "eladrin",
    "elf": "elves",
    "erinyes": "erinyes",
    "fey": "fey",
    "foot": "feet",
    "foulspawn": "foulspawn",
    "genasi": "genasi",
    "goose": "geese",
    "incubus": "incubi",
    "ki": "ki",
    "kenku": "kenku",
    "larva": "larvae",
    "lizardfolk": "lizardfolk",
    "man": "men",
    "merfolk": "merfolk",
    "merrow": "merrow",
    "mouse": "mice",
    "oni": "oni",
    "ox": "oxen",
    "person": "people",
    "sahuagin": "sahuagin",
    "sheep": "sheep",
    "slaad": "slaadi",
    "succubus": "succubi",
    "svirfneblin": "svirfneblin",
    "tael": "tael",
    "thri-kreen": "thri-kreen",
    "tooth": "teeth",
    "undead": "undead",
    "wolf": "wolves",
    "woman": "women",
    "xorn": "xorn",
    "yuan-ti": "yuan-ti",
}
"""`StrUtil._IRREGULAR_PLURAL_WORDS`."""
_PLURAL_ES = re.compile(r"(s|x|z|ch|sh)$", re.IGNORECASE)
_PLURAL_IES = re.compile(r"[bcdfghjklmnpqrstvwxyz]y$", re.IGNORECASE)
_HIT_DIE_ONE = re.compile(r"^\d+d1$")
_TEN = 10
_TWENTY = 20
_HUNDRED = 100
_PAIR = 2
_TRIPLE = 3
_FOUR = 4
_FIVE = 5


# --- generic helpers ------------------------------------------------------------------------


def join_conjunct(
    parts: Sequence[str], joiner: str, last_joiner: str, *, non_oxford: bool = False
) -> str:
    """Port of `Array.prototype.joinConjunct`."""
    if not parts:
        return ""
    if len(parts) == 1:
        return parts[0]
    if len(parts) == _PAIR:
        return last_joiner.join(parts)
    oxford = "" if non_oxford else joiner.strip()
    return joiner.join(parts[:-1]) + oxford + last_joiner + parts[-1]


def upper_first(value: str) -> str:
    """`String.prototype.uppercaseFirst`."""
    return value[:1].upper() + value[1:]


def js_number(value: Json) -> str:
    """`String(value)` of a JSON scalar as JavaScript writes it."""
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, int | float):
        return number_text(value)
    return value if isinstance(value, str) else ""


def locale_number(value: float) -> str:
    """`Number.prototype.toLocaleStringVe` in English (`1100` → `1,100`)."""
    if float(value).is_integer():
        return f"{int(value):,}"
    return f"{value:,.5f}".rstrip("0").rstrip(".")


def number_to_text(number: int) -> str:
    """Port of `Parser.numberToText` for integers."""
    if abs(number) >= _HUNDRED:
        return str(number)
    sign = "negative " if number < 0 else ""
    value = abs(number)
    if value < _TWENTY:
        return sign + _NUMBER_WORDS[value]
    tens, ones = divmod(value, _TEN)
    if ones == 0:
        return sign + _TENS_WORDS[tens]
    return f"{sign}{_TENS_WORDS[tens]}-{_NUMBER_WORDS[ones]}"


def to_plural(word: str) -> str:
    """Port of `StrUtil.toPlural`."""
    lower = word.lower()
    if lower in _IRREGULAR_PLURALS:
        plural = _IRREGULAR_PLURALS[lower]
    elif _PLURAL_ES.search(word):
        plural = f"{word}es"
    elif _PLURAL_IES.search(word):
        plural = f"{word[:-1]}ies"
    else:
        plural = f"{word}s"
    if word == lower:
        return plural
    if word == word.upper():
        return plural.upper()
    if word == title_case(word):
        return title_case(plural)
    return plural


def ability_mod(score: float) -> int:
    """`Parser.getAbilityModNumber`."""
    return math.floor((score - 10) / 2)


def signed(value: int) -> str:
    """`UiUtil.intToBonus` (`+2`, `-1`)."""
    return f"+{value}" if value >= 0 else str(value)


# --- challenge rating -----------------------------------------------------------------------


def cr_value(cr: Json) -> str | None:
    """The CR string of `cr` or `cr.cr`; None when absent."""
    obj = obj_or_none(cr)
    inner = obj.get("cr") if obj is not None else cr
    return inner if isinstance(inner, str) and inner else None


def cr_to_number(cr: Json) -> float:
    """Port of `Parser.crToNumber` (`CR_UNKNOWN` when absent, `CR_CUSTOM` when unparsable)."""
    obj = obj_or_none(cr)
    if obj is not None:
        return cr_to_number(obj.get("cr")) if truthy(obj, "cr") else CR_CUSTOM
    if not isinstance(cr, str) or cr in {"Unknown", "—"}:
        return CR_UNKNOWN
    parts = [p for p in cr.strip().split("/") if p]
    if not parts or len(parts) > _PAIR:
        return CR_CUSTOM
    try:
        numbers = [float(p) for p in parts]
    except ValueError:
        return CR_CUSTOM
    return numbers[0] / numbers[1] if len(numbers) == _PAIR else numbers[0]


def cr_to_xp_number(cr: Json) -> int | float | None:
    """Port of `Parser.crToXpNumber`."""
    obj = obj_or_none(cr)
    if obj is not None and (xp := get_number(obj, "xp")) is not None and xp != 0:
        return xp
    value = cr_value(cr)
    return None if value is None else XP_BY_CR.get(value)


def cr_to_xp(cr: Json) -> str:
    """Port of `Parser.crToXp` (formatted)."""
    obj = obj_or_none(cr)
    if obj is not None and (xp := get_number(obj, "xp")) is not None and xp != 0:
        return locale_number(xp)
    value = cr_value(cr)
    if value is None or value not in XP_BY_CR:
        return "Unknown"
    return locale_number(XP_BY_CR[value])


def pb_part(mon: JsonObj) -> str:
    """Port of `Renderer.monster.getPbPart`."""
    note = mon.get("pbNote")
    if note is None and cr_to_number(mon.get("cr")) >= CR_CUSTOM:
        return ""
    if isinstance(note, str):
        return note
    return signed(proficiency_bonus(mon.get("cr")))


def has_mythic_actions(mon: JsonObj) -> bool:
    """Port of `Renderer.monster.hasMythicActions`."""
    return bool(list_of(mon.get("mythic"))) or any(
        get_text(s, "displayAs") == "mythic" for s in objects(mon.get("spellcasting"))
    )


def _basic_cr_classic(
    cr: str | None, xp: float | None, xp_mythic: float | None, *, mythic: bool
) -> str | None:
    """Port of `_getChallengeRatingPart_classic_getBasicCrRender`."""
    if cr is None and xp is None:
        return None
    if xp is None and cr_to_number(cr) < CR_CUSTOM:
        xp = cr_to_xp_number(cr)
    if xp_mythic is None and xp is not None and mythic:
        base = cr_to_xp_number(cr)
        xp_mythic = None if base is None else base * 2
    parts = []
    if xp is not None:
        parts.append(f"{locale_number(xp)} XP")
    if xp_mythic is not None:
        parts.append(f"{locale_number(xp_mythic)} XP as a mythic encounter")
    xps = join_conjunct(parts, ", ", ", or ", non_oxford=True)
    if cr is None:
        return f"({xps})" if xps else None
    if cr_to_number(cr) >= CR_CUSTOM:
        return f"{cr} ({xps})" if xps else cr
    return f"{cr} ({xps})"


def challenge_rating(mon: JsonObj, style: Edition) -> str:
    """Port of `Renderer.monster.getChallengeRatingPart` (and classic `_getTdChallenge`)."""
    cr = mon.get("cr")
    mythic = has_mythic_actions(mon)
    if style == "2014":
        if cr_to_number(cr) >= CR_UNKNOWN:
            return "—"
        obj = obj_or_none(cr)
        if obj is None:
            return _basic_cr_classic(cr_value(cr), None, None, mythic=mythic) or ""
        stack = [
            _basic_cr_classic(
                cr_value(obj), get_number(obj, "xp"), get_number(obj, "xpMythic"), mythic=mythic
            )
        ]
        for key, xp_key, suffix in (
            ("lair", "xpLair", "when encountered in lair"),
            ("coven", "xpCoven", "when part of a coven"),
        ):
            if truthy(obj, key) or truthy(obj, xp_key):
                rendered = _basic_cr_classic(
                    get_text(obj, key) or None, get_number(obj, xp_key), None, mythic=False
                )
                stack.append(f"{rendered} {suffix}")
        return join_conjunct([s for s in stack if s is not None], ", ", " or ")
    return _challenge_rating_one(mon, mythic=mythic)


def _challenge_rating_one(mon: JsonObj, *, mythic: bool) -> str:
    """Port of `_getChallengeRatingPart_one`."""
    cr = mon.get("cr")
    obj = obj_or_none(cr)
    cr_base = cr_value(cr)
    xp_given = get_number(obj, "xp") if obj is not None else None
    if xp_given is not None:
        xp_base: float = xp_given
    elif cr_to_number(cr_base) < CR_CUSTOM:
        xp_base = cr_to_xp_number(cr_base) or 0
    else:
        xp_base = 0
    if cr_to_number(cr) >= CR_CUSTOM:
        xps = [locale_number(xp_base)] if xp_base else [number_text(xp_base)]
    else:
        xps = [locale_number(xp_base)] if xp_base else []
        if mythic:
            xp_mythic = get_number(obj, "xpMythic") if obj is not None else None
            xps.append(
                f"{locale_number(xp_mythic if xp_mythic is not None else xp_base * 2)}"
                " as a mythic encounter"
            )
    if obj is not None:
        for key, xp_key, suffix in (
            ("lair", "xpLair", "in lair"),
            ("coven", "xpCoven", "when part of a coven"),
        ):
            if truthy(obj, key) or truthy(obj, xp_key):
                xp = get_number(obj, xp_key)
                shown = locale_number(xp) if xp is not None and xp != 0 else cr_to_xp(obj.get(key))
                xps.append(f"{shown} {suffix}")
    pb = pb_part(mon)
    parens = [
        f"XP {join_conjunct(xps, ', ', ', or ', non_oxford=True)}" if xps else "",
        f"PB {pb}" if pb else "",
    ]
    inner = "; ".join(p for p in parens if p)
    return f"{cr_base or 'None'}{f' ({inner})' if inner else ''}"


# --- size, type, alignment ------------------------------------------------------------------


def rendered_size(size: Json) -> str:
    """Port of `Renderer.utils.getRenderedSize`."""
    sizes = strings(size) if isinstance(size, list) else [size] if isinstance(size, str) else []
    ordered = sorted(sizes, key=lambda s: SIZES.index(s) if s in SIZES else -1)
    return join_conjunct([SIZE_FULL.get(s.strip(), s) for s in ordered], ", ", " or ")


def _tag_metas(tags: Json) -> list[tuple[list[str], str]]:
    """Port of `Parser.monTypeToFullObj._getTagMetas`: (filter tags, display tag)."""
    out: list[tuple[list[str], str]] = []
    for tag in list_of(tags):
        if isinstance(tag, str):
            out.append(([tag.lower()], title_case(tag)))
            continue
        obj = obj_or_none(tag)
        if obj is None:
            continue
        name, prefix = get_text(obj, "tag"), get_text(obj, "prefix")
        both = [name.lower(), f"{prefix} {name}".lower()]
        display = name if truthy(obj, "prefixHidden") else f"{prefix} {name}"
        out.append((both, title_case(display)))
    return out


def type_types(type_: Json) -> list[str]:
    """Creature types of an upstream `type` (`choose` expanded)."""
    if isinstance(type_, str):
        return [type_]
    obj = obj_or_none(type_) or {}
    inner = obj.get("type")
    choose = obj_or_none(inner)
    if choose is not None:
        return strings(choose.get("choose"))
    return [inner] if isinstance(inner, str) else []


def type_tags(type_: Json) -> list[str]:
    """Filter tags of an upstream `type` (`swarm`, `demon`, `elf`, `high elf`, …)."""
    obj = obj_or_none(type_)
    if obj is None:
        return []
    out = ["swarm"] if truthy(obj, "swarmSize") else []
    out.extend(tag for tags, _ in _tag_metas(obj.get("tags")) for tag in tags)
    return out


def type_text(type_: Json) -> tuple[str, str | None]:
    """Port of `Parser.monTypeToFullObj`: (`asText`, `asTextSidekick`)."""
    if type_ is None:
        return "", None
    if isinstance(type_, str):
        return title_case(type_), None
    obj = obj_or_none(type_) or {}
    types = type_types(type_)
    swarm = get_text(obj, "swarmSize")
    if swarm:
        plurals = [title_case(MON_TYPE_PLURAL.get(t.strip(), t)) for t in types]
        text = f"swarm of {SIZE_FULL.get(swarm, swarm)} {join_conjunct(plurals, ', ', ' or ')}"
    else:
        text = join_conjunct([title_case(t) for t in types], ", ", " or ")
    metas = _tag_metas(obj.get("tags"))
    if metas:
        text += f" ({', '.join(display for _, display in metas)})"
    if note := get_text(obj, "note"):
        text += f" {note}"
    sidekick: str | None = None
    if (sidekick_type := get_text(obj, "sidekickType")) and not truthy(obj, "sidekickHidden"):
        sidekick = sidekick_type
        sidekick_metas = _tag_metas(obj.get("sidekickTags"))
        if sidekick_metas:
            sidekick += f" ({', '.join(display for _, display in sidekick_metas)})"
    return text, sidekick


def alignment_abv_to_full(alignment: Json) -> str:
    """Port of `Parser.alignmentAbvToFull`."""
    obj = obj_or_none(alignment)
    if obj is not None:
        if obj.get("special") is not None:
            return js_number(obj.get("special"))
        out = alignment_list_to_full(obj.get("alignment"))
        if truthy(obj, "chance"):
            out += f" ({js_number(obj.get('chance'))}%)"
        if truthy(obj, "note"):
            out += f" ({js_number(obj.get('note'))})"
        return out
    upper = js_number(alignment).upper()
    return ALIGNMENT_FULL.get(upper, upper)


def alignment_list_to_full(alignments: Json) -> str:  # noqa: PLR0911, PLR0912 - upstream port
    """Port of `Parser.alignmentListToFull`."""
    items = list(list_of(alignments))
    if not items:
        return ""
    if any(not isinstance(a, str) for a in items):
        if any(isinstance(a, str) for a in items):
            msg = f"mixed alignment types: {items}"
            raise ValueError(msg)
        parts = []
        for item in objects(items):
            if "alignment" in item and item["alignment"] is None:
                continue
            if any(item.get(k) is not None for k in ("special", "chance", "note")):
                parts.append(alignment_abv_to_full(item))
            else:
                parts.append(alignment_list_to_full(item.get("alignment")))
        return " or ".join(parts)
    codes = strings(items)
    if len(codes) == 1:
        return alignment_abv_to_full(codes[0])
    if len(codes) == _PAIR:
        return " ".join(alignment_abv_to_full(a) for a in codes)
    if len(codes) == _TRIPLE and {"NX", "NY", "N"} <= set(codes):
        return "any neutral alignment"
    has = set(codes)
    if len(codes) == _FIVE:
        for missing, text in (("G", "good"), ("E", "evil"), ("L", "lawful"), ("C", "chaotic")):
            if missing not in has:
                return f"any non-{text} alignment"
    if len(codes) == _FOUR:
        for absent, text in (
            (("L", "NX"), "chaotic"),
            (("G", "NY"), "evil"),
            (("C", "NX"), "lawful"),
            (("E", "NY"), "good"),
        ):
            if not has & set(absent):
                return f"any {text} alignment"
    msg = f"unmapped alignment: {codes}"
    raise ValueError(msg)


def type_alignment(mon: JsonObj) -> str:
    """Port of `Renderer.monster.getTypeAlignmentPart` (the subtitle line)."""
    type_ = mon.get("type")
    as_text, sidekick = type_text(type_)
    type_obj = obj_or_none(type_) or {}
    type_note = get_text(mon, "typeNote")
    pt_type = " ".join(
        p for p in ("" if truthy(type_obj, "typeHidden") else as_text, type_note) if p
    )
    alignment = ""
    if truthy(mon, "alignment"):
        prefix = get_text(mon, "alignmentPrefix")
        alignment = f"{prefix}{title_case(alignment_list_to_full(mon.get('alignment')))}"
    level = get_int(mon, "level")
    type_part = ("; " if "," in pt_type else ", ").join(p for p in (pt_type, alignment) if p)
    parts = (
        f"{ordinal_suffix(level)}-level" if level is not None else "",
        f"{sidekick};" if sidekick is not None else "",
        rendered_size(mon.get("size")),
        get_text(mon, "sizeNote"),
        type_part,
    )
    return " ".join(p for p in parts if p)


# --- armor class, hit points, speed ---------------------------------------------------------


def armor_class(ac: Json) -> str:  # noqa: PLR0912 - port of upstream's brace state machine
    """Port of `Parser.acToFull`."""
    if ac is None:
        return "—"
    if isinstance(ac, str):
        return ac
    items = list(list_of(ac))
    stack = ""
    in_braces = False
    for i, cur in enumerate(items):
        nxt = items[i + 1] if i + 1 < len(items) else None
        nxt_braces = isinstance(nxt, dict) and truthy(nxt, "braces")
        obj = obj_or_none(cur)
        if obj is not None and obj.get("special") is not None:
            in_braces = False
            stack += js_number(obj.get("special"))
        elif obj is not None and truthy(obj, "ac"):
            if not in_braces and truthy(obj, "braces"):
                stack += "("
                in_braces = True
            stack += js_number(obj.get("ac"))
            if truthy(obj, "from"):
                stack += " (" if truthy(obj, "braces") else ("; " if in_braces else " (")
                in_braces = True
                stack += ", ".join(js_number(f) for f in list_of(obj.get("from")))
                if truthy(obj, "braces"):
                    stack += ")"
                elif not nxt_braces:
                    stack += ")"
                    in_braces = False
            if truthy(obj, "condition"):
                stack += f" {js_number(obj.get('condition'))}"
            if in_braces and not nxt_braces:
                stack += ")"
                in_braces = False
        else:
            stack += js_number(cur)
        if nxt is not None:
            if nxt_braces:
                stack += "; " if in_braces else " ("
                in_braces = True
            else:
                stack += ", "
    if in_braces:
        stack += ")"
    return stack.strip()


def hit_points(hp: Json) -> str:
    """Port of `Renderer.monster.getRenderedHp` (formula as a dice tag)."""
    obj = obj_or_none(hp)
    if obj is None:
        return "—"
    if obj.get("special") is not None:
        return js_number(obj.get("special"))
    average = js_number(obj.get("average"))
    formula = get_text(obj, "formula")
    if _HIT_DIE_ONE.match(formula):
        return average
    return f"{average} ({{@dice {formula}|{formula}}})"


def _speed_name(prop: str, style: Edition) -> str:
    if prop == "walk":
        return ""
    return f"{prop if style == '2014' else title_case(prop)} "


def _speed_entry(prop: str, speed: Json, style: Edition) -> str:
    """Port of `Parser._getSpeedString_addSpeed`."""
    if speed is True and prop != "walk":
        value = "equal to your walking speed"
    elif speed is True:
        value = "0"
    else:
        obj = obj_or_none(speed)
        value = js_number(obj.get("number") if obj is not None else speed)
    unit = "" if speed is True else " ft."
    condition = ""
    obj = obj_or_none(speed)
    if obj is not None and truthy(obj, "condition"):
        condition = f" {js_number(obj.get('condition'))}"
    return f"{_speed_name(prop, style)}{value}{unit}{condition}"


def speed(mon: JsonObj, style: Edition) -> str:
    """Port of `Parser.getSpeedString`."""
    value = mon.get("speed")
    if value is None:
        return "—"
    obj = obj_or_none(value)
    if obj is None:
        text = js_number(value)
        return text if text == "Varies" else f"{text} ft."
    hidden = set(strings(obj.get("hidden")))
    alternate = obj_or_none(obj.get("alternate")) or {}
    stack: list[str] = []
    joiner = ", "
    for mode in SPEED_MODES:
        if mode in hidden:
            continue
        mode_speed = obj.get(mode)
        if truthy(obj, mode) or mode == "walk":
            stack.append(_speed_entry(mode, mode_speed if truthy(obj, mode) else 0, style))
        stack.extend(_speed_entry(mode, alt, style) for alt in list_of(alternate.get(mode)))
    choose = obj_or_none(obj.get("choose"))
    if choose is not None and "choose" not in hidden:
        joiner = "; "
        # Upstream joins names that end in a space ("Climb  or Fly  20 ft."); HTML collapses it.
        names = [_speed_name(p, style).strip() for p in sorted(strings(choose.get("from")))]
        text = f"{join_conjunct(names, ', ', ' or ')} {js_number(choose.get('amount'))} ft."
        if note := get_text(choose, "note"):
            text += f" {note}"
        stack.append(text)
    note = get_text(obj, "note")
    return joiner.join(stack) + (f" {note}" if note else "")


# --- saves, skills, tools -------------------------------------------------------------------


def _ability_order(key: str) -> int:
    return len(ABILITIES) if key == "special" else ABILITIES.index(key) if key in ABILITIES else -1


def saves(mon: JsonObj) -> str:
    """Port of `Renderer.monster.getSavesPart` (2014 `Saving Throws` line)."""
    save = obj_or_none(mon.get("save")) or {}
    parts = []
    for key in sorted(save, key=_ability_order):
        if key == "special":
            parts.append(js_number(save[key]))
        else:
            parts.append(f"{upper_first(key)} {{@savingThrow {key} {js_number(save[key])}}}")
    return ", ".join(parts)


def _skill_list(values: JsonObj, keys: Sequence[str], *, join_with_or: bool) -> str:
    """Port of `_getSkillsString_getSortedMappedJoinedSkillKeys`."""
    parts = []
    for key in sorted(keys, key=str.lower):
        name, _, source = (p.strip() for p in key.partition("|"))
        uid = title_case(name) if not source else f"{title_case(name)}|{source}"
        check = name.replace(" ", "_")
        parts.append(f"{{@skill {uid}}} {{@skillCheck {check} {js_number(values[key])}}}")
    return join_conjunct(parts, ", ", " or ") if join_with_or else ", ".join(parts)


def skills(mon: JsonObj) -> str:
    """Port of `Renderer.monster.getSkillsString`."""
    skill = obj_or_none(mon.get("skill"))
    if skill is None:
        return ""
    standard = [k for k in skill if k not in _SKILL_CUSTOM_KEYS]
    out = [_skill_list(skill, standard, join_with_or=False)]
    for other in objects(skill.get("other")):
        one_of = obj_or_none(other.get("oneOf"))
        if one_of is None:
            msg = f"unhandled monster 'other' skill: {other}"
            raise ValueError(msg)
        out.append(
            f"plus one of the following: {_skill_list(one_of, list(one_of), join_with_or=True)}"
        )
    if (special := skill.get("special")) is not None:
        out.append(js_number(special))
    return ", ".join(p for p in out if p)


def tools(mon: JsonObj, style: Edition) -> str:
    """Port of `Renderer.monster.getToolsString`."""
    tool = obj_or_none(mon.get("tool")) or {}
    parts = []
    for uid, bonus in tool.items():
        value = js_number(bonus)
        if "|" in uid:
            name, _, source = (p.strip() for p in uid.partition("|"))
            title = title_case(name)
            parts.append(f"{{@item {title}|{source}}} {{@d20 {value}||{title}}}")
            continue
        title = title_case(uid)
        if uid in _TOOL_FAUX and _TOOL_FAUX[uid] is None:
            parts.append(f"{title} {{@d20 {value}||{title}}}")
            continue
        faux = _TOOL_FAUX.get(uid) or {}
        name = title_case(get_text(faux, "name") or title)
        source = "XPHB" if style == "2024" else "PHB"
        parts.append(f"{{@item {name}|{source}}} {{@d20 {value}||{name}}}")
    return ", ".join(parts)


# --- damage and condition immunities --------------------------------------------------------


def _next_imm_prop(obj: JsonObj) -> str | None:
    return next(
        (p for p in ("immune", "resist", "vulnerable", "conditionImmune") if p in obj), None
    )


def _is_simple_term(value: Json) -> bool:
    obj = obj_or_none(value)
    return obj is None or obj.get("special") is not None or _next_imm_prop(obj) is None


def _imm_string(value: str, *, title: bool, condition: bool) -> str:
    text = title_case(value) if title else value
    return f"{{@condition {text}}}" if condition else text


def _imm_array(values: Sequence[Json], *, title: bool, group: bool, condition: bool) -> str:
    """Port of `Parser._getFullImmRes_getRenderedArray`."""
    if not condition and list(values) == list(DAMAGE_TYPES):
        return title_case("all damage") if title else "all damage"
    out = ""
    count = len(values)
    for i, value in enumerate(values):
        simple = _is_simple_term(value)
        obj = obj_or_none(value)
        if not simple and obj is not None:
            rendered = _imm_object(obj, title=title, condition=condition)
        elif obj is not None:
            rendered = js_number(obj.get("special"))
        else:
            rendered = _imm_string(js_number(value), title=title, condition=condition)
        if i == count - 1:
            out += rendered
        elif not simple or not _is_simple_term(values[i + 1]):
            out += f"{rendered}; "
        elif not group or i != count - _PAIR or count < _PAIR:
            out += f"{rendered}, "
        elif count == _PAIR:
            out += f"{rendered} and "
        else:
            out += f"{rendered}, and "
    return out


def _imm_object(obj: JsonObj, *, title: bool, condition: bool) -> str:
    """Port of `Parser._getFullImmRes_getRenderedObject`."""
    stack = []
    if truthy(obj, "preNote"):
        stack.append(js_number(obj.get("preNote")))
    prop = _next_imm_prop(obj)
    if prop is not None:
        nested = list(list_of(obj.get(prop)))
        stack.append(_imm_array(nested, title=title, group=True, condition=condition))
    if truthy(obj, "note"):
        stack.append(js_number(obj.get("note")))
    return " ".join(stack)


def damage_imm_res(values: Json, *, title: bool = False) -> str:
    """Port of `Parser.getFullImmRes`."""
    items = list(list_of(values))
    return _imm_array(items, title=title, group=False, condition=False) if items else ""


def condition_immunities(values: Json, *, title: bool = False) -> str:
    """Port of `Parser.getFullCondImm`."""
    items = list(list_of(values))
    return _imm_array(items, title=title, group=False, condition=True) if items else ""


def immunities_combined(mon: JsonObj) -> str:
    """Port of `Renderer.monster.getImmunitiesCombinedPart` (2024 `Immunities` line)."""
    parts = (
        damage_imm_res(mon.get("immune"), title=True),
        condition_immunities(mon.get("conditionImmune"), title=True),
    )
    return "; ".join(p for p in parts if p)


# --- gear, senses, languages, initiative ----------------------------------------------------


def gear(mon: JsonObj) -> str:
    """Port of `Renderer.monster.getGearPart` (2024 `Gear` line)."""
    refs = list_of(mon.get("gear")) or list_of(mon.get("attachedItems"))
    parts = []
    for ref in refs:
        obj = obj_or_none(ref)
        uid = js_number(obj.get("item")) if obj is not None else js_number(ref)
        quantity = (get_int(obj, "quantity") if obj is not None else None) or 1
        display = get_text(obj, "displayName") if obj is not None else ""
        pieces = [p.strip() for p in uid.split("|")]
        name = title_case(pieces[0])
        source = pieces[1] if len(pieces) > 1 and pieces[1] else "DMG"
        uid_title = f"{name}|{source}"
        if quantity == 1:
            parts.append(f"{{@item {uid_title}{f'|{display}' if display else ''}}}")
        else:
            shown = display or to_plural(name)
            parts.append(f"{number_to_text(quantity)} {{@item {uid_title}|{shown}}}")
    return ", ".join(parts)


def _tag_senses(text: str, style: Edition) -> str:
    """Port of `Renderer.utils._FN_TAG_SENSES` applied to one untagged piece."""
    for name, source in _SENSES[style]:
        pattern = re.compile(rf"\b(?P<sense>{re.escape(name)})\b", re.IGNORECASE)

        def tag(match: re.Match[str], source: str = source) -> str:
            sense = match["sense"]
            return f"{{@sense {title_case(sense) if style == '2024' else sense}|{source}}}"

        text = pattern.sub(tag, text)
    return text


def senses(mon: JsonObj, style: Edition) -> str:
    """Port of `Renderer.monster.getSensesPart` with `Renderer.utils.getSensesEntry`."""
    title = style == "2024"
    passive = mon.get("passive")
    if (
        passive is None
        and isinstance(wis := mon.get("wis"), int | float)
        and not isinstance(wis, bool)
    ):
        passive = 10 + ability_mod(wis)
    raw = mon.get("senses")
    sense_list = [raw] if isinstance(raw, str) else strings(raw)
    parts = []
    if raw is not None:
        tagged = []
        for sense in sense_list:
            pieces = [
                p if p.startswith("{@") else _tag_senses(p, style)
                for p in split_by_tags(sense)
                if p
            ]
            tagged.append("".join(pieces))
        joined = ", ".join(tagged)
        blinded = "Blinded" if title else "blinded"
        joined = _BLIND.sub(lambda m: f"{m[1]}{{@condition {blinded}||{m[2]}}}{m[3]}", joined)
        if joined:
            parts.append(joined)
    if passive is not None:
        parts.append(f"{'Passive' if title else 'passive'} Perception {js_number(passive)}")
    elif raw is not None:
        parts.append("—")
    return ", ".join(parts)


def languages(mon: JsonObj, style: Edition) -> str:
    """Port of `Renderer.monster.getRenderedLanguages`."""
    raw = mon.get("languages")
    items = [raw] if isinstance(raw, str) else strings(raw)
    if not items:
        return "—"
    out = ", ".join(items)
    return out if style == "2014" else upper_first(out)


def initiative_bonus(mon: JsonObj) -> int | None:
    """Port of `Renderer.monster.getInitiativeBonusNumber`."""
    init = mon.get("initiative")
    dex = mon.get("dex")
    dex_score = dex if isinstance(dex, int | float) and not isinstance(dex, bool) else None
    if init is None:
        return None if dex_score is None else ability_mod(dex_score)
    if isinstance(init, int) and not isinstance(init, bool):
        return init
    obj = obj_or_none(init)
    if obj is None:
        return None
    if (given := get_int(obj, "initiative")) is not None:
        return given
    if dex_score is None:
        return None
    proficiency = get_int(obj, "proficiency") or 0
    cr = mon.get("cr")
    bonus = (
        proficiency * proficiency_bonus(cr) if proficiency and cr_to_number(cr) < CR_CUSTOM else 0
    )
    return ability_mod(dex_score) + bonus


def initiative(mon: JsonObj) -> str:
    """Port of `Renderer.monster.getInitiativePart`."""
    bonus = initiative_bonus(mon)
    if bonus is None:
        return "—"
    passive = 10 + bonus
    obj = obj_or_none(mon.get("initiative"))
    if obj is not None:
        mode = get_text(obj, "advantageMode")
        passive += 5 if mode == "adv" else -5 if mode == "dis" else 0
    return f"{{@initiative {bonus}}} ({passive})"
