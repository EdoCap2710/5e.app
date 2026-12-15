"""Suggested characteristics of backgrounds: traits, ideals, bonds, flaws (data-format §11.6)."""

import re
from typing import Final

from fivee_pipeline.jsonutil import Json, JsonObj, get_text, list_of, obj_or_none, strings
from fivee_pipeline.ruledata.common import Scope, plain, tables_in, tags_in
from fivee_pipeline.ruledata.model import RuleObj, RuleValue, compact

TABLE_KEYS: Final = {
    "personality trait": "personalityTraits",
    "trait": "personalityTraits",
    "ideal": "ideals",
    "bond": "bonds",
    "flaw": "flaws",
}
"""Heading of a table's text column (lowercase) → key."""
ALIGNMENTS: Final = {
    "lawful": "lawful",
    "law": "lawful",
    "chaotic": "chaotic",
    "good": "good",
    "evil": "evil",
    "neutral": "neutral",
    "any": "any",
}
"""Word in the parentheses that end an ideal → alignment keyword."""
_SECTION: Final = re.compile(r"\bcharacteristics$", re.IGNORECASE)
_ENDING: Final = re.compile(r"^(?P<text>.*\S)\s*\((?P<word>\w+)\)$", re.DOTALL)
_ROLL_COLUMNS: Final = 2
"""Columns of a suggestion table: the die and the text."""


def _ideal(text: str) -> RuleObj:
    """An ideal without the alignment in its final parentheses, when they hold one."""
    match = _ENDING.match(text)
    alignment = ALIGNMENTS.get(match["word"].lower()) if match is not None else None
    if match is None or alignment is None:
        return {"text": text}
    return {"text": match["text"], "alignment": alignment}


def _rows(table: JsonObj) -> list[str] | None:
    """The texts of a suggestion table in die order, None when its die does not match its rows."""
    labels = strings(table.get("colLabels"))
    rows = [list_of(row) for row in list_of(table.get("rows"))]
    texts = [row[1] for row in rows if len(row) == _ROLL_COLUMNS]
    rolls = [str(row[0]) for row in rows if row]
    if (
        labels[0] != f"d{len(rows)}"
        or rolls != [str(n) for n in range(1, len(rows) + 1)]
        or len(texts) != len(rows)
    ):
        return None
    return [plain(text) for text in texts if isinstance(text, str)]


def _sections(value: Json) -> list[JsonObj]:
    """Sections called "… Characteristics", in reading order."""
    if isinstance(value, list):
        return [section for item in value for section in _sections(item)]
    obj = obj_or_none(value)
    if obj is None:
        return []
    if _SECTION.search(get_text(obj, "name")):
        return [obj]
    return _sections(obj.get("entries"))


def _borrowed(record: JsonObj, scope: Scope) -> RuleValue | None:
    """The background whose tables a "… Characteristics" section without tables links to."""
    links = {
        args
        for section in _sections(record.get("entries"))
        for paragraph in strings(section.get("entries"))
        for _, args in tags_in(paragraph, "background")
    }
    return scope.ref("background", links.pop(), "PHB") if len(links) == 1 else None


def characteristics(record: JsonObj, scope: Scope) -> RuleObj:
    """The suggestion tables of a background, or the background whose tables it refers to."""
    found: dict[str, list[RuleValue]] = {}
    for table in tables_in(record.get("entries")):
        labels = strings(table.get("colLabels"))
        key = TABLE_KEYS.get(labels[-1].lower()) if len(labels) == _ROLL_COLUMNS else None
        if key is None:
            continue
        texts = _rows(table)
        if texts is None or key in found:
            scope.notes.unparsed(f"suggestion table {get_text(table, 'caption') or labels[-1]!r}")
            continue
        found[key] = [_ideal(text) if key == "ideals" else text for text in texts]
    if not found:
        return compact({"tablesOf": _borrowed(record, scope)})
    return compact({key: found.get(key) for key in dict.fromkeys(TABLE_KEYS.values())})
