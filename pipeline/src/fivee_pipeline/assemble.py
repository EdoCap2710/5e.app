"""Pure assembly of all entries into database rows: links, reprints, facets, search text, meta."""

import re
from collections import Counter
from dataclasses import dataclass
from typing import Final
lazy from collections.abc import Mapping, Sequence
lazy from datetime import datetime

from fivee_pipeline import RELEASE_REPO, UPSTREAM_REPO
from fivee_pipeline.body import body_json, header_json
from fivee_pipeline.jsonutil import Json, dumps_compact, number_text
from fivee_pipeline.links import ResolvedEntry, build_link_index, resolve_entry
from fivee_pipeline.model import BuildError, Entry, FacetValue, Issue, issues_of
from fivee_pipeline.plaintext import blocks_lines, header_lines, opt_text
from fivee_pipeline.reprints import closure_by_id, reprint_edges, transitive_closure
from fivee_pipeline.schema import SCHEMA_VERSION
from fivee_pipeline.sources import EDITION_CUTOFF, SourceCatalog

IMAGE_BASE_URL = "https://raw.githubusercontent.com/5etools-mirror-3/5etools-img/{tag}/"
_NUMERIC_TOKEN: Final = re.compile(r"(?<![^\W_])\d+(?:d\d+)?(?![^\W_])")
"""A number or dice token (`19`, `2d6`) standing alone, as the `unicode61` tokenizer splits text."""


@dataclass(frozen=True, slots=True)
class EntryRow:
    """One row of table `entry`."""

    pk: int
    id: str
    kind: str
    name: str
    source: str
    page: int | None
    edition: str
    parent_id: str | None
    subtitle: str | None
    flags: int
    header: str
    facets: str
    body: str


@dataclass(frozen=True, slots=True)
class SourceRow:
    """One row of table `source`."""

    id: str
    name: str
    abbreviation: str
    edition: str
    published: str | None
    group_name: str
    is_adventure: int
    entry_count: int


@dataclass(frozen=True, slots=True)
class Tables:
    """Every row of the database, plus the report."""

    entries: list[EntryRow]
    fts: list[tuple[int, str, str]]
    facets: list[tuple[int, str, str, float | None]]
    reprints: list[tuple[int, int]]
    links: list[tuple[int, int]]
    sources: list[SourceRow]
    meta: dict[str, str]
    counts: dict[str, int]
    issues: list[Issue]


@dataclass(frozen=True, slots=True)
class BuildInfo:
    """Identity of a build."""

    upstream_tag: str
    built_at: datetime
    pipeline_version: str
    release_repo: str = RELEASE_REPO
    """GitHub repository whose release will hold the assets (the manifest's download URL)."""

    @property
    def build_id(self) -> int:
        """UTC `YYYYMMDDhhmmss` of the build."""
        return int(self.built_at.strftime("%Y%m%d%H%M%S"))

    @property
    def data_version(self) -> str:
        """`<upstream_tag>+<build_id>`."""
        return f"{self.upstream_tag}+{self.build_id}"

    @property
    def built_at_iso(self) -> str:
        """ISO-8601 UTC timestamp."""
        return self.built_at.strftime("%Y-%m-%dT%H:%M:%SZ")


def check_unique_ids(entries: Sequence[Entry]) -> None:
    """Raise `BuildError` if two entries share an id."""
    counts = Counter(e.id for e in entries)
    duplicates = sorted(i for i, n in counts.items() if n > 1)
    if duplicates:
        msg = f"duplicate entry ids: {duplicates[:20]}"
        raise BuildError(msg)


def facet_json(facets: Mapping[str, FacetValue]) -> Json:
    """Facets as a flat JSON object."""
    out: dict[str, Json] = {}
    for key, value in facets.items():
        out[key] = list(value) if isinstance(value, tuple) else value
    return out


def facet_rows(
    pk: int, facets: Mapping[str, FacetValue]
) -> list[tuple[int, str, str, float | None]]:
    """Flatten facets into `entry_facet` rows (§6.1); a false boolean has no row."""
    rows: list[tuple[int, str, str, float | None]] = []
    for key, value in facets.items():
        match value:
            case bool():
                if value:
                    rows.append((pk, key, "true", 1.0))
            case int() | float():
                rows.append((pk, key, number_text(value), float(value)))
            case str():
                rows.append((pk, key, value, None))
            case tuple():
                rows.extend((pk, key, v, None) for v in dict.fromkeys(value))
    return rows


