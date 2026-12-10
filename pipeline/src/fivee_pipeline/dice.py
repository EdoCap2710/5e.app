"""Dice expression grammar (data-format §4.7).

`sum := term (("+"|"-") term)*`, `term := COUNT "d" FACES | INT`, ASCII, no spaces, explicit count.
"""

import re
from dataclasses import dataclass

_TERM = r"(?:\d*d\d+|\d+)"
_SUM = re.compile(rf"{_TERM}(?:[+-]{_TERM})*")
_THOUSANDS = re.compile(r"(?<=\d),(?=\d{3}(?!\d))")
_MULTIPLIER = re.compile(r"^(?P<sum>.+?)[\u00d7x*](?P<mul>\d+)$")
_IMPLICIT_COUNT = re.compile(r"(?<!\d)d(?=\d)")


@dataclass(frozen=True, slots=True)
class DiceExpr:
    """A parsed dice expression: `e` times `mul`, with `;`-separated alternatives."""

    e: str
    mul: int | None = None
    alt: tuple[str, ...] = ()


def normalize_sum(raw: str) -> str | None:
    """Normalize one sum (`D8` → `1d8`, `2d6 + 3` → `2d6+3`); None if it is not a plain sum."""
    value = _THOUSANDS.sub("", raw.lower().replace(" ", "").replace("\u2212", "-"))
    value = _IMPLICIT_COUNT.sub("1d", value)
    return value if _SUM.fullmatch(value) else None


def _strip_parens(value: str) -> str:
    if value.startswith("(") and value.endswith(")"):
        return value[1:-1]
    return value


def parse_dice(raw: str) -> DiceExpr | None:
    """Parse an upstream dice argument; None when it is not rollable (variables, prompts…)."""
    first, *rest = raw.split(";")
    compact = _THOUSANDS.sub("", first.lower().replace(" ", ""))
    mul: int | None = None
    if match := _MULTIPLIER.match(compact):
        compact = _strip_parens(match["sum"])
        mul = int(match["mul"])
    e = normalize_sum(compact)
    if e is None:
        return None
    alts: list[str] = []
    for alt in rest:
        parsed = normalize_sum(alt)
        if parsed is None:
            return None
        alts.append(parsed)
    return DiceExpr(e, mul, tuple(alts))
