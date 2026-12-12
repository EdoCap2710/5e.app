"""Monster kind: stat block header (§5.1, §5.2), body sections (§4.3), versions and facets."""

import pytest

from conftest import FIXTURES, fixture
from fivee_pipeline.body import Ability, Block, Header, Inset, ListBlock, Para, Sec, header_json
from fivee_pipeline.categories import monster_text, monsters
from fivee_pipeline.category import BuildContext
from fivee_pipeline.model import FLAG_GENERATED, Entry, Ref
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.plaintext import blocks_text, inl_text
from fivee_pipeline.sources import build_catalog, parse_parser_js
lazy from fivee_pipeline.jsonutil import Json, JsonObj

FILES: dict[str, str] = {
    "data/bestiary/bestiary-fixture.json": "bestiary.json",
    "data/bestiary/bestiary-monsters.json": "bestiary-monsters.json",
    "data/bestiary/fluff-bestiary-fixture.json": "fluff-bestiary.json",
    monsters.LEGENDARY_PATH: "legendarygroups.json",
    monsters.TEMPLATE_PATH: "bestiary-template.json",
}


@pytest.fixture(scope="module")
def entries() -> dict[str, Entry]:
    parser = parse_parser_js((FIXTURES / "parser.js").read_text())
    ctx = BuildContext(build_catalog(fixture("books.json"), fixture("adventures.json"), parser))
    files: dict[str, Json] = {path: fixture(name) for path, name in FILES.items()}
    return {e.id: e for e in monsters.build(files, ctx)}


def fields(header: Header) -> dict[str, str]:
    return {f.k: inl_text(f.v) for f in header.fields}


def section_titles(blocks: tuple[Block, ...]) -> list[str | None]:
    return [
        (None if b.title is None else inl_text(b.title)) if isinstance(b, Sec) else type(b).__name__
        for b in blocks
    ]


def section(entry: Entry, title: str | None) -> Sec:
    for block in entry.body.blocks:
        if isinstance(block, Sec) and (block.title is None if title is None else False):
            return block
        if isinstance(block, Sec) and block.title is not None and inl_text(block.title) == title:
            return block
    msg = f"no section {title!r} in {entry.id}"
    raise KeyError(msg)


def item_names(sec: Sec) -> list[str]:
    return [inl_text(b.title) for b in sec.b if isinstance(b, Sec) and b.title is not None]


def test_2024_header(entries):
    dragon = entries["monster:adult red dragon|xmm"]
    assert dragon.edition == "2024"
    assert inl_text(dragon.header.subtitle or ()) == "Huge Dragon (Chromatic), Chaotic Evil"
    assert fields(dragon.header) == {
        "ac": "19",
        "initiative": "+12 (22)",
        "hp": "256 (19d12 + 133)",
        "speed": "40 ft., Climb 40 ft., Fly 80 ft.",
        "skills": "Perception +13, Stealth +6",
        "immunities": "Fire",
        "senses": "Blindsight 60 ft., Darkvision 120 ft., Passive Perception 23",
        "languages": "Common, Draconic",
        "cr": "17 (XP 18,000, or 20,000 in lair; PB +6)",
    }


def test_2024_abilities_carry_saves(entries):
    abilities = entries["monster:adult red dragon|xmm"].header.abilities
    assert abilities[:2] == (
        Ability("str", score=27, mod=8),
        Ability("dex", score=10, mod=0, save="+6"),
    )
    assert [a.key for a in abilities] == list(monster_text.ABILITIES)


def test_2014_header(entries):
    header = fields(entries["monster:adult red dragon|mm"].header)
    assert header["ac"] == "19 (natural armor)"
    assert "initiative" not in header
    assert header["saves"] == "Dex +6, Con +13, Wis +7, Cha +11"
    assert header["senses"] == "blindsight 60 ft., darkvision 120 ft., passive Perception 23"
    assert header["cr"] == "17 (18,000 XP)"
    assert header["pb"] == "+6"


@pytest.mark.parametrize(
    ("entry_id", "key", "expected"),
    [
        ("monster:green hag|mm", "cr", "3 (700 XP) or 5 (1,800 XP) when part of a coven"),
        (
            "monster:adult oblex|mtf",
            "skills",
            "Deception +5, Perception +4, plus one of the following: Arcana +7, History +7, "
            "Nature +7, or Religion +7",
        ),
        ("monster:swarm of insects|xmm", "speed", "20 ft.; Climb or Fly 20 ft. (DM's choice)"),
        ("monster:draconic spirit|xphb", "cr", "None (XP 0; PB equals your Proficiency Bonus)"),
    ],
)
def test_header_field(entries, entry_id, key, expected):
    assert fields(entries[entry_id].header)[key] == expected


