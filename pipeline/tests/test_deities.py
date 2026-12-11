"""Deity kind: id with pantheon (§2.3), header (§5.1) and facets (§6.2)."""

import pytest

from conftest import TREE
from fivee_pipeline.body import Para
from fivee_pipeline.categories import deities
from fivee_pipeline.plaintext import inl_text
from kind_helpers import entries_of, fields
lazy from fivee_pipeline.model import Entry


@pytest.fixture
def deity_entries() -> dict[str, Entry]:
    return entries_of({deities.DATA_PATH: TREE[deities.DATA_PATH]}, deities.build)


def test_deity_id_includes_the_pantheon(deity_entries):
    assert sorted(deity_entries) == [
        "deity:amaunator|faerûnian|frhof",
        "deity:bahgtru|orc|scag",
        "deity:bahgtru|orc|vgm",
        "deity:myrkul|faerûnian|scag",
        "deity:myrkul|forgotten realms|phb",
    ]


def test_deity_header_and_facets(deity_entries):
    myrkul = deity_entries["deity:myrkul|faerûnian|scag"]
    assert myrkul.header.subtitle == ("God of death",)
    assert fields(myrkul.header) == {
        "pantheon": "Faerûnian",
        "alignment": "Neutral Evil",
        "domains": "Death",
        "symbol": "White human skull",
    }
    assert myrkul.facets == {
        "pantheon": "Faerûnian",
        "domains": ("death",),
        "alignment": ("neutral", "evil"),
    }


def test_deity_extra_attributes_open_the_body(deity_entries):
    amaunator = deity_entries["deity:amaunator|faerûnian|frhof"]
    labels = [inl_text(b.c) for b in amaunator.body.blocks[:3] if isinstance(b, Para)]
    assert labels == [
        "Alternate Names: The Keeper of the Eternal Sun, The Light of Law, The Yellow God",
        "Home Plane: Mechanus",
        "Typical Worshipers: Farmers, lawmakers, travelers",
    ]
    assert amaunator.aliases == (
        "The Keeper of the Eternal Sun",
        "The Light of Law",
        "The Yellow God",
    )


def test_deity_copy_inherits_from_its_target(deity_entries):
    original = deity_entries["deity:bahgtru|orc|scag"]
    copy = deity_entries["deity:bahgtru|orc|vgm"]
    assert copy.header.subtitle == ("the Leg Breaker",)
    assert fields(copy.header)["alignment"] == fields(original.header)["alignment"] == "Lawful Evil"
    assert copy.facets["domains"] == ("war",)
    assert copy.page == 83
    assert copy.findings == ()
