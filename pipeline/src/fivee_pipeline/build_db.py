"""Writes the SQLite database, its build id file, `manifest.json` and the build report."""

import hashlib
import sqlite3
from dataclasses import astuple
lazy from collections.abc import Iterator
lazy from pathlib import Path

from fivee_pipeline.assemble import BuildInfo, EntryRow, Tables, report_json
from fivee_pipeline.jsoncolumns import compress, dictionary_text, train_dictionary
from fivee_pipeline.jsonutil import Json, dumps_compact
from fivee_pipeline.schema import JSON_DICTIONARY_KEY, SCHEMA_VERSION, STATEMENTS

type _StoredEntry = tuple[
    int, str, str, str, str, int | None, str, str | None, str | None, int, bytes, bytes, bytes
]


def _stored_entries(rows: list[EntryRow], dictionary: bytes) -> Iterator[_StoredEntry]:
    """`entry` rows with the JSON columns compressed (§3.5)."""
    for r in rows:
        yield (
            r.pk, r.id, r.kind, r.name, r.source, r.page, r.edition, r.parent_id, r.subtitle,
            r.flags,
            compress(r.header, dictionary),
            compress(r.facets, dictionary),
            compress(r.body, dictionary),
        )  # fmt: skip


def entry_dictionary(rows: list[EntryRow]) -> bytes:
    """The shared dictionary of the JSON columns, trained on the rows in `pk` order."""
    return train_dictionary(
        [r.header.encode() for r in rows],
        [r.facets.encode() for r in rows],
        [r.body.encode() for r in rows],
    )


def write_database(tables: Tables, path: Path) -> None:
    """Create the database at `path` atomically (written to a temporary file, then renamed).

    The JSON columns are compressed here, and their dictionary is added to `meta` (§3.5).
    """
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_name(f"{path.name}.tmp")
    tmp.unlink(missing_ok=True)
    conn = sqlite3.connect(tmp, isolation_level=None)
    try:
        conn.execute("PRAGMA page_size = 4096")
        conn.execute("PRAGMA journal_mode = DELETE")
        conn.execute("BEGIN")
        for statement in STATEMENTS:
            conn.execute(statement)
        dictionary = entry_dictionary(tables.entries)
        conn.executemany(
            "INSERT INTO entry (pk, id, kind, name, source, page, edition, parent_id, subtitle, "
            "flags, header, facets, body) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            _stored_entries(tables.entries, dictionary),
        )
        # External content (`content=entry`): only the index is stored, from these texts.
        conn.executemany("INSERT INTO entry_fts (docid, name, body) VALUES (?, ?, ?)", tables.fts)
        conn.executemany(
            "INSERT INTO entry_facet (entry_pk, key, value, num) VALUES (?, ?, ?, ?)",
            tables.facets,
        )
        conn.executemany("INSERT INTO reprint (old_pk, new_pk) VALUES (?, ?)", tables.reprints)
        conn.executemany("INSERT INTO link (from_pk, to_pk) VALUES (?, ?)", tables.links)
        conn.executemany(
            "INSERT INTO source (id, name, abbreviation, edition, published, group_name, "
            "is_adventure, entry_count) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            (astuple(row) for row in tables.sources),
        )
        meta = {**tables.meta, JSON_DICTIONARY_KEY: dictionary_text(dictionary)}
        conn.executemany("INSERT INTO meta (key, value) VALUES (?, ?)", meta.items())
        conn.execute("INSERT INTO entry_fts(entry_fts) VALUES('optimize')")
        conn.execute(f"PRAGMA user_version = {SCHEMA_VERSION:d}")
        conn.execute("COMMIT")
        conn.execute("ANALYZE")
        conn.execute("VACUUM")
    finally:
        conn.close()
    tmp.replace(path)


def sha256_of(path: Path) -> str:
    """Hex SHA-256 of a file."""
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def manifest_json(tables: Tables, info: BuildInfo, db_path: Path) -> Json:
    """`manifest.json` for a local build (§8.1); the `file` part is added when publishing."""
    counts: dict[str, Json] = dict(tables.counts.items())
    return {
        "schema_version": SCHEMA_VERSION,
        "build_id": info.build_id,
        "data_version": info.data_version,
        "upstream_tag": info.upstream_tag,
        "built_at": info.built_at_iso,
        "db": {"size": db_path.stat().st_size, "sha256": sha256_of(db_path)},
        "counts": counts,
    }


def write_outputs(tables: Tables, info: BuildInfo, db_path: Path, report_dir: Path) -> Path:
    """Write the database and its build id file, then the manifest and report to `report_dir`.

    Only the database and `<db>.build_id` belong in the app assets; the manifest and the report
    stay in the build directory (the release step publishes the manifest). Returns the report path.
    """
    write_database(tables, db_path)
    (db_path.parent / f"{db_path.name}.build_id").write_text(f"{info.build_id}\n", encoding="utf-8")
    report_dir.mkdir(parents=True, exist_ok=True)
    (report_dir / "manifest.json").write_text(
        dumps_compact(manifest_json(tables, info, db_path)) + "\n", encoding="utf-8"
    )
    report_path = report_dir / "build-report.json"
    report_path.write_text(
        dumps_compact(report_json(tables, info.upstream_tag)) + "\n", encoding="utf-8"
    )
    return report_path
