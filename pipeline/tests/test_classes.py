"""Class, subclass and feature kinds on fixture records (§2.3, §2.5, §5, §6)."""

import sqlite3
from contextlib import closing
lazy from collections.abc import Sequence

import pytest

from conftest import FIXTURES, fixture, record
from fivee_pipeline.body import Blocks, Header, ListBlock, Para, PendingLink, Sec, Styled, Table
from fivee_pipeline.categories import class_text, classes, optfeatures, subclass_progressions
from fivee_pipeline.category import BuildContext
from fivee_pipeline.jsonutil import Json, as_obj, list_of
from fivee_pipeline.kinds import make_ref
from fivee_pipeline.model import FLAG_FLUFF_IMAGES, Entry
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.plaintext import inl_text
from fivee_pipeline.records import records
from fivee_pipeline.sources import build_catalog, parse_parser_js
lazy from fivee_pipeline.build import BuildResult

WIZARD_FILES = {
    "data/class/class-wizard.json": fixture("class-wizard.json"),
    "data/class/fluff-class-wizard.json": fixture("fluff-class-wizard.json"),
    optfeatures.DATA_PATH: fixture("optionalfeatures.json"),
}


@pytest.fixture
def ctx() -> BuildContext:
    parser = parse_parser_js((FIXTURES / "parser.js").read_text())
    return BuildContext(build_catalog(fixture("books.json"), fixture("adventures.json"), parser))


@pytest.fixture
def entries(ctx: BuildContext) -> dict[str, Entry]:
    return {e.id: e for e in classes.build(WIZARD_FILES, ctx)}


def fields(header: Header) -> dict[str, str]:
    return {f.k: inl_text(f.v) for f in header.fields}


def section(blocks: Blocks, title: str) -> Sec:
    for block in blocks:
        if isinstance(block, Sec) and block.title is not None and inl_text(block.title) == title:
            return block
    msg = f"no section {title!r}"
    raise KeyError(msg)


def test_build_resolves_copy_records_and_builds_every_kind(entries):
    kinds = sorted({e.kind for e in entries.values()})
    assert kinds == ["class", "classfeature", "subclass", "subclassfeature"]
    assert len(entries) == 1 + 3 + 16 + 8
    assert all(e.findings == () for e in entries.values())


def test_copied_subclass_keeps_its_own_identity_and_features(entries):
    original = entries["subclass:abjuration|wizard|phb|phb"]
    copy = entries["subclass:abjuration|wizard|xphb|phb"]
    assert copy.parent_id == "class:wizard|xphb"
    assert original.parent_id == "class:wizard|phb"
    assert copy.page == original.page == 115
    assert copy.reprinted_as == original.reprinted_as
    feature = entries["subclassfeature:school of abjuration|wizard|xphb|abjuration|phb|3|phb"]
    assert feature.parent_id == "subclass:abjuration|wizard|xphb|phb"
    assert (
        feature.body.blocks
        == entries[
            "subclassfeature:school of abjuration|wizard|phb|abjuration|phb|2|phb"
        ].body.blocks
    )


def test_entry_ids_and_parents(entries):
    subclass = entries["subclass:evoker|wizard|xphb|xphb"]
    assert subclass.parent_id == "class:wizard|xphb"
    feature = entries["classfeature:arcane recovery|wizard|xphb|1|xphb"]
    assert feature.parent_id == "class:wizard|xphb"
    sub_feature = entries["subclassfeature:sculpt spells|wizard|xphb|evoker|xphb|6|xphb"]
    assert sub_feature.parent_id == "subclass:evoker|wizard|xphb|xphb"
    assert entries["class:wizard|xphb"].parent_id is None


def test_class_header_2024(entries):
    wizard = entries["class:wizard|xphb"]
    assert wizard.header.subtitle == ("Class",)
    assert wizard.edition == "2024"
    assert fields(wizard.header) == {
        "hitDie": "D6 per Wizard level",
        "primaryAbility": "Intelligence",
        "saves": "Intelligence, Wisdom",
        "weapons": "Simple weapons",
        "skills": (
            "Choose 2: Arcana, History, Insight, Investigation, Medicine, Nature, or Religion."
        ),
    }


