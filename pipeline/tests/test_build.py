"""Integration: build a database from the fixture tree (no network) and query it."""

import base64
import json
import sqlite3
from compression import zstd

import pytest

from fivee_pipeline.fetch import UpstreamFiles
from fivee_pipeline.jsoncolumns import DICTIONARY_SIZE, decompress
from fivee_pipeline.schema import SCHEMA_VERSION
lazy from fivee_pipeline.build import BuildResult

CORE_KINDS = {
    "class": 1,
    "classfeature": 16,
    "condition": 2,
    "disease": 1,
    "optfeature": 5,
    "spell": 5,
    "status": 2,
    "subclass": 3,
    "subclassfeature": 8,
}
"""Entry counts of the kinds this test file's fixtures were chosen for."""
CORE_SOURCES = {"DMG": "2014", "PHB": "2014", "XGE": "2014", "XPHB": "2024"}


@pytest.fixture
def db(built: BuildResult):
    conn = sqlite3.connect(built.db_path)
    yield conn
    conn.close()


def name_search(db: sqlite3.Connection, query: str) -> list[str]:
    rows = db.execute(
        "SELECT e.id FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid "
        "WHERE entry_fts MATCH ? ORDER BY length(e.name), e.id",
        (query,),
    )
    return [r[0] for r in rows]


def test_schema_has_contract_tables_and_no_room_master(db):
    names = {
        r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type IN ('table', 'index')")
    }
    expected = {"entry", "entry_fts", "entry_facet", "reprint", "link", "source", "meta"}
    assert expected <= names
    assert "room_master_table" not in names
    assert db.execute("PRAGMA user_version").fetchone() == (SCHEMA_VERSION,)
    assert db.execute("PRAGMA journal_mode").fetchone() == ("delete",)
    assert db.execute("PRAGMA page_size").fetchone() == (4096,)


def test_entry_counts(built, db):
    counts = built.tables.counts
    assert {kind: counts[kind] for kind in CORE_KINDS} == CORE_KINDS
    assert db.execute("SELECT count(*) FROM entry").fetchone() == (sum(counts.values()),)


def test_fts_prefix_search_finds_fireball(db):
    spells = [i for i in name_search(db, "name:fire*") if i.startswith("spell:")]
    assert spells == ["spell:fireball|phb", "spell:fireball|xphb"]


def test_fts_body_search_and_diacritics(db):
    assert "spell:chaos bolt|xge" in name_search(db, "warbling*")
    assert "spell:fireball|xphb" in name_search(db, "sorcerer*")


def test_reprint_rows(db):
    rows = db.execute(
        "SELECT o.id, n.id FROM reprint r JOIN entry o ON o.pk = r.old_pk "
        "JOIN entry n ON n.pk = r.new_pk ORDER BY o.id"
    ).fetchall()
    assert ("spell:fireball|phb", "spell:fireball|xphb") in rows
    assert ("condition:blinded|phb", "condition:blinded|xphb") in rows
    assert ("status:concentration|phb", "status:concentration|xphb") in rows


def test_display_rule_hides_old_fireball_in_2024_mode(db):
    query = (
        "SELECT e.id FROM entry e WHERE e.kind = 'spell' AND e.name = 'Fireball' AND NOT EXISTS ("
        "SELECT 1 FROM reprint r JOIN entry n ON n.pk = r.new_pk WHERE r.old_pk = e.pk "
        "AND n.source IN ('PHB', 'XPHB'))"
    )
    assert db.execute(query).fetchall() == [("spell:fireball|xphb",)]


def test_links_resolve_to_built_kinds(db):
    rows = db.execute(
        "SELECT f.id, t.id FROM link l JOIN entry f ON f.pk = l.from_pk "
        "JOIN entry t ON t.pk = l.to_pk WHERE f.id = 'spell:earthquake|phb'"
    ).fetchall()
    assert ("spell:earthquake|phb", "condition:prone|phb") not in rows
    assert ("spell:earthquake|phb", "status:concentration|phb") in rows


def dictionary(db: sqlite3.Connection) -> bytes:
    (text,) = db.execute("SELECT value FROM meta WHERE key = 'json_dictionary'").fetchone()
    return base64.b64decode(text)


def test_json_dictionary_fills_the_deflate_window(db):
    assert len(dictionary(db)) == DICTIONARY_SIZE


def test_body_header_and_facets_are_compressed_json(db):
    header, facets, body, subtitle = db.execute(
        "SELECT header, facets, body, subtitle FROM entry WHERE id = 'spell:fireball|xphb'"
    ).fetchone()
    zdict = dictionary(db)
    assert subtitle == "Level 3 Evocation"
    assert all(isinstance(v, bytes) for v in (header, facets, body))
    assert json.loads(decompress(header, zdict))["fields"][0] == {"k": "time", "v": ["Action"]}
    assert json.loads(decompress(facets, zdict))["ritual"] is False
    blocks = json.loads(decompress(body, zdict))["blocks"]
    assert {"t": "dice", "c": ["8d6"], "e": "8d6"} in blocks[0]["c"]
    assert json.loads(decompress(body, zdict))["images"][0]["path"] == "spells/XPHB/Fireball.webp"


