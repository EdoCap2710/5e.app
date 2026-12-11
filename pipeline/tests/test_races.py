"""Race kind: merged subraces, base races, `_copy`, `_versions`, header and facets (§2.5, §5.1)."""

import pytest

from fivee_pipeline.body import Hr, PendingLink, Sec, Table
from fivee_pipeline.categories import race_text, races
from fivee_pipeline.plaintext import inl_text
from kind_helpers import entries_of, fields
lazy from fivee_pipeline.model import Entry

TIMES = chr(0xD7)
MINUS = chr(0x2212)


@pytest.fixture
def race_entries() -> dict[str, Entry]:
    files = {races.DATA_PATH: "races.json", races.FLUFF_PATH: "fluff-races.json"}
    return entries_of(files, races.build)


@pytest.mark.parametrize(
    ("race", "subrace", "expected"),
    [
        ("Elf", "High", "Elf (High)"),
        ("Elf", None, "Elf"),
        ("Human (Innistrad)", "Gavony", "Human (Innistrad; Gavony)"),
    ],
)
def test_subrace_name(race, subrace, expected):
    assert races.subrace_name(race, subrace) == expected


def test_subraces_merge_into_the_race_and_keep_the_base_race(race_entries):
    elf = race_entries["race:elf|phb"]
    high = race_entries["race:elf (high)|phb"]
    assert elf.parent_id is None
    assert high.parent_id == "race:elf|phb"
    assert fields(high.header)["abilityScores"] == "Dexterity +2; Intelligence +1"
    assert fields(elf.header)["abilityScores"] == "Dexterity +2"
    assert high.facets["abilityBonus"] == ("dex", "int")


def test_race_with_a_nameless_subrace_gets_a_base_entry(race_entries):
    base = race_entries["race:human (base)|phb"]
    human = race_entries["race:human|phb"]
    assert base.parent_id is None
    assert human.parent_id == "race:human (base)|phb"
    first = base.body.blocks[0]
    assert inl_text(first.c) == "This race has multiple subraces, as listed below:"
    links = [
        part
        for block in base.body.blocks
        for item in getattr(block, "items", ())
        for para in item.b
        for part in para.c
        if isinstance(part, PendingLink)
    ]
    assert [link.key for link in links] == [
        "human|phb",
        "human (amonkhet)|psa",
        "human (variant)|phb",
    ]
    traits = [b for b in base.body.blocks if isinstance(b, Sec)]
    assert [inl_text(t.title or ()) for t in traits] == ["Traits"]


def test_subrace_copy_resolves_through_its_parent_subrace(race_entries):
    amonkhet = race_entries["race:human (amonkhet)|psa"]
    variant = race_entries["race:human (variant)|phb"]
    assert amonkhet.parent_id == "race:human (base)|phb"
    assert fields(amonkhet.header) == fields(variant.header)
    assert amonkhet.findings == ()


def test_race_copy_changes_source_but_keeps_inherited_fields(race_entries):
    wow = race_entries["race:human|wow"]
    xphb = race_entries["race:human|xphb"]
    assert wow.edition == "2024"
    assert fields(wow.header) == fields(xphb.header)
    assert wow.body.fluff


def test_2024_header_has_creature_type_and_size_text(race_entries):
    aasimar = race_entries["race:aasimar|xphb"]
    assert aasimar.header.subtitle == ("Species",)
    assert fields(aasimar.header) == {
        "creatureType": "Humanoid",
        "size": "Medium (about 4-7 feet tall) or Small (about 2-4 feet tall), "
        "chosen when you select this species",
        "speed": "30 feet",
    }
    assert aasimar.facets == {
        "size": ("small", "medium"),
        "speed": 30,
        "darkvision": 60,
        "creatureType": ("humanoid",),
        "lineage": False,
    }


def test_2014_header_hides_the_humanoid_type(race_entries):
    elf = race_entries["race:elf|phb"]
    assert elf.header.subtitle == ("Race",)
    assert fields(elf.header) == {
        "size": "Medium",
        "speed": "30 feet",
        "abilityScores": "Dexterity +2",
    }


def test_wood_elf_speed_comes_from_the_subrace(race_entries):
    assert fields(race_entries["race:elf (wood)|phb"].header)["speed"] == "35 feet"


def test_legacy_lineage_gets_generated_ability_scores_and_languages(race_entries):
    dhampir = race_entries["race:dhampir|vrgr"]
    assert fields(dhampir.header) == {
        "size": "Small or Medium",
        "speed": "35 feet, climb equal to your walking speed",
        "abilityScores": "Choose one of: (a) Choose any +2; choose any other +1 "
        "(b) Choose three different +1",
    }
    titles = [inl_text(b.title or ()) for b in dhampir.body.blocks if isinstance(b, Sec)]
    assert titles[-1] == "Languages"
    assert dhampir.facets["lineage"] is True


def test_versions_expand_abstract_templates_with_variables(race_entries):
    black = race_entries["race:dragonborn (black)|xphb"]
    assert black.parent_id == "race:dragonborn|xphb"
    assert black.body.fluff
    colors = {i for i in race_entries if i.startswith("race:dragonborn (")}
    assert len(colors) == 10
    text_of = repr(black.body)
    assert "Acid damage" in text_of
    assert "{{" not in text_of


def test_height_and_weight_table_follows_the_entries(race_entries):
    human = race_entries["race:human|phb"]
    blocks = human.body.blocks
    assert any(isinstance(b, Hr) for b in blocks)
    table = next(b for b in blocks if isinstance(b, Table))
    assert inl_text(table.rows[0][0].c or ()) == "4'8\""
    assert inl_text(table.rows[0][3].c or ()) == f"{TIMES} 2d4 lb."


def test_every_fixture_race_builds_without_findings(race_entries):
    assert all(e.findings == () for e in race_entries.values())


@pytest.mark.parametrize(
    ("abilities", "expected"),
    [
        ([{"str": 2, "con": 1}], "Strength +2; Constitution +1"),
        ([{"str": 2, "int": -2}], f"Strength +2; Intelligence {MINUS}2"),
        ([{"choose": {"from": ["str", "dex"], "count": 2}}], "Choose two Strength or Dexterity +1"),
        (
            [{"dex": 1, "choose": {"from": ["str", "dex", "con", "int", "wis", "cha"]}}],
            "Dexterity +1; Choose any +1",
        ),
    ],
)
def test_ability_text(abilities, expected):
    assert race_text.ability_text(abilities) == expected


@pytest.mark.parametrize(
    ("speed", "style", "expected"),
    [
        (30, "2014", "30 feet"),
        ({"walk": 30, "fly": 50}, "2014", "30 feet, fly 50 feet"),
        ({"walk": 30, "swim": 30}, "2024", "30 feet, Swim 30 feet"),
        ({"walk": 25, "climb": True}, "2014", "25 feet, climb equal to your walking speed"),
    ],
)
def test_speed_text(speed, style, expected):
    assert race_text.speed_text(speed, style) == expected
