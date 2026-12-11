"""Prerequisite wording shared by feats, optional features and backgrounds.

Port of `Renderer.utils.prerequisite.getEntry` (`js/render.js:4214`) in its non-list mode. Every
function returns 5etools markup (parsed into spans by the caller). Keys the port cannot render
(`itemType`, `itemProperty`, `alignment`: they need other data tables) are reported, not guessed.
"""

import re
from collections.abc import Callable, Mapping, Sequence

from fivee_pipeline.categories.spells import join_conjunct
from fivee_pipeline.copy_resolver import title_case
from fivee_pipeline.inline import ABILITY_FULL, ordinal_suffix
from fivee_pipeline.jsonutil import Json, JsonObj, get_int, get_text, obj_or_none, objects, strings
from fivee_pipeline.model import Edition

FEAT_CATEGORIES = {
    "D": "Dragonmark",
    "DG": "Dark Gift",
    "G": "General",
    "O": "Origin",
    "FS": "Fighting Style",
    "FS:P": "Fighting Style Replacement (Paladin)",
    "FS:R": "Fighting Style Replacement (Ranger)",
    "EB": "Epic Boon",
}
"""Port of `Parser.FEAT_CATEGORY_TO_FULL`."""

_WEIGHTS = (
    "level",
    "pact",
    "patron",
    "spell",
    "race",
    "alignment",
    "ability",
    "proficiency",
    "expertise",
    "spellcasting",
    "spellcasting2020",
    "spellcastingFeature",
    "spellcastingPrepared",
    "spellcastingFocus",
    "psionics",
    "feature",
    "feat",
    "featCategory",
    "optionalfeature",
    "background",
    "item",
    "itemType",
    "itemProperty",
    "campaign",
    "culture",
    "group",
    "other",
    "otherSummary",
    "exclusiveFeatCategory",
)
"""Display order of the keys (`Renderer.utils.prerequisite._WEIGHTS`); unlisted keys come last."""

_PACTS = {
    "Chain": "Pact of the Chain",
    "Tome": "Pact of the Tome",
    "Blade": "Pact of the Blade",
    "Talisman": "Pact of the Talisman",
}
_FOCUS_NAMES = {
    "arcane": "Arcane Focus",
    "druid": "Druidic Focus",
    "holy": "Holy Symbol",
    "artisansTool": "Artisan\u2019s Tools",
}
_NUMBER_WORDS = [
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
    "twenty",
]
_TENS = {
    20: "twenty",
    30: "thirty",
    40: "forty",
    50: "fifty",
    60: "sixty",
    70: "seventy",
    80: "eighty",
    90: "ninety",
}
_ARTICLE_VOWEL = re.compile(r"^[aeiou]", re.IGNORECASE)
_OR_WORD = re.compile(r" or ")

type KeyRenderer = Callable[[Json, Edition], str | None]


def number_to_text(number: int) -> str:
    """Port of `Parser.numberToText` for integers."""
    sign = "negative " if number < 0 else ""
    value = abs(number)
    if value >= 100:  # noqa: PLR2004 - upstream keeps digits from 100
        return str(number)
    if value < len(_NUMBER_WORDS):
        return sign + _NUMBER_WORDS[value]
    tens, ones = divmod(value, 10)
    tens_word = _TENS[tens * 10]
    return sign + (tens_word if ones == 0 else f"{tens_word}-{_NUMBER_WORDS[ones]}")


def article(value: str) -> str:
    """Port of `Parser.getArticle`: `a` or `an`."""
    return "an" if _ARTICLE_VOWEL.match(value) else "a"


def feat_category_name(category: str) -> str:
    """Port of `Parser.featCategoryToFull`; unknown codes are returned unchanged."""
    return FEAT_CATEGORIES.get(category, category)


def _conjunct(parts: Sequence[str], last: str = " or ") -> str:
    return join_conjunct(parts, ", ", last)


# --- per-key wording ------------------------------------------------------------------------


def _level(value: Json, style: Edition) -> str:
    obj = obj_or_none(value)
    level = value if isinstance(value, int) and not isinstance(value, bool) else None
    if obj is not None:
        level = get_int(obj, "level")
    level = level or 0
    level_text = f"{ordinal_suffix(level)} level" if style == "2014" else f"Level {level}+"
    cls = obj_or_none(obj.get("class")) if obj is not None else None
    sub = obj_or_none(obj.get("subclass")) if obj is not None else None
    if cls is None and sub is None:
        return level_text
    sub_visible = sub is not None and bool(sub.get("visible") or sub.get("visibleStats"))
    class_visible = cls is not None and bool(
        cls.get("visible") or sub_visible or cls.get("visibleStats")
    )
    sub_name = get_text(sub, "name") if sub is not None else ""
    class_name = get_text(cls, "name") if cls is not None else ""
    class_part = ""
    if class_visible and sub_visible:
        class_part = f"{class_name} ({sub_name})"
    elif class_visible:
        class_part = class_name
    return " ".join(p for p in (level_text if level != 1 else "", class_part) if p)


