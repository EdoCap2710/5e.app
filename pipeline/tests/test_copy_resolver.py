"""`_copy` resolution (§2.5, §9): chains, `_preserve`, `_templates`, every `_mod` mode in use."""

import copy
import json
import re

import pytest

from conftest import fixture
from fivee_pipeline.copy_resolver import (
    COPY_ISSUE,
    MOD_MODES,
    CopyResult,
    apply_copy,
    eval_math,
    js_regex,
    js_replace,
    proficiency_bonus,
    record_uid,
    resolve_copies,
    short_name,
    title_case,
)
from fivee_pipeline.jsonutil import Json, JsonObj, as_obj, objects
from fivee_pipeline.model import BuildError


def raw(file: str, prop: str) -> list[JsonObj]:
    """The records of one array of a fixture file."""
    return objects(as_obj(fixture(file), file).get(prop))


def find(records: list[JsonObj], name: str, source: str) -> JsonObj:
    """One record by name and source (`source` may come from `inherits`)."""
    for item in records:
        inherits = item.get("inherits")
        item_source = item.get("source") or (
            inherits.get("source") if isinstance(inherits, dict) else None
        )
        if item.get("name") == name and item_source == source:
            return item
    msg = f"{name}|{source} not found"
    raise KeyError(msg)


def strings(value: Json) -> list[str]:
    """Every string inside a JSON value, depth first."""
    if isinstance(value, str):
        return [value]
    if isinstance(value, list):
        return [s for v in value for s in strings(v)]
    if isinstance(value, dict):
        return [s for v in value.values() for s in strings(v)]
    return []


def names(value: Json) -> list[str]:
    """The `name` of every object of a JSON list."""
    return [str(item.get("name")) for item in objects(value)]


def spells_at(monster: JsonObj, level: str) -> Json:
    """The spell list of one slot level of the first spellcasting trait."""
    trait = objects(monster.get("spellcasting"))[0]
    return as_obj(as_obj(trait.get("spells"), "spells").get(level), level).get("spells")


@pytest.fixture(scope="module")
def monsters() -> CopyResult:
    templates = raw("copy-bestiary.json", "monsterTemplate")
    return resolve_copies(raw("copy-bestiary.json", "monster"), "monster", templates=templates)


def monster(result: CopyResult, name: str, source: str) -> JsonObj:
    return find(result.records, name, source)


# region Monsters


def test_fixture_monsters_resolve_without_issues(monsters):
    assert monsters.issues == ()
    assert [r["name"] for r in monsters.records] == [
        r["name"] for r in raw("copy-bestiary.json", "monster")
    ]
    assert not any("_copy" in r for r in monsters.records)


def test_inputs_are_not_mutated():
    records = raw("copy-bestiary.json", "monster")
    templates = raw("copy-bestiary.json", "monsterTemplate")
    before = copy.deepcopy((records, templates))
    resolve_copies(records, "monster", templates=templates)
    assert (records, templates) == before


def test_chain_of_depth_two_inherits_from_the_root(monsters):
    giant = monster(monsters, "Shatterskull Giant", "PSZ")
    stone = monster(monsters, "Stone Giant", "MM")
    assert giant["hp"] == stone["hp"]
    assert giant["action"] == stone["action"]
    assert giant["page"] == 30
    assert giant["_isCopy"] is True


def test_non_copy_records_are_returned_unchanged(monsters):
    assert monster(monsters, "Wight", "MM") == find(
        raw("copy-bestiary.json", "monster"), "Wight", "MM"
    )


def test_null_prop_deletes_the_inherited_one(monsters):
    subchief = monster(monsters, "Hill Giant Subchief", "TftYP")
    assert "trait" not in subchief
    assert subchief["action"] == monster(monsters, "Stone Giant", "MM")["action"]


@pytest.mark.parametrize(
    "prop", ["srd", "reprintedAs", "environment", "soundClip", "variant", "hasFluffImages"]
)
def test_preserve_only_props_are_not_inherited_by_default(monsters, prop):
    assert prop in monster(monsters, "Stone Giant", "MM")
    assert prop not in monster(monsters, "Hill Giant Subchief", "TftYP")


def test_preserve_keeps_named_props(monsters):
    small = monster(monsters, "Witchlight Hand (Small)", "WBtW")
    medium = monster(monsters, "Witchlight Hand (Medium)", "WBtW")
    assert small["page"] == medium["page"]
    assert small["size"] == ["S"]
    assert small["hp"] == {"average": 7, "formula": "2d6"}


