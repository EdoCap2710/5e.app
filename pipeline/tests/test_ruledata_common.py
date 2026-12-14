"""Rules data building blocks: references, resolution, pools and progressions (§11.1, §11.2)."""

import pytest

from fivee_pipeline.kinds import make_ref
from fivee_pipeline.model import Ref
from fivee_pipeline.ruledata.common import Scope, per_level, rules_of, spell_pool, weapon_pool
from fivee_pipeline.ruledata.model import (
    FINDING_UNPARSED,
    Notes,
    RuleObj,
    RuleRef,
    compact,
    resolve_rules,
)


def scope(source: str = "PHB", edition: str = "2014") -> Scope:
    return Scope(source, "2024" if edition == "2024" else "2014", Notes())


def test_explicit_source_gives_one_candidate():
    ref = scope().ref("item", "Chain Mail|XPHB")
    assert ref.candidates == (make_ref("item", "chain mail", "xphb"),)
    assert ref.unresolved_id == "item:chain mail|xphb"


def test_missing_source_tries_record_source_then_core_books():
    ref = scope("EFA", "2024").ref("item", "thieves' tools")
    assert [c.id for c in ref.candidates] == [
        "item:thieves' tools|efa",
        "item:thieves' tools|xphb",
        "item:thieves' tools|phb",
    ]
    assert ref.unresolved_id == "item:thieves' tools|xphb"


def test_upstream_markers_after_hash_are_dropped():
    ref = scope().ref("spell", "dancing lights|xphb#c")
    assert ref.candidates == (make_ref("spell", "dancing lights", "xphb"),)


def test_resolution_takes_the_first_existing_candidate_and_reports_the_rest():
    existing = {"item:thieves' tools|xphb"}
    rules: RuleObj = {
        "tools": [scope("EFA", "2024").ref("item", "thieves' tools")],
        "missing": scope("EFA", "2024").ref("language", "aquan"),
    }
    resolved, unresolved = resolve_rules(rules, lambda r: r.id if r.id in existing else None)
    assert resolved == {"tools": ["item:thieves' tools|xphb"], "missing": "language:aquan|xphb"}
    assert unresolved == ["language:aquan|xphb"]


def test_a_reference_needs_a_candidate():
    with pytest.raises(ValueError, match="at least one candidate"):
        RuleRef(())


def test_compact_drops_absent_parts():
    assert compact({"a": None, "b": [], "c": {}, "d": 0, "e": False, "f": [1]}) == {
        "d": 0,
        "e": False,
        "f": [1],
    }


@pytest.mark.parametrize(
    ("progression", "expected"),
    [
        ({"3": 2, "10": 3, "17": 4}, [0, 0] + [2] * 7 + [3] * 7 + [4] * 4),
        ([1, 3, 3], [1, 3] + [3] * 18),
    ],
)
def test_per_level_expands_totals(progression, expected):
    assert per_level(progression, Notes(), "x") == expected


def test_per_level_reports_an_unknown_shape():
    notes = Notes()
    assert per_level("1/day", notes, "x") is None
    assert [f.type for f in notes.findings] == [FINDING_UNPARSED]


def test_spell_filter_becomes_a_pool():
    found = spell_pool("level=0;1;2|class=Wizard|school=A;D", Notes())
    assert found == {
        "pool": "spell",
        "level": [0, 1, 2],
        "classes": ["wizard"],
        "school": ["abjuration", "divination"],
    }


def test_ritual_filter_becomes_a_boolean_facet():
    assert spell_pool("level=1|components & miscellaneous=ritual", Notes()) == {
        "pool": "spell",
        "level": [1],
        "ritual": [True],
    }


@pytest.mark.parametrize(
    "expression",
    ["level=0|class=Warlock|spell attack=m;r;o", "source=EGW;!XGE", "level=x"],
)
def test_unsupported_spell_filters_are_reported(expression):
    notes = Notes()
    assert spell_pool(expression, notes) is None
    assert notes.findings[0].detail == f"spell filter {expression!r}"


def test_weapon_filter_becomes_a_pool():
    assert weapon_pool("type=martial weapon|property=light;finesse", Notes()) == {
        "pool": "item",
        "weapon": [True],
        "origin": ["base", "item"],
        "weaponCategory": ["martial"],
        "properties": ["L", "F"],
    }


def test_unknown_weapon_filter_is_reported():
    notes = Notes()
    expression = "type=martial weapon;mundane weapon|miscellaneous=mundane"
    assert weapon_pool(expression, notes) is None
    assert notes.findings[0].type == FINDING_UNPARSED


def test_rules_of_returns_none_for_empty_rules():
    assert rules_of(lambda _record, _scope: {}, {"source": "PHB"}, "2014") == (None, ())


def test_ref_dataclass_is_hashable_for_dedupe():
    assert len({Ref("item", "a|phb"), Ref("item", "a|phb")}) == 1
