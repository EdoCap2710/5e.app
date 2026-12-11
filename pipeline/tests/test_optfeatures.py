"""Optional feature kind: header wording (§5), facets (§6) and reprints (§2.6)."""

import pytest

from conftest import FIXTURES, fixture
from fivee_pipeline.body import Header, PendingLink, Sec
from fivee_pipeline.categories import optfeatures
from fivee_pipeline.category import BuildContext
from fivee_pipeline.model import Entry, Ref
from fivee_pipeline.plaintext import inl_text
from fivee_pipeline.sources import build_catalog, parse_parser_js


@pytest.fixture
def ctx() -> BuildContext:
    parser = parse_parser_js((FIXTURES / "parser.js").read_text())
    return BuildContext(build_catalog(fixture("books.json"), fixture("adventures.json"), parser))


def fields(header: Header) -> dict[str, str]:
    return {f.k: inl_text(f.v) for f in header.fields}


@pytest.fixture
def opt_built(ctx: BuildContext) -> dict[str, Entry]:
    files = {
        optfeatures.DATA_PATH: fixture("optionalfeatures.json"),
        optfeatures.FLUFF_PATH: fixture("fluff-optionalfeatures.json"),
    }
    return {e.id: e for e in optfeatures.build(files, ctx)}


def test_optfeature_2024_header_and_facets(opt_built):
    blast = opt_built["optfeature:agonizing blast|xphb"]
    assert blast.header.subtitle == ("Eldritch Invocation",)
    assert fields(blast.header) == {
        "prerequisite": "Level 2+ Warlock, a Warlock Cantrip That Deals Damage"
    }
    assert blast.facets == {"featureType": ("EI",), "prereqLevel": 2}
    assert blast.findings == ()


def test_optfeature_2014_spell_prerequisite_and_reprint(opt_built):
    blast = opt_built["optfeature:agonizing blast|phb"]
    prerequisite = next(f.v for f in blast.header.fields if f.k == "prerequisite")
    assert prerequisite[0] == PendingLink(
        "spell", "eldritch blast|phb", ("eldritch blast",), "spell"
    )
    assert inl_text(prerequisite) == "eldritch blast cantrip"
    assert blast.reprinted_as == (Ref("optfeature", "agonizing blast|xphb"),)


def test_optfeature_cross_kind_reprint(opt_built):
    archery = opt_built["optfeature:archery|phb"]
    assert archery.header.subtitle == ("Fighting Style; Fighter, Fighting Style; Ranger",)
    assert archery.facets == {"featureType": ("FS:F", "FS:R")}
    assert archery.reprinted_as == (Ref("feat", "archery|xphb"),)


def test_optfeature_named_entries_run_in(opt_built):
    # Upstream renders `{entries: ent.entries}` at depth 1, so named children are at depth 2.
    void = opt_built["optfeature:call of the void|wow"]
    titled = [b for b in void.body.blocks if isinstance(b, Sec)]
    assert [(inl_text(s.title or ()), s.style, s.lvl) for s in titled] == [
        ("Quick Attack", "run", 2),
        ("Your Spell Attack", "run", 2),
        ("Shadow Shield", "run", 2),
    ]