def _spell(value: Json, _style: Edition) -> str:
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
    return _conjunct(parts)


def _uids(tag: str) -> KeyRenderer:
    def render(value: Json, style: Edition) -> str:
        links: list[str] = []
        for uid in strings(value):
            name, sep, rest = uid.partition("|")
            shown = uid if style == "2014" else f"{title_case(name)}{sep}{rest}"
            links.append(f"{{@{tag} {shown}}}")
        return _conjunct(links)

    return render


def _feature(value: Json, style: Edition) -> str:
    names = strings(value)
    joined = _conjunct(names)
    return joined if style == "2014" else f"{joined} Feature{'' if len(names) == 1 else 's'}"


def _feat_category(value: Json, _style: Edition) -> str:
    items = value if isinstance(value, list) else []
    names: list[str] = []
    for item in items:
        if isinstance(item, str):
            names.append(feat_category_name(item))
            continue
        obj = obj_or_none(item) or {}
        count = get_int(obj, "count") or 0
        names.append(f"{number_to_text(count)} {feat_category_name(get_text(obj, 'category'))}")
    plural = bool(items) and not isinstance(items[-1], str)
    return f"Any {_conjunct(names)} Feat{'s' if plural else ''}"


def _exclusive_feat_category(value: Json, _style: Edition) -> str:
    names = [feat_category_name(c) for c in strings(value)]
    return f"Can't Have Another {_conjunct(names)} Feat"


def _race(value: Json, style: Edition) -> str:
    parts: list[str] = []
    for index, item in enumerate(objects(value)):
        name = get_text(item, "name")
        shown = get_text(item, "displayEntry") or (
            title_case(name) if index == 0 or style != "2014" else name
        )
        subrace = get_text(item, "subrace")
        parts.append(f"{shown} ({subrace})" if subrace else shown)
    return f"{_conjunct(parts)}{' Species' if style == '2024' else ''}"


def _background(value: Json, style: Edition) -> str:
    parts: list[str] = []
    for index, item in enumerate(objects(value)):
        name = get_text(item, "name")
        parts.append(
            get_text(item, "displayEntry")
            or (title_case(name) if index == 0 or style != "2014" else name)
        )
    return _conjunct(parts)


def _ability_group(requirements: JsonObj, *, classic: bool) -> tuple[str, bool]:
    """One `ability` option as `(text, whether a score group names several abilities)`."""
    groups: dict[int, list[str]] = {}
    for ability, required in requirements.items():
        if isinstance(required, int):
            groups.setdefault(required, []).append(ability)
    suffix = " or higher" if classic else "+"
    any_multiple = False
    by_score: list[str] = []
    for required in sorted(groups, reverse=True):
        abilities = sorted(groups[required], key=lambda a: list(ABILITY_FULL).index(a))
        any_multiple = any_multiple or len(abilities) > 1
        names = _conjunct([ABILITY_FULL[a] for a in abilities], " and ")
        by_score.append(f"{names} {required}{suffix}")
    joined = (
        join_conjunct(by_score, "; ", " and ")
        if any_multiple
        else join_conjunct(by_score, ", ", " and ")
    )
    return joined, any_multiple


def _ability(value: Json, style: Edition) -> str:
    options = objects(value)
    classic = style == "2014"
    all_equal: int | None = None
    for option in options:
        for required in option.values():
            if not isinstance(required, int):
                continue
            if all_equal is None:
                all_equal = required
            elif required != all_equal:
                all_equal = None
                break
        else:
            continue
        break
    rendered: list[str] = []
    had_multiple = False
    had_multi_multiple = False
    for option in options:
        if all_equal is not None and all_equal != 0:
            names = [ABILITY_FULL[a] for a in option if a in ABILITY_FULL]
            had_multiple = had_multiple or len(names) > 1
            rendered.append(_conjunct(names, " and "))
        else:
            text, multiple = _ability_group(option, classic=classic)
            had_multiple = had_multiple or multiple
            had_multi_multiple = had_multi_multiple or multiple
            rendered.append(text)
    complex_ = had_multi_multiple or had_multiple or all_equal is None
    joiner = " - " if had_multi_multiple else "; " if had_multiple else ", "
    joined = join_conjunct(rendered, joiner, " {@i or} " if complex_ else " or ")
    suffix = " or higher" if classic else "+"
    return f"{joined}{f' {all_equal}{suffix}' if all_equal is not None else ''}"


def _title(value: str) -> str:
    return title_case(value)


