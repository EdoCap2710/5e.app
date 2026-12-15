"""Class and subclass rules data on real records (§11.4)."""

from conftest import record
from fivee_pipeline.jsonutil import as_obj
from fivee_pipeline.ruledata.classes import class_rules, subclass_rules
from rules_helpers import at, items_at, plain_rules
lazy from fivee_pipeline.jsonutil import Json, JsonObj
lazy from fivee_pipeline.model import Ref

FILE = "class-rules.json"
VARIANT = "classfeature:martial versatility|fighter|phb|4|tce"


def lookup(ref: Ref) -> JsonObj | None:
    if ref.id != VARIANT:
        return None
    return record(FILE, "classFeature", "Martial Versatility", "TCE")


def class_of(name: str, source: str) -> dict[str, Json]:
    edition = "2024" if source == "XPHB" else "2014"
    rules, findings = plain_rules(
        lambda r, s: class_rules(r, s, lookup), record(FILE, "class", name, source), edition
    )
    assert findings == ()
    return rules


def test_fighter_2024_basics():
    rules = class_of("Fighter", "XPHB")
    assert at(rules, "hitDie") == 10
    assert at(rules, "saves") == ["str", "con"]
    assert at(rules, "primaryAbility") == [["str"], ["dex"]]
    assert at(rules, "proficiencies", "skills") == [
        {
            "choices": [
                {
                    "count": 2,
                    "from": [
                        "acrobatics",
                        "animal handling",
                        "athletics",
                        "history",
                        "insight",
                        "intimidation",
                        "persuasion",
                        "perception",
                        "survival",
                    ],
                }
            ]
        }
    ]
    assert at(rules, "proficiencies", "armor") == [
        {"fixed": ["light", "medium", "heavy", "shield"]}
    ]
    assert at(rules, "proficiencies", "weapons") == [{"fixed": ["simple", "martial"]}]


def test_fighter_2024_progression():
    rules = class_of("Fighter", "XPHB")
    assert at(rules, "subclassLevels") == [3, 7, 10, 15, 18]
    assert at(rules, "asiLevels") == [4, 6, 8, 12, 14, 16]
    assert at(rules, "features", 0) == {
        "level": 1,
        "id": "classfeature:fighting style|fighter|xphb|1|xphb",
    }
    assert at(rules, "weaponMasteries") == [3] * 3 + [4] * 6 + [5] * 6 + [6] * 5
    assert at(rules, "featSlots") == [
        {"name": "Fighting Style", "pool": {"pool": "feat", "category": ["FS"]}, "known": [1] * 20},
        {
            "name": "Epic Boon",
            "pool": {"pool": "feat", "category": ["EB"]},
            "known": [0] * 18 + [1] * 2,
        },
    ]
    assert at(rules, "columns", 0) == {
        "label": "Second Wind",
        "kind": "number",
        "values": [2] * 3 + [3] * 6 + [4] * 11,
    }
    assert "spellcasting" not in rules


def test_fighter_2024_multiclass_uses_the_primary_ability_rule():
    multiclass = at(class_of("Fighter", "XPHB"), "multiclass")
    assert at(multiclass, "requirements") == [{"str": 13}, {"dex": 13}]
    assert at(multiclass, "proficiencies", "weapons") == [{"fixed": ["martial"]}]


def test_fighter_2024_equipment_options():
    groups = at(class_of("Fighter", "XPHB"), "equipment", "groups")
    assert [at(o, "label") for o in items_at(groups, 0, "options")] == ["A", "B", "C"]
    assert at(groups, 0, "options", 0, "items", 3) == {"item": "item:javelin|xphb", "quantity": 8}
    assert at(groups, 0, "options", 2, "items") == [{"valueCp": 15500}]


def test_fighter_2014_or_requirement_and_optional_feature():
    rules = class_of("Fighter", "PHB")
    assert at(rules, "multiclass", "requirements") == [{"str": 13}, {"dex": 13}]
    assert {"level": 4, "id": VARIANT, "optional": True} in items_at(rules, "features")
    assert at(rules, "optionalFeatures") == [
        {
            "name": "Fighting Style",
            "pool": {"pool": "optfeature", "featureType": ["FS:F"]},
            "known": [1] * 20,
        }
    ]
    assert at(rules, "asiLevels") == [4, 6, 8, 12, 14, 16, 19]