def test_monster_header_keeps_its_token(db):
    (header,) = db.execute("SELECT header FROM entry WHERE id = 'monster:balor|mm'").fetchone()
    path = json.loads(decompress(header, dictionary(db)))["token"]
    assert path == "bestiary/tokens/MM/Balor.webp"


def test_fts_stores_no_content(db):
    tables = {r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type = 'table'")}
    assert "entry_fts_content" not in tables
    assert "entry_fts_docsize" not in tables


def test_fts_body_skips_numbers_but_names_keep_them(db):
    # Fireball deals 8d6 damage; numbers are not indexed in the body.
    assert "spell:fireball|xphb" not in name_search(db, "body:8d6")
    assert "spell:fireball|xphb" in name_search(db, "body:evocation")


def test_facet_rows(db):
    rows = db.execute(
        "SELECT f.key, f.value, f.num FROM entry_facet f JOIN entry e ON e.pk = f.entry_pk "
        "WHERE e.id = 'spell:fireball|xphb' AND f.key IN ('level', 'ritual', 'classes') "
        "ORDER BY f.key, f.value"
    ).fetchall()
    assert rows == [
        ("classes", "evoker", None),
        ("classes", "mage", None),
        ("classes", "sorcerer", None),
        ("classes", "wizard", None),
        ("level", "3", 3.0),
    ]


def test_only_true_booleans_have_facet_rows(db):
    values = {r[0] for r in db.execute("SELECT DISTINCT value FROM entry_facet WHERE num = 1")}
    assert "true" in values
    assert db.execute("SELECT count(*) FROM entry_facet WHERE value = 'false'").fetchone() == (0,)


def test_source_and_meta_rows(built, db):
    sources = dict(db.execute("SELECT id, edition FROM source").fetchall())
    assert {s: sources[s] for s in CORE_SOURCES} == CORE_SOURCES
    meta = dict(db.execute("SELECT key, value FROM meta").fetchall())
    assert meta["schema_version"] == str(SCHEMA_VERSION)
    assert meta["build_id"] == "20261210190000"
    assert meta["data_version"] == "v2.42.0+20261210190000"
    assert meta["entry_count"] == str(sum(built.tables.counts.values()))
    assert meta["image_base_url"].endswith("/5etools-img/v2.42.0/")


@pytest.mark.usefixtures("built")
def test_assets_folder_holds_only_the_compressed_database_and_build_id(tmp_path):
    assets = tmp_path / "assets"
    assert sorted(p.name for p in assets.iterdir()) == ["5e.sqlite.build_id", "5e.sqlite.zst"]
    assert (assets / "5e.sqlite.build_id").read_text().strip() == "20261210190000"


def test_bundled_asset_is_the_release_file(built, tmp_path):
    bundled = (tmp_path / "assets" / "5e.sqlite.zst").read_bytes()
    assert bundled == (built.report_path.parent / "5e.sqlite.zst").read_bytes()
    assert zstd.decompress(bundled) == built.db_path.read_bytes()


def test_manifest_and_report_go_to_the_report_dir(built):
    report_dir = built.report_path.parent
    manifest = json.loads((report_dir / "manifest.json").read_text())
    assert manifest["schema_version"] == SCHEMA_VERSION
    assert manifest["build_id"] == 20261210190000
    assert manifest["db"]["size"] == built.db_path.stat().st_size
    assert len(manifest["db"]["sha256"]) == 64
    report = json.loads(built.report_path.read_text())
    assert built.report_path.name == "build-report.json"
    assert report["counts"]["spell"] == 5
    types = {i["type"] for i in report["issues"]}
    assert "unknown_tag" not in types
    assert "unknown_entry_type" not in types


def test_offline_reader_refuses_missing_files(tmp_path):
    reader = UpstreamFiles(tmp_path, "v2.42.0")
    with pytest.raises(FileNotFoundError, match="not available offline"):
        reader.read_json("data/missing.json")


def test_ordinary_tables_pass_integrity_check(db):
    # The whole-file check flags the external-content FTS index by design (§3.1).
    tables = [
        r[0]
        for r in db.execute(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND sql NOT LIKE 'CREATE VIRTUAL%'"
        )
    ]
    assert "entry" in tables
    for table in tables:
        assert db.execute(f"PRAGMA integrity_check({table})").fetchall() == [("ok",)], table
