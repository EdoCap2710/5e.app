"""Entries → blocks (data-format §4.3, §4.4), on upstream records from the fixtures."""

import pytest

from conftest import fixture, record
from fivee_pipeline.body import (
    Cell,
    Dice,
    Hr,
    Img,
    Inset,
    ListBlock,
    Para,
    PendingLink,
    Quote,
    Sec,
    Styled,
    Table,
)
from fivee_pipeline.jsonutil import Json, as_obj, list_of, objects
from fivee_pipeline.model import Edition, Finding, Ref
from fivee_pipeline.normalize import NormalizeOptions, Normalizer, normalize_entries
from fivee_pipeline.plaintext import blocks_text


def norm(entries: Json, depth: int = 1, style: Edition = "2024"):
    blocks, findings = normalize_entries(entries, depth, NormalizeOptions(style=style))
    return blocks, findings


def test_strings_become_paragraphs():
    blinded = record("conditionsdiseases.json", "condition", "Blinded", "XPHB")
    blocks, findings = norm(blinded["entries"])
    assert blocks[0] == Para(
        ("While you have the Blinded condition, you experience the following effects.",)
    )
    assert findings == ()


def test_named_entries_become_heading_sections_at_low_depth():
    blinded = record("conditionsdiseases.json", "condition", "Blinded", "XPHB")
    blocks, _ = norm(blinded["entries"], depth=1)
    sec = blocks[1]
    assert isinstance(sec, Sec)
    assert (sec.title, sec.style, sec.lvl) == (("Can't See",), "h", 1)


def test_named_entries_are_run_in_from_depth_two():
    fireball = record("spells.json", "spell", "Fireball", "XPHB")
    blocks, _ = norm(fireball["entriesHigherLevel"], depth=2)
    (sec,) = blocks
    assert isinstance(sec, Sec)
    assert (sec.title, sec.style, sec.lvl) == (("Using a Higher-Level Spell Slot",), "run", 2)


def test_lists_map_to_bullet_items():
    blinded = record("conditionsdiseases.json", "condition", "Blinded", "PHB")
    blocks, _ = norm(blinded["entries"])
    (lst,) = blocks
    assert isinstance(lst, ListBlock)
    assert lst.style == "bullet"
    assert len(lst.items) == 2
    assert lst.items[0].title is None


def test_table_with_cell_rolls_and_die_label():
    chaos_bolt = record("spells.json", "spell", "Chaos Bolt", "XGE")
    blocks, _ = norm(chaos_bolt["entries"], depth=2)
    table = next(b for b in blocks if isinstance(b, Table))
    assert table.caption == ("Chaos Bolt",)
    assert table.roll == "1d8"
    assert [(c.align, c.w) for c in table.cols] == [("c", 2), ("l", 10)]
    assert table.rows[0] == (Cell(c=("1",)), Cell(c=("Acid",)))
    assert len(table.rows) == 8


def test_table_cells_keep_inline_markup():
    spray = record("spells.json", "spell", "Prismatic Spray", "XPHB")
    blocks, _ = norm(spray["entries"], depth=2)
    table = next(b for b in blocks if isinstance(b, Table))
    assert table.roll == "1d8"
    effect = table.rows[0][1].c
    assert effect is not None
    assert effect[0] == Styled("b", ("Red.",))
    assert Dice(("12d6",), e="12d6") in effect


@pytest.mark.parametrize(
    ("roll", "expected"),
    [
        ({"exact": 7}, "7"),
        ({"exact": 1, "pad": True}, "01"),
        ({"min": 2, "max": 5}, "2\u20135"),
        ({"min": 1, "max": 5, "pad": True}, "01\u201305"),
        ({"min": 96}, "96+"),
    ],
)
def test_roll_cells(roll, expected):
    table: Json = {
        "type": "table",
        "colLabels": ["d100", "Effect"],
        "rows": [[{"type": "cell", "roll": roll}, "x"]],
    }
    (block,), _ = norm([table])
    assert isinstance(block, Table)
    assert block.rows[0][0] == Cell(c=(expected,))
    assert block.roll == "1d100"


def test_roll_cell_with_entry_keeps_roll_first():
    cell: Json = {"type": "cell", "roll": {"exact": 1}, "entry": "Ace of hearts"}
    (block,), _ = norm([{"type": "table", "colLabels": ["d4"], "rows": [[cell]]}])
    assert isinstance(block, Table)
    assert block.rows[0][0] == Cell(c=("1 Ace of hearts",))


