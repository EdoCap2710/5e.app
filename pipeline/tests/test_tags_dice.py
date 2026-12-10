import pytest

from fivee_pipeline.dice import DiceExpr, parse_dice
from fivee_pipeline.tags import split_by_tags, split_first_space, split_tag_by_pipe


def test_split_by_tags_keeps_nested_tags_in_one_piece():
    text = "Roll {@dice 1d6} then {@b bold {@i nested}} end"
    assert split_by_tags(text) == [
        "Roll ",
        "{@dice 1d6}",
        " then ",
        "{@b bold {@i nested}}",
        " end",
    ]


def test_split_by_tags_leaves_plain_braces_alone():
    assert split_by_tags("a {b} c") == ["a {b} c"]


def test_split_first_space():
    assert split_first_space("@spell fireball|XPHB") == ("@spell", "fireball|XPHB")
    assert split_first_space("@h") == ("@h", "")


@pytest.mark.parametrize(
    ("text", "expected"),
    [
        ("fireball|XPHB", ["fireball", "XPHB"]),
        ("Cult Fanatic||Cult Fanatics", ["Cult Fanatic", "", "Cult Fanatics"]),
        ("a|{@b x|y}|c", ["a", "{@b x|y}", "c"]),
        ("trailing|", ["trailing"]),
    ],
)
def test_split_tag_by_pipe(text, expected):
    assert split_tag_by_pipe(text) == expected


@pytest.mark.parametrize(
    ("raw", "expected"),
    [
        ("8d6", DiceExpr("8d6")),
        ("D8", DiceExpr("1d8")),
        ("d20", DiceExpr("1d20")),
        ("2d6 + 3", DiceExpr("2d6+3")),
        ("2d8 + 1d6", DiceExpr("2d8+1d6")),
        ("1d20-2", DiceExpr("1d20-2")),
        ("d12;d20", DiceExpr("1d12", alt=("1d20",))),
        ("4d8;2d8", DiceExpr("4d8", alt=("2d8",))),
        ("2d6 \u00d7 1,000", DiceExpr("2d6", mul=1000)),
        ("(1d6 + 1) \u00d7 10", DiceExpr("1d6+1", mul=10)),
        ("1d10 \u00d7 10", DiceExpr("1d10", mul=10)),
    ],
)
def test_parse_dice(raw, expected):
    assert parse_dice(raw) == expected


@pytest.mark.parametrize(
    "raw",
    [
        "1d8 + 3 + summonSpellLevel",
        "1d6 + PB",
        "#$prompt_number:title=Enter Strength Score$# \u00d7 15",
        "ceil(1d4/2)",
        "1d10 \u00d7 1d10",
        "",
    ],
)
def test_parse_dice_rejects_non_rollable(raw):
    assert parse_dice(raw) is None