def test_remove_mode_deletes_a_prop(monsters):
    archfiend = monster(monsters, "Archfiend of Ifnir", "PSA")
    assert "variant" in monster(monsters, "Nalfeshnee", "MM")
    assert "variant" not in archfiend


def test_replace_txt_on_star_is_case_insensitive_and_skips_tags(monsters):
    archfiend = monster(monsters, "Archfiend of Ifnir", "PSA")
    text = " ".join(strings(archfiend["action"]))
    assert "nalfeshnee" not in text.lower()
    assert "archfiend" in text
    navid = monster(monsters, "Navid", "JttRC")
    header = strings(objects(navid["spellcasting"])[0]["headerEntries"])[0]
    assert header.startswith("Navid's innate spellcasting")


def test_replace_arr_and_insert_arr(monsters):
    knight = monster(monsters, "Knight of the Order", "CoS")
    actions = objects(knight["action"])
    assert names(knight["action"])[:3] == ["Multiattack", "Longsword", "Fist"]
    assert actions[0]["entries"] == ["The knight makes two longsword attacks or two fist attacks."]


def test_reduced_threat_template_applies_scalar_modes(monsters):
    wight = monster(monsters, "Reduced-Threat Wight", "TftYP")
    assert wight["cr"] == {"cr": "3", "xp": 350}
    assert wight["hp"] == {"average": 22, "formula": "floor((6d8 + 18) ÷ 2)"}
    assert wight["skill"] == {"perception": "+1", "stealth": "+2"}
    assert wight["size"] == ["M"]
    assert names(wight["trait"])[0] == "Reduced Threat"
    life_drain = strings(objects(wight["action"])[1])
    assert "{@hit 2}" in life_drain[1]
    assert "{@dc 11}" in life_drain[1]
    assert wight["_copy_templates"] == [{"name": "Reduced Threat", "source": "TftYP"}]


def test_template_that_copies_a_template(monsters):
    guard = monster(monsters, "Shield Dwarf Guard", "SKT")
    assert guard["type"] == {
        "type": "humanoid",
        "tags": [{"tag": "dwarf", "prefix": "Shield", "prefixHidden": True}],
    }
    assert guard["speed"] == {"walk": 25}
    assert guard["senses"] == ["darkvision 60 ft."]
    assert guard["resist"] == ["poison"]
    assert guard["languages"] == ["any one language (usually Common)", "Dwarvish"]
    assert objects(guard["trait"])[0]["entries"] == [
        "The shield dwarf guard has advantage on saving throws against poison, "
        "and has resistance against poison damage."
    ]


def test_template_root_does_not_override_own_props(monsters):
    guard = monster(monsters, "Shield Dwarf Guard", "SKT")
    own = find(raw("copy-bestiary.json", "monster"), "Shield Dwarf Guard", "SKT")
    assert guard["action"] == own["action"]


def test_template_variables_resolve_against_the_creature(monsters):
    cloaks = monster(monsters, "Two Dry Cloaks", "OoW")
    claws = objects(cloaks["action"])[-1]
    assert claws["entries"] == [
        "{@atk mw} {@hit +2} to hit, reach 5 ft., one target. "
        "{@h}2 ({@damage 1d4}) slashing damage."
    ]
    agility = strings(objects(cloaks["trait"])[-1]["entries"])[0]
    assert agility.startswith("When Two Dry Cloaks moves on its turn")
    assert "<$" not in json.dumps(cloaks)


def test_copier_mods_run_before_template_mods_of_the_same_target(monsters):
    cat = monster(monsters, "Cat Skeleton", "CoS")
    # The template appends "bludgeoning", then the copier's `"_"` setProp (applied last) nulls it.
    assert cat["vulnerable"] is None
    assert cat["languages"] is None
    assert cat["immune"] == ["poison"]
    assert cat["conditionImmune"] == ["exhaustion", "poisoned"]
    assert cat["type"] == {"type": "undead"}
    assert cat["senses"] == ["darkvision 60 ft."]


def test_add_skills_never_lowers_an_existing_bonus(monsters):
    assert monster(monsters, "Reghed Warrior", "IDRotF")["skill"] == {"survival": "+4"}


def test_add_spells_appends_at_will_spells(monsters):
    trait = objects(monster(monsters, "Navid", "JttRC")["spellcasting"])[0]
    assert trait["will"] == ["{@spell detect magic}", "{@spell polymorph} (self only)"]


