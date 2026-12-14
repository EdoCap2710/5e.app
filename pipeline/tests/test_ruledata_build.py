"""Rules data end to end: real records built into a database, read back from `header.rules`."""

import base64
import json
import shutil
import sqlite3

import pytest

from conftest import BUILD_INFO, FIXTURES
from fivee_pipeline.build import run_build
from fivee_pipeline.build_db import OutputPaths
from fivee_pipeline.categories import (
    backgrounds,
    classes,
    feats,
    items,
    languages,
    optfeatures,
    races,
)
from fivee_pipeline.fetch import UpstreamFiles
from fivee_pipeline.jsoncolumns import decompress
from fivee_pipeline.jsonutil import Json, as_obj, objects, parse_json
from fivee_pipeline.schema import JSON_DICTIONARY_KEY
from rules_helpers import at

TREE = {
    "data/class/class-rules.json": "class-rules.json",
    "data/races.json": "rules-races.json",
    "data/backgrounds.json": "rules-backgrounds.json",
    "data/feats.json": "rules-feats.json",
    "data/optionalfeatures.json": "optionalfeatures.json",
    "data/items-base.json": "rules-items-base.json",
    "data/items.json": "rules-items.json",
    "data/languages.json": "languages.json",
    "data/fluff-languages.json": "fluff-languages.json",
    "data/books.json": "books.json",
    "data/adventures.json": "adventures.json",
    "js/parser.js": "parser.js",
}
EMPTY = {
    "data/class/index.json": {"rules": "class-rules.json"},
    "data/class/fluff-index.json": {},
    "data/fluff-races.json": {"raceFluff": []},
    "data/fluff-backgrounds.json": {"backgroundFluff": []},
    "data/fluff-feats.json": {"featFluff": []},
    "data/fluff-optionalfeatures.json": {"optionalfeatureFluff": []},
    "data/magicvariants.json": {"magicvariant": []},
    "data/fluff-items.json": {"itemFluff": []},
}
CATEGORIES = tuple(
    m.CATEGORY for m in (classes, races, backgrounds, feats, optfeatures, items, languages)
)


@pytest.fixture(scope="module")
def build(tmp_path_factory: pytest.TempPathFactory) -> tuple[sqlite3.Connection, Json]:
    tmp = tmp_path_factory.mktemp("rules")
    root = tmp / "upstream"
    for repo_path, name in TREE.items():
        target = root / repo_path
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(FIXTURES / name, target)
    for repo_path, content in EMPTY.items():
        (root / repo_path).write_text(json.dumps(content))
    paths = OutputPaths(tmp / "5e.sqlite", tmp / "report")
    result = run_build(UpstreamFiles(root, "v2.42.0"), paths, BUILD_INFO, CATEGORIES)
    report = parse_json(result.report_path.read_bytes())
    return sqlite3.connect(result.db_path), report


def rules(build: tuple[sqlite3.Connection, Json], entry_id: str) -> Json:
    db, _ = build
    (encoded,) = db.execute(
        "SELECT value FROM meta WHERE key = ?", (JSON_DICTIONARY_KEY,)
    ).fetchone()
    dictionary = base64.b64decode(encoded)
    (header,) = db.execute("SELECT header FROM entry WHERE id = ?", (entry_id,)).fetchone()
    return as_obj(parse_json(decompress(header, dictionary)), entry_id).get("rules")


def test_fighter_2024_progression(build):
    fighter = as_obj(rules(build, "class:fighter|xphb"), "fighter")
    assert at(fighter, "hitDie") == 10
    assert at(fighter, "subclassLevels") == [3, 7, 10, 15, 18]
    assert at(fighter, "asiLevels") == [4, 6, 8, 12, 14, 16]
    assert at(fighter, "featSlots", 1, "known", 18) == 1


def test_wizard_2014_slots(build):
    casting = as_obj(as_obj(rules(build, "class:wizard|phb"), "wizard")["spellcasting"], "casting")
    assert at(casting, "slots", 16) == [4, 3, 3, 3, 2, 1, 1, 1, 1]
    assert at(casting, "cantrips", 3) == 4


def test_warlock_pact_slots(build):
    for warlock in ("class:warlock|phb", "class:warlock|xphb"):
        casting = as_obj(as_obj(rules(build, warlock), warlock)["spellcasting"], "casting")
        assert at(casting, "pactSlots", 0) == {"count": 1, "level": 1}
        assert at(casting, "pactSlots", 19) == {"count": 4, "level": 5}


def test_background_feat_resolves_to_the_version_entry(build):
    sage = as_obj(rules(build, "background:sage|xphb"), "sage")
    assert at(sage, "feats") == [{"fixed": ["feat:magic initiate; wizard|xphb"]}]
    assert at(sage, "abilities", 0) == {
        "choices": [{"from": ["con", "int", "wis"], "amounts": [2, 1]}]
    }


def test_species_lineage_choice(build):
    elf = as_obj(rules(build, "race:elf|xphb"), "elf")
    assert [at(s, "name") for s in objects(at(elf, "spells"))] == ["Drow", "High Elf", "Wood Elf"]


def test_feat_without_mechanics(build):
    assert rules(build, "feat:tough|xphb") == {"category": "O"}


def test_items(build):
    assert as_obj(rules(build, "item:chain mail|xphb"), "chain mail")["armor"] == {
        "category": "heavy",
        "ac": 16,
        "dexCap": 0,
        "strength": 13,
        "stealthDisadvantage": True,
    }
    longsword = as_obj(as_obj(rules(build, "item:longsword|xphb"), "longsword")["weapon"], "w")
    assert at(longsword, "masteries") == ["itemmastery:sap|xphb"]


def test_references_resolve_against_built_entries(build):
    dwarf = as_obj(rules(build, "race:dwarf|phb"), "dwarf")
    assert at(dwarf, "languages") == [{"fixed": ["language:common|phb", "language:dwarvish|phb"]}]
    _, report = build
    unresolved = {
        (at(i, "id"), at(i, "detail"))
        for i in objects(as_obj(report, "report")["issues"])
        if at(i, "type") == "unresolved_rule_ref"
    }
    assert ("race:dwarf|phb", "language:dwarvish|phb") in unresolved
    assert ("race:dwarf|phb", "language:common|phb") not in unresolved


def test_entries_without_rules_have_no_key(build):
    assert rules(build, "language:common|phb") is None
    assert rules(build, "classfeature:martial versatility|fighter|phb|4|tce") is None
