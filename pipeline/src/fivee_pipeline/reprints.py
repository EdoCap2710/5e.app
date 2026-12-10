"""Reprint graph: `reprintedAs` targets and their transitive closure (data-format §2.6)."""

lazy from collections.abc import Iterable, Mapping

from fivee_pipeline.jsonutil import Json, get_text, list_of, obj_or_none
from fivee_pipeline.kinds import TAG_TO_KIND
from fivee_pipeline.model import BuildError, Entry, Finding, Issue, Ref
lazy from fivee_pipeline.links import LinkIndex


def parse_reprinted_as(value: Json, own_kind: str) -> tuple[tuple[Ref, ...], tuple[Finding, ...]]:
    """Parse upstream `reprintedAs` (`"Name|SRC"` strings or `{uid, tag}` objects)."""
    refs: list[Ref] = []
    findings: list[Finding] = []
    for item in list_of(value):
        obj = obj_or_none(item)
        if isinstance(item, str):
            uid, kind = item, own_kind
        elif obj is not None and (uid_value := get_text(obj, "uid")):
            tag = get_text(obj, "tag")
            mapped = TAG_TO_KIND.get(tag) if tag else own_kind
            if mapped is None:
                findings.append(Finding("unresolved_reprint", f"unknown tag {tag}: {uid_value}"))
                continue
            uid, kind = uid_value, mapped
        else:
            continue
        refs.append(Ref(kind, "|".join(part.strip().lower() for part in uid.split("|"))))
    return tuple(refs), tuple(findings)


def reprint_edges(
    entries: Iterable[Entry], index: LinkIndex
) -> tuple[list[tuple[str, str]], list[Issue]]:
    """Directed edges old id → new id for every `reprinted_as` target that resolves."""
    edges: list[tuple[str, str]] = []
    issues: list[Issue] = []
    for entry in entries:
        for ref in entry.reprinted_as:
            target = index.resolve(ref)
            if target is None:
                issues.append(Issue("unresolved_reprint", entry.kind, entry.id, ref.id))
            elif target != entry.id:
                edges.append((entry.id, target))
    return edges, issues


def transitive_closure(edges: Iterable[tuple[str, str]]) -> set[tuple[str, str]]:
    """All pairs (old, newer) reachable through the edges; a cycle is a `BuildError`."""
    graph: dict[str, set[str]] = {}
    for old, new in edges:
        graph.setdefault(old, set()).add(new)
    reach: dict[str, frozenset[str]] = {}

    def visit(node: str, stack: tuple[str, ...]) -> frozenset[str]:
        if node in stack:
            cycle = " -> ".join((*stack[stack.index(node) :], node))
            msg = f"reprint cycle: {cycle}"
            raise BuildError(msg)
        if node in reach:
            return reach[node]
        found: set[str] = set()
        for nxt in graph.get(node, ()):
            found.add(nxt)
            found |= visit(nxt, (*stack, node))
        reach[node] = frozenset(found)
        return reach[node]

    return {(old, new) for old in graph for new in visit(old, ())}


def closure_by_id(
    pairs: Iterable[tuple[str, str]], pks: Mapping[str, int]
) -> list[tuple[int, int]]:
    """Translate (old id, new id) pairs to sorted (old pk, new pk) rows."""
    return sorted((pks[old], pks[new]) for old, new in pairs)