def test_remove_spells_filters_daily_lists(monsters):
    trait = objects(monster(monsters, "Jijibisha Manivarshi", "JttRC")["spellcasting"])[0]
    assert trait["daily"] == {"3e": ["{@spell wall of fire}"], "1e": []}


@pytest.mark.parametrize(
    ("level", "added", "removed"),
    [
        ("4", "{@spell ice storm}", "{@spell banishment}"),
        ("7", "{@spell finger of death}", "{@spell teleport}"),
    ],
)
def test_replace_spells_swaps_and_sorts(monsters, level, added, removed):
    spells = spells_at(monster(monsters, "Animated Statue", "WDMM"), level)
    assert isinstance(spells, list)
    assert added in spells
    assert removed not in spells
    assert spells == sorted(spells, key=lambda s: str(s).lower())


def test_version_copy_with_rename_arr():
    base = find(raw("copy-bestiary.json", "monster"), "Celestial Spirit", "TCE")
    version = objects(base["_versions"])[0]
    copier: JsonObj = {k: v for k, v in version.items() if k != "_mod"}
    copier["_copy"] = {"_mod": version["_mod"], "_preserve": {"*": True}}
    parent = {k: v for k, v in base.items() if k != "_versions"}
    resolved, issues = apply_copy(parent, copier, "monster")
    assert issues == ()
    assert resolved is not None
    assert "Radiant Bow" in names(resolved["action"])
    assert "Radiant Mace (Defender Only)" not in names(resolved["action"])
    assert resolved["ac"] == version["ac"]


# endregion
# region Races, backgrounds, items


def test_race_copy_replaces_a_named_entry():
    result = resolve_copies(raw("copy-races.json", "race"), "race")
    human = find(result.records, "Human", "WoW")
    xphb = find(result.records, "Human", "XPHB")
    assert result.issues == ()
    assert names(human["entries"]) == names(xphb["entries"])
    versatile = objects(human["entries"])[names(human["entries"]).index("Versatile")]
    assert versatile["entries"] == [
        "You gain an {@filter Origin feat|feats|category=O} of your choice."
    ]
    assert human["size"] == xphb["size"]


def test_race_copy_preserves_reprinted_as_when_asked():
    result = resolve_copies(raw("copy-races.json", "race"), "race")
    hobgoblin = find(result.records, "Hobgoblin", "ERLW")
    assert hobgoblin["reprintedAs"] == ["Hobgoblin|MPMM"]
    assert names(hobgoblin["entries"])[-1] == "Alignment"
    assert objects(hobgoblin["entries"])[1]["entries"] == ["Your size is Medium."]


def test_subrace_copy_matches_on_race_name():
    result = resolve_copies(raw("copy-races.json", "subrace"), "subrace")
    amonkhet = find(result.records, "Amonkhet", "PSA")
    assert result.issues == ()
    assert amonkhet["raceName"] == "Human"
    assert names(amonkhet["entries"])[-3:] == ["Age", "Languages", "Alignment"]
    assert "basicRules" not in amonkhet
    assert record_uid(amonkhet, "subrace") == "Amonkhet|Human|PSA"


def test_background_copies():
    result = resolve_copies(raw("copy-backgrounds.json", "background"), "background")
    sailor = find(result.records, "Sailor", "PHB")
    pirate = find(result.records, "Variant Sailor (Pirate)", "PHB")
    revelry = find(result.records, "Revelry Pirate (Sailor)", "EGW")
    assert result.issues == ()
    assert "Feature: Bad Reputation" in names(pirate["entries"])
    assert "Feature: Ship's Passage" not in names(pirate["entries"])
    assert revelry["entries"] == sailor["entries"]
    assert revelry["page"] == 203


def test_item_copy_removes_an_entry_and_preserves_page():
    result = resolve_copies(raw("copy-items.json", "item"), "item")
    staff = find(result.records, "Staff of Light and Shadow (Benediction)", "WoW")
    base = find(result.records, "Staff of Light and Shadow", "WoW")
    assert result.issues == ()
    assert "Anathema" in names(base["entries"])
    assert "Anathema" not in names(staff["entries"])
    assert staff["page"] == base["page"]


def test_magic_variant_copy_uses_inherits_source_and_dotted_paths():
    result = resolve_copies(raw("copy-magicvariants.json", "magicvariant"), "magicvariant")
    regal = find(result.records, "Regal Breastplate of the Tyrant (*)", "AU")
    inherits = as_obj(regal["inherits"], "inherits")
    assert result.issues == ()
    assert inherits["source"] == "AU"
    assert inherits["rarity"] == "very rare"
    assert "basicRules2024" not in inherits
    assert "srd52" not in inherits
    assert names(inherits["entries"])[-1] == "Regal"


