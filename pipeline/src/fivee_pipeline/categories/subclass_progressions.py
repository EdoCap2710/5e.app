"""Progressions that upstream tells only in the text of a subclass (data-format §4.3).

Upstream gives a table (`subclassTableGroups`) to a few subclasses. For the others, what grows with
the class level (superiority dice, runes known, the size of an aura) was read from the text of their
features by hand. Values are game facts, one per level where they change.
"""

from dataclasses import dataclass
lazy from collections.abc import Mapping, Sequence

from fivee_pipeline.jsonutil import Json, JsonObj, get_text, objects

LEVELS = 20
NONE_YET = "—"

type Key = tuple[str, str, str]
"""Lowercase `className`, `shortName` and `source` of a subclass, whichever class lists it."""


@dataclass(frozen=True, slots=True)
class Progression:
    """A column: its label, and its value from each level where it changes."""

    label: str
    steps: Mapping[int, str]

    def at(self, level: int) -> str:
        """The value at `level`; a dash before the first one."""
        reached = [step for step in self.steps if step <= level]
        return self.steps[max(reached)] if reached else NONE_YET


def _p(label: str, **steps: str) -> Progression:
    """`_p("Runes Known", l3="2", l7="3")`."""
    return Progression(label, {int(level[1:]): value for level, value in steps.items()})


def _dice(label: str, **steps: str) -> Progression:
    """Like `_p`, with dice that can be rolled."""
    return _p(label, **{level: f"{{@dice {value}}}" for level, value in steps.items()})


_DIVINE_STRIKE = (_dice("Divine Strike", l8="1d8", l14="2d8"),)
_AURA = (_p("Aura Range", l7="10 ft.", l18="30 ft."),)
_ARCANE_JOLT = (_dice("Arcane Jolt", l9="2d6", l15="4d6"),)
_CRITICAL = (_p("Critical Hit", l3="19-20", l15="18-20"),)
_SUPERIORITY = (
    _p("Superiority Dice", l3="4", l7="5", l15="6"),
    _p("Die Size", l3="d8", l10="d10", l18="d12"),
    _p("Maneuvers Known", l3="3", l7="5", l10="7", l15="9"),
)
_PSIONIC_ENERGY = (
    _p("Psionic Energy Dice", l3="4", l5="6", l9="8", l13="10", l17="12"),
    _p("Die Size", l3="d6", l5="d8", l11="d10", l17="d12"),
)
_ARCANE_SHOTS = _p("Arcane Shot Options", l3="2", l7="3", l10="4", l15="5", l18="6")
_STARRY_FORM = _dice("Archer and Chalice", l2="1d8", l10="2d8")
_FEY_STRIKES = (_dice("Dreadful Strikes", l3="1d4", l11="1d6"),)

