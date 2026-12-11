"""Command line: `uv run fivee <command>`."""

import argparse
import sys
import time
from collections import Counter
from datetime import UTC, datetime
from importlib.metadata import version
from pathlib import Path

from fivee_pipeline import UPSTREAM_REPO, upstream
from fivee_pipeline.assemble import BuildInfo
from fivee_pipeline.build import run_build
from fivee_pipeline.build_db import OutputPaths
from fivee_pipeline.fetch import UpstreamFiles, http_get
from fivee_pipeline.gates import (
    GateResult,
    artifact_failures,
    count_failures,
    integrity_failures,
    load_json,
    manifest_counts,
    report_failures,
)
from fivee_pipeline.jsonutil import as_obj, get_int, get_str
from fivee_pipeline.model import BuildError
from fivee_pipeline.release import (
    DB_ASSET,
    MANIFEST_ASSET,
    release_prefix,
    release_tag,
    schema_prefix,
)
from fivee_pipeline.schema import SCHEMA_VERSION

DEFAULT_DB = Path("pipeline/build/5e.sqlite")
DEFAULT_CACHE = Path("pipeline/.cache")
DEFAULT_REPORT_DIR = Path("pipeline/build")
DEFAULT_ASSETS_DIR = Path("android/core/data/src/main/assets/databases")


def find_repo_root(start: Path) -> Path | None:
    """The nearest ancestor of `start` that contains `pipeline/pyproject.toml`."""
    for directory in (start, *start.parents):
        if (directory / "pipeline" / "pyproject.toml").is_file():
            return directory
    return None


def _default_path(relative: Path) -> Path:
    root = find_repo_root(Path.cwd())
    if root is None:
        msg = f"cannot find the repository root from {Path.cwd()}; pass the path explicitly"
        raise SystemExit(msg)
    return root / relative


def cmd_build(args: argparse.Namespace) -> int:
    """Build the database."""
    started = time.monotonic()
    tag = args.tag if isinstance(args.tag, str) else upstream.latest_tag()
    out = args.out if isinstance(args.out, Path) else _default_path(DEFAULT_DB)
    cache = args.cache if isinstance(args.cache, Path) else _default_path(DEFAULT_CACHE)
    report_dir = (
        args.report_dir if isinstance(args.report_dir, Path) else _default_path(DEFAULT_REPORT_DIR)
    )
    assets_dir = _path_arg(args.assets_dir, DEFAULT_ASSETS_DIR)
    info = BuildInfo(tag, datetime.now(UTC), version("fivee-pipeline"))
    reader = UpstreamFiles(cache / tag, tag, http_get)
    print(f"Building {out} from {UPSTREAM_REPO}@{tag} (cache {cache})")
    try:
        result = run_build(reader, OutputPaths(out, report_dir, assets_dir), info)
    except BuildError as error:
        print(f"build error: {error}", file=sys.stderr)
        return 1
    tables = result.tables
    print(f"Entries: {sum(tables.counts.values())}")
    for kind, count in tables.counts.items():
        print(f"  {kind}: {count}")
    issue_counts = Counter(i.type for i in tables.issues)
    print(f"Issues ({result.report_path}):")
    for issue_type, count in sorted(issue_counts.items()):
        print(f"  {issue_type}: {count}")
    size = result.db_path.stat().st_size
    print(f"Database: {result.db_path} ({size / 1_000_000:.1f} MB)")
    bundled = assets_dir / DB_ASSET
    print(f"App asset: {bundled} ({bundled.stat().st_size / 1_000_000:.1f} MB)")
    print(f"Done in {time.monotonic() - started:.1f} s")
    return 0


def _path_arg(value: object, relative: Path) -> Path:
    return value if isinstance(value, Path) else _default_path(relative)


def cmd_release_prefix(args: argparse.Namespace) -> str:
    """The tag prefix of the current schema, narrowed to one upstream version when given."""
    if isinstance(args.upstream_tag, str):
        return release_prefix(SCHEMA_VERSION, args.upstream_tag)
    return schema_prefix(SCHEMA_VERSION)