def test_row_wrappers_and_numbers_and_block_cells():
    table: Json = {
        "type": "table",
        "colLabels": ["A", "B"],
        "colStyles": ["col-1-2 text-right", "col-6"],
        "rows": [{"type": "row", "row": [1.5, {"type": "list", "items": ["x"]}]}],
        "footnotes": ["{@note note}"],
    }
    (block,), _ = norm([table])
    assert isinstance(block, Table)
    assert [(c.align, c.w) for c in block.cols] == [("r", None), ("l", 6)]
    first, second = block.rows[0]
    assert first == Cell(c=("1.5",))
    assert second.b is not None
    assert isinstance(second.b[0], ListBlock)
    assert block.roll is None
    assert block.foot == ((Styled("note", ("note",)),),)


def test_quickref_and_filter_are_plain_text():
    earthquake = record("spells.json", "spell", "Earthquake", "PHB")
    blocks, findings = norm(earthquake["entries"], depth=2)
    assert findings == ()
    assert "difficult terrain" in blocks_text(blocks)


def test_options_and_ref_class_feature_embed_titles():
    divine_order = record("class-cleric-features.json", "classFeature", "Divine Order", "XPHB")
    embedded = (Para(("embedded",)),)

    def embed(ref: Ref, depth: int):
        return embedded if ref.kind == "classfeature" and depth == 2 else None

    blocks, findings = normalize_entries(divine_order["entries"], 1, NormalizeOptions(embed=embed))
    assert findings == ()
    protector, thaumaturge = blocks[1:]
    assert isinstance(protector, Sec)
    assert protector.b == embedded
    assert protector.title == (
        PendingLink("classfeature", "protector|cleric|xphb|1|xphb", ("Protector",), "classFeature"),
    )
    assert isinstance(thaumaturge, Sec)


def test_filter_tags_in_class_features_are_plain():
    protector = record("class-cleric-features.json", "classFeature", "Protector", "XPHB")
    (para,), findings = norm(protector["entries"])
    assert findings == ()
    assert isinstance(para, Para)
    assert para.c[0] == (
        "Trained for battle, you gain proficiency with Martial weapons"
        " and training with Heavy armor."
    )


@pytest.mark.parametrize(
    ("entry", "expected"),
    [
        (
            {"type": "inset", "name": "Note", "entries": ["x"]},
            Inset((Para(("x",)),), "note", ("Note",)),
        ),
        ({"type": "insetReadaloud", "entries": ["x"]}, Inset((Para(("x",)),), "readaloud", None)),
        (
            {"type": "variant", "name": "Rule", "entries": ["x"]},
            Inset((Para(("x",)),), "variant", ("Variant: Rule",)),
        ),
        (
            {"type": "quote", "entries": ["x"], "by": "Elminster", "from": "a book"},
            Quote((Para(("x",)),), ("Elminster",), ("a book",)),
        ),
        ({"type": "hr"}, Hr()),
        ({"type": "section", "name": "S", "entries": ["x"]}, Sec((Para(("x",)),), ("S",), "h", 0)),
        (
            {"type": "variantInner", "name": "V", "entries": ["x"]},
            Sec((Para(("x",)),), ("V",), "run", 2),
        ),
        ({"type": "bonus", "value": 2}, Para(("+2",))),
        ({"type": "bonusSpeed", "value": 0}, Para(("—",))),
        ({"type": "bonusSpeed", "value": 10}, Para(("+10 ft.",))),
        (
            {"type": "dice", "toRoll": [{"number": 1, "faces": 6, "modifier": 2}]},
            Para((Dice(("1d6+2",), e="1d6+2"),)),
        ),
        ({"type": "inline", "entries": ["a ", "{@b b}"]}, Para(("a ", Styled("b", ("b",))))),
        (
            {
                "type": "link",
                "text": "statgen",
                "href": {"type": "internal", "path": "statgen.html"},
            },
            Para(("statgen",)),
        ),
        (
            {
                "type": "image",
                "href": {"type": "internal", "path": "spells/XPHB/Fireball.webp"},
                "width": 2,
                "height": 3,
                "credit": "C",
            },
            Img("spells/XPHB/Fireball.webp", 2, 3, None, "C"),
        ),
        (
            {
                "type": "image",
                "href": {"type": "internal", "path": "bestiary/VD/Book of Vile Darkness.webp"},
                "credit": "",
            },
            Img("bestiary/VD/Book of Vile Darkness.webp"),
        ),
    ],
)
def test_block_types(entry, expected):
    (block,), findings = norm([entry])
    assert findings == ()
    assert block == expected