PROGRESSIONS: Mapping[Key, Sequence[Progression]] = {
    ("artificer", "alchemist", "efa"): (_p("Elixirs", l3="2", l5="3", l9="4", l15="5"),),
    ("artificer", "alchemist", "tce"): (_p("Elixirs", l3="1", l6="2", l15="3"),),
    ("artificer", "artillerist", "efa"): (_p("Eldritch Cannons", l3="1", l15="2"),),
    ("artificer", "artillerist", "tce"): (
        _p("Eldritch Cannons", l3="1", l15="2"),
        _dice("Cannon Damage", l3="2d8", l9="3d8"),
    ),
    ("artificer", "battle smith", "efa"): _ARCANE_JOLT,
    ("artificer", "battle smith", "tce"): _ARCANE_JOLT,
    ("artificer", "reanimator", "rhw"): (
        _dice("Lightning Damage", l3="2d4", l11="3d4", l17="4d4"),
    ),
    ("barbarian", "ancestral guardian", "xge"): (
        _dice("Spirit Shield", l6="2d6", l10="3d6", l14="4d6"),
    ),
    ("barbarian", "storm herald", "xge"): (
        _p("Desert Damage", l3="2", l5="3", l10="4", l15="5", l20="6"),
        _dice("Sea Damage", l3="1d6", l10="2d6", l15="3d6", l20="4d6"),
        _p("Tundra Temporary HP", l3="2", l5="3", l10="4", l15="5", l20="6"),
    ),
    ("barbarian", "zealot", "xphb"): (
        _dice("Warrior of the Gods", l3="4d12", l6="5d12", l12="6d12", l17="7d12"),
    ),
    ("bard", "creation", "tce"): (_p("Item Size", l3="Medium", l6="Large", l14="Huge"),),
    ("bard", "glamour", "xge"): (_p("Mantle Temporary HP", l3="5", l5="8", l10="11", l15="14"),),
    ("bard", "whispers", "xge"): (
        _dice("Psychic Blades", l3="2d6", l5="3d6", l10="5d6", l15="8d6"),
    ),
    ("cleric", "death", "dmg"): _DIVINE_STRIKE,
    ("cleric", "forge", "xge"): _DIVINE_STRIKE,
    ("cleric", "life", "phb"): _DIVINE_STRIKE,
    ("cleric", "nature", "phb"): _DIVINE_STRIKE,
    ("cleric", "order", "tce"): _DIVINE_STRIKE,
    ("cleric", "solidarity (psa)", "psa"): _DIVINE_STRIKE,
    ("cleric", "strength (psa)", "psa"): _DIVINE_STRIKE,
    ("cleric", "tempest", "phb"): _DIVINE_STRIKE,
    ("cleric", "trickery", "phb"): _DIVINE_STRIKE,
    ("cleric", "twilight", "tce"): _DIVINE_STRIKE,
    ("cleric", "war", "phb"): _DIVINE_STRIKE,
    ("cleric", "zeal (psa)", "psa"): _DIVINE_STRIKE,
    ("cleric", "arcana", "scag"): (_p("Banished CR", l5="1/2", l8="1", l11="2", l14="3", l17="4"),),
    ("cleric", "grave", "rhw"): (_dice("Circle of Mortality", l3="1d4", l11="1d6"),),
    ("druid", "land", "xphb"): (_dice("Land's Aid", l3="2d6", l10="3d6", l14="4d6"),),
    ("druid", "moon", "phb"): (
        _p("Wild Shape Max. CR", l2="1", l6="2", l9="3", l12="4", l15="5", l18="6"),
    ),
    ("druid", "moon", "xphb"): (
        _p("Wild Shape Max. CR", l3="1", l6="2", l9="3", l12="4", l15="5", l18="6"),
    ),
    ("druid", "spores", "tce"): (
        _dice("Halo of Spores", l2="1d4", l6="1d6", l10="1d8", l14="1d10"),
    ),
    ("druid", "stars", "tce"): (_STARRY_FORM,),
    ("druid", "stars", "xphb"): (_STARRY_FORM,),
    ("fighter", "arcane archer", "xge"): (_ARCANE_SHOTS,),
    ("fighter", "arcane archer", "au"): (
        _ARCANE_SHOTS,
        _p("Arcane Shot Die", l3="d6", l10="d8", l15="d10", l18="d12"),
    ),
    ("fighter", "battle master", "phb"): _SUPERIORITY,
    ("fighter", "battle master", "xphb"): _SUPERIORITY,
    ("fighter", "champion", "phb"): _CRITICAL,
    ("fighter", "champion", "xphb"): _CRITICAL,
    ("fighter", "psi warrior", "tce"): _PSIONIC_ENERGY,
    ("fighter", "rune knight", "tce"): (
        _p("Runes Known", l3="2", l7="3", l10="4", l15="5"),
        _dice("Giant's Might", l3="1d6", l10="1d8", l18="1d10"),
    ),
    ("fighter", "samurai", "xge"): (
        _p("Fighting Spirit Temporary HP", l3="5", l10="10", l15="15"),
    ),
    ("monk", "ascendant dragon", "ftd"): (_p("Breath Martial Arts Dice", l3="2", l11="3"),),
    ("monk", "four elements", "phb"): (
        _p("Disciplines Known", l3="2", l6="3", l11="4", l17="5"),
        _p("Max. Ki per Spell", l5="3", l9="4", l13="5", l17="6"),
    ),
    ("monk", "kensei", "xge"): (_p("Kensei Weapons", l3="2", l6="3", l11="4", l17="5"),),
    ("paladin", "ancients", "phb"): _AURA,
    ("paladin", "conquest", "xge"): _AURA,
    ("paladin", "devotion", "phb"): _AURA,
    ("paladin", "oathbreaker", "dmg"): _AURA,
    ("paladin", "redemption", "xge"): _AURA,
    ("paladin", "watchers", "tce"): _AURA,
    ("paladin", "glory", "tce"): (_p("Aura Range", l7="5 ft.", l18="10 ft."),),
    ("ranger", "drakewarden", "ftd"): (_dice("Drake's Breath", l11="8d6", l15="10d6"),),
    ("ranger", "fey wanderer", "tce"): _FEY_STRIKES,
    ("ranger", "fey wanderer", "xphb"): _FEY_STRIKES,
    ("ranger", "gloom stalker", "xphb"): (_dice("Dreadful Strike", l3="2d6", l11="2d8"),),
    ("ranger", "hollow warden", "rhw"): (_p("Wrath of the Wild AC", l3="+1", l11="+2"),),
    ("ranger", "horizon walker", "xge"): (_dice("Planar Warrior", l3="1d8", l11="2d8"),),
    ("ranger", "swarmkeeper", "tce"): (_dice("Gathered Swarm", l3="1d6", l11="1d8"),),
    ("ranger", "winter walker", "frhof"): (_dice("Frigid Explorer", l3="1d4", l11="1d6"),),
    ("rogue", "phantom", "rhw"): (_p("Soul Trinkets", l9="2", l13="3", l17="4"),),
    ("rogue", "soulknife", "tce"): _PSIONIC_ENERGY,
    ("warlock", "fathomless", "tce"): (_dice("Tentacle", l1="1d8", l10="2d8"),),
    ("wizard", "divination", "phb"): (_p("Portent Dice", l2="2", l14="3"),),
    ("wizard", "diviner", "xphb"): (_p("Portent Dice", l3="2", l14="3"),),
}


def key_of(record: JsonObj) -> Key:
    """The key of a subclass record in `PROGRESSIONS`."""
    name, short, source = (get_text(record, key) for key in ("className", "shortName", "source"))
    return name.lower(), short.lower(), source.lower()


def table_groups(record: JsonObj, first_level: int) -> Sequence[JsonObj]:
    """The table groups of a subclass: upstream's own, or else the progressions of its text.

    `first_level` is the level of its first feature: a 2014 subclass listed under a 2024 class
    starts later there, and has nothing before.
    """
    if groups := objects(record.get("subclassTableGroups")):
        return groups
    progressions = PROGRESSIONS.get(key_of(record), ())
    if not progressions:
        return ()
    labels: list[Json] = [progression.label for progression in progressions]
    rows: list[Json] = [
        [p.at(level) if level >= first_level else NONE_YET for p in progressions]
        for level in range(1, LEVELS + 1)
    ]
    group: JsonObj = {"colLabels": labels, "rows": rows}
    return (group,)