def cmd_release_tag(args: argparse.Namespace) -> int:
    """Print the release tag of the build in the build directory."""
    manifest = as_obj(
        load_json(_path_arg(args.build_dir, DEFAULT_REPORT_DIR) / MANIFEST_ASSET), "manifest"
    )
    schema_version = get_int(manifest, "schema_version")
    build_id = get_int(manifest, "build_id")
    upstream_tag = get_str(manifest, "upstream_tag")
    if schema_version is None or build_id is None or upstream_tag is None:
        print(f"{MANIFEST_ASSET} lacks schema_version, upstream_tag or build_id", file=sys.stderr)
        return 1
    print(release_tag(schema_version, upstream_tag, build_id))
    return 0


def cmd_verify(args: argparse.Namespace) -> int:
    """Run the publish gates on the last build; exit 1 when any of them fails."""
    db = _path_arg(args.db, DEFAULT_DB)
    build_dir = _path_arg(args.build_dir, DEFAULT_REPORT_DIR)
    manifest = load_json(build_dir / MANIFEST_ASSET)
    results = [
        GateResult("database integrity", tuple(integrity_failures(db))),
        GateResult(
            "build report", tuple(report_failures(load_json(build_dir / "build-report.json")))
        ),
        GateResult("release files", tuple(artifact_failures(manifest, db, build_dir / DB_ASSET))),
    ]
    if isinstance(args.previous_manifest, Path):
        previous = manifest_counts(load_json(args.previous_manifest))
        failures = count_failures(manifest_counts(manifest), previous)
        results.append(GateResult("entry counts", tuple(failures)))
    else:
        print("entry counts: skipped (no previous manifest)")
    for result in results:
        print(f"{result.name}: {'FAILED' if result.failures else 'ok'}")
        for failure in result.failures:
            print(f"  - {failure}")
    return 1 if any(result.failures for result in results) else 0


def main(argv: list[str] | None = None) -> int:
    """Run the command line interface and return the process exit code."""
    parser = argparse.ArgumentParser(prog="fivee", description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("upstream-version", help="print the latest 5etools-src release tag")
    build_dir_help = (
        f"where the release files and reports are (default: <repo>/{DEFAULT_REPORT_DIR})"
    )
    build = commands.add_parser("build", help="build the SQLite database")
    build.add_argument("--tag", help="upstream release tag (default: latest release)")
    build.add_argument("--out", type=Path, help=f"database path (default: <repo>/{DEFAULT_DB})")
    build.add_argument(
        "--cache", type=Path, help=f"download cache (default: <repo>/{DEFAULT_CACHE})"
    )
    build.add_argument(
        "--report-dir",
        type=Path,
        help="where 5e.sqlite.zst, manifest.json and build-report.json go "
        f"(default: <repo>/{DEFAULT_REPORT_DIR})",
    )
    build.add_argument(
        "--assets-dir",
        type=Path,
        help="where the app assets 5e.sqlite.zst and 5e.sqlite.build_id go "
        f"(default: <repo>/{DEFAULT_ASSETS_DIR})",
    )
    prefix = commands.add_parser(
        "release-prefix",
        help="print the release tag prefix (narrowed by --upstream-tag)",
    )
    prefix.add_argument("--upstream-tag", help="upstream release tag (default: any version)")
    tag = commands.add_parser("release-tag", help="print the release tag of the last build")
    tag.add_argument("--build-dir", type=Path, help=build_dir_help)
    verify = commands.add_parser("verify", help="run the publish gates on the last build")
    verify.add_argument("--db", type=Path, help=f"database path (default: <repo>/{DEFAULT_DB})")
    verify.add_argument("--build-dir", type=Path, help=build_dir_help)
    verify.add_argument(
        "--previous-manifest",
        type=Path,
        help="manifest.json of the previous release, for the entry count guard",
    )

    args = parser.parse_args(argv)
    match args.command:
        case "upstream-version":
            print(upstream.latest_tag())
            return 0
        case "release-prefix":
            print(cmd_release_prefix(args))
            return 0
        case "release-tag":
            return cmd_release_tag(args)
        case "verify":
            return cmd_verify(args)
        case _:
            return cmd_build(args)  # "build": the only command left


if __name__ == "__main__":
    sys.exit(main())
