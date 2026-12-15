"""Species, background, feat and optional feature rules data on real records (§11.5 to §11.8)."""

from conftest import record
from fivee_pipeline.jsonutil import as_obj
from fivee_pipeline.ruledata.model import FINDING_UNPARSED
from fivee_pipeline.ruledata.options import (
    background_rules,
    feat_rules,
    optfeature_rules,
    race_rules,
)
from rules_helpers import at, items_at, plain_rules
lazy from fivee_pipeline.jsonutil import Json, JsonObj
lazy from fivee_pipeline.model import Finding

ANY_TOOL = {
    "pool": "item",
    "type": ["AT", "GS", "INS", "T"],
    "origin": ["base", "item"],
    "magic": [False],
}
ABILITIES = ["str", "dex", "con", "int", "wis", "cha"]


def race(name: str, source: str) -> dict[str, Json]:
    edition = "2024" if source == "XPHB" else "2014"
    rules, findings = plain_rules(
        race_rules, record("rules-races.json", "race", name, source), edition
    )
    assert findings == ()
    return rules


def test_2014_race_grants():
    rules = race("Dwarf", "PHB")
    assert at(rules, "size") == ["medium"]
    assert at(rules, "speed") == {"walk": 25}
    assert at(rules, "senses") == {"darkvision": 60}
    assert at(rules, "abilities") == [{"fixed": {"con": 2}}]
    assert at(rules, "languages") == [{"fixed": ["language:common|phb", "language:dwarvish|phb"]}]
    assert at(rules, "tools") == [
        {
            "choices": [
                {
                    "count": 1,
                    "from": [
                        "item:smith's tools|phb",
                        "item:brewer's supplies|phb",
                        "item:mason's tools|phb",
                    ],
                }
            ]
        }
    ]
    assert at(rules, "weapons", 0, "fixed", 0) == "item:battleaxe|phb"
    assert at(rules, "resist") == [{"fixed": ["poison"]}]


def test_2014_race_ability_choice_and_any_skills():
    rules = race("Half-Elf", "PHB")
    assert at(rules, "abilities") == [
        {
            "fixed": {"cha": 2},
            "choices": [{"from": ["str", "dex", "con", "int", "wis"], "amounts": [1, 1]}],
        }
    ]
    assert at(rules, "skills") == [{"choices": [{"count": 2, "pools": [{"pool": "skill"}]}]}]
    assert at(rules, "languages", 0, "choices") == [
        {"count": 1, "pools": [{"pool": "language", "type": ["standard"]}]}
    ]


def test_2024_species_lineages_are_named_spell_alternatives():
    rules = race("Elf", "XPHB")
    assert [at(s, "name") for s in items_at(rules, "spells")] == ["Drow", "High Elf", "Wood Elf"]
    drow = at(rules, "spells", 0)
    assert at(drow, "ability") == {"choose": ["int", "wis", "cha"]}
    assert at(drow, "grants", 0) == {
        "type": "innate",
        "level": 3,
        "uses": {"per": "daily", "count": 1},
        "spell": "spell:faerie fire|xphb",
    }
    assert at(rules, "spells", 1, "grants", 2) == {
        "type": "known",
        "level": 1,
        "choose": {"count": 1, "pools": [{"pool": "spell", "level": [0], "classes": ["wizard"]}]},
    }
    assert at(rules, "skills") == [
        {"choices": [{"count": 1, "from": ["insight", "perception", "survival"]}]}
    ]


def test_2024_species_size_choice_and_origin_feat():
    rules = race("Human", "XPHB")
    assert at(rules, "size") == ["small", "medium"]
    assert at(rules, "feats") == [
        {"choices": [{"count": 1, "pools": [{"pool": "feat", "category": ["O"]}]}]}
    ]
    assert at(race("Tiefling", "XPHB"), "resist") == [
        {"choices": [{"count": 1, "from": ["poison", "necrotic", "fire"]}]}
    ]


def background(name: str, source: str) -> dict[str, Json]:
    edition = "2024" if source == "XPHB" else "2014"
    rules, findings = plain_rules(
        background_rules, record("rules-backgrounds.json", "background", name, source), edition
    )
    assert findings == ()
    return rules


