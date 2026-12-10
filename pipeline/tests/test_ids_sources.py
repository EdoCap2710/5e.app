"""Entry ids (§2.3), the edition rule (§2.4) and the source catalog."""

import pytest

from conftest import FIXTURES, fixture, record
from fivee_pipeline.kinds import id_key, make_id
from fivee_pipeline.model import BuildError
from fivee_pipeline.sources import SourceCatalog, build_catalog, entity_edition, parse_parser_js


@pytest.fixture
def catalog() -> SourceCatalog:
    parser = parse_parser_js((FIXTURES / "parser.js").read_text())
    return build_catalog(fixture("books.json"), fixture("adventures.json"), parser)


@pytest.mark.parametrize(
    ("parts", "expected"),
    [
        (("spell", "Fireball", "XPHB"), "spell:fireball|xphb"),
        (("race", "Elf (High)", "PHB"), "race:elf (high)|phb"),
        (("subclass", "Evoker", "Wizard", "XPHB", "XPHB"), "subclass:evoker|wizard|xphb|xphb"),
        (
            ("classfeature", "Divine Order", "Cleric", "XPHB", 1, "XPHB"),
            "classfeature:divine order|cleric|xphb|1|xphb",
        ),
        (("deity", "Myrkul", "Faerûnian", "PHB"), "deity:myrkul|faerûnian|phb"),
        (("spell", "Syluné's  Viper", "FRHoF"), "spell:syluné's  viper|frhof"),
    ],
)
def test_make_id_lowercases_and_keeps_everything_else(parts, expected):
    kind, *rest = parts
    assert make_id(kind, *rest) == expected


def test_id_parts_must_not_contain_pipes():
    with pytest.raises(BuildError, match="contains '\\|'"):
        id_key("bad|name", "PHB")


def test_parser_js_tables_expand_templates_and_references():
    tables = parse_parser_js((FIXTURES / "parser.js").read_text())
    assert tables.full["TftYP"] == "Tales from the Yawning Portal"
    assert tables.full["MisMV1"] == "Misplaced Monsters: Volume 1"
    assert tables.abv["XPHB"] == "PHB'24"
    assert tables.date["MisMV1"] == "2023-05-03"


def test_catalog_prefers_books_json_and_falls_back_to_parser(catalog):
    assert catalog.get("XPHB").name == "Player's Handbook (2024)"
    assert catalog.get("XPHB").abbreviation == "PHB'24"
    assert catalog.get("XPHB").group == "core"
    assert catalog.get("LMoP").is_adventure
    assert catalog.get("TftYP").published == "2017-04-04"
    assert catalog.get("TftYP").group == "other"


@pytest.mark.parametrize(
    ("source", "edition"),
    [("PHB", "2014"), ("XGE", "2014"), ("XPHB", "2024"), ("XDMG", "2024"), ("UNKNOWN", "2014")],
)
def test_edition_by_source_date(catalog, source, edition):
    assert catalog.edition(source) == edition


def test_unknown_source_falls_back_to_its_id(catalog):
    info = catalog.get("NOPE")
    assert (info.name, info.abbreviation, info.published) == ("NOPE", "NOPE", None)


@pytest.mark.parametrize(("value", "edition"), [("classic", "2014"), ("one", "2024")])
def test_edition_field_wins(catalog, value, edition):
    spell = dict(record("spells.json", "spell", "Fireball", "XPHB"))
    spell["edition"] = value
    assert entity_edition(spell, "XPHB", catalog) == edition


def test_edition_without_field_uses_source(catalog):
    spell = record("spells.json", "spell", "Fireball", "PHB")
    assert entity_edition(spell, "PHB", catalog) == "2014"
