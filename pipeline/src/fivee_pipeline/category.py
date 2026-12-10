"""The category plug-in interface: one module in `categories/` per group of kinds."""

from collections.abc import Callable, Iterable, Mapping
from dataclasses import dataclass
from typing import Protocol

from fivee_pipeline.jsonutil import Json, as_obj
lazy from fivee_pipeline.model import Entry
lazy from fivee_pipeline.sources import SourceCatalog

type RawFiles = Mapping[str, Json]
"""Parsed upstream files keyed by repository path (e.g. `data/spells/spells-phb.json`)."""


class Reader(Protocol):
    """Reads upstream files by repository path (`data/…`, `js/…`)."""

    def read_json(self, path: str) -> Json:
        """Parse one upstream JSON file."""
        ...

    def read_text(self, path: str) -> str:
        """Read one upstream text file."""
        ...

    def prefetch(self, paths: Iterable[str]) -> None:
        """Make the files available locally (download them in parallel if needed)."""
        ...


@dataclass(frozen=True, slots=True)
class BuildContext:
    """Shared, read-only information every category may use."""

    sources: SourceCatalog


@dataclass(frozen=True, slots=True)
class Category:
    """A group of kinds built from the same upstream files.

    `load` does the only I/O (through the reader); `build` is a pure transform from the loaded
    files to entries whose links are still pending.
    """

    name: str
    kinds: tuple[str, ...]
    load: Callable[[Reader], RawFiles]
    build: Callable[[RawFiles, BuildContext], list[Entry]]


def read_files(reader: Reader, paths: Iterable[str]) -> dict[str, Json]:
    """Read several upstream JSON files."""
    path_list = list(paths)
    reader.prefetch(path_list)
    return {path: reader.read_json(path) for path in path_list}


def read_indexed(reader: Reader, directory: str, index_name: str) -> dict[str, Json]:
    """Read `data/<directory>/<index_name>` and every file it lists (index file included)."""
    index_path = f"data/{directory}/{index_name}"
    index = as_obj(reader.read_json(index_path), index_path)
    files = read_files(
        reader, (f"data/{directory}/{name}" for name in index.values() if isinstance(name, str))
    )
    return {index_path: index, **files}