def _proficiency_single(options: Sequence[JsonObj]) -> str | None:
    if len(options) < 2 or any(len(o) != 1 for o in options):  # noqa: PLR2004 - "more than one"
        return None
    for prop in ("weapon", "weaponGroup", "skill", "tool"):
        values = [o.get(prop) for o in options]
        if prop in ("skill", "tool"):
            if not all(isinstance(v, list) and len(v) == 1 for v in values):
                continue
        elif not all(isinstance(v, str) for v in values):
            continue
        firsts = [v[0] if isinstance(v, list) else v for v in values]
        names = [str(f) for f in firsts]
        match prop:
            case "weapon":
                return f"Proficiency with a {_conjunct(names)} weapon"
            case "weaponGroup":
                return f"{_conjunct([_title(n) for n in names])} Weapon Proficiency"
            case "skill":
                links = [f"{{@skill {_title(n)}}}" for n in names]
                return f"Proficiency in the {_conjunct(links)} skill"
            case _:
                return f"Proficiency with {_conjunct([_title(n) for n in names])}"
    return None


def _proficiency_part(kind: str, prof: Json, style: Edition) -> str | None:  # noqa: PLR0911 - per type
    classic = style == "2014"
    match kind:
        case "armor":
            name = str(prof)
            if name == "shield":
                return "Proficiency with shields" if classic else "Shield Training"
            return f"Proficiency with {name} armor" if classic else f"{_title(name)} Armor Training"
        case "weapon":
            return f"Proficiency with a {prof} weapon"
        case "weaponGroup":
            return f"{_title(str(prof))} Weapon Proficiency"
        case "skill":
            if prof is True:
                return "Proficiency in a skill"
            skills = strings(prof)
            links = [f"{{@skill {_title(s)}}}" for s in skills]
            plural = "" if len(skills) == 1 else "s"
            return f"Proficiency in the {_conjunct(links, ' and ')} skill{plural}"
        case "tool":
            if prof is True:
                return "Proficiency with a Tool"
            return f"Proficiency with {_conjunct([_title(t) for t in strings(prof)], ' and ')}"
        case _:
            return None


def _proficiency(value: Json, style: Edition) -> str | None:
    options = objects(value)
    single = _proficiency_single(options)
    if single is not None:
        return single
    parts: list[str] = []
    for option in options:
        pieces = [_proficiency_part(kind, prof, style) for kind, prof in option.items()]
        if None in pieces:
            return None
        parts.append(_conjunct([p for p in pieces if p is not None], " and "))
    return _conjunct(parts)


def _expertise(value: Json, _style: Edition) -> str | None:
    parts: list[str] = []
    for option in objects(value):
        for kind, prof in option.items():
            if kind != "skill":
                return None
            parts.append(
                "Expertise in a skill" if prof is True else f"Expertise in {_title(str(prof))}"
            )
    return _conjunct(parts)


def _spellcasting_2020(_value: Json, style: Edition) -> str:
    return (
        "Spellcasting or Pact Magic feature"
        if style == "2014"
        else ("Spellcasting or Pact Magic Feature")
    )


def _spellcasting_focus(value: Json, style: Edition) -> str:
    suffix = "spellcasting focus" if style == "2014" else "{@variantrule Spellcasting Focus|XPHB}"
    if value is True:
        return f"Ability to use a {suffix}"
    parts: list[str] = []
    for index, focus in enumerate(strings(value)):
        known = _FOCUS_NAMES.get(focus)
        link = (
            f"{{@item {known}{'' if style == '2014' else '|XPHB'}}}" if known is not None else focus
        )
        parts.append(f"{article(known or focus)} {link}" if index == 0 else link)
    return f"Ability to use {_conjunct(parts)} as a {suffix}"


def _other_summary(value: Json, _style: Edition) -> str:
    return get_text(obj_or_none(value) or {}, "entry")


def _plain_list(suffix: str, prefix: str = "") -> KeyRenderer:
    def render(value: Json, _style: Edition) -> str:
        return f"{prefix}{_conjunct(strings(value))}{suffix}"

    return render


def _titled_list(suffix: str) -> KeyRenderer:
    def render(value: Json, _style: Edition) -> str:
        return f"{_conjunct([_title(v) for v in strings(value)])}{suffix}"

    return render


