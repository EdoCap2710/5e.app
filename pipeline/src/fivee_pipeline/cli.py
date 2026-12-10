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
from fivee_pipeline.fetch import UpstreamFiles, http_get
from fivee_pipeline.model import BuildError

DEFAULT_DB = Path("android/core/data/src/main/assets/databases/5e.sqlite")
DEFAULT_CACHE = Path("pipeline/.cache")
DEFAULT_REPORT_DIR = Path("pipeline/build")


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
    info = BuildInfo(tag, datetime.now(UTC), version("fivee-pipeline"))
    reader = UpstreamFiles(cache / tag, tag, http_get)
    print(f"Building {out} from {UPSTREAM_REPO}@{tag} (cache {cache})")
    try:
        result = run_build(reader, out, report_dir, info)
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
    print(f"Done in {time.monotonic() - started:.1f} s")
    return 0


def main(argv: list[str] | None = None) -> int:
    """Run the command line interface and return the process exit code."""
    parser = argparse.ArgumentParser(prog="fivee", description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("upstream-version", help="print the latest 5etools-src release tag")
    build = commands.add_parser("build", help="build the SQLite database")
    build.add_argument("--tag", help="upstream release tag (default: latest release)")
    build.add_argument("--out", type=Path, help=f"database path (default: <repo>/{DEFAULT_DB})")
    build.add_argument(
        "--cache", type=Path, help=f"download cache (default: <repo>/{DEFAULT_CACHE})"
    )
    build.add_argument(
        "--report-dir",
        type=Path,
        help=f"where manifest.json and build-report.json go (default: <repo>/{DEFAULT_REPORT_DIR})",
    )

    args = parser.parse_args(argv)
    if args.command == "upstream-version":
        print(upstream.latest_tag())
        return 0
    return cmd_build(args)


if __name__ == "__main__":
    sys.exit(main())
