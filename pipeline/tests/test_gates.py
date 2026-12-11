"""Publish gates and the `fivee verify` / `release-tag` / `release-prefix` commands."""

import json
import shutil
import sqlite3
lazy from collections.abc import Mapping
lazy from pathlib import Path

import pytest

from fivee_pipeline.cli import main
from fivee_pipeline.gates import (
    artifact_failures,
    count_failures,
    integrity_failures,
    manifest_counts,
    report_failures,
)
from fivee_pipeline.jsonutil import Json, JsonObj, as_obj, parse_json
from fivee_pipeline.release import DB_ASSET
from fivee_pipeline.schema import SCHEMA_VERSION
lazy from fivee_pipeline.build import BuildResult


def issue(kind: str) -> JsonObj:
    return {"type": kind, "kind": "spell", "id": "spell:x|phb", "detail": "d"}


def load(path: Path) -> JsonObj:
    return as_obj(parse_json(path.read_bytes()), path.name)


def clean_report(built: BuildResult) -> None:
    """The fixture tree is partial, so its report has unresolved links: make it clean."""
    built.report_path.write_text(json.dumps({"issues": [issue("dice_unparsed")]}))


@pytest.mark.parametrize(
    ("current", "previous"),
    [
        ({"spell": 100}, {"spell": 100}),
        ({"spell": 90}, {"spell": 100}),
        ({"spell": 150, "monster": 5}, {"spell": 100}),
        ({"spell": 1}, {"spell": 0}),
        ({"spell": 1}, {"spell": 0, "monster": 0}),
        ({}, {}),
    ],
)
def test_count_guard_accepts_small_changes(current: Mapping[str, int], previous: Mapping[str, int]):
    assert count_failures(current, previous) == []


@pytest.mark.parametrize(
    ("current", "previous", "message"),
    [
        ({"spell": 89}, {"spell": 100}, "kind spell dropped from 100 to 89"),
        ({"spell": 0}, {"spell": 100}, "kind spell dropped from 100 to 0"),
        ({"monster": 5}, {"spell": 100, "monster": 5}, "kind spell disappeared"),
    ],
)
def test_count_guard_rejects_drops_and_missing_kinds(
    current: Mapping[str, int], previous: Mapping[str, int], message: str
):
    failures = count_failures(current, previous)
    assert len(failures) == 1
    assert message in failures[0]


def test_report_gate_ignores_tolerated_issue_types():
    report: JsonObj = {"issues": [issue("dice_unparsed"), issue("unresolved_reprint")]}
    assert report_failures(report) == []


def test_report_gate_names_each_blocking_type_once():
    report: JsonObj = {
        "issues": [issue("unknown_tag"), issue("unknown_tag"), issue("unresolved_link")]
    }
    failures = report_failures(report)
    assert [f.split(" ")[:3] for f in failures] == [
        ["2", "x", "unknown_tag"],
        ["1", "x", "unresolved_link"],
    ]
    assert "spell:x|phb: d" in failures[0]


def test_report_gate_rejects_a_non_object():
    with pytest.raises(TypeError, match="expected a JSON object"):
        report_failures([])


@pytest.mark.parametrize(
    ("manifest", "message"),
    [
        ({}, "no counts object"),
        ({"counts": {"spell": -1}}, "non-negative integer"),
        ({"counts": {"spell": "3"}}, "non-negative integer"),
        ({"counts": {"spell": True}}, "non-negative integer"),
    ],
)
def test_manifest_counts_rejects_malformed_counts(manifest: JsonObj, message: str):
    with pytest.raises(ValueError, match=message):
        manifest_counts(manifest)


def test_manifest_counts_reads_the_counts():
    assert manifest_counts({"counts": {"spell": 3, "monster": 0}}) == {"spell": 3, "monster": 0}


def test_integrity_gate_passes_on_a_built_database(built: BuildResult):
    assert integrity_failures(built.db_path) == []


def edited_copy(built: BuildResult, tmp_path: Path, statement: str) -> Path:
    copy = tmp_path / "edited.sqlite"
    shutil.copyfile(built.db_path, copy)
    conn = sqlite3.connect(copy)
    conn.execute(statement)
    conn.commit()
    conn.close()
    return copy


def test_integrity_gate_detects_an_entry_missing_from_the_search_index(
    built: BuildResult, tmp_path: Path
):
    copy = edited_copy(
        built,
        tmp_path,
        "INSERT INTO entry (pk, id, kind, name, source, edition, flags, header, facets, body) "
        "VALUES (999999, 'spell:zzz|phb', 'spell', 'Zzz', 'PHB', '2014', 0, x'00', x'00', x'00')",
    )
    assert integrity_failures(copy) == ["entry_fts: 1 entries are not in the index (pk [999999])"]


def test_integrity_gate_detects_a_corrupt_search_index(built: BuildResult, tmp_path: Path):
    copy = edited_copy(built, tmp_path, "UPDATE entry_fts_segments SET block = x'0001'")
    failures = integrity_failures(copy)
    assert any(f.startswith("entry_fts: cannot be read") for f in failures)


