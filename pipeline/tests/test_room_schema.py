"""The pipeline DDL must match the app's exported Room schema exactly (data-format §3.1)."""

import json
import sqlite3
from pathlib import Path

import pytest

from fivee_pipeline.schema import SCHEMA_VERSION, STATEMENTS

ROOM_SCHEMA = (
    Path(__file__).resolve().parents[2]
    / "android/core/data/schemas/io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabase"
    / f"{SCHEMA_VERSION}.json"
)
CONTRACT_SQL = (
    Path(__file__).resolve().parents[2]
    / f"android/core/data/src/androidTest/assets/contract-schema-v{SCHEMA_VERSION}.sql"
)


def room_statements() -> list[tuple[str, str, str]]:
    """(type, name, createSql with the table name substituted) for every Room table and index."""
    database = json.loads(ROOM_SCHEMA.read_text())["database"]
    assert database["version"] == SCHEMA_VERSION
    out: list[tuple[str, str, str]] = []
    for entity in database["entities"]:
        table = entity["tableName"]
        out.append(("table", table, entity["createSql"].replace("${TABLE_NAME}", table)))
        out.extend(
            ("index", index["name"], index["createSql"].replace("${TABLE_NAME}", table))
            for index in entity.get("indices", [])
        )
    return out


def stored(sql: str) -> str:
    """The form SQLite keeps in `sqlite_master` (it drops `IF NOT EXISTS`)."""
    return sql.replace(" IF NOT EXISTS", "", 1)


def test_schema_statements_equal_room_create_sql():
    assert sorted(STATEMENTS) == sorted(sql for _, _, sql in room_statements())


def test_app_contract_sql_is_the_pipeline_ddl():
    """The androidTest asset that builds contract databases on a device uses this DDL."""
    expected = [*STATEMENTS, f"PRAGMA user_version = {SCHEMA_VERSION}"]
    assert CONTRACT_SQL.read_text().rstrip(";\n").split(";\n") == expected


@pytest.fixture
def built_master(built) -> dict[tuple[str, str], str]:
    conn = sqlite3.connect(built.db_path)
    try:
        rows = conn.execute("SELECT type, name, sql FROM sqlite_master WHERE sql IS NOT NULL")
        return {(kind, name): sql for kind, name, sql in rows}
    finally:
        conn.close()


def test_built_database_matches_room_schema(built_master):
    expected = {(kind, name): stored(sql) for kind, name, sql in room_statements()}
    actual = {
        key: sql
        for key, sql in built_master.items()
        if not key[1].startswith(("sqlite_", "entry_fts_"))
    }
    assert actual == expected


def test_built_database_has_no_room_master_table(built_master):
    assert ("table", "room_master_table") not in built_master