def test_swarm_subtitle(entries):
    swarm = entries["monster:swarm of insects|xmm"]
    assert inl_text(swarm.header.subtitle or ()) == "Medium swarm of Tiny Beasts, Unaligned"


def test_2014_body_sections_in_order(entries):
    titles = section_titles(entries["monster:adult red dragon|mm"].body.blocks)
    assert titles[:5] == [None, "Actions", "Legendary Actions", "Lair Actions", "Regional Effects"]
    assert "Inset" in titles
    assert titles[-1] == "Para"


def test_spellcasting_is_woven_into_actions(entries):
    archmage = entries["monster:archmage|xmm"]
    assert item_names(section(archmage, "Actions")) == [
        "Multiattack",
        "Arcane Burst",
        "Spellcasting",
    ]
    assert item_names(section(archmage, "Bonus Actions")) == ["Misty Step (3/Day)"]
    assert item_names(section(archmage, "Reactions")) == ["Protective Magic (3/Day)"]


def test_legendary_intro_by_edition(entries):
    modern = section(entries["monster:adult red dragon|xmm"], "Legendary Actions").b[0]
    classic = section(entries["monster:adult red dragon|mm"], "Legendary Actions").b[0]
    assert isinstance(modern, Para)
    assert inl_text(modern.c).startswith("Legendary Action Uses: 3 (4 in Lair). Immediately")
    assert isinstance(classic, Para)
    assert inl_text(classic.c).startswith("The dragon can take 3 legendary actions, choosing")


def test_legendary_group_sections(entries):
    modern = entries["monster:adult red dragon|xmm"]
    assert "Regional Effects" in section_titles(modern.body.blocks)
    assert "Lair Actions" not in section_titles(modern.body.blocks)
    lair = section(entries["monster:adult red dragon|mm"], "Lair Actions")
    assert isinstance(lair.b[1], ListBlock)
    assert item_names(lair) == ["Additional Lair Actions"]


def test_dragon_casting_variants(entries):
    insets = [b for b in entries["monster:adult red dragon|mm"].body.blocks if isinstance(b, Inset)]
    titles = [inl_text(i.title or ()) for i in insets if i.style == "variant"]
    assert titles == ["Variant: Dragons as Innate Spellcasters"] * 2
    assert "innately cast five spells, once per day each" in blocks_text(insets[-1].b)


def test_variant_version_is_a_child_entry(entries):
    summoner = entries["monster:balor (summoner)|mm"]
    assert summoner.parent_id == "monster:balor|mm"
    assert summoner.flags & FLAG_GENERATED
    assert "Summon Demon (1/Day)" in item_names(section(summoner, "Actions"))
    assert not any(isinstance(b, Inset) for b in summoner.body.blocks)


def test_abstract_versions_fill_variables(entries):
    fire = entries["monster:draconic spirit (fire)|xphb"]
    assert fire.parent_id == "monster:draconic spirit|xphb"
    assert "Resistance to Fire damage" in blocks_text(section(fire, None).b)
    children = [e for e in entries.values() if e.parent_id == "monster:draconic spirit|xphb"]
    assert len(children) == 5


def test_record_with_has_token_gets_its_token(entries):
    path = entries["monster:adult red dragon|mm"].header.token
    assert path == "bestiary/tokens/MM/Adult Red Dragon.webp"


def test_token_is_written_to_the_header_json():
    path = "bestiary/tokens/MM/Aboleth.webp"
    assert header_json(Header(token=path)) == {"token": path}


@pytest.mark.parametrize(
    "entry_id", ["monster:balor (summoner)|mm", "monster:draconic spirit (fire)|xphb"]
)
def test_versions_have_no_token(entries, entry_id):
    assert entries[entry_id].header.token is None


