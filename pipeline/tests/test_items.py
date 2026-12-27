"""Item kinds: variant generation (§2.5), header (§5), facets (§6) and reprints (§2.6)."""

import pytest

from conftest import FIXTURES, fixture, record
from fivee_pipeline.body import Header, Para, PendingLink, iter_inl
from fivee_pipeline.categories import item_text, item_variants, items
from fivee_pipeline.category import BuildContext
from fivee_pipeline.jsonutil import as_obj, objects
from fivee_pipeline.model import FLAG_GENERATED, Entry, Ref
from fivee_pipeline.plaintext import blocks_lines, inl_text
from fivee_pipeline.sources import build_catalog, parse_parser_js


@pytest.fixture
def ctx() -> BuildContext:
    parser = parse_parser_js((FIXTURES / "parser.js").read_text())
    return BuildContext(build_catalog(fixture("books.json"), fixture("adventures.json"), parser))


@pytest.fixture
def built(ctx: BuildContext) -> dict[str, Entry]:
    files = {
        items.ITEMS_PATH: fixture("items.json"),
        items.BASE_PATH: fixture("items-base.json"),
        items.VARIANTS_PATH: fixture("magicvariants.json"),
        items.FLUFF_PATH: fixture("fluff-items.json"),
    }
    return {e.id: e for e in items.build(files, ctx)}


def fields(header: Header) -> dict[str, str]:
    return {f.k: inl_text(f.v) for f in header.fields}


def body_text(entry: Entry) -> str:
    return "\n".join(blocks_lines(entry.body.blocks))


def test_built_ids_by_origin(built):
    origins = {i: e.facets.get("origin") for i, e in built.items() if e.kind == "item"}
    assert origins == {
        "item:longsword|phb": "base",
        "item:longsword|xphb": "base",
        "item:plate armor|xphb": "base",
        "item:wand of magic missiles|dmg": "item",
        "item:charred wand of magic missiles|wdh": "item",
        "item:wraps of unarmed power|xdmg": "group",
        "item:+1 weapon|dmg": "generic",
        "item:+1 weapon|xdmg": "generic",
        "item:armor of acid resistance|xdmg": "generic",
        "item:+1 longsword|dmg": "variant",
        "item:+1 longsword|xdmg": "variant",
        "item:plate armor of acid resistance|xdmg": "variant",
    }


def test_copy_records_are_resolved(built):
    charred = built["item:charred wand of magic missiles|wdh"]
    assert charred.edition == "2014"
    assert "magic missile" in body_text(charred)
    assert charred.findings == ()


@pytest.mark.parametrize(
    ("variant", "base", "applies"),
    [
        (("+1 Weapon", "DMG"), ("Longsword", "PHB"), True),
        (("+1 Weapon", "DMG"), ("Longsword", "XPHB"), False),
        (("+1 Weapon", "XDMG"), ("Longsword", "PHB"), False),
        (("+1 Weapon", "XDMG"), ("Longsword", "XPHB"), True),
        (("Armor of Acid Resistance", "XDMG"), ("Plate Armor", "XPHB"), True),
        (("Armor of Acid Resistance", "XDMG"), ("Longsword", "XPHB"), False),
    ],
)
def test_variant_matching_follows_edition_and_requires(variant, base, applies):
    generic = next(
        v
        for v in objects(as_obj(fixture("magicvariants.json"), "mv").get("magicvariant"))
        if v["name"] == variant[0] and item_variants.inherits_of(v)["source"] == variant[1]
    )
    base_item = record("items-base.json", "baseitem", *base)
    assert item_variants.applies_to(base_item, generic) is applies


def test_specific_variant_identity_and_reprint(built):
    plus_one = built["item:+1 longsword|dmg"]
    assert plus_one.name == "+1 Longsword"
    assert plus_one.edition == "2014"
    assert plus_one.parent_id == "item:+1 weapon|dmg"
    assert plus_one.flags & FLAG_GENERATED
    assert plus_one.reprinted_as == (Ref("item", "+1 longsword|xdmg"),)
    assert built["item:+1 longsword|xdmg"].edition == "2024"
    assert built["item:+1 longsword|xdmg"].reprinted_as == ()


