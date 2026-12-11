"""Whole build of the rules and reference kinds: counts, reprints across files and facet rows."""

import sqlite3
lazy from pathlib import Path

import pytest

from conftest import BUILD_INFO
from fivee_pipeline.build import run_build
from fivee_pipeline.build_db import OutputPaths
from fivee_pipeline.categories import deities, languages, rules, tables, traps
from fivee_pipeline.fetch import UpstreamFiles

CATEGORIES = (
    rules.CATEGORY,
    languages.CATEGORY,
    deities.CATEGORY,
    tables.CATEGORY,
    traps.CATEGORY,
)


@pytest.fixture
def db(upstream_root: Path, tmp_path: Path) -> sqlite3.Connection:
    reader = UpstreamFiles(upstream_root, "v2.42.0")
    paths = OutputPaths(tmp_path / "5e.sqlite", tmp_path / "report")
    result = run_build(reader, paths, BUILD_INFO, CATEGORIES)
    return sqlite3.connect(result.db_path)


def test_build_counts_per_kind(db):
    counts = dict(db.execute("SELECT kind, count(*) FROM entry GROUP BY kind"))
    assert counts == {
        "variantrule": 6,
        "action": 6,
        "skill": 2,
        "sense": 1,
        "language": 4,
        "deity": 5,
        "table": 4,
        "trap": 5,
        "hazard": 4,
    }


def test_build_resolves_reprints_between_files(db):
    rows = db.execute(
        "SELECT o.id, n.id FROM reprint r JOIN entry o ON o.pk = r.old_pk "
        "JOIN entry n ON n.pk = r.new_pk WHERE o.kind = 'variantrule' ORDER BY o.id"
    ).fetchall()
    assert rows == [
        ("variantrule:alien technology|dmg", "variantrule:alien technology|xdmg"),
        ("variantrule:diagonals|dmg", "variantrule:diagonal movement|xdmg"),
    ]


def test_build_indexes_deity_facets(db):
    rows = db.execute(
        "SELECT e.id FROM entry e JOIN entry_facet f ON f.entry_pk = e.pk "
        "WHERE f.key = 'pantheon' AND f.value = 'Faerûnian' ORDER BY e.id"
    ).fetchall()
    assert rows == [("deity:amaunator|faerûnian|frhof",), ("deity:myrkul|faerûnian|scag",)]