def test_fighter_2014_equipment_pools_and_gold():
    equipment = at(class_of("Fighter", "PHB"), "equipment")
    assert at(equipment, "goldAlternative") == {"dice": "5d4", "multiplier": 10}
    assert at(equipment, "fromBackground") is True
    second = at(equipment, "groups", 1, "options")
    martial = {
        "pool": "item",
        "weapon": [True],
        "weaponCategory": ["martial"],
        "origin": ["base", "item"],
        "magic": [False],
    }
    assert at(second, 0, "items") == [{"pools": [martial]}, {"item": "item:shield|phb"}]
    assert at(second, 1, "items") == [{"pools": [martial], "quantity": 2}]


def test_wizard_2014_spellcasting():
    rules = class_of("Wizard", "PHB")
    casting = at(rules, "spellcasting")
    assert at(casting, "progression") == "full"
    assert at(casting, "ability") == "int"
    assert at(casting, "cantrips", 0) == 3
    assert at(casting, "preparedFormula") == {"ability": "int", "levelDivisor": 1}
    assert at(casting, "spellbook") == [6] + [2] * 19
    assert at(casting, "spellbookAnyLevel") is True
    assert len(items_at(casting, "slots")) == 20
    assert at(casting, "slots", 0) == [2, 0, 0, 0, 0, 0, 0, 0, 0]
    assert at(casting, "slots", 19) == [4, 3, 3, 3, 3, 2, 2, 1, 1]
    assert "columns" not in rules


def test_wizard_2014_weapons_from_the_display_list():
    weapons = at(class_of("Wizard", "PHB"), "proficiencies", "weapons")
    assert weapons == [
        {
            "fixed": [
                "item:dagger|phb",
                "item:dart|phb",
                "item:sling|phb",
                "item:quarterstaff|phb",
                "item:light crossbow|phb",
            ]
        }
    ]


def test_warlock_2014_pact_magic():
    rules = class_of("Warlock", "PHB")
    casting = at(rules, "spellcasting")
    assert at(casting, "progression") == "pact"
    assert at(casting, "known", 0) == 2
    assert at(casting, "pactSlots", 0) == {"count": 1, "level": 1}
    assert at(casting, "pactSlots", 10) == {"count": 3, "level": 5}
    assert at(casting, "fixedSpells", 0) == {"level": 11, "spellLevel": 6, "count": 1}
    assert "slots" not in as_obj(casting, "casting")
    assert [at(c, "label") for c in items_at(rules, "columns")] == ["Invocations Known"]
    assert [at(o, "name") for o in items_at(rules, "optionalFeatures")] == [
        "Eldritch Invocations",
        "Pact Boon",
    ]


def test_warlock_2024_prepared_spells_and_pact_slots():
    casting = at(class_of("Warlock", "XPHB"), "spellcasting")
    assert items_at(casting, "prepared")[:3] == [2, 3, 4]
    assert at(casting, "preparedChange") == "levelUp"
    assert at(casting, "pactSlots", 19) == {"count": 4, "level": 5}


def test_warlock_2024_spells_granted_by_level():
    spells = at(class_of("Warlock", "XPHB"), "spells")
    assert spells == [
        {"grants": [{"type": "prepared", "level": 9, "spell": "spell:contact other plane|xphb"}]}
    ]


def test_monk_2024_alternative_tools_and_filtered_weapons():
    rules = class_of("Monk", "XPHB")
    tools = at(rules, "proficiencies", "tools")
    assert [at(t, "choices", 0, "pools", 0, "type") for t in items_at(tools)] == [["AT"], ["INS"]]
    assert at(rules, "proficiencies", "weapons", 0, "all") == [
        {
            "pool": "item",
            "weapon": [True],
            "origin": ["base", "item"],
            "weaponCategory": ["martial"],
            "properties": ["L"],
        }
    ]
    kinds = {at(c, "label"): at(c, "kind") for c in items_at(rules, "columns")}
    assert kinds == {
        "Martial Arts": "dice",
        "Focus Points": "number",
        "Unarmored Movement": "speed",
    }
    assert at(rules, "columns", 0, "values", 0) == "1d6"
    assert at(rules, "multiclass", "requirements") == [{"dex": 13, "wis": 13}]


def test_third_caster_subclass():
    rules, findings = plain_rules(
        lambda r, s: subclass_rules(r, s, lookup, None),
        record(FILE, "subclass", "Eldritch Knight", "PHB"),
        "2014",
    )
    assert findings == ()
    casting = at(rules, "spellcasting")
    assert at(casting, "progression") == "1/3"
    assert at(casting, "slots", 2) == [2, 0, 0, 0, 0, 0, 0, 0, 0]
    assert at(casting, "known", 2) == 3
    assert at(rules, "spells", 0, "grants", 0) == {
        "type": "expanded",
        "level": 3,
        "all": {"pool": "spell", "level": [0], "classes": ["wizard"]},
    }
    assert at(rules, "features", 0, "level") == 3