def test_integrity_gate_detects_an_empty_search_index(built: BuildResult, tmp_path: Path):
    copy = edited_copy(built, tmp_path, "DELETE FROM entry_fts_segdir")
    failures = integrity_failures(copy)
    assert "entry_fts: the index has no terms" in failures


def test_integrity_gate_leaves_the_database_untouched(built: BuildResult):
    before = built.db_path.read_bytes()
    integrity_failures(built.db_path)
    assert built.db_path.read_bytes() == before


def test_artifact_gate_passes_on_a_fresh_build(built: BuildResult):
    manifest = load(built.report_path.parent / "manifest.json")
    assert artifact_failures(manifest, built.db_path, built.report_path.parent / DB_ASSET) == []


@pytest.mark.parametrize(
    ("section", "key", "value", "message"),
    [
        (None, "schema_version", SCHEMA_VERSION + 1, "schema_version"),
        (None, "build_id", 20261210190001, "meta.build_id"),
        (None, "data_version", "v0+1", "meta.data_version"),
        ("file", "sha256", "0" * 64, "file.sha256"),
        ("file", "size", 1, "file.size"),
        ("file", "url", "https://example.org/5e.sqlite.zst", "file.url"),
        ("db", "sha256", "0" * 64, "db.sha256"),
        ("db", "size", 1, "db.size"),
        (None, "counts", {"spell": 1}, "entry counts"),
    ],
)
def test_artifact_gate_rejects_a_tampered_manifest(
    built: BuildResult, section: str | None, key: str, value: Json, message: str
):
    build_dir = built.report_path.parent
    manifest = load(build_dir / "manifest.json")
    target = manifest if section is None else as_obj(manifest[section], section)
    target[key] = value
    failures = artifact_failures(manifest, built.db_path, build_dir / DB_ASSET)
    assert any(message in f for f in failures), failures


def test_artifact_gate_rejects_a_different_database(built: BuildResult, tmp_path: Path):
    build_dir = built.report_path.parent
    other = edited_copy(built, tmp_path, "UPDATE meta SET value = 'x' WHERE key = 'upstream_tag'")
    manifest = load(build_dir / "manifest.json")
    failures = artifact_failures(manifest, other, build_dir / DB_ASSET)
    assert any("database file sha256" in f for f in failures)
    assert any("meta.upstream_tag" in f for f in failures)


def verify(built: BuildResult, *extra: str) -> int:
    return main(
        ["verify", "--db", str(built.db_path), "--build-dir", str(built.report_path.parent), *extra]
    )


def test_verify_passes_without_a_previous_manifest(
    built: BuildResult, capsys: pytest.CaptureFixture[str]
):
    clean_report(built)
    assert verify(built) == 0
    out = capsys.readouterr().out
    assert "database integrity: ok" in out
    assert "entry counts: skipped" in out


def test_verify_passes_against_an_equal_previous_manifest(built: BuildResult):
    clean_report(built)
    manifest = built.report_path.parent / "manifest.json"
    assert verify(built, "--previous-manifest", str(manifest)) == 0


def test_verify_fails_when_a_kind_disappeared(
    built: BuildResult, tmp_path: Path, capsys: pytest.CaptureFixture[str]
):
    clean_report(built)
    previous = tmp_path / "previous.json"
    previous.write_text(json.dumps({"counts": {**built.tables.counts, "gone": 10}}))
    assert verify(built, "--previous-manifest", str(previous)) == 1
    out = capsys.readouterr().out
    assert "entry counts: FAILED" in out
    assert "kind gone disappeared (was 10)" in out


def test_verify_fails_on_a_blocking_report_issue(
    built: BuildResult, capsys: pytest.CaptureFixture[str]
):
    built.report_path.write_text(json.dumps({"issues": [issue("unknown_tag")]}))
    assert verify(built) == 1
    assert "build report: FAILED" in capsys.readouterr().out


def test_release_tag_command_reads_the_manifest(
    built: BuildResult, capsys: pytest.CaptureFixture[str]
):
    assert main(["release-tag", "--build-dir", str(built.report_path.parent)]) == 0
    assert capsys.readouterr().out == f"data-s{SCHEMA_VERSION}-v2.42.0-20261210190000\n"


def test_release_tag_command_rejects_an_incomplete_manifest(
    tmp_path: Path, capsys: pytest.CaptureFixture[str]
):
    (tmp_path / "manifest.json").write_text('{"schema_version": 2}')
    assert main(["release-tag", "--build-dir", str(tmp_path)]) == 1
    assert "lacks schema_version" in capsys.readouterr().err


def test_release_prefix_command_prints_the_current_schema(capsys: pytest.CaptureFixture[str]):
    assert main(["release-prefix", "--upstream-tag", "v2.42.0"]) == 0
    assert capsys.readouterr().out == f"data-s{SCHEMA_VERSION}-v2.42.0-\n"


def test_release_prefix_command_without_a_tag_prints_the_schema_prefix(
    capsys: pytest.CaptureFixture[str],
):
    assert main(["release-prefix"]) == 0
    assert capsys.readouterr().out == f"data-s{SCHEMA_VERSION}-\n"