def test_generic_variant_keeps_its_own_reprint(built):
    assert built["item:+1 weapon|dmg"].reprinted_as == (Ref("item", "+1 weapon|xdmg"),)


def test_variant_entries_are_templated_and_merged(built):
    text = body_text(built["item:+1 longsword|dmg"])
    assert text.startswith(
        "You have a +1 bonus to attack and damage rolls made with this magic weapon."
    )
    assert "Versatile" in text


def test_item_entry_reference_is_expanded_against_the_variant(built):
    armor = built["item:plate armor of acid resistance|xdmg"]
    first = armor.body.blocks[0]
    assert isinstance(first, Para)
    assert inl_text(first.c) == "You have Resistance to Acid damage while you wear this armor."


def test_variant_falls_back_to_generic_fluff(built):
    assert built["item:+1 longsword|dmg"].body.images[0].path == "items/DMG/+1 Weapon.webp"


def test_classic_variant_header(built):
    plus_one = built["item:+1 longsword|dmg"]
    assert inl_text(plus_one.header.subtitle) == "Weapon (longsword), Uncommon"
    assert plus_one.header.subtitle[1] == PendingLink(
        "item", "longsword|phb", ("longsword",), "item"
    )
    assert fields(plus_one.header) == {
        "subtype": "Martial weapon, melee weapon",
        "tier": "Major tier",
        "damage": "1d8 slashing",
        "properties": "Versatile (1d10)",
        "weight": "3 lb.",
    }


def test_2024_base_item_header_links_property_and_mastery(built):
    longsword = built["item:longsword|xphb"]
    assert inl_text(longsword.header.subtitle) == "Weapon"
    header = fields(longsword.header)
    assert header["subtype"] == "Martial Weapon, Melee Weapon"
    assert header["mastery"] == "Sap"
    assert header["value"] == "15 GP"
    spans = {
        s.kind: s.key for f in longsword.header.fields for s in f.v if isinstance(s, PendingLink)
    }
    assert spans == {"itemproperty": "v|xphb", "itemmastery": "sap|xphb"}


@pytest.mark.parametrize(
    ("name", "source", "expected"),
    [
        ("Dagger", "PHB", "{@itemProperty T|PHB|thrown} (20/60\u00a0ft.)"),
        ("Dagger", "XPHB", "{@itemProperty T|XPHB|Thrown} (20/60\u00a0ft.)"),
        ("Longbow", "PHB", "{@itemProperty A|PHB|ammunition} (150/600\u00a0ft.)"),
        (
            "Longbow",
            "XPHB",
            "{@itemProperty A|XPHB|Ammunition} (Range 150/600\u00a0ft.; {@item Arrow|Xphb})",
        ),
    ],
)
def test_range_with_unit_is_written_once(name, source, expected):
    base = "items-base-ranges.json"
    refs = item_text.ItemRefs.of(as_obj(fixture(base), base))
    text = item_text.properties_text(
        record(base, "baseitem", name, source), refs, classic=source == "PHB"
    )
    assert expected.lower() in text.lower()
    assert text.count("ft.") == 1


def test_armor_header_and_merged_rules(built):
    plate = built["item:plate armor|xphb"]
    assert inl_text(plate.header.subtitle) == "Heavy Armor"
    assert fields(plate.header) == {
        "ac": "18",
        "strength": "15",
        "stealth": "Disadvantage",
        "weight": "65 lb.",
        "value": "1,500 GP",
    }
    assert "If the wearer has a Strength score lower than 15" in body_text(plate)


