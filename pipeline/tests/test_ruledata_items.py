"""Item rules data on real records (§11.9)."""

import pytest

from conftest import fixture, record
from fivee_pipeline.categories import items
from fivee_pipeline.ruledata.items import item_rules
from fivee_pipeline.ruledata.model import resolve_rules
from kind_helpers import build_context
from rules_helpers import at, plain_rules
lazy from fivee_pipeline.jsonutil import Json

BASE = "rules-items-base.json"


def base(name: str, source: str) -> dict[str, Json]:
    edition = "2024" if source == "XPHB" else "2014"
    rules, findings = plain_rules(item_rules, record(BASE, "baseitem", name, source), edition)
    assert findings == ()
    return rules


@pytest.mark.parametrize("source", ["PHB", "XPHB"])
def test_heavy_armor(source):
    assert base("Chain Mail", source) == {
        "armor": {
            "category": "heavy",
            "ac": 16,
            "dexCap": 0,
            "strength": 13,
            "stealthDisadvantage": True,
        }
    }


def test_medium_armor_caps_dexterity_at_two():
    assert base("Breastplate", "PHB") == {"armor": {"category": "medium", "ac": 14, "dexCap": 2}}


def test_shield():
    assert base("Shield", "XPHB") == {"shield": {"ac": 2}}


def test_melee_weapon():
    assert base("Longsword", "XPHB") == {
        "weapon": {
            "category": "martial",
            "damage": "1d8",
            "damageType": "slashing",
            "versatileDamage": "1d10",
            "properties": ["V"],
            "masteries": ["itemmastery:sap|xphb"],
        }
    }


def test_ranged_weapon():
    weapon = at(base("Longbow", "XPHB"), "weapon")
    assert at(weapon, "ranged") is True
    assert at(weapon, "range") == {"normal": 150, "long": 600}
    assert at(weapon, "ammunition") == "item:arrow|xphb"
    assert at(weapon, "properties") == ["A", "H", "2H"]


def test_item_that_sets_an_ability_score():
    rules, _ = plain_rules(
        item_rules, record("rules-items.json", "item", "Belt of Hill Giant Strength", "DMG"), "2014"
    )
    assert rules == {"abilityScores": {"str": 21}}


def test_generated_variant_names_its_base_item_and_bonuses():
    files = {
        items.ITEMS_PATH: fixture("items.json"),
        items.BASE_PATH: fixture("items-base.json"),
        items.VARIANTS_PATH: fixture("magicvariants.json"),
        items.FLUFF_PATH: fixture("fluff-items.json"),
    }
    built = {e.id: e for e in items.build(files, build_context())}
    rules = built["item:+1 longsword|xdmg"].rules
    assert rules is not None
    resolved, _ = resolve_rules(rules, lambda _ref: None)
    assert at(resolved, "baseItem") == "item:longsword|xphb"
    assert at(resolved, "bonuses") == {"weaponAttack": 1, "weaponDamage": 1}
    assert at(resolved, "weapon", "damage") == "1d8"


def test_item_without_mechanics_has_no_rules():
    files = {
        items.ITEMS_PATH: fixture("items.json"),
        items.BASE_PATH: fixture("items-base.json"),
        items.VARIANTS_PATH: fixture("magicvariants.json"),
        items.FLUFF_PATH: fixture("fluff-items.json"),
    }
    built = {e.id: e for e in items.build(files, build_context())}
    assert built["item:wand of magic missiles|dmg"].rules is None
