"""Source books: names, dates, groups and the edition rule (data-format §2.4, `source` table)."""

import re
from dataclasses import dataclass
lazy from collections.abc import Mapping

from fivee_pipeline.jsonutil import Json, JsonObj, get_text, objects
lazy from fivee_pipeline.model import Edition

EDITION_CUTOFF = "2024-09-17"
"""Publication date of XPHB: sources published on or after it are 2024 (§2.4)."""

_VALUE = r'(?P<value>"[^"]*"|`[^`]*`|Parser\.\w+)'
_CONST = re.compile(rf"^Parser\.(?P<name>\w+)\s*=\s*{_VALUE}\s*;", re.MULTILINE)
_MAP = re.compile(
    rf"^Parser\.(?P<table>SOURCE_JSON_TO_(?:FULL|ABV|DATE))\[Parser\.(?P<key>\w+)\]\s*=\s*{_VALUE}\s*;",
    re.MULTILINE,
)
_TEMPLATE_VAR = re.compile(r"\$\{Parser\.(\w+)\}")


@dataclass(frozen=True, slots=True)
class SourceInfo:
    """What is known about one upstream source."""

    id: str
    name: str
    abbreviation: str
    published: str | None
    group: str
    is_adventure: bool

    @property
    def edition(self) -> Edition:
        """Edition by the date rule; undated sources are 2014."""
        published = self.published or ""
        return "2024" if published >= EDITION_CUTOFF else "2014"


@dataclass(frozen=True, slots=True)
class ParserTables:
    """Source tables read from upstream `js/parser.js`."""

    full: Mapping[str, str]
    abv: Mapping[str, str]
    date: Mapping[str, str]


def parse_parser_js(source: str) -> ParserTables:
    """Read `Parser.SOURCE_JSON_TO_FULL/ABV/DATE` from `js/parser.js`.

    Values may be string literals, template literals using `${Parser.X}` or `Parser.X`
    references to string constants; anything else is ignored.
    """
    consts: dict[str, str] = {}

    def evaluate(value: str) -> str | None:
        if value.startswith("Parser."):
            return consts.get(value.removeprefix("Parser."))
        return _TEMPLATE_VAR.sub(lambda m: consts.get(m[1], m[0]), value[1:-1])

    for m in _CONST.finditer(source):
        if (value := evaluate(m["value"])) is not None:
            consts[m["name"]] = value
    tables: dict[str, dict[str, str]] = {
        "SOURCE_JSON_TO_FULL": {},
        "SOURCE_JSON_TO_ABV": {},
        "SOURCE_JSON_TO_DATE": {},
    }
    for m in _MAP.finditer(source):
        key, value = consts.get(m["key"]), evaluate(m["value"])
        if key is not None and value is not None:
            tables[m["table"]][key] = value
    return ParserTables(
        tables["SOURCE_JSON_TO_FULL"], tables["SOURCE_JSON_TO_ABV"], tables["SOURCE_JSON_TO_DATE"]
    )


def _date(value: str | None) -> str | None:
    return None if value is None else value[:10] or None


@dataclass(frozen=True, slots=True)
class SourceCatalog:
    """Every source known from `books.json`, `adventures.json` and `parser.js`."""

    sources: Mapping[str, SourceInfo]

    def get(self, source_id: str) -> SourceInfo:
        """Info for a source; unknown sources fall back to their id, undated, group 'other'."""
        found = self.sources.get(source_id)
        if found is not None:
            return found
        return SourceInfo(source_id, source_id, source_id, None, "other", is_adventure=False)

    def edition(self, source_id: str) -> Edition:
        """Edition of a source by the date rule."""
        return self.get(source_id).edition


def build_catalog(books: Json, adventures: Json, parser: ParserTables) -> SourceCatalog:
    """Merge `books.json`, `adventures.json` and the `parser.js` tables into a catalog."""
    out: dict[str, SourceInfo] = {}

    def add(record: JsonObj, *, is_adventure: bool) -> None:
        source_id = get_text(record, "source") or get_text(record, "id")
        if not source_id:
            return
        out[source_id] = SourceInfo(
            id=source_id,
            name=get_text(record, "name") or parser.full.get(source_id) or source_id,
            abbreviation=parser.abv.get(source_id) or source_id,
            published=_date(get_text(record, "published")) or _date(parser.date.get(source_id)),
            group=get_text(record, "group") or "other",
            is_adventure=is_adventure,
        )

    for book in objects(books.get("book") if isinstance(books, dict) else None):
        add(book, is_adventure=False)
    for adventure in objects(adventures.get("adventure") if isinstance(adventures, dict) else None):
        add(adventure, is_adventure=True)
    for source_id in parser.full.keys() | parser.date.keys() | parser.abv.keys():
        if source_id in out:
            continue
        out[source_id] = SourceInfo(
            id=source_id,
            name=parser.full.get(source_id) or source_id,
            abbreviation=parser.abv.get(source_id) or source_id,
            published=_date(parser.date.get(source_id)),
            group="other",
            is_adventure=False,
        )
    return SourceCatalog(out)


def entity_edition(record: JsonObj, source: str, catalog: SourceCatalog) -> Edition:
    """Edition of an upstream record: its `edition` field, else its source date (§2.4)."""
    match get_text(record, "edition"):
        case "classic":
            return "2014"
        case "one":
            return "2024"
        case _:
            return catalog.edition(source)
