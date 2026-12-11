"""Helpers shared by the tests of the rules and reference kinds."""

lazy from collections.abc import Callable

from conftest import FIXTURES, fixture
from fivee_pipeline.category import BuildContext, RawFiles
from fivee_pipeline.plaintext import inl_text
from fivee_pipeline.sources import build_catalog, parse_parser_js
lazy from fivee_pipeline.body import Header
lazy from fivee_pipeline.model import Entry


def build_context() -> BuildContext:
    """A build context with the fixture source catalog."""
    parser = parse_parser_js((FIXTURES / "parser.js").read_text())
    return BuildContext(build_catalog(fixture("books.json"), fixture("adventures.json"), parser))


def fields(header: Header) -> dict[str, str]:
    """Header fields as plain text by key."""
    return {f.k: inl_text(f.v) for f in header.fields}


def entries_of(
    files: dict[str, str], build: Callable[[RawFiles, BuildContext], list[Entry]]
) -> dict[str, Entry]:
    """Build a category from fixture files (repository path → fixture name), entries by id."""
    loaded = {path: fixture(name) for path, name in files.items()}
    return {e.id: e for e in build(loaded, build_context())}
