"""Dragon innate spellcasting variants, ported from `Renderer.monster.dragonCasterVariant`.

Upstream appends these `variant` entries to dragons that have a `dragonCastingColor` and no
spellcasting of their own (`js/render.js:10983-11160` at v2.42.0).
"""

import math

from fivee_pipeline.categories.monster_text import cr_to_number, number_to_text
from fivee_pipeline.copy_resolver import proficiency_bonus
from fivee_pipeline.inline import ordinal_suffix
from fivee_pipeline.jsonutil import Json, JsonObj, get_text, truthy

type SpellTable = dict[int, dict[str, tuple[str, ...]]]

_UNOFFICIAL: SpellTable = {
    2: {
        "black": ("darkness", "Melf's acid arrow", "fog cloud", "scorching ray"),
        "green": (
            "ray of sickness",
            "charm person",
            "detect thoughts",
            "invisibility",
            "suggestion",
        ),
        "white": ("ice knife|XGE", "Snilloc's snowball swarm|XGE"),
        "brass": (
            "see invisibility",
            "magic mouth",
            "blindness/deafness",
            "sleep",
            "detect thoughts",
        ),
        "bronze": (
            "gust of wind",
            "misty step",
            "locate object",
            "blur",
            "witch bolt",
            "thunderwave",
            "shield",
        ),
        "copper": (
            "knock",
            "sleep",
            "detect thoughts",
            "blindness/deafness",
            "tasha's hideous laughter",
        ),
    },
    3: {
        "blue": (
            "wall of sand|XGE",
            "thunder step|XGE",
            "lightning bolt",
            "blink",
            "magic missile",
            "slow",
        ),
        "red": (
            "fireball",
            "scorching ray",
            "haste",
            "erupting earth|XGE",
            "Aganazzar's scorcher|XGE",
        ),
        "gold": (
            "slow",
            "fireball",
            "dispel magic",
            "counterspell",
            "Aganazzar's scorcher|XGE",
            "shield",
        ),
        "silver": (
            "sleet storm",
            "protection from energy",
            "catnap|XGE",
            "locate object",
            "identify",
            "Leomund's tiny hut",
        ),
    },
    4: {
        "black": (
            "vitriolic sphere|XGE",
            "sickening radiance|XGE",
            "Evard's black tentacles",
            "blight",
            "hunger of Hadar",
        ),
        "white": ("fire shield", "ice storm", "sleet storm"),
        "brass": (
            "charm monster|XGE",
            "sending",
            "wall of sand|XGE",
            "hypnotic pattern",
            "tongues",
        ),
        "copper": (
            "polymorph",
            "greater invisibility",
            "confusion",
            "stinking cloud",
            "major image",
            "charm monster|XGE",
        ),
    },
    5: {
        "blue": ("telekinesis", "hold monster", "dimension door", "wall of stone", "wall of force"),
        "green": (
            "cloudkill",
            "charm monster|XGE",
            "modify memory",
            "mislead",
            "hallucinatory terrain",
            "dimension door",
        ),
        "bronze": (
            "steel wind strike|XGE",
            "control winds|XGE",
            "watery sphere|XGE",
            "storm sphere|XGE",
            "tidal wave|XGE",
        ),
        "gold": (
            "hold monster",
            "immolation|XGE",
            "wall of fire",
            "greater invisibility",
            "dimension door",
        ),
        "silver": (
            "cone of cold",
            "ice storm",
            "teleportation circle",
            "skill empowerment|XGE",
            "creation",
            "Mordenkainen's private sanctum",
        ),
    },
    6: {
        "white": ("cone of cold", "wall of ice"),
        "brass": (
            "scrying",
            "Rary's telepathic bond",
            "Otto's irresistible dance",
            "legend lore",
            "hold monster",
            "dream",
        ),
    },
    7: {
        "black": ("power word pain|XGE", "finger of death", "disintegrate", "hold monster"),
        "blue": ("chain lightning", "forcecage", "teleport", "etherealness"),
        "green": ("project image", "mirage arcane", "prismatic spray", "teleport"),
        "bronze": (
            "whirlwind|XGE",
            "chain lightning",
            "scatter|XGE",
            "teleport",
            "disintegrate",
            "lightning bolt",
        ),
        "copper": (
            "symbol",
            "simulacrum",
            "reverse gravity",
            "project image",
            "Bigby's hand",
            "mental prison|XGE",
            "seeming",
        ),
        "silver": (
            "Otiluke's freezing sphere",
            "prismatic spray",
            "wall of ice",
            "contingency",
            "arcane gate",
        ),
    },
    8: {
        "gold": (
            "sunburst",
            "delayed blast fireball",
            "antimagic field",
            "teleport",
            "globe of invulnerability",
            "maze",
        ),
    },
}
"""`_LVL_TO_COLOR_TO_SPELLS__UNOFFICIAL` (community-created, legacy)."""