_RENDERERS: Mapping[str, KeyRenderer] = {
    "level": _level,
    "pact": lambda v, _s: _PACTS.get(v, v) if isinstance(v, str) else None,
    "patron": lambda v, _s: f"{v} patron" if isinstance(v, str) else None,
    "spell": _spell,
    "feat": _uids("feat"),
    "featCategory": _feat_category,
    "exclusiveFeatCategory": _exclusive_feat_category,
    "optionalfeature": _uids("optfeature"),
    "feature": _feature,
    "item": _plain_list(""),
    "otherSummary": _other_summary,
    "other": lambda v, _s: v if isinstance(v, str) else None,
    "race": _race,
    "background": _background,
    "ability": _ability,
    "proficiency": _proficiency,
    "expertise": _expertise,
    "spellcasting": lambda _v, _s: "The ability to cast at least one spell",
    "spellcasting2020": _spellcasting_2020,
    "spellcastingFeature": lambda _v, _s: "Spellcasting Feature",
    "spellcastingPrepared": lambda _v, _s: "Spellcasting feature from a class that prepares spells",
    "spellcastingFocus": _spellcasting_focus,
    "psionics": lambda _v, _s: "Psionic Talent feature or Wild Talent feat",
    "campaign": _plain_list(" Campaign"),
    "culture": _plain_list(" Culture"),
    "membership": _plain_list("", "Membership in the "),
    "group": _titled_list(" Group"),
}
"""Renderer per key; a renderer returns None when the value has a shape it does not handle."""


# --- whole prerequisite ---------------------------------------------------------------------


def _common_suffix(values: Sequence[str]) -> str:
    """Port of `MiscUtil.findCommonSuffix` with word boundaries."""
    if not values:
        return ""
    longest = max(len(v) for v in values)
    common: list[str] | None = None
    for value in values:
        words = value.split(" ")[::-1]
        if common is None:
            common = list(words)
            continue
        del common[len(words) :]
        for index, word in enumerate(common):
            if word != words[index]:
                del common[index:]
                break
    if common is None or not common:
        return ""
    joined = " ".join(reversed(common))
    return joined if len(joined) == longest else f" {joined}"


def _shared(prerequisites: Sequence[JsonObj]) -> JsonObj:
    """Keys with the same value in every option (`prereqsShared`)."""
    if len(prerequisites) < 2:  # noqa: PLR2004 - sharing needs several options
        return {}
    first = prerequisites[0]
    return {
        key: value
        for key, value in first.items()
        if all(key in other and other[key] == value for other in prerequisites[1:])
    }


def _sort_key(key: str) -> int:
    return _WEIGHTS.index(key) if key in _WEIGHTS else len(_WEIGHTS)


def _entry(
    prerequisites: Sequence[JsonObj], style: Edition, unknown: list[str], *, skip_prefix: bool
) -> str:
    shared_keys = _shared(prerequisites)
    shared = _entry([shared_keys], style, unknown, skip_prefix=True) if shared_keys else ""
    count = 0
    has_note = False
    choices: list[str] = []
    for prereq in prerequisites:
        note = get_text(prereq, "note")
        has_note = has_note or bool(note)
        parts: list[str] = []
        for key in sorted((k for k in prereq if k not in shared_keys), key=_sort_key):
            if key == "note":
                continue
            renderer = _RENDERERS.get(key)
            part = renderer(prereq[key], style) if renderer is not None else None
            if part is None:
                unknown.append(key)
                continue
            count += 1
            if part:
                parts.append(part)
        joined = ("; " if any(_OR_WORD.search(p) for p in parts) else ", ").join(parts)
        choice = ". ".join(p for p in (joined, note) if p)
        if choice:
            choices.append(choice)
    if not choices and not shared:
        return ""
    suffix = _common_suffix(choices)
    trimmed = [c[: -len(suffix)] for c in choices] if suffix else choices
    if has_note:
        joined_choices = " Or, ".join(trimmed)
    else:
        any_or = any(_OR_WORD.search(c) for c in trimmed)
        joined_choices = join_conjunct(trimmed, "; " if any_or else ", ", " or ")
    joined_choices += suffix
    prefix = "" if skip_prefix else f"Prerequisite{'' if count == 1 else 's'}: "
    both = [p for p in (shared, joined_choices) if p]
    if len(both) < 2:  # noqa: PLR2004 - nothing to join
        return f"{prefix}{', '.join(both)}"
    if any("," in p for p in both):
        joiner = "; plus " if any(";" in p for p in both) else "; "
    else:
        joiner = ", "
    return f"{prefix}{joiner.join(both)}"


def prerequisite_entry(
    prerequisites: Json, style: Edition, *, skip_prefix: bool = False
) -> tuple[str, tuple[str, ...]]:
    """Port of `Renderer.utils.prerequisite.getEntry` (non-list mode).

    Returns the markup, starting with `Prerequisite: ` unless `skip_prefix`, and the keys it
    could not render (they are left out of the text).
    """
    options = objects(prerequisites)
    unknown: list[str] = []
    markup = _entry(options, style, unknown, skip_prefix=skip_prefix) if options else ""
    return markup, tuple(dict.fromkeys(unknown))


def prerequisite_markup(prerequisites: Json, style: Edition) -> tuple[str, tuple[str, ...]]:
    """The prerequisite text without its `Prerequisite:` prefix, and the keys left out."""
    return prerequisite_entry(prerequisites, style, skip_prefix=True)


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