def test_item_facets(built):
    assert built["item:+1 longsword|xdmg"].facets == {
        "rarity": "uncommon",
        "rarityRank": 2,
        "type": "M",
        "origin": "variant",
        "magic": True,
        "wondrous": False,
        "tattoo": False,
        "sentient": False,
        "curse": False,
        "poison": False,
        "firearm": False,
        "weapon": True,
        "armor": False,
        "shield": False,
        "attunement": False,
        "weaponCategory": "martial",
        "damage": ("slashing",),
        "properties": ("V",),
        "mastery": ("sap",),
        "weightLb": 3,
        "charges": False,
    }


def test_wand_header_and_charges(built):
    wand = built["item:wand of magic missiles|dmg"]
    assert inl_text(wand.header.subtitle) == "Wand, Uncommon"
    assert fields(wand.header)["charges"] == "7"
    assert wand.facets["charges"] is True


def test_item_group_lists_its_items(built):
    group = built["item:wraps of unarmed power|xdmg"]
    links = [
        s.key for inl in iter_inl(group.body.blocks) for s in inl if isinstance(s, PendingLink)
    ]
    assert "Multiple variations of this item exist" in body_text(group)
    assert links[-3:] == [
        "+1 wraps of unarmed power|xdmg",
        "+2 wraps of unarmed power|xdmg",
        "+3 wraps of unarmed power|xdmg",
    ]


def test_generic_variant_lists_base_items(built):
    text = body_text(built["item:+1 weapon|xdmg"])
    assert "This item variant can be applied to the following base items:" in text
    assert "Longsword (+1 Longsword)" in text


def test_item_property_entry(built):
    versatile = built["itemproperty:v|xphb"]
    assert versatile.name == "Versatile"
    assert inl_text(versatile.header.subtitle) == "Weapon Property"
    assert body_text(versatile).startswith("A Versatile weapon can be used")
    assert built["itemproperty:v|phb"].reprinted_as == (Ref("itemproperty", "v|xphb"),)


def test_item_mastery_entry(built):
    sap = built["itemmastery:sap|xphb"]
    assert inl_text(sap.header.subtitle) == "Weapon Mastery Property"
    assert sap.facets == {}


@pytest.mark.parametrize(
    ("template", "expected"),
    [
        ("{=bonusWeapon}", "+1"),
        ("{=baseName/l}", "longsword"),
        ("{=baseName/a}", "a"),
        ("{=dmgType}", "slashing"),
    ],
)
def test_apply_properties(template, expected):
    props = {"bonusWeapon": "+1", "baseName": "Longsword", "dmgType": "slashing"}
    assert item_variants.apply_properties(template, props) == expected


def test_apply_properties_rejects_missing_values():
    with pytest.raises(ValueError, match="has no value"):
        item_variants.apply_properties("{=bonusAc}", {"bonusAc": None})


@pytest.mark.parametrize(
    ("value", "expected"),
    [
        ("weapon ({@item longsword|xphb})", "Weapon ({@item Longsword|Xphb})"),
        ("requires attunement by a wizard", "Requires Attunement by a Wizard"),
        ("martial weapon, melee weapon", "Martial Weapon, Melee Weapon"),
    ],
)
def test_title_case(value, expected):
    assert item_variants.title_case(value) == expected


@pytest.mark.parametrize(
    ("item", "expected"),
    [
        ({"value": 1500}, "15 gp"),
        ({"value": 1525}, "15 gp, 2 sp, 5 cp"),
        ({"value": 0}, "0 gp"),
        ({"valueMult": 4}, "base value \u00d74"),
    ],
)
def test_value_text(item, expected):
    assert item_text.value_text(item, classic=True) == expected


@pytest.mark.parametrize(
    ("item", "expected"),
    [({"weight": 3}, "3 lb."), ({"weight": 0.25}, "¼ lb."), ({"weight": 1.5}, "1½ lb.")],
)
def test_weight_text(item, expected):
    assert item_text.weight_text(item) == expected


def test_expression_evaluation():
    assert item_variants.evaluate_expression("1500 + 50000") == 51500
    assert item_variants.evaluate_expression("undefined * 4") is None