_FTD: SpellTable = {
    1: {"deep": ("command", "dissonant whispers", "faerie fire")},
    2: {
        "black": ("blindness/deafness", "create or destroy water"),
        "green": ("invisibility", "speak with animals"),
        "white": ("gust of wind",),
        "brass": ("create or destroy water", "speak with animals"),
        "bronze": ("beast sense", "detect thoughts", "speak with animals"),
        "copper": ("lesser restoration", "phantasmal force"),
    },
    3: {
        "blue": ("create or destroy water", "major image"),
        "red": ("bane", "heat metal", "hypnotic pattern", "suggestion"),
        "gold": ("bless", "cure wounds", "slow", "suggestion", "zone of truth"),
        "silver": ("beacon of hope", "calm emotions", "hold person", "zone of truth"),
        "deep": ("command", "dissonant whispers", "faerie fire", "water breathing"),
    },
    4: {
        "black": ("blindness/deafness", "create or destroy water", "plant growth"),
        "white": ("gust of wind",),
        "brass": ("create or destroy water", "speak with animals", "suggestion"),
        "copper": ("lesser restoration", "phantasmal force", "stone shape"),
    },
    5: {
        "blue": ("arcane eye", "create or destroy water", "major image"),
        "red": ("bane", "dominate person", "heat metal", "hypnotic pattern", "suggestion"),
        "green": ("invisibility", "plant growth", "speak with animals"),
        "bronze": ("beast sense", "control water", "detect thoughts", "speak with animals"),
        "gold": (
            "bless",
            "commune",
            "cure wounds",
            "geas",
            "slow",
            "suggestion",
            "zone of truth",
        ),
        "silver": ("beacon of hope", "calm emotions", "hold person", "polymorph", "zone of truth"),
    },
    6: {
        "white": ("gust of wind", "ice storm"),
        "brass": ("create or destroy water", "locate creature", "speak with animals", "suggestion"),
        "deep": ("command", "dissonant whispers", "faerie fire", "passwall", "water breathing"),
    },
    7: {
        "black": ("blindness/deafness", "create or destroy water", "insect plague", "plant growth"),
        "blue": ("arcane eye", "create or destroy water", "major image", "project image"),
        "red": (
            "bane",
            "dominate person",
            "heat metal",
            "hypnotic pattern",
            "power word stun",
            "suggestion",
        ),
        "green": ("invisibility", "mass suggestion", "plant growth", "speak with animals"),
        "bronze": (
            "beast sense",
            "control water",
            "detect thoughts",
            "heroes' feast",
            "speak with animals",
        ),
        "copper": ("lesser restoration", "move earth", "phantasmal force", "stone shape"),
        "silver": (
            "beacon of hope",
            "calm emotions",
            "hold person",
            "polymorph",
            "teleport",
            "zone of truth",
        ),
    },
    8: {
        "gold": (
            "bless",
            "commune",
            "cure wounds",
            "geas",
            "plane shift",
            "slow",
            "suggestion",
            "word of recall",
            "zone of truth",
        ),
    },
}
"""`_LVL_TO_COLOR_TO_SPELLS__FTD` (Fizban's Treasury of Dragons)."""