def test_2024_background_weighted_abilities_feat_and_equipment():
    rules = background("Sage", "XPHB")
    assert at(rules, "abilities") == [
        {"choices": [{"from": ["con", "int", "wis"], "amounts": [2, 1]}]},
        {"choices": [{"from": ["con", "int", "wis"], "amounts": [1, 1, 1]}]},
    ]
    assert at(rules, "feats") == [{"fixed": ["feat:magic initiate; wizard|xphb"]}]
    assert at(rules, "skills") == [{"fixed": ["arcana", "history"]}]
    assert at(rules, "tools") == [{"fixed": ["item:calligrapher's supplies|xphb"]}]
    options = at(rules, "equipment", 0, "options")
    assert at(options, 0, "items", 3) == {"item": "item:parchment|xphb", "quantity": 8}
    assert at(options, 1) == {"label": "B", "items": [{"valueCp": 5000}]}


def test_2014_background_equipment_specials():
    equipment = at(background("Acolyte", "PHB"), "equipment")
    assert at(equipment, 0, "fixed", 0) == {
        "item": "item:holy symbol|phb",
        "name": "holy symbol (a gift to you when you entered the priesthood)",
    }
    assert {"special": "sticks of incense", "quantity": 5} in items_at(equipment, 0, "fixed")
    assert {"item": "item:pouch|phb", "containsCp": 1500} in items_at(equipment, 0, "fixed")
    assert at(equipment, 1, "options", 1) == {"label": "b", "items": [{"special": "prayer wheel"}]}


def test_mixed_skill_tool_language_alternatives():
    rules = background("Custom Background", "PHB")
    language = {"pool": "language"}
    assert at(rules, "skillsToolsLanguages") == [
        {"choices": [{"count": 2, "pools": [language]}]},
        {"choices": [{"count": 1, "pools": [language]}, {"count": 1, "pools": [ANY_TOOL]}]},
        {"choices": [{"count": 1, "pools": [ANY_TOOL]}]},
    ]


def test_suggested_characteristics():
    characteristics = at(background("Acolyte", "PHB"), "characteristics")
    assert list(as_obj(characteristics, "characteristics")) == [
        "personalityTraits",
        "ideals",
        "bonds",
        "flaws",
    ]
    assert len(items_at(characteristics, "personalityTraits")) == 8
    assert at(characteristics, "personalityTraits", 1) == (
        "I can find common ground between the fiercest enemies, empathizing with them and always "
        "working toward peace."
    )
    assert at(characteristics, "ideals", 1) == {
        "text": "Charity. I always try to help those in need, no matter what the personal cost.",
        "alignment": "good",
    }
    assert len(items_at(characteristics, "bonds")) == 6
    assert len(items_at(characteristics, "flaws")) == 6


def test_ideal_markup_becomes_plain_text():
    ideals = items_at(background("Azorius Functionary", "GGR"), "characteristics", "ideals")
    assert ideals[0] == {
        "text": "Guild. My guild is all that really matters.",
        "alignment": "any",
    }


def test_ideal_alignment_written_as_law():
    ideals = items_at(background("Volstrucker Agent", "EGW"), "characteristics", "ideals")
    assert ideals[0] == {
        "text": "Order. The will of the crown is absolute.",
        "alignment": "lawful",
    }


def test_ideal_without_alignment_keeps_its_parentheses():
    ideals = items_at(background("Vizier", "PSA"), "characteristics", "ideals")
    assert ideals[0] == {
        "text": (
            "Solidarity. The worthy must respect the worthy. In the afterlife, all will be united "
            "in goal and action. (Oketra)"
        )
    }


def test_suggestion_tables_headed_horror_characteristics():
    characteristics = at(background("Haunted One", "VRGR"), "characteristics")
    for key in ("personalityTraits", "ideals", "bonds", "flaws"):
        assert len(items_at(characteristics, key)) == 12
    assert "alignment" not in as_obj(at(characteristics, "ideals", 0), "ideal")


def test_background_with_personality_traits_only():
    characteristics = as_obj(
        at(background("Lorehold Student", "SCC"), "characteristics"), "characteristics"
    )
    assert list(characteristics) == ["personalityTraits"]
    assert len(items_at(characteristics, "personalityTraits")) == 6


