"""Publish gates: checks a build must pass before its release is created (data-format §8.4).

Each gate returns a list of failure messages; an empty list means it passed. `count_failures` and
`report_failures` are pure; the others read the database or the release files.
"""

import hashlib
import sqlite3
from compression import zstd
from dataclasses import dataclass
from typing import Final
lazy from collections.abc import Mapping
lazy from pathlib import Path

from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    as_obj,
    get_int,
    get_str,
    obj_or_none,
    objects,
    parse_json,
)
from fivee_pipeline.package import file_digest
from fivee_pipeline.release import DB_ASSET, release_tag
from fivee_pipeline.schema import SCHEMA_VERSION

BLOCKING_ISSUES: Final = frozenset({"unknown_tag", "unknown_entry_type", "unresolved_link"})
"""Build report issue types that stop a release (the other types are reported only)."""

MAX_COUNT_DROP: Final = 0.10
"""A kind may lose at most this fraction of its entries compared with the previous release."""


@dataclass(frozen=True, slots=True)
class GateResult:
    """Outcome of one gate."""

    name: str
    failures: tuple[str, ...]


def _first_alnum(name: str) -> str | None:
    return next((c for c in name if c.isalnum()), None)


def search_index_failures(conn: sqlite3.Connection) -> list[str]:
    """Check `entry_fts` without the FTS4 `'integrity-check'` command.

    That command always reports this index as malformed (§3.1): it compares the index with the
    compressed `entry.body`, which is not the indexed text. Instead the whole index is read
    through `fts4aux` (corruption raises an error) and every entry must be found again by a
    prefix query on the first letter or digit of its name (an empty or partial index fails).
    """
    try:
        conn.execute(
            "CREATE VIRTUAL TABLE IF NOT EXISTS temp.fts_terms USING fts4aux(main, entry_fts)"
        )
        (terms,) = conn.execute("SELECT count(*) FROM temp.fts_terms").fetchone()
        entries = {
            pk: first
            for pk, name in conn.execute("SELECT pk, name FROM entry")
            if (first := _first_alnum(name)) is not None
        }
        query = " OR ".join(f"name:{c}*" for c in sorted(set(entries.values())))
        found = {
            row[0]
            for row in conn.execute("SELECT docid FROM entry_fts WHERE entry_fts MATCH ?", (query,))
        }
    except sqlite3.DatabaseError as error:
        return [f"entry_fts: cannot be read ({error})"]
    failures: list[str] = []
    if terms == 0:
        failures.append("entry_fts: the index has no terms")
    missing = sorted(set(entries) - found)
    if missing:
        failures.append(
            f"entry_fts: {len(missing)} entries are not in the index (pk {missing[:5]})"
        )
    return failures


def integrity_failures(db_path: Path) -> list[str]:
    """Per-table `PRAGMA integrity_check(<table>)` plus the check of the search index.

    The whole-database check cannot be used: it reports the external-content FTS index as
    malformed by design (§3.1), so every ordinary table is checked on its own, and the index is
    checked by `search_index_failures`.
    """
    failures: list[str] = []
    conn = sqlite3.connect(db_path)
    try:
        tables = [
            row[0]
            for row in conn.execute(
                "SELECT name FROM sqlite_master WHERE type = 'table' "
                "AND sql NOT LIKE 'CREATE VIRTUAL%' ORDER BY name"
            )
        ]
        for table in tables:
            quoted = table.replace('"', '""')
            rows = conn.execute(f'PRAGMA integrity_check("{quoted}")').fetchall()
            if rows != [("ok",)]:
                failures.append(f"table {table}: {'; '.join(str(r[0]) for r in rows)}")
        failures.extend(search_index_failures(conn))
    finally:
        conn.close()
    return failures


def report_failures(report: Json) -> list[str]:
    """Blocking issues of a `build-report.json` (§7): one message per issue type that occurs."""
    counts: dict[str, int] = {}
    examples: dict[str, str] = {}
    for issue in objects(as_obj(report, "build report").get("issues")):
        issue_type = get_str(issue, "type") or "?"
        if issue_type in BLOCKING_ISSUES:
            counts[issue_type] = counts.get(issue_type, 0) + 1
            examples.setdefault(issue_type, f"{get_str(issue, 'id')}: {get_str(issue, 'detail')}")
    return [f"{n} x {t} (first: {examples[t]})" for t, n in sorted(counts.items())]


