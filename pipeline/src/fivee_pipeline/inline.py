"""Inline markup (`{@tag …}`) → inline spans (data-format §4.2, §4.5)."""

import math
import re
from typing import ClassVar
lazy from collections.abc import Callable, Mapping

from fivee_pipeline.body import (
    Dice,
    Inl,
    PendingLink,
    Scale,
    Span,
    Styled,
    StyleTag,
    Url,
    merge_text,
    text,
)
from fivee_pipeline.dice import normalize_sum, parse_dice
from fivee_pipeline.kinds import link_target
from fivee_pipeline.model import BuildError, Finding
from fivee_pipeline.tags import split_by_tags, split_first_space, split_tag_by_pipe

ABILITY_FULL = {
    "str": "Strength",
    "dex": "Dexterity",
    "con": "Constitution",
    "int": "Intelligence",
    "wis": "Wisdom",
    "cha": "Charisma",
}

_FORMAT: dict[str, StyleTag] = {
    "b": "b",
    "bold": "b",
    "i": "i",
    "italic": "i",
    "s": "s",
    "strike": "s",
    "s2": "s",
    "strikeDouble": "s",
    "u": "u",
    "underline": "u",
    "u2": "u",
    "underlineDouble": "u",
    "sup": "sup",
    "sub": "sub",
    "code": "code",
    "kbd": "code",
    "note": "note",
}

_DISPLAY_ARG: dict[str, int] = {
    **dict.fromkeys(
        (
            "legroup",
            "deck",
            "cult",
            "boon",
            "reward",
            "vehicle",
            "vehupgrade",
            "object",
            "psionic",
            "recipe",
            "crochet",
            "charoption",
            "facility",
            "cite",
            "spellFluff",
            "creatureFluff",
            "itemFluff",
            "raceFluff",
            "classFluff",
            "backgroundFluff",
            "recipeFluff",
            "crochetFluff",
        ),
        2,
    ),
    "subclassFluff": 4,
    "card": 3,
    "quickref": 4,
    **dict.fromkeys(
        (
            "book",
            "adventure",
            "5etools",
            "5etoolsImg",
            "5etoolsAudio",
            "filter",
            "loader",
            "help",
            "tip",
            "color",
            "highlight",
            "font",
            "comic",
            "comicH1",
            "comicH2",
            "comicH3",
            "comicH4",
            "comicNote",
        ),
        0,
    ),
}
"""Known tags rendered as plain text: tag → display argument index (falls back to arg 0)."""

_STATBLOCK_TEXT = {
    "h": "Hit: ",
    "m": "Miss: ",
    "hom": "Hit or Miss: ",
    "actSaveSuccess": "Success:",
    "actSaveSuccessOrFail": "Failure or Success:",
    "actTrigger": "Trigger:",
}

_ORDINALS = [
    "zeroth",
    "first",
    "second",
    "third",
    "fourth",
    "fifth",
    "sixth",
    "seventh",
    "eighth",
    "ninth",
    "tenth",
    "eleventh",
    "twelfth",
]

_PROMPT_SHOWN = "(\U0001d45b)"
"""How upstream displays a `#$prompt_number…$#` dice variable."""
_PROMPT = re.compile(r"#\$prompt_number[^$]*\$#")
_TEMPLATE_LEFTOVER = re.compile(r"\{#|<\$|\{\{")
_SCHEME = re.compile(r"^[a-zA-Z]+:")
_URL_OK = re.compile(r"^https?://", re.IGNORECASE)
_DIE_FACES = re.compile(r"^(\d*)d(\d+)$", re.IGNORECASE)


def ordinal_suffix(number: int) -> str:
    """`1` → `1st`, `12` → `12th` (upstream `Parser.getOrdinalForm`)."""
    if number % 10 == 1 and number % 100 != 11:  # noqa: PLR2004 - English ordinal rules
        return f"{number}st"
    if number % 10 == 2 and number % 100 != 12:  # noqa: PLR2004
        return f"{number}nd"
    if number % 10 == 3 and number % 100 != 13:  # noqa: PLR2004
        return f"{number}rd"
    return f"{number}th"


def attack_tag_to_full(tags: str, *, is_roll: bool = False) -> str:
    """Port of `Renderer.attackTagToFull` (`mw` → `Melee Weapon Attack:`)."""
    groups = [list(g.strip()) for g in tags.lower().split(",") if g.strip()]
    if len(groups) > 1:
        seen = set(groups[-1])
        for i in range(len(groups) - 2, -1, -1):
            kept = [c for c in groups[i] if c not in seen]
            seen.update(groups[i])
            groups[i] = kept

    def render(group: list[str]) -> str:
        kind = next(
            (
                v
                for k, v in (("m", "Melee "), ("r", "Ranged "), ("g", "Magical "), ("a", "Area "))
                if k in group
            ),
            "",
        )
        method = next(
            (v for k, v in (("w", "Weapon "), ("s", "Spell "), ("p", "Power ")) if k in group), ""
        )
        return f"{kind}{method}"

    # Upstream joins "Melee " and "Ranged Weapon " with " or " (HTML hides the double space).
    prefix = " or ".join(part for g in groups if (part := render(g).strip()))
    head = f"{prefix} Attack" if prefix else "Attack"
    return f"{head} Roll:" if is_roll else f"{head}:"


