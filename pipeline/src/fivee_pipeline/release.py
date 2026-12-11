"""Pure naming and content of a data release: tag scheme, asset URLs, `manifest.json` (§8)."""

import re
from dataclasses import dataclass
from typing import Final
lazy from collections.abc import Mapping

from fivee_pipeline.schema import SCHEMA_VERSION
lazy from fivee_pipeline.assemble import BuildInfo
lazy from fivee_pipeline.jsonutil import Json

RELEASE_TAG_PREFIX: Final = "data-s"
"""Every data release tag starts with this, then the schema version (§8.3)."""

DB_ASSET: Final = "5e.sqlite.zst"
"""Release asset holding the zstd-compressed database."""

MANIFEST_ASSET: Final = "manifest.json"
"""Release asset describing the database asset (§8.1)."""

BUNDLED_BUILD_ID: Final = "5e.sqlite.build_id"
"""App asset next to the bundled `DB_ASSET`: its `build_id` on one line (§8.2)."""

_SAFE_TAG: Final = re.compile(r"[A-Za-z0-9._+]+")


@dataclass(frozen=True, slots=True)
class FileDigest:
    """Size in bytes and hex SHA-256 of a file."""

    size: int
    sha256: str


def schema_prefix(schema_version: int) -> str:
    """`data-s<schema>-`: the tag prefix of every release the app of that schema accepts."""
    return f"{RELEASE_TAG_PREFIX}{schema_version}-"


def release_prefix(schema_version: int, upstream_tag: str) -> str:
    """The tag prefix shared by every release of one schema and upstream version.

    The skip rule of the workflow looks for a release starting with it.
    """
    if not _SAFE_TAG.fullmatch(upstream_tag):
        msg = f"upstream tag {upstream_tag!r} is not usable in a release tag"
        raise ValueError(msg)
    return f"{schema_prefix(schema_version)}{upstream_tag}-"


def release_tag(schema_version: int, upstream_tag: str, build_id: int) -> str:
    """`data-s<schema>-<upstream_tag>-<build_id>`, the tag of a data release (§8.3)."""
    return f"{release_prefix(schema_version, upstream_tag)}{build_id}"


def asset_url(repo: str, tag: str, name: str) -> str:
    """Download URL of a release asset."""
    return f"https://github.com/{repo}/releases/download/{tag}/{name}"


def release_manifest(
    info: BuildInfo, counts: Mapping[str, int], db: FileDigest, packed: FileDigest
) -> Json:
    """`manifest.json` of a release (§8.1); `file.url` points at the asset of this build's tag."""
    tag = release_tag(SCHEMA_VERSION, info.upstream_tag, info.build_id)
    return {
        "schema_version": SCHEMA_VERSION,
        "build_id": info.build_id,
        "data_version": info.data_version,
        "upstream_tag": info.upstream_tag,
        "built_at": info.built_at_iso,
        "db": {"size": db.size, "sha256": db.sha256},
        "file": {
            "name": DB_ASSET,
            "url": asset_url(info.release_repo, tag, DB_ASSET),
            "compression": "zstd",
            "size": packed.size,
            "sha256": packed.sha256,
        },
        "counts": dict(counts),
    }