# endregion
# region Problems


def with_copy(record: JsonObj, **meta: Json) -> JsonObj:
    """A copy of a real copier record with its `_copy` changed."""
    changed = copy.deepcopy(record)
    changed["_copy"] = {**as_obj(record["_copy"], "_copy"), **meta}
    return changed


def test_missing_target_is_fatal():
    fish = find(raw("bestiary.json", "monster"), "Fish", "GoS")
    result = resolve_copies([fish], "monster")
    assert result.records == []
    assert [i.fatal for i in result.issues] == [True]
    with pytest.raises(BuildError, match=r"Fish\|GoS: _copy target not found: Quipper\|MM"):
        result.raise_on_fatal()


def test_lookup_records_are_targets_but_not_returned():
    quipper = find(raw("bestiary.json", "monster"), "Quipper", "MM")
    fish = find(raw("bestiary.json", "monster"), "Fish", "GoS")
    result = resolve_copies([fish], "monster", lookup=[quipper])
    assert [r["name"] for r in result.records] == ["Fish"]
    assert "Blood Frenzy" not in names(result.records[0]["trait"])
    assert "action" not in result.records[0]


def test_copy_cycle_is_fatal():
    giants = raw("copy-bestiary.json", "monster")
    boulderfoot = with_copy(
        find(giants, "Boulderfoot Giant", "PSZ"), name="Shatterskull Giant", source="PSZ"
    )
    shatterskull = find(giants, "Shatterskull Giant", "PSZ")
    result = resolve_copies([boulderfoot, shatterskull], "monster")
    assert result.records == []
    assert any("_copy cycle" in i.detail for i in result.fatal)
    with pytest.raises(BuildError, match="unresolved monster _copy"):
        result.raise_on_fatal()


def test_self_reference_is_fatal():
    giant = find(raw("copy-bestiary.json", "monster"), "Boulderfoot Giant", "PSZ")
    result = resolve_copies([with_copy(giant, name="Boulderfoot Giant", source="psz")], "monster")
    assert [i.detail for i in result.fatal] == ["_copy references itself"]


def test_unknown_template_is_fatal():
    records = raw("copy-bestiary.json", "monster")
    result = resolve_copies(records, "monster")
    assert {i.uid for i in result.fatal} >= {"Reduced-Threat Wight|TftYP", "Cat Skeleton|CoS"}
    assert all("_copy template not found" in i.detail for i in result.fatal)


def test_failed_mod_is_reported_and_skipped():
    records = raw("copy-bestiary.json", "monster")
    knight = find(records, "Knight of the Order", "CoS")
    meta = as_obj(knight["_copy"], "_copy")
    mod = as_obj(copy.deepcopy(meta["_mod"]), "_mod")
    objects(mod["action"])[0]["replace"] = "Greatsword"
    result = resolve_copies(
        [*records[:-1], with_copy(knight, _mod=mod)],
        "monster",
        templates=raw("copy-bestiary.json", "monsterTemplate"),
    )
    resolved = find(result.records, "Knight of the Order", "CoS")
    findings = result.findings_for(resolved)
    assert [f.type for f in findings] == [COPY_ISSUE]
    assert "no item 'Greatsword' to replace" in findings[0].detail
    assert names(resolved["action"])[1] == "Longsword"


@pytest.mark.parametrize(
    ("mods", "message"),
    [
        ({"_": {"mode": "addFeats"}}, "_mod addFeats on '_': unknown mode"),
        ({"trait": "erase"}, "_mod erase on 'trait': unknown mode"),
        ({"_": {"mode": "appendArr", "items": "x"}}, "needs a target property"),
        (
            {"action": {"mode": "appendArr", "items": {"entries": ["<$foo__str$>"]}}},
            "unknown template variable <$foo__str$>",
        ),
        (
            {"action": {"mode": "appendArr", "items": {"entries": ["<$dc__luck$>"]}}},
            "unknown ability score 'luck'",
        ),
    ],
)
def test_non_fatal_problems_become_findings(mods, message):
    records = raw("bestiary.json", "monster")
    fish = with_copy(find(records, "Fish", "GoS"), _mod=mods)
    result = resolve_copies([fish, find(records, "Quipper", "MM")], "monster")
    resolved = find(result.records, "Fish", "GoS")
    assert result.fatal == ()
    assert any(message in f.detail for f in result.findings_for(resolved))