def manifest_counts(manifest: Json) -> dict[str, int]:
    """The per-kind entry counts of a manifest; `ValueError` when they are missing or malformed."""
    raw = obj_or_none(as_obj(manifest, "manifest").get("counts"))
    if raw is None:
        msg = "manifest has no counts object"
        raise ValueError(msg)
    counts: dict[str, int] = {}
    for kind, value in raw.items():
        count = get_int(raw, kind)
        if count is None or count < 0:
            msg = f"manifest count of {kind!r} is not a non-negative integer: {value!r}"
            raise ValueError(msg)
        counts[kind] = count
    return counts


def count_failures(current: Mapping[str, int], previous: Mapping[str, int]) -> list[str]:
    """Kinds that disappeared or lost more than `MAX_COUNT_DROP` of their entries."""
    failures: list[str] = []
    for kind, before in sorted(previous.items()):
        after = current.get(kind)
        if after is None:
            if before > 0:
                failures.append(f"kind {kind} disappeared (was {before})")
        elif after < before * (1 - MAX_COUNT_DROP):
            failures.append(
                f"kind {kind} dropped from {before} to {after} (more than {MAX_COUNT_DROP:.0%})"
            )
    return failures


def _same(failures: list[str], what: str, found: object, expected: object) -> None:
    if found != expected:
        failures.append(f"{what}: {found!r}, expected {expected!r}")


def artifact_failures(manifest: Json, db_path: Path, packed_path: Path) -> list[str]:
    """Check the release files as the app will: the manifest against the zstd file and database.

    The compressed file must match the manifest's size and SHA-256, decompress to a database
    matching `db.size` and `db.sha256` that is byte-identical to `db_path`, and `schema_version`,
    `build_id` and `data_version` must equal the database's `meta` and `PRAGMA user_version`.
    """
    root = as_obj(manifest, "manifest")
    file_part = obj_or_none(root.get("file")) or {}
    db_part = obj_or_none(root.get("db")) or {}
    failures: list[str] = []
    _same(failures, "schema_version", root.get("schema_version"), SCHEMA_VERSION)
    tag = release_tag(
        SCHEMA_VERSION, get_str(root, "upstream_tag") or "", get_int(root, "build_id") or 0
    )
    url = get_str(file_part, "url") or ""
    if not url.endswith(f"/{tag}/{DB_ASSET}"):
        failures.append(f"file.url {url!r} does not end with /{tag}/{DB_ASSET}")
    _same(failures, "file.name", file_part.get("name"), DB_ASSET)
    _same(failures, "file.compression", file_part.get("compression"), "zstd")
    packed = file_digest(packed_path)
    _same(failures, "file.size", file_part.get("size"), packed.size)
    _same(failures, "file.sha256", file_part.get("sha256"), packed.sha256)
    plain = zstd.decompress(packed_path.read_bytes())
    _same(failures, "db.size", db_part.get("size"), len(plain))
    _same(failures, "db.sha256", db_part.get("sha256"), hashlib.sha256(plain).hexdigest())
    _same(failures, "database file sha256", file_digest(db_path).sha256, db_part.get("sha256"))
    failures.extend(_database_failures(root, db_path))
    return failures


def _database_failures(manifest: JsonObj, db_path: Path) -> list[str]:
    conn = sqlite3.connect(db_path)
    try:
        meta = dict(conn.execute("SELECT key, value FROM meta").fetchall())
        (user_version,) = conn.execute("PRAGMA user_version").fetchone()
        kinds = conn.execute("SELECT kind, count(*) FROM entry GROUP BY kind").fetchall()
    finally:
        conn.close()
    failures: list[str] = []
    _same(failures, "entry counts of the database", dict(kinds), manifest_counts(manifest))
    _same(failures, "PRAGMA user_version", user_version, manifest.get("schema_version"))
    for key in ("schema_version", "build_id", "data_version", "upstream_tag"):
        _same(failures, f"meta.{key}", meta.get(key), str(manifest.get(key)))
    return failures


def load_json(path: Path) -> Json:
    """Parse a JSON file."""
    return parse_json(path.read_bytes())