def _bonus(value: int) -> str:
    return f"+{value}" if value >= 0 else str(value)


def _int_or_none(value: str) -> int | None:
    try:
        return int(value.strip())
    except ValueError:
        return None


def _parse_levels(value: str) -> tuple[int, ...]:
    levels: list[int] = []
    for part in value.split(","):
        lo, sep, hi = part.strip().partition("-")
        start, end = _int_or_none(lo), _int_or_none(hi) if sep else _int_or_none(lo)
        if start is None or end is None:
            continue
        levels.extend(range(start, end + 1))
    return tuple(sorted(set(levels)))


class InlineParser:
    """Parses upstream strings into spans and records findings."""

    def __init__(self) -> None:
        """Start with no findings."""
        self.findings: list[Finding] = []

    def note(self, kind: str, detail: str) -> None:
        """Record a finding."""
        self.findings.append(Finding(kind, detail))

    def parse(self, value: str) -> Inl:
        """Parse a string with inline tags."""
        spans: list[Span] = []
        for piece in split_by_tags(value):
            if piece.startswith("{@") and piece.endswith("}"):
                tag, args = split_first_space(piece[2:-1])
                spans.extend(self.tag(tag, args))
            elif piece.startswith("{="):
                msg = f"template variable left in text: {piece}"
                raise BuildError(msg)
            else:
                if _TEMPLATE_LEFTOVER.search(piece):
                    msg = f"template left in text: {piece!r}"
                    raise BuildError(msg)
                spans.append(piece)
        return merge_text(spans)

    def tag(self, tag: str, raw: str) -> Inl:  # noqa: PLR0911 - one branch per tag family
        """Render one tag (`tag` without `@`, `raw` = text after the first space)."""
        if tag in _FORMAT:
            return (Styled(_FORMAT[tag], self.parse(raw)),)
        args = [a.strip() for a in split_tag_by_pipe(raw)]
        if (target := link_target(tag, args)) is not None:
            return (PendingLink(target.ref.kind, target.ref.key, self.parse(target.display), tag),)
        if tag in _DISPLAY_ARG:
            return self._display(args, _DISPLAY_ARG[tag])
        if (dice := self._dice(tag, args)) is not None:
            return dice
        if (statblock := self._statblock(tag, args)) is not None:
            return (Styled("i", text(statblock)),)
        if (formatted := self._formatting(tag, raw, args)) is not None:
            return formatted
        if (plain := self._plain(tag, args)) is not None:
            return text(plain)
        self.note("unknown_tag", f"@{tag} {raw}".rstrip())
        return self._display(args, 0)

    def _display(self, args: list[str], index: int) -> Inl:
        value = args[index] if index < len(args) and args[index] else (args[0] if args else "")
        return self.parse(value)

    def _formatting(self, tag: str, raw: str, args: list[str]) -> Inl | None:
        first = args[0] if args else ""
        second = args[1] if len(args) > 1 else ""
        match tag:
            case "style":
                content = self.parse(split_tag_by_pipe(raw)[0] if raw else "")
                return (Styled("sc", content),) if "small-caps" in second else content
            case "link":
                url = second or first
                if not _SCHEME.match(url):
                    url = f"http://{url}"
                content = self.parse(first)
                return (Url(url, content),) if _URL_OK.match(url) else content
            case "footnote":
                return (*self.parse(first), Styled("note", self.parse(second)))
            case _:
                return None

    @staticmethod
    def _statblock(tag: str, args: list[str]) -> str | None:  # noqa: PLR0911 - one per tag
        first = args[0] if args else ""
        match tag:
            case _ if tag in _STATBLOCK_TEXT:
                return _STATBLOCK_TEXT[tag]
            case "atk":
                return attack_tag_to_full(first)
            case "atkr":
                return attack_tag_to_full(first, is_roll=True)
            case "actSave":
                return f"{ABILITY_FULL.get(first.lower(), first)} Saving Throw:"
            case "actSaveFail":
                number = _int_or_none(first)
                if number is None:
                    return "Failure:"
                word = _ORDINALS[number] if 0 <= number < len(_ORDINALS) else ordinal_suffix(number)
                return f"{word.title()} Failure:"
            case "actSaveFailBy":
                return f"Failure by {first} or More:"
            case "actResponse":
                return "Response—" if "d" in first else "Response:"
            case _:
                return None

    @staticmethod
    def _plain(tag: str, args: list[str]) -> str | None:
        first = args[0] if args else ""
        second = args[1] if len(args) > 1 else ""
        match tag:
            case "dc":
                return f"DC {second or first}"
            case "dcYourSpellSave":
                return first or "your spell save DC"
            case "hitYourSpellAttack":
                return first or "your spell attack modifier"
            case "area":
                flags = args[2] if len(args) > 2 else ""  # noqa: PLR2004 - name|id|flags
                return first if "x" in flags else f"{'A' if 'u' in flags else 'a'}rea {first}"
            case "unit":
                amount = _int_or_none(first)
                plural = args[2] if len(args) > 2 and args[2] else f"{second}s"  # noqa: PLR2004
                return plural if amount is not None and amount > 1 else second
            case _:
                return None

    # --- dice -------------------------------------------------------------------------------

    def _dice(self, tag: str, args: list[str]) -> Inl | None:
        handler = self._DICE_HANDLERS.get(tag)
        return None if handler is None else handler(self, args)

    def _display_text(self, value: str) -> Inl:
        value = value.replace("summonSpellLevel", "the spell's level")
        value = value.replace("summonClassLevel", "your class level")
        return self.parse(value)

    def _expr(self, raw: str) -> tuple[str | None, int | None, tuple[str, ...]]:
        parsed = parse_dice(raw)
        if parsed is None:
            self.note("dice_unparsed", raw)
            return None, None, ()
        return parsed.e, parsed.mul, parsed.alt

    def _sum_dice(self, args: list[str]) -> Inl:
        roll = args[0] if args else ""
        display = (
            args[1]
            if len(args) > 1 and args[1]
            else _PROMPT.sub(_PROMPT_SHOWN, roll.replace(";", "/"))
        )
        e, mul, alt = self._expr(roll)
        return (Dice(self._display_text(display), e=e, mul=mul, alt=alt),)

    def _d20_dice(self, args: list[str]) -> Inl:
        roll = args[0] if args else ""
        number = _int_or_none(roll)
        mod = _bonus(number) if number is not None else (roll if roll[:1] in "+-" else f"+{roll}")
        display = args[1] if len(args) > 1 and args[1] else mod
        e, _, _ = self._expr(f"1d20{mod}")
        return (Dice(self._display_text(display), e=e, mode="d20"),)

    def _chance(self, args: list[str]) -> Inl:
        value = args[0] if args else ""
        display = args[1] if len(args) > 1 and args[1] else f"{value} percent"
        return (Dice(self.parse(display), e="1d100", mode="chance", tgt=_int_or_none(value)),)

    def _recharge(self, args: list[str]) -> Inl:
        number = _int_or_none(args[0]) if args and args[0] else 6
        number = 6 if number is None else number
        flags = args[1] if len(args) > 1 else ""
        label = f"Recharge {number}" + ("\u20136" if number < 6 else "")  # noqa: PLR2004 - d6
        if "m" not in flags:
            label = f"({label})"
        return (Dice(text(label), e="1d6", mode="recharge", tgt=number),)

    def _ability(self, args: list[str]) -> Inl:
        parts = (args[0] if args else "").split()
        score = _int_or_none(" ".join(parts[1:])) or 0
        mod = _bonus(math.floor((score - 10) / 2))
        display = args[1] if len(args) > 1 and args[1] else f"{score} ({mod})"
        e, _, _ = self._expr(f"1d20{mod}")
        return (Dice(self.parse(display), e=e, mode="d20"),)

    def _check(self, args: list[str]) -> Inl:
        parts = (args[0] if args else "").split()
        raw_mod = " ".join(parts[1:])
        number = _int_or_none(raw_mod) if raw_mod else 0
        mod = _bonus(number) if number is not None else raw_mod
        display = args[1] if len(args) > 1 and args[1] else mod
        e, _, _ = self._expr(f"1d20{mod}")
        return (Dice(self.parse(display), e=e, mode="d20"),)

    def _scale(self, args: list[str]) -> Inl:
        base, levels, step = [*args, "", "", ""][:3]
        display = args[4] if len(args) > 4 and args[4] else step  # noqa: PLR2004
        e = normalize_sum(step)
        if e is None:
            self.note("dice_unparsed", step)
        base_e = normalize_sum(base.split(";")[0]) or base
        scale = Scale(base_e, _parse_levels(levels), e or step)
        return (Dice(self.parse(display), e=e, scale=scale),)

    def _coinflip(self, args: list[str]) -> Inl:
        display = args[0] if args and args[0] else "flip a coin"
        return (Dice(self.parse(display), e="1d2"),)

    _DICE_HANDLERS: ClassVar[Mapping[str, Callable[[InlineParser, list[str]], Inl]]] = {
        "dice": _sum_dice,
        "damage": _sum_dice,
        "autodice": _sum_dice,
        "hit": _d20_dice,
        "d20": _d20_dice,
        "initiative": _d20_dice,
        "chance": _chance,
        "recharge": _recharge,
        "ability": _ability,
        "savingThrow": _check,
        "skillCheck": _check,
        "scaledice": _scale,
        "scaledamage": _scale,
        "coinflip": _coinflip,
    }


def die_label_roll(label: str) -> str | None:
    """`d8`/`1d6`/`2d6` column label → normalized roll expression, else None."""
    match = _DIE_FACES.match(label.strip())
    if match is None:
        return None
    return f"{match[1] or 1}d{match[2]}"


def parse_inline(value: str) -> tuple[Inl, tuple[Finding, ...]]:
    """Parse one upstream string; returns the spans and the findings."""
    parser = InlineParser()
    return parser.parse(value), tuple(parser.findings)
