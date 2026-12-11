"""Packs a built database for release (zstd file, `manifest.json`, §8.1) and for the app assets."""

import hashlib
import shutil
from compression import zstd
lazy from collections.abc import Mapping
lazy from pathlib import Path

from fivee_pipeline.jsonutil import dumps_compact
from fivee_pipeline.release import (
    BUNDLED_BUILD_ID,
    DB_ASSET,
    MANIFEST_ASSET,
    FileDigest,
    release_manifest,
)
lazy from fivee_pipeline.assemble import BuildInfo

ZSTD_LEVEL = 19
"""Best size within a few seconds; the decoder needs at most an 8 MiB window at this level."""


def file_digest(path: Path) -> FileDigest:
    """Size and hex SHA-256 of a file."""
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            digest.update(chunk)
    return FileDigest(path.stat().st_size, digest.hexdigest())


def compress_file(source: Path, target: Path, level: int = ZSTD_LEVEL) -> None:
    """Write `source` zstd-compressed to `target` atomically (temporary file, then rename)."""
    tmp = target.with_name(f"{target.name}.tmp")
    with source.open("rb") as reader, zstd.open(tmp, "wb", level=level) as writer:
        shutil.copyfileobj(reader, writer)
    tmp.replace(target)


def write_release_files(
    db_path: Path, out_dir: Path, info: BuildInfo, counts: Mapping[str, int]
) -> Path:
    """Write `5e.sqlite.zst` and the complete `manifest.json` for `db_path` to `out_dir`.

    Returns the path of the compressed database.
    """
    out_dir.mkdir(parents=True, exist_ok=True)
    packed_path = out_dir / DB_ASSET
    compress_file(db_path, packed_path)
    manifest = release_manifest(info, counts, file_digest(db_path), file_digest(packed_path))
    (out_dir / MANIFEST_ASSET).write_text(dumps_compact(manifest) + "\n", encoding="utf-8")
    return packed_path


def write_app_assets(packed_path: Path, build_id: int, assets_dir: Path) -> None:
    """Bundle the compressed database and its `build_id` file in the app assets (§8.2).

    The asset is a byte-for-byte copy of the release file, written atomically.
    """
    assets_dir.mkdir(parents=True, exist_ok=True)
    target = assets_dir / DB_ASSET
    tmp = target.with_name(f"{target.name}.tmp")
    shutil.copyfile(packed_path, tmp)
    tmp.replace(target)
    (assets_dir / BUNDLED_BUILD_ID).write_text(f"{build_id}\n", encoding="utf-8")
