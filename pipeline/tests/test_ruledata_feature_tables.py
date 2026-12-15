"""Choices read from the tables of class features, on real records (§11.4)."""

import pytest

from conftest import fixture, record
from fivee_pipeline.jsonutil import as_obj, objects
from fivee_pipeline.kinds import make_ref
from fivee_pipeline.ruledata.classes import class_rules, subclass_rules
from fivee_pipeline.ruledata.common import Scope
from fivee_pipeline.ruledata.feature_tables import beast_pool, item_pool
from fivee_pipeline.ruledata.model import FINDING_UNPARSED, Notes
from rules_helpers import at, items_at, plain_rules
lazy from fivee_pipeline.jsonutil import Json, JsonObj
lazy from fivee_pipeline.model import Ref

FILE = "class-choices.json"
NO_FLIGHT = {"speeds": ["fly"], "typeTags": ["swarm"]}


def lookup(ref: Ref) -> JsonObj | None:
    records = as_obj(fixture(FILE), FILE)
    for feature in objects(records["classFeature"]):
        if ref == make_ref(
            "classfeature",
            *(str(feature[k]) for k in ("name", "className", "classSource", "level", "source")),
        ):
            return feature
    for feature in objects(records["subclassFeature"]):
        keys = ("name", "className", "classSource", "subclassShortName", "subclassSource")
        if ref == make_ref(
            "subclassfeature",
            *(str(feature[k]) for k in (*keys, "level", "source")),
        ):
            return feature
    return None


def class_of(name: str, source: str) -> dict[str, Json]:
    rules, findings = plain_rules(
        lambda r, s: class_rules(r, s, lookup),
        record(FILE, "class", name, source),
        "2014" if source == "PHB" else "2024",
    )
    assert findings == ()
    return rules


def subclass_of(name: str, source: str, parent: str) -> dict[str, Json]:
    parent_record = record(FILE, "class", parent, source)
    rules, findings = plain_rules(
        lambda r, s: subclass_rules(r, s, lookup, parent_record),
        record(FILE, "subclass", name, source),
        "2014" if source == "PHB" else "2024",
    )
    assert findings == ()
    return rules


def scope() -> Scope:
    return Scope("EFA", "2024", Notes())


def test_magic_item_plans_known_by_level():
    plans = at(class_of("Artificer", "EFA"), "magicItemPlans")
    assert at(plans, "id") == "classfeature:replicate magic item|artificer|efa|2|efa"
    assert items_at(plans, "known") == [0] + [4] * 4 + [5] * 4 + [6] * 4 + [7] * 4 + [8] * 3


def test_magic_item_plan_tables_resolve_every_row():
    tables = items_at(class_of("Artificer", "EFA"), "magicItemPlans", "tables")
    assert [at(t, "level") for t in tables] == [2, 6, 10, 14]
    assert [len(items_at(t, "from")) for t in tables] == [15, 22, 10, 6]
    assert at(tables[0], "from", 0) == "item:alchemy jug|xdmg"
    assert "item:+1 weapon|xdmg" in items_at(tables[0], "from")
    assert "item:helm of awareness|efa" in items_at(tables[1], "from")
    assert "pools" not in as_obj(tables[1], "table")


def test_magic_item_plans_that_name_a_category_are_pools():
    tables = items_at(class_of("Artificer", "EFA"), "magicItemPlans", "tables")
    whole = {"pool": "item", "origin": ["item", "generic"]}
    assert at(tables[0], "pools") == [
        {**whole, "rarity": ["common"], "curse": [False], "not": {"type": ["P", "SC"]}}
    ]
    for index, rarity in ((2, "uncommon"), (3, "rare")):
        assert at(tables[index], "pools") == [
            {**whole, "wondrous": [True], "rarity": [rarity], "curse": [False]}
        ]


def test_wild_shape_known_forms_2024():
    steps = items_at(class_of("Druid", "XPHB"), "wildShape")
    assert [(at(s, "level"), at(s, "known")) for s in steps] == [(2, 4), (4, 6), (8, 8)]
    assert at(steps[0], "pool") == {
        "pool": "monster",
        "cr": ["0", "1/8", "1/4"],
        "type": ["beast"],
        "not": NO_FLIGHT,
    }
    assert at(steps[2], "pool", "not") == {"typeTags": ["swarm"]}


def test_wild_shape_2014_limits_flying_and_swimming():
    steps = items_at(class_of("Druid", "PHB"), "wildShape")
    assert [at(s, "level") for s in steps] == [2, 4, 8]
    assert at(steps[0], "pool", "not") == {"speeds": ["fly", "swim"], "typeTags": ["swarm"]}
    assert all("known" not in as_obj(s, "step") for s in steps)


def test_wild_shape_of_a_subclass_comes_from_its_nested_feature():
    steps = items_at(subclass_of("Circle of the Moon", "PHB", "Druid"), "wildShape")
    assert [at(s, "level") for s in steps] == [2, 4, 6, 8, 9, 12, 15, 18]
    assert [items_at(s, "pool", "cr")[-1] for s in steps] == [
        "1",
        "1",
        "2",
        "2",
        "3",
        "4",
        "5",
        "6",
    ]


def test_free_spellbook_spells_are_never_cantrips():
    grants = items_at(subclass_of("Illusionist", "XPHB", "Wizard"), "spells", 0, "grants")
    choices = [at(g, "choose", "pools", 0, "level") for g in grants if "choose" in as_obj(g, "g")]
    assert choices[:3] == [[1, 2], [1, 2], [1, 2, 3]]
    assert {"type": "known", "level": 3, "spell": "spell:minor illusion|xphb"} in grants


@pytest.mark.parametrize("expression", ["rarity=!common", "type=ring", "type=!ring|rarity=rare"])
def test_unknown_item_filter_is_reported(expression):
    where = scope()
    assert item_pool(expression, where) is None
    assert [f.type for f in where.notes.findings] == [FINDING_UNPARSED]


@pytest.mark.parametrize("expression", ["challenge rating=1", "type=!beast", "environment=arctic"])
def test_unknown_bestiary_filter_is_reported(expression):
    where = scope()
    assert beast_pool(expression, where) is None
    assert [f.type for f in where.notes.findings] == [FINDING_UNPARSED]
