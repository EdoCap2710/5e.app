"""Link resolution against the final set of entries (data-format §4.6)."""

from dataclasses import dataclass, replace
lazy from collections.abc import Iterable, Mapping

from fivee_pipeline.body import (
    Inl,
    Link,
    PendingLink,
    Span,
    map_body_inl,
    map_header_inl,
    map_spans,
)
from fivee_pipeline.model import Entry, FacetValue, Issue, Ref
from fivee_pipeline.ruledata.model import FINDING_UNRESOLVED, resolve_rules
lazy from fivee_pipeline.jsonutil import JsonObj


@dataclass(frozen=True, slots=True)
class LinkIndex:
    """Every entry id, plus alias ids (`kind:alias|source…`) mapped to the real id."""

    ids: frozenset[str]
    aliases: Mapping[str, str]

    def resolve(self, ref: Ref) -> str | None:
        """The entry id `ref` points at, or None."""
        target = ref.id
        if target in self.ids:
            return target
        return self.aliases.get(target)


def build_link_index(entries: Iterable[Entry]) -> LinkIndex:
    """Index entry ids and the alias names of each entry."""
    entry_list = list(entries)
    ids = frozenset(e.id for e in entry_list)
    aliases: dict[str, str] = {}
    for entry in entry_list:
        kind, _, key = entry.id.partition(":")
        rest = key.split("|")[1:]
        for alias in entry.aliases:
            alias_id = f"{kind}:{'|'.join([alias.lower(), *rest])}"
            if alias_id not in ids:
                aliases.setdefault(alias_id, entry.id)
    return LinkIndex(ids, aliases)


@dataclass(frozen=True, slots=True)
class ResolvedEntry:
    """An entry whose links are resolved, with its link targets and report lines."""

    entry: Entry
    targets: frozenset[str]
    issues: tuple[Issue, ...]
    rules: JsonObj | None = None
    """The entry's rules data with every reference turned into an entry id (§11)."""


def resolve_entry(entry: Entry, index: LinkIndex) -> ResolvedEntry:
    """Turn pending links into links or plain text and resolve id facets."""
    targets: set[str] = set()
    issues: list[Issue] = []

    def resolve_span(span: Span) -> Inl:
        if not isinstance(span, PendingLink):
            return (span,)
        target = index.resolve(Ref(span.kind, span.key))
        if target is None:
            detail = f"@{span.tag} {span.kind}:{span.key}"
            issues.append(Issue("unresolved_link", entry.kind, entry.id, detail))
            return span.c
        if target != entry.id:
            targets.add(target)
        return (Link(span.kind, target, span.c),)

    def resolve_inl(inl: Inl) -> Inl:
        return map_spans(inl, resolve_span)

    facets: dict[str, FacetValue] = dict(entry.facets)
    for key, refs in entry.facet_refs.items():
        resolved = [t for r in refs if (t := index.resolve(r)) is not None]
        if resolved:
            facets[key] = tuple(dict.fromkeys(resolved))
    rules: JsonObj | None = None
    if entry.rules is not None:
        rules, unresolved = resolve_rules(entry.rules, index.resolve)
        issues.extend(
            Issue(FINDING_UNRESOLVED, entry.kind, entry.id, target) for target in unresolved
        )
    resolved_entry = replace(
        entry,
        header=map_header_inl(entry.header, resolve_inl),
        body=map_body_inl(entry.body, resolve_inl),
        facets=facets,
        facet_refs={},
        rules=None,
    )
    return ResolvedEntry(resolved_entry, frozenset(targets), tuple(issues), rules)
