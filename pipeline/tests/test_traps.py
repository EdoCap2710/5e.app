"""Trap and hazard kinds: header wording (§5.1), facets (§6.2) and body layout."""

import pytest

from conftest import TREE
from fivee_pipeline.body import ListBlock, Para, Sec
from fivee_pipeline.categories import traps
from fivee_pipeline.model import FLAG_FLUFF_IMAGES, Entry, Ref
from fivee_pipeline.plaintext import blocks_text, inl_text
from kind_helpers import entries_of, fields


@pytest.fixture
def trap_entries() -> dict[str, Entry]:
    files = {p: TREE[p] for p in (traps.DATA_PATH, traps.FLUFF_PATH)}
    return entries_of(files, traps.build)


def test_trap_type_subtitle_and_facet(trap_entries):
    bear = trap_entries["trap:bear trap|xge"]
    assert bear.header.subtitle == ("Simple Trap",)
    assert bear.facets == {"trapHazType": "SMPL"}


@pytest.mark.parametrize(
    ("entry_id", "threat"),
    [
        ("trap:bear trap|xge", "Dangerous (1st\u20134th Level)"),
        ("trap:collapsing roof|xdmg", "Deadly (Levels 1\u20134)"),
        ("hazard:brown mold|xdmg", "Deadly (Levels 5\u201310) or Nuisance (Levels 11\u201316)"),
    ],
)
def test_threat_wording_follows_the_edition(trap_entries, entry_id, threat):
    assert fields(trap_entries[entry_id].header) == {"threat": threat}


def test_classic_trap_starts_with_a_hang_list(trap_entries):
    roof = trap_entries["trap:collapsing roof|xdmg"]
    first = roof.body.blocks[0]
    assert isinstance(first, ListBlock)
    assert first.style == "hang"
    assert [inl_text(i.title or ()) for i in first.items] == ["Trigger:", "Duration:"]


def test_haunt_bonus_adds_the_detection_threshold(trap_entries):
    malice = trap_entries["trap:faceless malice|vrgr"]
    first = malice.body.blocks[0]
    assert isinstance(first, ListBlock)
    detection = next(i for i in first.items if inl_text(i.title or ()) == "Detection:")
    assert "equals or exceeds 12" in blocks_text(detection.b)


def test_simple_trap_shows_entries_before_run_in_sections(trap_entries):
    bear = trap_entries["trap:bear trap|xge"]
    assert isinstance(bear.body.blocks[0], Para)
    titles = [inl_text(b.title or ()) for b in bear.body.blocks if isinstance(b, Sec)]
    assert titles == ["Trigger", "Effect", "Countermeasures"]
    assert all(b.style == "run" for b in bear.body.blocks if isinstance(b, Sec))


def test_complex_trap_initiative_section(trap_entries):
    doom = trap_entries["trap:sphere of crushing doom|xge"]
    initiative = next(
        b
        for b in doom.body.blocks
        if isinstance(b, Sec) and inl_text(b.title or ()) == "Initiative"
    )
    assert blocks_text(initiative.b) == (
        "The trap acts on initiative count 10 (but see the dynamic element below)."
    )


def test_hazard_without_type_is_a_plain_hazard(trap_entries):
    effluence = trap_entries["hazard:arcane effluence|nf"]
    assert effluence.header.subtitle == ("Hazard",)
    assert effluence.facets == {"trapHazType": "HAZ"}


def test_generic_hazard_has_no_subtitle(trap_entries):
    damage = trap_entries["hazard:improvised damage|xdmg"]
    assert damage.header.subtitle is None
    assert damage.facets == {"trapHazType": "GEN"}


def test_trap_fluff_images(trap_entries):
    malice = trap_entries["trap:faceless malice|vrgr"]
    assert malice.flags & FLAG_FLUFF_IMAGES
    assert len(malice.body.images) == 1


def test_hazard_reprint(trap_entries):
    assert trap_entries["hazard:slippery ice|dmg"].reprinted_as == (
        Ref("hazard", "slippery ice|xdmg"),
    )