def test_class_facets_and_fluff(entries):
    wizard = entries["class:wizard|xphb"]
    assert wizard.facets == {
        "hitDie": 6,
        "primaryAbility": ("int",),
        "casterProgression": "full",
        "spellcastingAbility": "int",
    }
    assert wizard.flags & FLAG_FLUFF_IMAGES
    assert wizard.body.fluff
    assert wizard.findings == ()


def test_class_table_has_level_bonus_features_and_spell_slots(entries):
    table = entries["class:wizard|xphb"].body.blocks[0]
    assert isinstance(table, Table)
    labels = [inl_text(c.label) for c in table.cols]
    assert labels[:5] == ["Level", "Proficiency Bonus", "Features", "Cantrips", "Prepared Spells"]
    assert labels[5:] == [str(n) for n in range(1, 10)]
    title_row, first, *_ = table.rows
    assert [c.span for c in title_row] == [3, 2, 9]
    assert title_row[2].c == (Styled("b", ("Spell Slots per Spell Level",)),)
    assert len(table.rows) == 1 + 20
    assert inl_text(first[0].c or ()) == "1st"
    assert inl_text(first[1].c or ()) == "+2"
    assert inl_text(first[2].c or ()) == "Spellcasting, Ritual Adept, Arcane Recovery"
    assert first[2].c[0] == PendingLink(
        "classfeature", "spellcasting|wizard|xphb|1|xphb", ("Spellcasting",), "classFeature"
    )
    assert [inl_text(c.c or ()) for c in first[3:6]] == ["3", "4", "2"]
    assert inl_text(first[6].c or ()) == "—"
    assert inl_text(table.rows[20][1].c or ()) == "+6"


def test_class_features_are_embedded_by_level(entries):
    features = section(entries["class:wizard|xphb"].body.blocks, "Class Features")
    first = features.b[0]
    assert isinstance(first, Sec)
    assert first.lvl == 1
    assert first.title == (
        PendingLink(
            "classfeature",
            "spellcasting|wizard|xphb|1|xphb",
            ("Level 1: Spellcasting",),
            "classFeature",
        ),
    )
    assert first.b
    assert len(features.b) == 16


def test_class_lists_its_subclasses(entries):
    listing = section(entries["class:wizard|xphb"].body.blocks, "Subclasses")
    (lst,) = listing.b
    assert isinstance(lst, ListBlock)
    assert [item.b for item in lst.items] == [
        (Para((PendingLink("subclass", "evoker|wizard|xphb|xphb", ("Evoker",), "subclass"),)),),
        (
            Para(
                (
                    PendingLink(
                        "subclass",
                        "abjuration|wizard|xphb|phb",
                        ("School of Abjuration",),
                        "subclass",
                    ),
                )
            ),
        ),
    ]


def test_class_sidebar_sections(entries):
    blocks = entries["class:wizard|xphb"].body.blocks
    hit_points = section(blocks, "Hit Points")
    assert [inl_text(p.c) for p in hit_points.b if isinstance(p, Para)] == [
        "Hit Point Die: D6 per Wizard level",
        "Hit Points at Level 1: 6 + Con. modifier",
        "Hit Points per additional Wizard Level: D6 + your Con. modifier, or, 4 + your Con."
        " modifier",
    ]
    equipment = section(blocks, "Starting Equipment")
    (equipment_text,) = equipment.b
    assert isinstance(equipment_text, Para)
    assert "Spellbook" in inl_text(equipment_text.c)
    section(blocks, "Multiclassing")


def test_subclass_intro_inlined_and_features_level_titled(entries):
    evoker = entries["subclass:evoker|wizard|xphb|xphb"]
    assert evoker.header.subtitle == ("Wizard Subclass",)
    assert evoker.facets == {"class": "class:wizard|xphb"}
    blocks = evoker.body.blocks
    assert isinstance(blocks[0], Para)
    titles = [inl_text(b.title or ()) for b in blocks if isinstance(b, Sec)]
    assert titles == [
        "Level 3: Evocation Savant",
        "Level 3: Potent Cantrip",
        "Level 6: Sculpt Spells",
        "Level 10: Empowered Evocation",
        "Level 14: Overchannel",
    ]
    assert evoker.body.images
    assert evoker.findings == ()


