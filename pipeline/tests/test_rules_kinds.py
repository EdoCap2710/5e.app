"""Variant rule, action, skill and sense kinds: header wording (§5.1), facets (§6.2), reprints."""

import pytest

from conftest import TREE, fixture
from fivee_pipeline.body import Header, Table
from fivee_pipeline.categories import rules
from fivee_pipeline.model import FLAG_SRD, Entry, Ref
from fivee_pipeline.plaintext import inl_text
from kind_helpers import build_context, entries_of, fields

RULE_FILES = {
    path: TREE[path]
    for path in (
        "data/variantrules.json",
        "data/generated/gendata-variantrules.json",
        "data/actions.json",
        "data/skills.json",
        "data/senses.json",
    )
}
"""Repository path → fixture file of the rules category."""


@pytest.fixture
def rule_entries() -> dict[str, Entry]:
    return entries_of(RULE_FILES, rules.build)


def test_variant_rules_come_from_both_files(rule_entries):
    kinds = [i for i in rule_entries if i.startswith("variantrule:")]
    assert sorted(kinds) == [
        "variantrule:adamantine weapons|xge",
        "variantrule:alien technology|dmg",
        "variantrule:alien technology|xdmg",
        "variantrule:bright light|xphb",
        "variantrule:diagonal movement|xdmg",
        "variantrule:diagonals|dmg",
    ]


@pytest.mark.parametrize(
    ("entry_id", "subtitle", "rule_type"),
    [
        ("variantrule:alien technology|dmg", "Optional Rule", "O"),
        ("variantrule:alien technology|xdmg", "Core Rule", "C"),
        ("variantrule:diagonal movement|xdmg", "Variant Rule", "V"),
    ],
)
def test_variant_rule_subtitle_and_facet(rule_entries, entry_id, subtitle, rule_type):
    rule = rule_entries[entry_id]
    assert inl_text(rule.header.subtitle or ()) == subtitle
    assert rule.facets == {"ruleType": rule_type}
    assert rule.header.fields == ()


def test_variant_rule_reprint_targets_the_generated_rule(rule_entries):
    diagonals = rule_entries["variantrule:diagonals|dmg"]
    assert diagonals.reprinted_as == (Ref("variantrule", "diagonal movement|xdmg"),)
    assert any(
        isinstance(b, Table) for b in rule_entries["variantrule:alien technology|dmg"].body.blocks
    )


def test_variant_rule_srd_flag(rule_entries):
    assert rule_entries["variantrule:bright light|xphb"].flags & 2


def test_action_time_field_and_facet(rule_entries):
    attack = rule_entries["action:attack|phb"]
    assert attack.header.subtitle == ("Action",)
    assert fields(attack.header) == {"time": "1 action"}
    assert attack.facets == {"time": ("action",)}
    assert attack.flags & FLAG_SRD
    assert attack.reprinted_as == (Ref("action", "attack|xphb"),)


@pytest.mark.parametrize(
    ("entry_id", "time", "facet"),
    [
        ("action:cast a spell|phb", "Varies", ("varies",)),
        ("action:end concentration|phb", "Free", ("free",)),
        ("action:overrun|dmg", "1 action/1 bonus action", ("action", "bonus")),
    ],
)
def test_action_free_text_and_multiple_times(rule_entries, entry_id, time, facet):
    action = rule_entries[entry_id]
    assert fields(action.header) == {"time": time}
    assert action.facets == {"time": facet}


def test_action_without_time_has_no_field(rule_entries):
    mark = rule_entries["action:mark|dmg"]
    assert mark.header.fields == ()
    assert mark.facets == {}


def test_skill_ability(rule_entries):
    acrobatics = rule_entries["skill:acrobatics|phb"]
    assert acrobatics.header.subtitle == ("Skill",)
    assert fields(acrobatics.header) == {"ability": "Dexterity"}
    assert acrobatics.facets == {"ability": "dex"}
    assert acrobatics.reprinted_as == (Ref("skill", "acrobatics|xphb"),)


def test_sense_has_subtitle_only(rule_entries):
    blindsight = rule_entries["sense:blindsight|phb"]
    assert blindsight.header == Header(subtitle=("Sense",))
    assert blindsight.facets == {}


def test_rules_skip_copies():
    files = {path: fixture(name) for path, name in RULE_FILES.items()}
    skill = files["data/skills.json"]
    assert isinstance(skill, dict)
    skills = skill["skill"]
    assert isinstance(skills, list)
    skills.append({"name": "Copy", "source": "PHB", "_copy": {"name": "Acrobatics"}})
    built = {e.id for e in rules.build(files, build_context())}
    assert "skill:copy|phb" not in built
    assert "skill:acrobatics|phb" in built
