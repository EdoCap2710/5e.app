"""Inline tags → spans (data-format §4.5). Tag strings are taken from upstream v2.42.0 text."""

import pytest

from fivee_pipeline.body import Dice, PendingLink, Scale, Styled, Url
from fivee_pipeline.inline import attack_tag_to_full, parse_inline
from fivee_pipeline.model import BuildError, Finding


def spans(text: str):
    result, _ = parse_inline(text)
    return result


@pytest.mark.parametrize(
    ("text", "kind", "key", "display"),
    [
        ("{@spell fireball}", "spell", "fireball|phb", "fireball"),
        ("{@spell Greater Restoration|XPHB}", "spell", "greater restoration|xphb", None),
        ("{@creature Cult Fanatic||Cult Fanatics}", "monster", "cult fanatic|mm", "Cult Fanatics"),
        ("{@item +1 shortsword|dmg}", "item", "+1 shortsword|dmg", None),
        ("{@condition prone}", "condition", "prone|phb", None),
        ("{@disease cackle fever}", "disease", "cackle fever|dmg", None),
        ("{@status concentration||concentrating}", "status", "concentration|phb", "concentrating"),
        (
            "{@variantrule Sphere [Area of Effect]|XPHB|Sphere}",
            "variantrule",
            "sphere [area of effect]|xphb",
            "Sphere",
        ),
        ("{@table Artifact Properties; Major Beneficial Properties|dmg}", "table", None, None),
        ("{@itemMastery Sap}", "itemmastery", "sap|xphb", None),
        ("{@itemProperty V|XPHB}", "itemproperty", "v|xphb", None),
        ("{@class Fighter|XPHB}", "class", "fighter|xphb", None),
        (
            "{@class Cleric|PHB|Knowledge Domain|Knowledge|PSA}",
            "subclass",
            "knowledge|cleric|phb|psa",
            "Knowledge Domain",
        ),
        (
            "{@subclass Evoker|Wizard|XPHB|XPHB}",
            "subclass",
            "evoker|wizard|xphb|xphb",
            "Evoker",
        ),
        (
            "{@classFeature Divine Order|Cleric|XPHB|1}",
            "classfeature",
            "divine order|cleric|xphb|1|xphb",
            "Divine Order",
        ),
        (
            "{@subclassFeature Circle Forms|Druid|XPHB|Moon|XPHB|3}",
            "subclassfeature",
            "circle forms|druid|xphb|moon|xphb|3|xphb",
            "Circle Forms",
        ),
        ("{@deity Lliira|Faerûnian|scag}", "deity", "lliira|faerûnian|scag", "Lliira"),
        ("{@deity Myrkul}", "deity", "myrkul|forgotten realms|phb", "Myrkul"),
    ],
)
def test_link_tags_use_default_source_and_display(text, kind, key, display):
    (span,) = spans(text)
    assert isinstance(span, PendingLink)
    assert span.kind == kind
    if key is not None:
        assert span.key == key
    if display is not None:
        assert span.c == (display,)


def test_table_name_with_semicolon_is_kept():
    (span,) = spans("{@table Artifact Properties; Major Beneficial Properties|dmg}")
    assert isinstance(span, PendingLink)
    assert span.key == "artifact properties; major beneficial properties|dmg"


@pytest.mark.parametrize(
    ("text", "t"),
    [
        ("{@b Red.}", "b"),
        ("{@bold x}", "b"),
        ("{@i Failed Save:}", "i"),
        ("{@s x}", "s"),
        ("{@strikeDouble x}", "s"),
        ("{@u x}", "u"),
        ("{@underlineDouble x}", "u"),
        ("{@sup x}", "sup"),
        ("{@sub x}", "sub"),
        ("{@code x}", "code"),
        ("{@kbd x}", "code"),
        ("{@note x}", "note"),
    ],
)
def test_formatting_tags(text, t):
    (span,) = spans(text)
    assert isinstance(span, Styled)
    assert span.t == t


def test_nested_formatting():
    assert spans("{@b bold {@i both}}") == (Styled("b", ("bold ", Styled("i", ("both",)))),)


def test_style_small_caps():
    assert spans("{@style Exit|small-caps}") == (Styled("sc", ("Exit",)),)


def test_style_other_is_plain():
    assert spans("{@style Exit|bold}") == ("Exit",)


def test_link_tag_becomes_url():
    assert spans("{@link D&D Beyond|https://www.dndbeyond.com}") == (
        Url("https://www.dndbeyond.com", ("D&D Beyond",)),
    )


def test_link_tag_without_scheme_gets_http():
    assert spans("{@link example.com}") == (Url("http://example.com", ("example.com",)),)


def test_footnote_adds_note():
    assert spans("{@footnote text|the note}") == ("text", Styled("note", ("the note",)))


