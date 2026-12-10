"""The `fivee build` pipeline: load upstream files, build every category, write the database."""

from dataclasses import dataclass
lazy from collections.abc import Sequence
lazy from pathlib import Path

from fivee_pipeline.assemble import BuildInfo, Tables, assemble
from fivee_pipeline.build_db import write_outputs
from fivee_pipeline.categories import discover
from fivee_pipeline.category import BuildContext, Category, Reader
from fivee_pipeline.sources import SourceCatalog, build_catalog, parse_parser_js
lazy from fivee_pipeline.model import Entry

BOOKS_PATH = "data/books.json"
ADVENTURES_PATH = "data/adventures.json"
PARSER_JS_PATH = "js/parser.js"


def load_catalog(reader: Reader) -> SourceCatalog:
    """Read the source catalog from `books.json`, `adventures.json` and `js/parser.js`."""
    reader.prefetch([BOOKS_PATH, ADVENTURES_PATH, PARSER_JS_PATH])
    return build_catalog(
        reader.read_json(BOOKS_PATH),
        reader.read_json(ADVENTURES_PATH),
        parse_parser_js(reader.read_text(PARSER_JS_PATH)),
    )


def build_entries(
    reader: Reader, categories: Sequence[Category], catalog: SourceCatalog
) -> list[Entry]:
    """Load and build every category."""
    ctx = BuildContext(sources=catalog)
    entries: list[Entry] = []
    for category in categories:
        entries.extend(category.build(category.load(reader), ctx))
    return entries


@dataclass(frozen=True, slots=True)
class BuildResult:
    """What a build produced."""

    tables: Tables
    db_path: Path
    report_path: Path


def run_build(
    reader: Reader,
    db_path: Path,
    report_dir: Path,
    info: BuildInfo,
    categories: Sequence[Category] | None = None,
) -> BuildResult:
    """Build the database at `db_path` (build id beside it, manifest and report in `report_dir`)."""
    catalog = load_catalog(reader)
    entries = build_entries(reader, discover() if categories is None else categories, catalog)
    tables = assemble(entries, catalog, info)
    report_path = write_outputs(tables, info, db_path, report_dir)
    return BuildResult(tables, db_path, report_path)
