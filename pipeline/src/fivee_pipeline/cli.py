"""Command line: `uv run fivee <command>`."""

import argparse
import sys

from fivee_pipeline import upstream


def main(argv: list[str] | None = None) -> int:
    """Run the command line interface and return the process exit code."""
    parser = argparse.ArgumentParser(prog="fivee", description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("upstream-version", help="print the latest 5etools-src release tag")

    args = parser.parse_args(argv)
    if args.command == "upstream-version":
        print(upstream.latest_tag())
    return 0


if __name__ == "__main__":
    sys.exit(main())