@pytest.mark.parametrize(
    ("text", "expected"),
    [
        ("{@quickref difficult terrain||3}", "difficult terrain"),
        ("{@quickref Cover||3||half cover}", "half cover"),
        ("{@filter Martial weapons|items|type=martial weapon}", "Martial weapons"),
        ("{@book chapter 1|XPHB|1|Skill List}", "chapter 1"),
        ("{@legroup Ancient Black Dragon|MM|Black Dragon}", "Black Dragon"),
        ("{@card Donjon|Deck of Many Things|DMG|the Donjon card}", "the Donjon card"),
        ("{@subclassFluff Evoker|Wizard|XPHB|XPHB|evokers}", "evokers"),
        ("{@area Chapter 7|728|x}", "Chapter 7"),
        ("{@area Hungry for More|1eb|x}", "Hungry for More"),
        ("{@area Library|12a}", "area Library"),
        ("{@area Library|12a|u}", "Area Library"),
        ("{@dc 20}", "DC 20"),
        ("{@dcYourSpellSave}", "your spell save DC"),
        ("{@hitYourSpellAttack}", "your spell attack modifier"),
        ("{@unit 1|copper piece}", "copper piece"),
        ("{@unit 3|copper piece}", "copper pieces"),
        ("{@unit 3|foot|feet}", "feet"),
    ],
)
def test_plain_text_tags(text, expected):
    assert spans(text) == (expected,)


@pytest.mark.parametrize(
    ("text", "expected"),
    [
        ("{@atk mw}", "Melee Weapon Attack:"),
        ("{@atk rw}", "Ranged Weapon Attack:"),
        ("{@atk ms}", "Melee Spell Attack:"),
        ("{@atk mw,rw}", "Melee or Ranged Weapon Attack:"),
        ("{@atkr m}", "Melee Attack Roll:"),
        ("{@atkr m,r}", "Melee or Ranged Attack Roll:"),
        ("{@h}", "Hit: "),
        ("{@m}", "Miss: "),
        ("{@hom}", "Hit or Miss: "),
        ("{@actSave dex}", "Dexterity Saving Throw:"),
        ("{@actSaveSuccess}", "Success:"),
        ("{@actSaveFail}", "Failure:"),
        ("{@actSaveFail 2}", "Second Failure:"),
        ("{@actSaveFailBy 5}", "Failure by 5 or More:"),
        ("{@actSaveSuccessOrFail}", "Failure or Success:"),
        ("{@actTrigger}", "Trigger:"),
        ("{@actResponse}", "Response:"),
        ("{@actResponse d}", "Response—"),
    ],
)
def test_stat_block_tags(text, expected):
    assert spans(text) == (Styled("i", (expected,)),)


def test_attack_tag_dedupes_shared_letters():
    assert attack_tag_to_full("mw,rw", is_roll=False) == "Melee or Ranged Weapon Attack:"


@pytest.mark.parametrize(
    ("text", "expected"),
    [
        ("{@damage 8d6}", Dice(("8d6",), e="8d6")),
        ("{@dice d8}", Dice(("d8",), e="1d8")),
        ("{@dice 1d10 \u00d7 10}", Dice(("1d10 \u00d7 10",), e="1d10", mul=10)),
        ("{@dice d12;d20}", Dice(("d12/d20",), e="1d12", alt=("1d20",))),
        ("{@hit 7}", Dice(("+7",), e="1d20+7", mode="d20")),
        ("{@hit +8}", Dice(("+8",), e="1d20+8", mode="d20")),
        ("{@d20 -1}", Dice(("-1",), e="1d20-1", mode="d20")),
        ("{@chance 25}", Dice(("25 percent",), e="1d100", mode="chance", tgt=25)),
        ("{@recharge 5}", Dice(("(Recharge 5\u20136)",), e="1d6", mode="recharge", tgt=5)),
        ("{@recharge}", Dice(("(Recharge 6)",), e="1d6", mode="recharge", tgt=6)),
        ("{@recharge 5|m}", Dice(("Recharge 5\u20136",), e="1d6", mode="recharge", tgt=5)),
        ("{@ability str 20}", Dice(("20 (+5)",), e="1d20+5", mode="d20")),
        ("{@savingThrow dex 5}", Dice(("+5",), e="1d20+5", mode="d20")),
        ("{@skillCheck animal_handling 5}", Dice(("+5",), e="1d20+5", mode="d20")),
        ("{@coinflip}", Dice(("flip a coin",), e="1d2")),
        (
            "{@scaledamage 8d6|3-9|1d6}",
            Dice(("1d6",), e="1d6", scale=Scale("8d6", (3, 4, 5, 6, 7, 8, 9), "1d6")),
        ),
        (
            "{@scaledice 1d4|1,5,11,17|1d4|psi|extra}",
            Dice(("extra",), e="1d4", scale=Scale("1d4", (1, 5, 11, 17), "1d4")),
        ),
    ],
)
def test_dice_tags(text, expected):
    assert spans(text) == (expected,)


def test_unparsed_dice_is_shown_and_reported():
    result, findings = parse_inline("{@dice 1d8 + 3 + summonSpellLevel}")
    assert result == (Dice(("1d8 + 3 + the spell's level",)),)
    assert findings == (Finding("dice_unparsed", "1d8 + 3 + summonSpellLevel"),)


def test_unknown_tag_is_plain_text_and_reported():
    result, findings = parse_inline("a {@newtag shown|hidden} b")
    assert result == ("a shown b",)
    assert findings == (Finding("unknown_tag", "@newtag shown|hidden"),)


def test_adjacent_text_is_merged():
    assert spans("{@quickref Cover||3||half cover} and more") == ("half cover and more",)


@pytest.mark.parametrize("text", ["{=bonusWeapon}", "{#itemEntry Foo|DMG}", "<$name$>", "{{x}}"])
def test_template_leftovers_are_build_errors(text):
    with pytest.raises(BuildError, match="template"):
        parse_inline(text)