def test_background_that_uses_the_tables_of_another():
    assert at(background("City Watch", "SCAG"), "characteristics") == {
        "tablesOf": "background:soldier|phb"
    }


def test_background_without_suggestions():
    assert "characteristics" not in background("Sage", "XPHB")
    assert "characteristics" not in background("Custom Background", "PHB")


def test_suggestion_table_with_a_missing_row_is_reported():
    broken: JsonObj = {
        "name": "Acolyte",
        "source": "PHB",
        "entries": [{"type": "table", "colLabels": ["d6", "Bond"], "rows": [["1", "A bond."]]}],
    }
    rules, findings = plain_rules(background_rules, broken, "2014")
    assert rules == {}
    assert [f.type for f in findings] == [FINDING_UNPARSED]


def feat(name: str, source: str) -> tuple[dict[str, Json], tuple[Finding, ...]]:
    edition = "2024" if source == "XPHB" else "2014"
    return plain_rules(feat_rules, record("rules-feats.json", "feat", name, source), edition)


def test_feat_without_structured_mechanics_keeps_its_category():
    assert feat("Tough", "XPHB") == ({"category": "O"}, ())


def test_ability_score_improvement_alternatives():
    rules, _ = feat("Ability Score Improvement", "XPHB")
    assert rules == {
        "category": "G",
        "repeatable": True,
        "prerequisites": [{"level": 4}],
        "abilities": [
            {"choices": [{"from": ABILITIES, "amounts": [2]}]},
            {"choices": [{"from": ABILITIES, "amounts": [1, 1]}]},
        ],
    }


def test_feat_saving_throw_choice():
    rules, _ = feat("Resilient", "XPHB")
    assert at(rules, "saves") == [{"choices": [{"count": 1, "from": ABILITIES}]}]
    assert at(rules, "abilities") == [{"choices": [{"from": ABILITIES, "amounts": [1]}]}]


def test_feat_optional_feature_slot_and_spellcasting_prerequisite():
    rules, _ = feat("Eldritch Adept", "TCE")
    assert at(rules, "optionalFeatures") == [
        {
            "name": "Eldritch Invocations",
            "pool": {"pool": "optfeature", "featureType": ["EI"]},
            "count": 1,
        }
    ]
    assert at(rules, "prerequisites") == [{"spellcasting": ["spellcastingOrPactMagic"]}]


def test_feat_spell_choices_by_name():
    rules, _ = feat("Magic Initiate", "XPHB")
    assert [at(s, "name") for s in items_at(rules, "spells")] == [
        "Cleric Spells",
        "Druid Spells",
        "Wizard Spells",
    ]
    assert at(rules, "spells", 0, "grants", 0) == {
        "type": "innate",
        "uses": {"per": "daily", "count": 1},
        "choose": {"count": 1, "pools": [{"pool": "spell", "level": [1], "classes": ["cleric"]}]},
    }


def test_unsupported_spell_filter_is_left_out_and_reported():
    rules, findings = feat("Spell Sniper", "PHB")
    assert {f.type for f in findings} == {FINDING_UNPARSED}
    assert "spells" not in rules
    assert at(rules, "prerequisites") == [{"spellcasting": ["spell"]}]


def test_optional_feature_prerequisites():
    rules_2024, _ = plain_rules(
        optfeature_rules,
        record("optionalfeatures.json", "optionalfeature", "Agonizing Blast", "XPHB"),
        "2024",
    )
    assert rules_2024 == {
        "featureType": ["EI"],
        "prerequisites": [
            {
                "level": 2,
                "class": "warlock",
                "spellPools": [{"pool": "spell", "level": [0], "classes": ["warlock"]}],
                "text": ["Warlock Cantrip That Deals Damage"],
            }
        ],
    }
    rules_2014, _ = plain_rules(
        optfeature_rules,
        record("optionalfeatures.json", "optionalfeature", "Agonizing Blast", "PHB"),
        "2014",
    )
    assert at(rules_2014, "prerequisites") == [{"spells": ["spell:eldritch blast|phb"]}]