def progression_rows(subclass: dict[str, Json], first_level: int) -> list[Sequence[Json]]:
    (group,) = subclass_progressions.table_groups(subclass, first_level)
    return [list_of(row) for row in list_of(group["rows"])]


def test_progressions_told_in_the_text_become_a_table():
    battle_master: dict[str, Json] = {
        "className": "Fighter",
        "classSource": "XPHB",
        "shortName": "Battle Master",
        "source": "XPHB",
    }
    rows = progression_rows(battle_master, 3)
    assert len(rows) == 20
    assert rows[1] == ["—", "—", "—"]
    assert rows[2] == ["4", "d8", "3"]
    assert rows[9] == ["5", "d10", "7"]
    assert rows[19] == ["6", "d12", "9"]


def test_a_progression_starts_with_the_first_feature_of_the_subclass():
    moon: dict[str, Json] = {"className": "Druid", "shortName": "Moon", "source": "PHB"}
    assert [row[0] for row in progression_rows(moon, 2)[:3]] == ["—", "1", "1"]
    assert [row[0] for row in progression_rows(moon, 3)[:3]] == ["—", "—", "1"]


def test_the_table_of_upstream_wins_and_most_subclasses_have_none():
    own: dict[str, Json] = {"colLabels": ["Mine"], "rows": []}
    record: dict[str, Json] = {"className": "Fighter", "shortName": "Champion", "source": "PHB"}
    unknown = {**record, "source": "none"}
    assert subclass_progressions.table_groups(unknown, 3) == ()
    record["subclassTableGroups"] = [own]
    assert list(subclass_progressions.table_groups(record, 3)) == [own]


def test_feature_headers_and_facets(entries):
    feature = entries["classfeature:arcane recovery|wizard|xphb|1|xphb"]
    assert feature.header.subtitle == ("Wizard Feature, Level 1",)
    assert feature.facets == {"class": "class:wizard|xphb", "level": 1}
    sub_feature = entries["subclassfeature:overchannel|wizard|xphb|evoker|xphb|14|xphb"]
    assert sub_feature.header.subtitle == ("Evoker Feature, Level 14",)
    assert sub_feature.facets == {"subclass": "subclass:evoker|wizard|xphb|xphb", "level": 14}


def test_subclass_feature_page_embeds_children_without_level_prefix(entries):
    intro = entries["subclassfeature:evoker|wizard|xphb|evoker|xphb|3|xphb"]
    titles = [inl_text(b.title or ()) for b in intro.body.blocks if isinstance(b, Sec)]
    assert titles == ["Evocation Savant", "Potent Cantrip"]


def test_ref_optional_feature_embeds_prerequisite_and_entries(ctx):
    metamagic = record("class-sorcerer-features.json", "classFeature", "Metamagic Options", "XPHB")
    opt_records = records({"o": fixture("optionalfeatures.json")}, "optionalfeature")
    targets = classes.target_index([metamagic], [], opt_records)
    embedder = classes.Embedder(targets, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(embed=embedder))
    blocks = classes.feature_blocks(metamagic, normalizer, 1)
    careful = section(tuple(blocks), "Careful Spell")
    assert careful.b
    distant = section(tuple(blocks), "Distant Spell")
    assert distant.b == ()


def test_embedder_stops_cycles(ctx):
    divine_order = record("class-cleric-features.json", "classFeature", "Divine Order", "XPHB")
    targets = classes.target_index([divine_order], [], [])
    ref = make_ref("classfeature", "Divine Order", "Cleric", "XPHB", 1, "XPHB")
    embedder = classes.Embedder(targets, ctx.sources)
    assert embedder(ref, 1) is not None
    assert embedder.within(ref.id)(ref, 1) is None


