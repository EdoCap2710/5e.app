"""Link resolution (§4.6) and the reprint graph (§2.6)."""

import pytest

from fivee_pipeline.body import Body, Header, Link, Para, PendingLink
from fivee_pipeline.links import build_link_index, resolve_entry
from fivee_pipeline.model import BuildError, Entry, Issue, Ref
from fivee_pipeline.reprints import parse_reprinted_as, reprint_edges, transitive_closure


def entry(entry_id: str, *, body: Body | None = None, **kwargs) -> Entry:
    kind, _, key = entry_id.partition(":")
    name, source = key.split("|")[:2]
    return Entry(
        id=entry_id,
        kind=kind,
        name=name,
        source=source,
        page=None,
        edition="2014",
        header=Header(),
        body=body or Body(),
        **kwargs,
    )


def pending(kind: str, key: str, display: str) -> PendingLink:
    return PendingLink(kind, key, (display,), kind)


def test_pending_link_resolves_to_link_and_records_target():
    body = Body((Para(("see ", pending("spell", "fireball|phb", "fireball"))),))
    source = entry("spell:earthquake|phb", body=body)
    index = build_link_index([source, entry("spell:fireball|phb")])
    resolved = resolve_entry(source, index)
    assert resolved.entry.body.blocks == (
        Para(("see ", Link("spell", "spell:fireball|phb", ("fireball",)))),
    )
    assert resolved.targets == frozenset({"spell:fireball|phb"})
    assert resolved.issues == ()


def test_unresolved_link_becomes_text_and_is_reported():
    body = Body((Para(("a ", pending("monster", "spy|mm", "spy"), " b")),))
    source = entry("spell:x|phb", body=body)
    resolved = resolve_entry(source, build_link_index([source]))
    assert resolved.entry.body.blocks == (Para(("a spy b",)),)
    assert resolved.issues == (
        Issue("unresolved_link", "spell", "spell:x|phb", "@monster monster:spy|mm"),
    )


def test_self_links_are_not_targets():
    body = Body((Para((pending("spell", "x|phb", "x"),)),))
    source = entry("spell:x|phb", body=body)
    assert resolve_entry(source, build_link_index([source])).targets == frozenset()


def test_alias_names_resolve():
    target = entry("spell:fire bolt|phb", aliases=("Firebolt",))
    body = Body((Para((pending("spell", "firebolt|phb", "firebolt"),)),))
    source = entry("spell:x|phb", body=body)
    resolved = resolve_entry(source, build_link_index([target, source]))
    assert resolved.targets == frozenset({"spell:fire bolt|phb"})


def test_facet_refs_keep_only_resolved_ids():
    source = entry(
        "spell:x|phb",
        facet_refs={"subclasses": (Ref("subclass", "a|b|c|d"), Ref("subclass", "missing"))},
    )
    index = build_link_index([source, entry("subclass:a|b|c|d")])
    assert resolve_entry(source, index).entry.facets == {"subclasses": ("subclass:a|b|c|d",)}


def test_reprinted_as_strings_and_objects():
    refs, findings = parse_reprinted_as(
        ["Fireball|XPHB", {"uid": "Archery|XPHB", "tag": "feat"}, {"uid": "X|Y", "tag": "nope"}],
        "spell",
    )
    assert refs == (Ref("spell", "fireball|xphb"), Ref("feat", "archery|xphb"))
    assert [f.type for f in findings] == ["unresolved_reprint"]


def test_reprint_edges_and_unresolved_targets():
    old = entry("spell:fireball|phb", reprinted_as=(Ref("spell", "fireball|xphb"),))
    gone = entry("spell:gone|phb", reprinted_as=(Ref("spell", "gone|xphb"),))
    new = entry("spell:fireball|xphb")
    edges, issues = reprint_edges([old, gone, new], build_link_index([old, gone, new]))
    assert edges == [("spell:fireball|phb", "spell:fireball|xphb")]
    assert issues == [Issue("unresolved_reprint", "spell", "spell:gone|phb", "spell:gone|xphb")]


def test_transitive_closure_includes_chains_and_multiple_targets():
    edges = [
        ("derro|ota", "derro|mtf"),
        ("derro|mtf", "derro|mpmm"),
        ("a|vgm", "a|mpmm"),
        ("a|vgm", "a|xphb"),
    ]
    assert transitive_closure(edges) == {
        ("derro|ota", "derro|mtf"),
        ("derro|ota", "derro|mpmm"),
        ("derro|mtf", "derro|mpmm"),
        ("a|vgm", "a|mpmm"),
        ("a|vgm", "a|xphb"),
    }


def test_reprint_cycle_is_a_build_error():
    with pytest.raises(BuildError, match="reprint cycle"):
        transitive_closure([("a", "b"), ("b", "c"), ("c", "a")])