def test_unsupported_copy_key_is_reported():
    records = raw("bestiary.json", "monster")
    fish = with_copy(find(records, "Fish", "GoS"), _trait={"name": "Fish", "source": "GoS"})
    result = resolve_copies([fish, find(records, "Quipper", "MM")], "monster")
    details = [f.detail for f in result.findings_for(result.records[0])]
    assert details == ["unsupported _copy key '_trait'"]


def test_every_mode_in_v2_42_data_is_supported():
    in_data = {
        "prependArr", "replaceTxt", "replaceArr", "appendArr", "removeArr", "appendIfNotExistsArr",
        "renameArr", "setProp", "insertArr", "addSenses", "addSpells", "remove", "addSkills",
        "replaceSpells", "scalarAddHit", "scalarAddDc", "scalarAddProp", "removeSpells", "maxSize",
        "scalarMultXp", "scalarMultProp", "prefixSuffixStringProp",
    }  # fmt: skip
    assert in_data <= MOD_MODES
    assert len(MOD_MODES) == 29


# endregion
# region Upstream helpers


@pytest.mark.parametrize(
    ("pattern", "flags", "replacement", "text", "expected"),
    [
        ("quipper", "gi", "fish", "The Quipper bites a quipper.", "The fish bites a fish."),
        ("(^| )mage", "g", "$1goblin", "mage and the mage", "goblin and the goblin"),
        (r"(?<word>\w+)!", "g", "$<word>?", "hi!", "hi?"),
        ("a", "g", "$$&$&", "a", "$&a"),
        (r"^(once\.$)", "g", "$1 more", "once.", "once. more"),
    ],
)
def test_js_regex_replace(pattern, flags, replacement, text, expected):
    assert js_replace(js_regex(pattern, flags), replacement, text) == expected


def test_js_dollar_matches_only_at_the_very_end():
    assert js_regex("end$").search("the end\n") is None
    assert js_regex("end$", "m").search("the end\nx") is not None


@pytest.mark.parametrize(("tag_insensitive", "tag_kept"), [(False, True), (True, False)])
def test_replace_txt_leaves_tags_alone_unless_tag_insensitive(tag_insensitive, tag_kept):
    records = raw("copy-bestiary.json", "monster")
    mod = {"mode": "replaceTxt", "replace": "damage", "with": "harm"}
    archfiend = with_copy(
        find(records, "Archfiend of Ifnir", "PSA"),
        _mod={"action": {**mod, "tagInsensitive": tag_insensitive}},
    )
    result = resolve_copies([archfiend, find(records, "Nalfeshnee", "MM")], "monster")
    text = " ".join(strings(find(result.records, "Archfiend of Ifnir", "PSA")["action"]))
    assert ("{@damage" in text) is tag_kept
    assert re.search(r"\) piercing harm", text)


@pytest.mark.parametrize(
    ("creature", "title", "expected"),
    [
        ({"name": "Shield Dwarf Guard"}, True, "The shield dwarf guard"),
        ({"name": "Adult Red Dragon"}, False, "the dragon"),
        (
            {"name": "Two Dry Cloaks", "shortName": True, "isNamedCreature": True},
            True,
            "Two Dry Cloaks",
        ),
        ({"name": "Jijibisha Manivarshi", "isNamedCreature": True}, True, "Jijibisha"),
        ({"name": "Kraken Priest", "shortName": "priest"}, True, "The priest"),
        (
            {"name": "Tiamat", "shortName": "the dragon queen", "isNamedCreature": True},
            True,
            "The Dragon Queen",
        ),
    ],
)
def test_short_name(creature, title, expected):
    assert short_name(creature, title=title) == expected


def test_title_case_keeps_minor_words_lower():
    assert title_case("staff of the magi and npc") == "Staff of the Magi and NPC"


@pytest.mark.parametrize(
    ("cr", "pb"),
    [
        ("1/8", 2),
        ("4", 2),
        ("5", 3),
        ("17", 6),
        ({"cr": "30", "lair": "30"}, 9),
        (None, 0),
        ("x", 0),
    ],
)
def test_proficiency_bonus(cr, pb):
    assert proficiency_bonus(cr) == pb


@pytest.mark.parametrize(
    ("expression", "value"),
    [("2.5+3", 5.5), ("2.5+-1", 1.5), ("2*3+1", 7.0), ("1,000", 0.0), ("floor(7)/2", 3.5)],
)
def test_eval_math_matches_javascript(expression, value):
    assert eval_math(expression) == value


# endregion
