"""Spell and condition kinds: header wording (§5) and facets (§6) on fixture records."""

import pytest

from conftest import FIXTURES, fixture, record
from fivee_pipeline.body import Header, PendingLink
from fivee_pipeline.categories import conditions, discover, spells
from fivee_pipeline.category import BuildContext
from fivee_pipeline.jsonutil import JsonObj, as_obj, objects
from fivee_pipeline.model import FLAG_BASIC_RULES, FLAG_FLUFF_IMAGES, FLAG_SRD, Entry, Ref
from fivee_pipeline.plaintext import inl_text
from fivee_pipeline.records import FluffIndex, records
from fivee_pipeline.sources import build_catalog, parse_parser_js


@pytest.fixture
def ctx() -> BuildContext:
    parser = parse_parser_js((FIXTURES / "parser.js").read_text())
    return BuildContext(build_catalog(fixture("books.json"), fixture("adventures.json"), parser))


def build_spell(ctx: BuildContext, name: str, source: str) -> Entry:
    fluff = FluffIndex.of(records({"f": fixture("fluff-spells.json")}, "spellFluff"))
    lookup = fixture("gendata-spell-source-lookup.json")
    return spells.build_spell(record("spells.json", "spell", name, source), ctx, lookup, fluff)


def fields(header: Header) -> dict[str, str]:
    return {f.k: inl_text(f.v) for f in header.fields}


def test_registry_discovers_categories_in_module_order():
    names = [c.name for c in discover()]
    assert {"classes", "conditions", "optfeatures", "spells"} <= set(names)
    assert names == sorted(names)


def test_fireball_2024_header(ctx):
    fireball = build_spell(ctx, "Fireball", "XPHB")
    assert fireball.header.subtitle == ("Level 3 Evocation",)
    assert fields(fireball.header) == {
        "time": "Action",
        "range": "150 feet",
        "components": "V, S, M (a ball of bat guano and sulfur)",
        "duration": "Instantaneous",
        "classes": "Sorcerer, Wizard, Evoker, Mage",
    }
    classes = next(f.v for f in fireball.header.fields if f.k == "classes")
    assert classes[0] == PendingLink("class", "sorcerer|xphb", ("Sorcerer",), "class")


def test_fireball_2014_header(ctx):
    fireball = build_spell(ctx, "Fireball", "PHB")
    assert fireball.header.subtitle == ("3rd-level evocation",)
    assert fields(fireball.header)["time"] == "1 action"
    assert fireball.edition == "2014"


def test_concentration_duration_links_status_by_edition(ctx):
    earthquake = build_spell(ctx, "Earthquake", "PHB")
    duration = next(f.v for f in earthquake.header.fields if f.k == "duration")
    assert duration[0] == PendingLink("status", "concentration|phb", ("Concentration",), "status")
    assert inl_text(duration) == "Concentration, up to 1 minute"


def test_spell_entry_identity_flags_and_fluff(ctx):
    fireball = build_spell(ctx, "Fireball", "PHB")
    assert fireball.id == "spell:fireball|phb"
    assert fireball.page == 241
    assert fireball.flags & FLAG_SRD
    assert fireball.flags & FLAG_BASIC_RULES
    assert fireball.flags & FLAG_FLUFF_IMAGES
    assert fireball.body.images[0].path == "spells/PHB/Fireball.webp"
    assert fireball.reprinted_as == (Ref("spell", "fireball|xphb"),)
    assert fireball.findings == ()


def test_spell_facets(ctx):
    fireball = build_spell(ctx, "Fireball", "XPHB")
    assert fireball.facets == {
        "level": 3,
        "school": "evocation",
        "ritual": False,
        "concentration": False,
        "castingTime": ("action",),
        "rangeType": "feet",
        "rangeFeet": 150,
        "components": ("v", "s", "m"),
        "materialCost": False,
        "materialConsumed": False,
        "duration": ("instant",),
        "classes": ("sorcerer", "wizard", "evoker", "mage"),
        "damage": ("fire",),
        "saves": ("dexterity",),
    }
    assert Ref("subclass", "evoker|wizard|xphb|xphb") in fireball.facet_refs["subclasses"]


def test_area_spell_range_and_facets(ctx):
    spray = build_spell(ctx, "Prismatic Spray", "XPHB")
    assert fields(spray.header)["range"] == "Self"
    assert spray.facets["rangeType"] == "self"
    assert spray.facets["area"] == ("cone",)
    assert "rangeFeet" not in spray.facets


@pytest.mark.parametrize(
    ("time", "style", "expected"),
    [
        ({"number": 1, "unit": "bonus"}, "2024", "Bonus action"),
        ({"number": 1, "unit": "bonus"}, "2014", "1 bonus action"),
        ({"number": 10, "unit": "minute"}, "2024", "10 minutes"),
    ],
)
def test_casting_time_wording(time, style, expected):
    assert spells.casting_time({"time": [time]}, style) == expected


def test_ritual_adds_time_in_2024_and_subtitle_tag_in_2014():
    spell: JsonObj = {
        "level": 1,
        "school": "D",
        "meta": {"ritual": True},
        "time": [{"number": 1, "unit": "action"}],
    }
    assert spells.casting_time(spell, "2024") == "Action or Ritual"
    assert spells.level_school(spell, "2014") == "1st-level divination (ritual)"
    assert spells.level_school(spell, "2024") == "Level 1 Divination"


def test_join_conjunct_uses_oxford_comma():
    assert spells.join_conjunct(["a", "b", "c"], ", ", " or ") == "a, b, or c"
    assert spells.join_conjunct(["a", "b"], ", ", " or ") == "a or b"


def test_conditions_build_condition_disease_status(ctx):
    files = {
        conditions.DATA_PATH: fixture("conditionsdiseases.json"),
        conditions.FLUFF_PATH: fixture("fluff-conditionsdiseases.json"),
    }
    built = {e.id: e for e in conditions.build(files, ctx)}
    assert set(built) == {
        "condition:blinded|phb",
        "condition:blinded|xphb",
        "disease:cackle fever|dmg",
        "status:concentration|phb",
        "status:concentration|xphb",
    }
    assert built["disease:cackle fever|dmg"].header.subtitle == ("Disease",)
    assert built["status:concentration|xphb"].header.subtitle == ("Status",)
    blinded = built["condition:blinded|phb"]
    assert blinded.reprinted_as == (Ref("condition", "blinded|xphb"),)
    assert blinded.body.images
    assert all(e.facets == {} for e in built.values())
    assert all(e.findings == () for e in built.values())


def test_spells_build_reads_every_spell(ctx):
    files = {
        "data/spells/spells-fixture.json": fixture("spells.json"),
        "data/spells/fluff-spells-fixture.json": fixture("fluff-spells.json"),
        spells.LOOKUP_PATH: fixture("gendata-spell-source-lookup.json"),
    }
    built = spells.build(files, ctx)
    assert len(built) == len(objects(as_obj(fixture("spells.json"), "spells").get("spell")))