@pytest.mark.parametrize(
    ("record", "expected"),
    [
        ({"name": "Môrgæn", "source": "AI", "hasToken": True}, "bestiary/tokens/AI/Morgaen.webp"),
        (
            {"name": 'Rosavalda "Rose" Durst', "source": "CoS", "hasToken": True},
            "bestiary/tokens/CoS/Rosavalda Rose Durst.webp",
        ),
        (
            {"name": "Demilich", "source": "MM", "token": {"name": "Acererak", "source": "MM"}},
            "bestiary/tokens/MM/Acererak.webp",
        ),
        (
            {"name": "X", "source": "MM", "tokenHref": {"type": "internal", "path": "a/b.webp"}},
            "a/b.webp",
        ),
        (
            {"name": "X", "source": "MM", "tokenHref": {"type": "external", "url": "https://x"}},
            None,
        ),
        ({"name": "Aboleth", "source": "MM"}, None),
    ],
)
def test_token_path(record, expected):
    assert monsters.token_path(record) == expected


def test_isreprinted_copy_points_at_the_copied_creature(entries):
    assert Ref("monster", "ankheg|xmm") in entries["monster:ankheg|wtthc"].reprinted_as


def test_template_copy_resolves_variables(entries):
    spy = entries["monster:vistana spy|cos"]
    assert "Evil Eye (Recharges after a Short or Long Rest)" in blocks_text(spy.body.blocks)


def test_fluff_is_resolved_through_copy(entries):
    dragon = entries["monster:adult red dragon|xmm"]
    assert dragon.body.fluff
    assert dragon.body.images[0].path == "bestiary/XMM/Red Dragon.webp"


def test_facets(entries):
    facets = entries["monster:adult red dragon|xmm"].facets
    assert facets["cr"] == "17"
    assert facets["crValue"] == 17
    assert facets["size"] == ("huge",)
    assert facets["typeTags"] == ("chromatic",)
    assert facets["alignment"] == ("chaotic", "evil")
    assert facets["senses"] == ("blindsight", "superior darkvision")
    assert facets["legendary"] is True
    assert facets["spellcaster"] is True
    assert facets["lair"] is False
    assert entries["monster:adult red dragon|mm"].facets["lair"] is True
    assert entries["monster:swarm of insects|xmm"].facets["speeds"] == ("walk", "fly", "climb")
    assert entries["monster:green hag|mm"].facets["crValue"] == 3


@pytest.mark.parametrize(
    ("ac", "expected"),
    [
        ([{"ac": 17, "from": ["natural armor"]}], "17 (natural armor)"),
        (
            [12, {"ac": 15, "condition": "with {@spell mage armor}", "braces": True}],
            "12 (15 with {@spell mage armor})",
        ),
        ([{"special": "11 + the spell's level"}], "11 + the spell's level"),
    ],
)
def test_armor_class(ac: Json, expected: str):
    assert monster_text.armor_class(ac) == expected


@pytest.mark.parametrize(
    ("alignment", "expected"),
    [
        (["C", "E"], "chaotic evil"),
        (["L", "NX", "C", "NY", "E"], "any non-good alignment"),
        (["C", "G", "NY", "E"], "any chaotic alignment"),
        ([{"alignment": ["N", "G"], "chance": 50}], "neutral good (50%)"),
        ([{"special": "lawful grumpy"}], "lawful grumpy"),
    ],
)
def test_alignment(alignment: Json, expected: str):
    assert monster_text.alignment_list_to_full(alignment) == expected


def test_unmapped_alignment_is_rejected():
    with pytest.raises(ValueError, match="unmapped alignment"):
        monster_text.alignment_list_to_full(["L", "G", "E"])


def test_recharge_spell_group_is_a_recharge_roll():
    record: JsonObj = {
        "type": "spellcasting",
        "name": "Innate Spellcasting",
        "recharge": {"5": ["{@spell fireball}"]},
    }
    sec = Normalizer(NormalizeOptions(style="2014")).entry(record, 2)[0]
    assert isinstance(sec, Sec)
    spells = sec.b[0]
    assert isinstance(spells, ListBlock)
    assert inl_text(spells.items[0].title or ()) == "Recharge 5\u20136:"


@pytest.mark.parametrize(
    ("values", "title", "expected"),
    [
        # Dragonbait|ToA and Hlam|WDH: upstream writes `{@condition disease}`, a link to nothing.
        (["disease"], False, "disease"),
        (["poisoned", "disease"], True, "{@condition Poisoned}, Disease"),
    ],
)
def test_disease_condition_immunity_is_plain_text(values, title, expected):
    assert monster_text.condition_immunities(values, title=title) == expected
