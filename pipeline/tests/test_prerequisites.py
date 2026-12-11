"""Prerequisite wording (`Renderer.utils.prerequisite.getEntry`) on upstream prerequisites."""

import pytest

from conftest import record
from fivee_pipeline.prerequisites import (
    number_to_text,
    prereq_level,
    prerequisite_entry,
    prerequisite_markup,
)
from fivee_pipeline.versions import expand_versions
lazy from fivee_pipeline.jsonutil import Json

WARLOCK = {"name": "Warlock", "source": "XPHB", "visibleStats": True}


@pytest.mark.parametrize(
    ("prerequisites", "style", "expected"),
    [
        ([{"level": 4}], "2024", "Prerequisite: Level 4+"),
        ([{"level": 4}], "2014", "Prerequisite: 4th level"),
        ([{"level": 4, "ability": [{"cha": 13}]}], "2024", "Prerequisites: Level 4+, Charisma 13+"),
        (
            [{"ability": [{"str": 13}, {"dex": 13}]}],
            "2014",
            "Prerequisite: Strength or Dexterity 13 or higher",
        ),
        (
            [{"ability": [{"dex": 13, "wis": 13}]}],
            "2024",
            "Prerequisite: Dexterity and Wisdom 13+",
        ),
        (
            [{"ability": [{"str": 15, "dex": 13}]}],
            "2024",
            "Prerequisite: Strength 15+ and Dexterity 13+",
        ),
        ([{"level": {"level": 2, "class": WARLOCK}}], "2024", "Prerequisite: Level 2+ Warlock"),
        ([{"level": {"level": 1, "class": WARLOCK}}], "2024", "Prerequisite: Warlock"),
        (
            [{"race": [{"name": "human"}], "campaign": ["World of Warcraft"]}],
            "2014",
            "Prerequisites: Human, World of Warcraft Campaign",
        ),
        ([{"race": [{"name": "elf"}]}], "2024", "Prerequisite: Elf Species"),
        ([{"feature": ["Fighting Style"]}], "2024", "Prerequisite: Fighting Style Feature"),
        ([{"feature": ["Fighting Style"]}], "2014", "Prerequisite: Fighting Style"),
        ([{"spellcasting": True}], "2014", "Prerequisite: The ability to cast at least one spell"),
        ([{"spellcasting2020": True}], "2014", "Prerequisite: Spellcasting or Pact Magic feature"),
        ([{"spellcasting2020": True}], "2024", "Prerequisite: Spellcasting or Pact Magic Feature"),
        ([{"spellcastingFeature": True}], "2014", "Prerequisite: Spellcasting Feature"),
        (
            [{"proficiency": [{"weapon": "martial"}]}],
            "2014",
            "Prerequisite: Proficiency with a martial weapon",
        ),
        (
            [{"proficiency": [{"armor": "heavy"}]}],
            "2024",
            "Prerequisite: Heavy Armor Training",
        ),
        ([{"featCategory": ["D"]}], "2014", "Prerequisite: Any Dragonmark Feat"),
        (
            [{"featCategory": [{"category": "FS", "count": 2}]}],
            "2024",
            "Prerequisite: Any two Fighting Style Feats",
        ),
        (
            [{"exclusiveFeatCategory": ["D"]}],
            "2024",
            "Prerequisite: Can't Have Another Dragonmark Feat",
        ),
        ([{"other": "No other dragonmark"}], "2014", "Prerequisite: No other dragonmark"),
        (
            [{"otherSummary": {"entry": "Special case", "entrySummary": "Special"}}],
            "2024",
            "Prerequisite: Special case",
        ),
        ([{"level": 4, "note": "Ask your DM"}], "2024", "Prerequisite: Level 4+. Ask your DM"),
        ([{"pact": "Tome"}], "2014", "Prerequisite: Pact of the Tome"),
        ([{"patron": "The Fiend"}], "2014", "Prerequisite: The Fiend patron"),
        ([{"expertise": [{"skill": True}]}], "2024", "Prerequisite: Expertise in a skill"),
        (
            [{"spellcastingFocus": ["arcane", "holy"]}],
            "2014",
            (
                "Prerequisite: Ability to use an {@item Arcane Focus} or {@item Holy Symbol}"
                " as a spellcasting focus"
            ),
        ),
        ([], "2024", ""),
    ],
)
def test_prerequisite_entry(prerequisites, style, expected):
    markup, unknown = prerequisite_entry(prerequisites, style)
    assert markup == expected
    assert unknown == ()


def test_options_share_their_common_keys():
    initiate: list[Json] = [
        {
            "campaign": ["Dragonlance"],
            "level": {"level": 1, "class": {"name": "Sorcerer", "visible": True}},
        },
        {
            "campaign": ["Dragonlance"],
            "level": {"level": 1, "class": {"name": "Wizard", "visible": True}},
        },
        {"campaign": ["Dragonlance"], "background": [{"name": "Mage of High Sorcery"}]},
    ]
    markup, _ = prerequisite_entry(initiate, "2014")
    assert (
        markup == "Prerequisites: Dragonlance Campaign; Sorcerer, Wizard, or Mage of High Sorcery"
    )


def test_options_with_a_note_are_joined_with_or_comma():
    options: list[Json] = [{"level": 5, "note": "first"}, {"level": 6, "note": "second"}]
    markup, _ = prerequisite_markup(options, "2024")
    assert markup == "Level 5+. first Or, Level 6+. second"


def test_unknown_keys_are_reported_and_left_out():
    markup, unknown = prerequisite_entry(
        [{"level": 4, "itemType": ["HA"], "alignment": ["G"]}], "2024"
    )
    assert markup == "Prerequisite: Level 4+"
    assert unknown == ("alignment", "itemType")


@pytest.mark.parametrize(
    ("prerequisites", "expected"),
    [
        ([{"level": 4}], 4),
        ([{"level": {"level": 2, "class": WARLOCK}}], 2),
        ([{"ability": [{"cha": 13}]}], None),
    ],
)
def test_prereq_level(prerequisites, expected):
    assert prereq_level(prerequisites) == expected


@pytest.mark.parametrize(
    ("number", "expected"),
    [(0, "zero"), (2, "two"), (13, "thirteen"), (20, "twenty"), (21, "twenty-one"), (100, "100")],
)
def test_number_to_text(number, expected):
    assert number_to_text(number) == expected


def test_expand_versions_keeps_parent_props_and_applies_mods():
    parent = record("feats.json", "feat", "Magic Initiate", "XPHB")
    versions = expand_versions(parent, "feat")
    assert [v.record["name"] for v in versions] == [
        "Magic Initiate; Cleric",
        "Magic Initiate; Druid",
        "Magic Initiate; Wizard",
    ]
    cleric = versions[0].record
    assert cleric["page"] == parent["page"]
    assert cleric["category"] == "O"
    assert "_versions" not in cleric
    assert "Cleric" in repr(cleric["entries"])
    assert all(v.findings == () for v in versions)
