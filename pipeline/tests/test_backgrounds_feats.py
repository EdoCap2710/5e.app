"""Background and feat kinds: `_copy`, `_versions`, header wording and facets (§5.1, §6.2)."""

import pytest

from fivee_pipeline.body import Sec
from fivee_pipeline.categories import backgrounds, feats
from fivee_pipeline.kinds import make_ref
from fivee_pipeline.model import FLAG_FLUFF_IMAGES, FLAG_SRD
from fivee_pipeline.plaintext import inl_text
from kind_helpers import entries_of, fields
lazy from fivee_pipeline.model import Entry


@pytest.fixture
def background_entries() -> dict[str, Entry]:
    files = {
        backgrounds.DATA_PATH: "backgrounds.json",
        backgrounds.FLUFF_PATH: "fluff-backgrounds.json",
    }
    return entries_of(files, backgrounds.build)


@pytest.fixture
def feat_entries() -> dict[str, Entry]:
    files = {feats.DATA_PATH: "feats.json", feats.FLUFF_PATH: "fluff-feats.json"}
    return entries_of(files, feats.build)


def test_background_has_only_a_subtitle_and_facets(background_entries):
    acolyte = background_entries["background:acolyte|xphb"]
    assert acolyte.header.subtitle == ("Background",)
    assert acolyte.header.fields == ()
    assert acolyte.edition == "2024"
    assert acolyte.facets == {"skills": ("insight", "religion"), "abilities": ("int", "wis", "cha")}
    assert acolyte.facet_refs == {"feats": (make_ref("feat", "Magic Initiate; Cleric", "XPHB"),)}
    assert acolyte.body.fluff


def test_2014_background_has_no_ability_facet(background_entries):
    acolyte = background_entries["background:acolyte|phb"]
    assert acolyte.edition == "2014"
    assert acolyte.facets == {"skills": ("insight", "religion")}
    assert acolyte.flags & FLAG_SRD


def test_background_copies_resolve_with_their_own_identity(background_entries):
    sailor = background_entries["background:sailor|phb"]
    variant = background_entries["background:variant sailor (pirate)|phb"]
    revelry = background_entries["background:revelry pirate (sailor)|egw"]
    assert variant.facets == sailor.facets == revelry.facets
    assert variant.flags & FLAG_SRD == 0
    assert all(e.findings == () for e in background_entries.values())


def test_background_feat_refs_skip_non_feat_keys(background_entries):
    warden = background_entries["background:gate warden|sato"]
    assert [r.id for r in warden.facet_refs["feats"]] == ["feat:scion of the outer planes|sato"]


def test_2024_feat_subtitle_joins_category_and_prerequisite(feat_entries):
    asi = feat_entries["feat:ability score improvement|xphb"]
    assert asi.header.subtitle == ("General Feat (Prerequisite: Level 4+)",)
    assert asi.facets == {
        "category": "G",
        "prereqLevel": 4,
        "hasPrerequisite": True,
        "abilityIncrease": ("str", "dex", "con", "int", "wis", "cha"),
        "repeatable": True,
    }
    assert feat_entries["feat:alert|xphb"].header.subtitle == ("Origin Feat",)


def test_2024_feat_with_several_prerequisites(feat_entries):
    actor = feat_entries["feat:actor|xphb"]
    assert actor.header.subtitle == ("General Feat (Prerequisites: Level 4+, Charisma 13+)",)
    assert fields(actor.header) == {
        "abilityIncrease": "Increase your Charisma score by 1, to a maximum of 20."
    }


def test_2014_feat_lists_the_prerequisite_as_a_field(feat_entries):
    fighting = feat_entries["feat:fighting initiate|tce"]
    assert fighting.header.subtitle == ("Feat",)
    assert fields(fighting.header) == {"prerequisite": "Proficiency with a martial weapon"}
    assert fighting.facets == {"hasPrerequisite": True, "repeatable": False}


def test_shared_prerequisite_is_factored_out_of_the_options(feat_entries):
    initiate = feat_entries["feat:initiate of high sorcery|dsotdq"]
    assert fields(initiate.header)["prerequisite"] == (
        "Dragonlance Campaign; Sorcerer, Wizard, or Mage of High Sorcery"
    )
    assert initiate.facets["prereqLevel"] == 1


def test_feat_versions_are_children_of_the_base_feat(feat_entries):
    cleric = feat_entries["feat:magic initiate; cleric|xphb"]
    assert cleric.parent_id == "feat:magic initiate|xphb"
    assert cleric.facets == feat_entries["feat:magic initiate|xphb"].facets
    sections = [inl_text(b.title or ()) for b in cleric.body.blocks if isinstance(b, Sec)]
    assert sections[0] == "Two Cantrips"
    assert "Cleric" in repr(cleric.body)
    giants = [i for i in feat_entries if i.startswith("feat:strike of the giants;")]
    assert len(giants) == 6


def test_feat_fluff_images_attach(feat_entries):
    adept = feat_entries["feat:adept of the black robes|dsotdq"]
    assert adept.flags & FLAG_FLUFF_IMAGES
    assert adept.body.images
    assert all(e.findings == () for e in feat_entries.values())


@pytest.mark.parametrize(
    ("abilities", "expected"),
    [
        ([{"str": 1, "max": 30}], "Increase your Strength score by 1, to a maximum of 30."),
        (
            [{"choose": {"from": ["str", "dex"], "amount": 1}}],
            "Increase your Strength or Dexterity by 1, to a maximum of 20.",
        ),
        (
            [{"choose": {"weighted": {"from": ["int", "wis", "cha"], "weights": [2, 1]}}}],
            "Choose an ability score to increase by 2 and another ability score to increase by 1"
            " from among Intelligence, Wisdom, and Charisma.",
        ),
        ([{"choose": {"from": ["str"]}, "hidden": True}], ""),
    ],
)
def test_ability_increase_text(abilities, expected):
    assert feats.ability_increase_text(abilities) == expected