DEATH_KNIGHT_FILES = {
    "data/class/class-deathknight.json": fixture("class-deathknight.json"),
    "data/class/fluff-class-deathknight.json": fixture("fluff-class-deathknight.json"),
}


def test_copied_class_gets_copy_edits_page_and_fluff(ctx):
    built = {e.id: e for e in classes.build(DEATH_KNIGHT_FILES, ctx)}
    knight = built["class:death knight|wow"]
    paladin = built["class:paladin|xphb"]
    assert knight.edition == "2024"
    assert knight.page == 11
    assert knight.facets == paladin.facets
    assert knight.body.fluff
    assert knight.findings == ()
    table = next(b for b in knight.body.blocks if isinstance(b, Table))
    labels = [inl_text(c.label) for c in table.cols]
    assert "Prepared Spells" in labels
    level_one = table.rows[1][2].c
    assert level_one is not None
    assert inl_text(level_one) == "Death Coil, Spellcasting, Weapon Mastery"


def test_prepared_spells_template_text_is_not_rendered(ctx):
    files = {"data/class/class-deathknight.json": fixture("class-deathknight.json")}
    built = {e.id: e for e in classes.build(files, ctx)}
    old_paladin = built["class:paladin|phb"]
    assert "preparedSpells" in record("class-deathknight.json", "class", "Paladin", "PHB")
    dumped = repr((old_paladin.header, old_paladin.body))
    assert "<$" not in dumped
    assert "preparedSpells" not in dumped


def test_database_links_class_to_features_and_subclass(built: BuildResult):
    with closing(sqlite3.connect(built.db_path)) as db:
        rows = db.execute(
            "SELECT t.id FROM link l JOIN entry f ON f.pk = l.from_pk "
            "JOIN entry t ON t.pk = l.to_pk WHERE f.id = 'class:wizard|xphb'"
        ).fetchall()
        children = db.execute(
            "SELECT count(*) FROM entry WHERE parent_id = 'class:wizard|xphb'"
        ).fetchone()
    targets = {r[0] for r in rows}
    assert "classfeature:arcane recovery|wizard|xphb|1|xphb" in targets
    assert "subclass:evoker|wizard|xphb|xphb" in targets
    assert children == (18,)


# --- wording ports --------------------------------------------------------------------------


@pytest.mark.parametrize(
    ("value", "style", "expected"),
    [
        (
            ["light", "medium", "shield"],
            "2014",
            "light armor, medium armor, {@item shield|PHB|shields}",
        ),
        (
            ["light", "medium", "shield"],
            "2024",
            "Light and Medium armor and {@item shield|XPHB|Shields}",
        ),
        (["light", "medium", "heavy"], "2024", "Light, Medium, and Heavy armor"),
    ],
)
def test_armor_wording(value, style, expected):
    assert class_text.armor(value, style) == expected


@pytest.mark.parametrize(
    ("value", "style", "expected"),
    [
        (["simple", "martial"], "2014", "simple weapons, martial weapons"),
        (["simple", "martial"], "2024", "Simple and Martial weapons"),
    ],
)
def test_weapon_wording(value, style, expected):
    assert class_text.weapons(value, style) == expected


@pytest.mark.parametrize(
    ("value", "style", "expected"),
    [
        (
            [{"choose": {"from": ["arcana", "history"], "count": 2}}],
            "2014",
            "Choose 2 from {@skill Arcana|PHB} and {@skill History|PHB}.",
        ),
        ([{"any": 3}], "2014", "Choose any 3."),
        ([{"athletics": True}], "2024", "{@skill Athletics|XPHB}."),
    ],
)
def test_skill_wording(value, style, expected):
    assert class_text.skills(value, style) == expected


def test_primary_ability_and_requirements():
    value: Json = [{"str": True}, {"dex": True}]
    assert class_text.primary_ability(value) == "Strength or Dexterity"
    assert class_text.primary_abilities(value) == ("str", "dex")
    requirements = as_obj({"or": [{"str": 13, "dex": 13}]}, "requirements")
    assert class_text.ability_requirements(requirements) == "Strength 13 or Dexterity 13"