def test_list_styles_and_item_titles():
    entry: Json = {
        "type": "list",
        "style": "list-hang-notitle",
        "items": [{"type": "item", "name": "Title.", "entry": "Body"}, "plain"],
    }
    (block,), _ = norm([entry])
    assert isinstance(block, ListBlock)
    assert block.style == "hang"
    assert block.items[0].title == ("Title.",)
    assert block.items[0].b == (Para(("Body",)),)
    assert block.items[1].b == (Para(("plain",)),)


def test_list_no_bullets_is_plain():
    (block,), _ = norm([{"type": "list", "style": "list-no-bullets", "items": ["x"]}])
    assert isinstance(block, ListBlock)
    assert block.style == "plain"


@pytest.mark.parametrize(
    ("style", "expected"),
    [
        ("2014", " = 8 + your proficiency bonus + your Wisdom modifier"),
        ("2024", " = 8 + Wisdom modifier + Proficiency Bonus"),
    ],
)
def test_ability_dc_wording_follows_edition(style, expected):
    (block,), _ = norm([{"type": "abilityDc", "name": "Spell", "attributes": ["wis"]}], style=style)
    assert block == Para((Styled("b", ("Spell save DC",)), expected))


def test_spellcasting_entry_lists_spells_by_frequency():
    entry: Json = {
        "type": "spellcasting",
        "name": "Innate Spellcasting",
        "headerEntries": ["The creature casts:"],
        "will": ["{@spell mage hand}"],
        "daily": {"1e": ["{@spell fly}", "{@spell fireball}"]},
        "spells": {
            "0": {"spells": ["{@spell light}"]},
            "1": {"slots": 4, "spells": ["{@spell shield}"]},
        },
        "ability": "cha",
    }
    (sec,), findings = norm([entry])
    assert findings == ()
    assert isinstance(sec, Sec)
    assert sec.style == "run"
    assert sec.title == ("Innate Spellcasting",)
    lists = [b for b in sec.b if isinstance(b, ListBlock)]
    titles = [item.title for lst in lists for item in lst.items]
    assert titles == [
        ("At will:",),
        ("1/day each:",),
        ("Cantrips (at will):",),
        ("1st level (4 slots):",),
    ]


def test_statblock_becomes_link():
    (block,), _ = norm([{"type": "statblock", "tag": "creature", "name": "Spy", "source": "MM"}])
    assert block == Para((PendingLink("monster", "spy|mm", ("Spy",), "creature"),))


def test_external_image_is_dropped_and_reported():
    blocks, findings = norm([{"type": "image", "href": {"type": "external", "url": "https://x"}}])
    assert blocks == ()
    assert findings == (Finding("dropped_content", "image external"),)


def test_unknown_entry_type_keeps_text_and_reports():
    blocks, findings = norm([{"type": "mystery", "entries": ["kept {@b text}"]}])
    assert blocks == (Para(("kept text",)),)
    assert findings == (Finding("unknown_entry_type", "mystery"),)


def test_wrapped_html_is_dropped_content():
    blocks, findings = norm([{"type": "wrappedHtml", "html": "<b>hi</b>"}])
    assert blocks == (Para(("hi",)),)
    assert findings == (Finding("dropped_content", "wrappedHtml"),)


def test_normalizer_collects_findings_across_calls():
    normalizer = Normalizer()
    normalizer.blocks(["{@newtag x}"], 1)
    normalizer.blocks(["{@dice ceil(1)}"], 1)
    assert [f.type for f in normalizer.findings] == ["unknown_tag", "dice_unparsed"]


def test_every_fixture_spell_normalizes_without_findings():
    for spell in objects(as_obj(fixture("spells.json"), "spells").get("spell")):
        entries = [*list_of(spell.get("entries")), *list_of(spell.get("entriesHigherLevel"))]
        _, findings = norm(entries, depth=2)
        assert findings == ()
