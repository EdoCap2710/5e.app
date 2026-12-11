"""Release naming, packaging and the manifest (data-format §8)."""

import hashlib
import json
from compression import zstd
from datetime import UTC, datetime
lazy from pathlib import Path

import pytest

from fivee_pipeline import RELEASE_REPO
from fivee_pipeline.assemble import BuildInfo
from fivee_pipeline.package import compress_file, file_digest
from fivee_pipeline.release import (
    DB_ASSET,
    FileDigest,
    asset_url,
    release_manifest,
    release_prefix,
    release_tag,
)
from fivee_pipeline.schema import SCHEMA_VERSION
lazy from fivee_pipeline.build import BuildResult


def test_release_tag_follows_the_scheme():
    assert release_tag(2, "v2.42.0", 20261211120000) == "data-s2-v2.42.0-20261211120000"


def test_release_tag_starts_with_the_release_prefix():
    assert release_tag(2, "v2.42.0", 1).startswith(release_prefix(2, "v2.42.0"))
    assert release_prefix(2, "v2.42.0") == "data-s2-v2.42.0-"


def test_prefix_of_one_schema_does_not_match_another():
    assert not release_tag(12, "v2.42.0", 1).startswith(release_prefix(1, "v2.42.0"))


@pytest.mark.parametrize("tag", ["", "v2 42", "v2/42", "../x"])
def test_release_prefix_rejects_unusable_upstream_tags(tag):
    with pytest.raises(ValueError, match="not usable in a release tag"):
        release_prefix(2, tag)


def test_asset_url_points_at_the_release_asset():
    url = asset_url("owner/repo", "data-s2-v2.42.0-1", "5e.sqlite.zst")
    assert url == "https://github.com/owner/repo/releases/download/data-s2-v2.42.0-1/5e.sqlite.zst"


def test_manifest_has_every_field_of_the_format():
    info = BuildInfo("v2.42.0", datetime(2026, 12, 11, 12, 0, tzinfo=UTC), "0.1.0", "o/r")
    manifest = release_manifest(
        info, {"spell": 3}, FileDigest(100, "a" * 64), FileDigest(40, "b" * 64)
    )
    assert manifest == {
        "schema_version": SCHEMA_VERSION,
        "build_id": 20261211120000,
        "data_version": "v2.42.0+20261211120000",
        "upstream_tag": "v2.42.0",
        "built_at": "2026-12-11T12:00:00Z",
        "db": {"size": 100, "sha256": "a" * 64},
        "file": {
            "name": "5e.sqlite.zst",
            "url": f"https://github.com/o/r/releases/download/data-s{SCHEMA_VERSION}"
            "-v2.42.0-20261211120000/5e.sqlite.zst",
            "compression": "zstd",
            "size": 40,
            "sha256": "b" * 64,
        },
        "counts": {"spell": 3},
    }


def test_compress_file_round_trips(tmp_path: Path):
    source = tmp_path / "data.bin"
    source.write_bytes(b"spell " * 10_000)
    target = tmp_path / "data.bin.zst"
    compress_file(source, target, level=3)
    assert target.stat().st_size < source.stat().st_size
    assert zstd.decompress(target.read_bytes()) == source.read_bytes()
    assert not (tmp_path / "data.bin.zst.tmp").exists()


def test_file_digest_matches_hashlib(tmp_path: Path):
    path = tmp_path / "f"
    path.write_bytes(b"abc")
    assert file_digest(path) == FileDigest(3, hashlib.sha256(b"abc").hexdigest())


def test_build_writes_the_release_files(built: BuildResult):
    build_dir = built.report_path.parent
    manifest = json.loads((build_dir / "manifest.json").read_text())
    packed = build_dir / DB_ASSET
    assert manifest["file"]["url"].startswith(
        f"https://github.com/{RELEASE_REPO}/releases/download/"
    )
    assert manifest["file"]["url"].endswith(
        f"/data-s{SCHEMA_VERSION}-v2.42.0-20261210190000/{DB_ASSET}"
    )
    assert manifest["file"]["size"] == packed.stat().st_size
    assert manifest["file"]["sha256"] == hashlib.sha256(packed.read_bytes()).hexdigest()
    plain = zstd.decompress(packed.read_bytes())
    assert plain == built.db_path.read_bytes()
    assert manifest["db"] == {"size": len(plain), "sha256": hashlib.sha256(plain).hexdigest()}
    assert manifest["counts"] == built.tables.counts