def entry_header_json(resolved: ResolvedEntry) -> Json:
    """Header JSON (§5) with the resolved rules data under `rules` (§11) when there is any."""
    out = header_json(resolved.entry.header)
    if resolved.rules is not None:
        out["rules"] = resolved.rules
    return out


def search_text(entry: Entry) -> tuple[str, str]:
    """Text indexed in `entry_fts` (§3.3): names with aliases; header and blocks without numbers."""
    names = "\n".join((entry.name, *entry.aliases))
    body = "\n".join((*header_lines(entry.header), *blocks_lines(entry.body.blocks)))
    return names, _NUMERIC_TOKEN.sub("", body)


def source_rows(entries: Sequence[Entry], catalog: SourceCatalog) -> list[SourceRow]:
    """Rows of table `source` for every source with at least one entry."""
    counts = Counter(e.source for e in entries)
    rows: list[SourceRow] = []
    for source_id in sorted(counts):
        info = catalog.get(source_id)
        rows.append(
            SourceRow(
                id=source_id,
                name=info.name,
                abbreviation=info.abbreviation,
                edition=info.edition,
                published=info.published,
                group_name=info.group,
                is_adventure=int(info.is_adventure),
                entry_count=counts[source_id],
            )
        )
    return rows


def meta_rows(info: BuildInfo, entry_count: int) -> dict[str, str]:
    """Table `meta` (§3.4)."""
    return {
        "schema_version": str(SCHEMA_VERSION),
        "build_id": str(info.build_id),
        "data_version": info.data_version,
        "upstream_repo": UPSTREAM_REPO,
        "upstream_tag": info.upstream_tag,
        "built_at": info.built_at_iso,
        "pipeline_version": info.pipeline_version,
        "image_base_url": IMAGE_BASE_URL.format(tag=info.upstream_tag),
        "edition_cutoff": EDITION_CUTOFF,
        "entry_count": str(entry_count),
    }


def assemble(entries: Sequence[Entry], catalog: SourceCatalog, info: BuildInfo) -> Tables:
    """Resolve links and reprints across all entries and produce every table row."""
    check_unique_ids(entries)
    index = build_link_index(entries)
    resolved = sorted((resolve_entry(e, index) for e in entries), key=lambda r: r.entry.id)
    pks = {r.entry.id: pk for pk, r in enumerate(resolved, start=1)}
    issues: list[Issue] = []
    for r in resolved:
        issues.extend(issues_of(r.entry))
        issues.extend(r.issues)
    edges, reprint_issues = reprint_edges((r.entry for r in resolved), index)
    issues.extend(reprint_issues)
    final = [r.entry for r in resolved]
    issues.extend(
        Issue("missing_source_date", "source", row.id, "edition defaults to 2014")
        for row in source_rows(final, catalog)
        if row.published is None
    )
    entry_rows: list[EntryRow] = []
    fts: list[tuple[int, str, str]] = []
    facets: list[tuple[int, str, str, float | None]] = []
    links: list[tuple[int, int]] = []
    for r in resolved:
        entry, pk = r.entry, pks[r.entry.id]
        entry_rows.append(
            EntryRow(
                pk=pk,
                id=entry.id,
                kind=entry.kind,
                name=entry.name,
                source=entry.source,
                page=entry.page,
                edition=entry.edition,
                parent_id=entry.parent_id,
                subtitle=opt_text(entry.header.subtitle) or None,
                flags=entry.flags,
                header=dumps_compact(entry_header_json(r)),
                facets=dumps_compact(facet_json(entry.facets)),
                body=dumps_compact(body_json(entry.body)),
            )
        )
        fts.append((pk, *search_text(entry)))
        facets.extend(facet_rows(pk, entry.facets))
        links.extend((pk, pks[target]) for target in sorted(r.targets))
    counts = dict(sorted(Counter(e.kind for e in final).items()))
    return Tables(
        entries=entry_rows,
        fts=fts,
        facets=facets,
        reprints=closure_by_id(transitive_closure(edges), pks),
        links=sorted(set(links)),
        sources=source_rows(final, catalog),
        meta=meta_rows(info, len(final)),
        counts=counts,
        issues=sorted(issues, key=lambda i: (i.type, i.kind, i.id, i.detail)),
    )


def report_json(tables: Tables, upstream_tag: str) -> Json:
    """`build-report.json` (§7)."""
    return {
        "upstream_tag": upstream_tag,
        "counts": dict(tables.counts),
        "issue_counts": dict(sorted(Counter(i.type for i in tables.issues).items())),
        "issues": [
            {"type": i.type, "kind": i.kind, "id": i.id, "detail": i.detail} for i in tables.issues
        ],
    }
