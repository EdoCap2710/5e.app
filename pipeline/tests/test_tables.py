"""Table kind: `tables.json` and generated tables and table groups."""

import pytest

from conftest import TREE
from fivee_pipeline.body import Table
from fivee_pipeline.categories import tables
from fivee_pipeline.model import Entry, Ref
from fivee_pipeline.plaintext import inl_text
from kind_helpers import entries_of


@pytest.fixture
def table_entries() -> dict[str, Entry]:
    files = {p: TREE[p] for p in (tables.DATA_PATH, tables.GENERATED_PATH)}
    return entries_of(files, tables.build)


def test_table_entries_from_both_files(table_entries):
    assert sorted(table_entries) == [
        "table:ability score point costs|xphb",
        "table:damage types|phb",
        "table:speed factor initiative modifiers|dmg",
        "table:variant: customizing ability scores; ability score point cost|phb",
    ]


def test_table_subtitle_is_caption_or_table(table_entries):
    cost = table_entries["table:variant: customizing ability scores; ability score point cost|phb"]
    assert cost.header.subtitle == ("Ability Score Point Cost",)
    assert table_entries["table:damage types|phb"].header.subtitle == ("Table",)
    assert table_entries["table:damage types|phb"].facets == {}


def test_table_body_and_reprint(table_entries):
    cost = table_entries["table:variant: customizing ability scores; ability score point cost|phb"]
    assert [type(b) for b in cost.body.blocks] == [Table]
    assert cost.reprinted_as == (Ref("table", "ability score point costs|xphb"),)


def test_table_group_body_is_its_tables_in_a_row(table_entries):
    group = table_entries["table:speed factor initiative modifiers|dmg"]
    assert [type(b) for b in group.body.blocks] == [Table, Table]
    first = group.body.blocks[0]
    assert isinstance(first, Table)
    assert inl_text(first.cols[0].label) == "Factor"