_FTD_TEXT = (
    "A suggested spell list is shown below, but you can also choose spells to reflect the "
    "dragon's character. A dragon who innately casts {@filter druid|spells|class=druid} spells "
    "feels different from one who casts {@filter warlock|spells|class=warlock} spells. You can "
    "also give a dragon spells of a higher level than this rule allows, but such a tweak might "
    "increase the dragon's challenge rating—especially if those spells deal damage or "
    "impose conditions on targets."
)
_BASIC_INTRO = (
    "Dragons are innately magical creatures that can master a few spells as they age, using "
    "this variant."
)
_BASIC_RULE = (
    "A young or older dragon can innately cast a number of spells equal to its Charisma "
    "modifier. Each spell can be cast once per day, requiring no material components, and the "
    "spell's level can be no higher than one-third the dragon's challenge rating (rounded "
    "down). The dragon's bonus to hit with spell attacks is equal to its proficiency bonus + its "
    "Charisma bonus. The dragon's spell save DC equals 8 + its proficiency bonus + its Charisma "
    "modifier."
)
_TITLE = "Dragons as Innate Spellcasters"


def _example_spells(color: str, max_level: int, table: SpellTable) -> tuple[str, ...]:
    """Port of `_getMeta_getExampleSpells`: the exact level, else the next lower one."""
    if color in table.get(max_level, {}):
        return table[max_level][color]
    level = max_level - 1
    while level > -1:
        if color in table.get(level, {}):
            return table[level][color]
        level -= 1
    return ()


def _level_text(level: int) -> str:
    return "Cantrip" if level == 0 else ordinal_suffix(level)


def _details(cha_mod: int, max_level: int, dc: int, to_hit: int, *, see_spells: bool) -> str:
    """Port of `getSpellcasterDetailsPart`."""
    one = cha_mod == 1
    if max_level == 0:
        level_text = f"{'This' if one else 'These'} spells are Cantrips."
    else:
        level_text = (
            f"{'The' if one else 'Each'} spell's level can be no higher than "
            f"{_level_text(max_level)}."
        )
    out = (
        f"This dragon can innately cast {number_to_text(cha_mod)} spell{'' if one else 's'}, "
        f"once per day{'' if one else ' each'}, requiring no material components. {level_text} "
        f"The dragon's spell save DC is {{@dc {dc}}}, and it has {{@hit {to_hit}}} to hit with "
        "spell attacks."
    )
    if see_spells:
        levels = ";".join(str(i) for i in range(max_level + 1))
        out += (
            f" See the {{@filter spell page|spells|level={levels}}} for a list of spells the "
            "dragon is capable of casting."
        )
    return out


def variant_entries(dragon: JsonObj) -> list[Json]:
    """Port of `Renderer.monster.dragonCasterVariant.getVariantEntries`."""
    color = get_text(dragon, "dragonCastingColor")
    cha = dragon.get("cha")
    if not color or truthy(dragon, "spellcasting"):
        return []
    if not isinstance(cha, int | float) or isinstance(cha, bool):
        return []
    cha_mod = math.floor((cha - 10) / 2)
    pb = proficiency_bonus(dragon.get("cr"))
    max_level = math.floor(cr_to_number(dragon.get("cr")) / 3)
    dc, to_hit = pb + cha_mod + 8, pb + cha_mod
    unofficial = _example_spells(color, max_level, _UNOFFICIAL)
    ftd = _example_spells(color, max_level, _FTD)
    out: list[Json] = []
    if ftd:
        out.append(
            {
                "type": "variant",
                "name": _TITLE,
                "source": "FTD",
                "entries": [
                    _details(cha_mod, max_level, dc, to_hit, see_spells=False),
                    _FTD_TEXT,
                    {"type": "list", "items": [f"{{@spell {s}}}" for s in ftd]},
                ],
            }
        )
    examples = " A selection of examples are shown below:" if unofficial else ""
    basic_entries: list[Json] = [
        _BASIC_INTRO,
        _BASIC_RULE,
        f"{{@note {_details(cha_mod, max_level, dc, to_hit, see_spells=True)}{examples}}}",
    ]
    if unofficial:
        basic_entries.append(
            {
                "type": "list",
                "style": "list-italic",
                "items": [f"{{@spell {s}}}" for s in unofficial],
            }
        )
    out.append({"type": "variant", "name": _TITLE, "entries": basic_entries})
    return out
