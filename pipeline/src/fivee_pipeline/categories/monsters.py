"""Monsters (kind `monster`): the bestiary page of upstream, as header, body and facets.

Ports `RenderBestiary.getRenderedCreature` (`js/render-bestiary.js`) and the
`Renderer.monster` helpers it calls (`js/render.js:10903-12145` at v2.42.0); header text lives
in `monster_text`. Records are resolved with the shared `_copy` resolver, then every `_versions`
entry (and every variant with a `_version`) becomes an entry of its own (data-format §2.5).
"""

import re
from dataclasses import dataclass, replace
from functools import cmp_to_key
lazy from collections.abc import Callable, Mapping, Sequence

from fivee_pipeline.body import Ability, Block, Blocks, Field, Header, Inl, Para, Sec
from fivee_pipeline.categories import monster_text as mt
from fivee_pipeline.categories.dragon_casting import variant_entries
from fivee_pipeline.category import (
    BuildContext,
    Category,
    RawFiles,
    Reader,
    read_files,
    read_indexed,
)
from fivee_pipeline.copy_resolver import (
    CopyIssue,
    apply_copy,
    resolve_copies,
    short_name,
    title_case,
)
from fivee_pipeline.inline import parse_inline
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_number,
    get_text,
    list_of,
    obj_or_none,
    objects,
    strings,
    truthy,
)
from fivee_pipeline.kinds import make_ref
from fivee_pipeline.model import FLAG_GENERATED, Finding, Ref
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.plaintext import inl_text
from fivee_pipeline.records import EntryParts, FluffIndex, files_under, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Edition, Entry, FacetValue

KIND = "monster"
LEGENDARY_PATH = "data/bestiary/legendarygroups.json"
TEMPLATE_PATH = "data/bestiary/template.json"
ITEM_DEPTH = 2
"""Upstream renders stat block items one level below a depth-1 section: named items run in."""
LAIR_DEPTH = 1
"""Lair actions and regional effects are rendered inside a depth-0 wrapper."""

ACTION_SECTIONS = (
    ("action", "Actions"),
    ("bonus", "Bonus Actions"),
    ("reaction", "Reactions"),
    ("legendary", "Legendary Actions"),
    ("mythic", "Mythic Actions"),
)
_TRAIT_ORDER = ("temporary statblock", "special equipment", "shapechanger")
"""`SortUtil._MON_TRAIT_ORDER`."""
_ATTACK = re.compile(r"\{@atkr? ")
_TEMPLATE_VARIABLE = re.compile(r"\{\{([^}]+)\}\}")
_ENVIRONMENT_NAMES = {
    "planar, feywild": "Planar (Feywild)",
    "planar, shadowfell": "Planar (Shadowfell)",
    "planar, water": "Planar (Elemental Plane of Water)",
    "planar, earth": "Planar (Elemental Plane of Earth)",
    "planar, fire": "Planar (Elemental Plane of Fire)",
    "planar, air": "Planar (Elemental Plane of Air)",
    "planar, ooze": "Planar (Para-elemental Plane of Ooze)",
    "planar, magma": "Planar (Para-elemental Plane of Magma)",
    "planar, ash": "Planar (Para-elemental Plane of Ash)",
    "planar, ice": "Planar (Para-elemental Plane of Ice)",
    "planar, elemental chaos": "Planar (Elemental Chaos)",
    "planar, ethereal": "Planar (Ethereal Plane)",
    "planar, astral": "Planar (Astral Plane)",
    "planar, arborea": "Planar (Arborea)",
    "planar, arcadia": "Planar (Arcadia)",
    "planar, beastlands": "Planar (Beastlands)",
    "planar, bytopia": "Planar (Bytopia)",
    "planar, elysium": "Planar (Elysium)",
    "planar, mount celestia": "Planar (Mount Celestia)",
    "planar, ysgard": "Planar (Ysgard)",
    "planar, abyss": "Planar (Abyss)",
    "planar, acheron": "Planar (Acheron)",
    "planar, carceri": "Planar (Carceri)",
    "planar, gehenna": "Planar (Gehenna)",
    "planar, hades": "Planar (Hades)",
    "planar, nine hells": "Planar (Nine Hells)",
    "planar, pandemonium": "Planar (Pandemonium)",
    "planar, limbo": "Planar (Limbo)",
    "planar, mechanus": "Planar (Mechanus)",
    "planar, outlands": "Planar (Outlands)",
    "planar, emerald dream": "Planar (Emerald Dream)",
    "planar, twisting nether": "Planar (Twisting Nether)",
    "planar, transitive": "Planar (Transitive Planes)",
    "planar, elemental": "Planar (Elemental Planes)",
    "planar, inner": "Planar (Inner Planes)",
    "planar, upper": "Planar (Upper Planes)",
    "planar, lower": "Planar (Lower Planes)",
}
"""`Parser.ENVIRONMENT_DISPLAY_NAMES`."""
_TREASURE_TABLES = frozenset({"arcana", "armaments", "implements", "relics"})
"""`Parser.TREASURE_TYPES`."""
_ALIGNMENT_FACET = {
    "L": "lawful",
    "N": "neutral",
    "NX": "neutral",
    "NY": "neutral",
    "C": "chaotic",
    "G": "good",
    "E": "evil",
    "U": "unaligned",
    "A": "any",
}
_SENSE_FACET = {
    "B": "blindsight",
    "D": "darkvision",
    "SD": "superior darkvision",
    "T": "tremorsense",
    "U": "truesight",
}
_DAMAGE_FACET = {
    "A": "acid",
    "B": "bludgeoning",
    "C": "cold",
    "F": "fire",
    "I": "poison",
    "L": "lightning",
    "N": "necrotic",
    "O": "force",
    "P": "piercing",
    "R": "radiant",
    "S": "slashing",
    "T": "thunder",
    "Y": "psychic",
}
_SPEED_FACET = ("walk", "fly", "swim", "climb", "burrow")
_IMM_PROPS = ("immune", "resist", "vulnerable", "conditionImmune")
_JS_SORT_LAST = 1
_JS_SORT_FIRST = -1


# --- header ---------------------------------------------------------------------------------


def header_fields(mon: JsonObj, style: Edition) -> list[tuple[str, str]]:
    """Header field markup in display order (§5.1), ported from both upstream renderers."""
    out: list[tuple[str, str]] = [("ac", mt.armor_class(mon.get("ac")))]
    if style == "2024" or truthy(mon, "initiative"):
        out.append(("initiative", mt.initiative(mon)))
    out.append(("hp", mt.hit_points(mon.get("hp"))))
    out.append(("speed", mt.speed(mon, style)))
    save = obj_or_none(mon.get("save"))
    if style == "2014" and save is not None:
        out.append(("saves", mt.saves(mon)))
    elif save is not None and save.get("special") is not None:
        out.append(("saves", mt.js_number(save.get("special"))))
    optional = [
        ("skills", mt.skills(mon)),
        ("tools", mt.tools(mon, style)),
        ("vulnerabilities", mt.damage_imm_res(mon.get("vulnerable"), title=style == "2024")),
        ("resistances", mt.damage_imm_res(mon.get("resist"), title=style == "2024")),
    ]
    if style == "2014":
        optional += [
            ("immunities", mt.damage_imm_res(mon.get("immune"))),
            ("conditionImmunities", mt.condition_immunities(mon.get("conditionImmune"))),
        ]
    else:
        optional += [("immunities", mt.immunities_combined(mon)), ("gear", mt.gear(mon))]
    optional.append(("senses", mt.senses(mon, style)))
    out.extend((key, value) for key, value in optional if value)
    out.append(("languages", mt.languages(mon, style)))
    out.append(("cr", mt.challenge_rating(mon, style)))
    if style == "2014" and (pb := mt.pb_part(mon)):
        out.append(("pb", pb))
    return out


def abilities(mon: JsonObj, parse: Callable[[str], Inl]) -> tuple[Ability, ...]:
    """Ability scores (§5.2): score, modifier and the upstream save string."""
    save = obj_or_none(mon.get("save")) or {}
    out: list[Ability] = []
    for key in mt.ABILITIES:
        score = mon.get(key)
        special = obj_or_none(score)
        if special is not None:
            out.append(Ability(key, special=parse(mt.js_number(special.get("special")))))
        elif isinstance(score, int | float) and not isinstance(score, bool):
            value = int(score)
            saved = save.get(key)
            out.append(
                Ability(
                    key,
                    score=value,
                    mod=mt.ability_mod(value),
                    save=None if saved is None else mt.js_number(saved),
                )
            )
    return tuple(out)


# --- body: ordering -------------------------------------------------------------------------


@dataclass(frozen=True, slots=True)
class StatItem:
    """One stat block item: a raw upstream entry, or a pre-rendered spellcasting block."""

    name: str
    raw: JsonObj | None = None
    rendered: Blocks = ()
    sort: float | None = None


def _plain(markup: str) -> str:
    """`Renderer.stripTags`: plain text of upstream markup."""
    return inl_text(parse_inline(markup)[0])


def _js_cmp(a: str, b: str) -> int:
    return _JS_SORT_LAST if a > b else _JS_SORT_FIRST if a < b else 0


def trait_order(a: StatItem, b: StatItem) -> int:  # noqa: PLR0911 - port of a comparator
    """Port of `SortUtil.monTraitSort`."""
    if a.sort is not None and b.sort is not None:
        return (a.sort > b.sort) - (a.sort < b.sort)
    if a.sort is not None:
        return _JS_SORT_FIRST
    if b.sort is not None:
        return _JS_SORT_LAST
    if not a.name and not b.name:
        return 0
    a_clean, b_clean = _plain(a.name).lower().strip(), _plain(b.name).lower().strip()
    a_only, b_only = a.name.endswith(" Only)"), b.name.endswith(" Only)")
    if a_only != b_only:
        return _JS_SORT_LAST if a_only else _JS_SORT_FIRST
    a_ix = _TRAIT_ORDER.index(a_clean) if a_clean in _TRAIT_ORDER else -1
    b_ix = _TRAIT_ORDER.index(b_clean) if b_clean in _TRAIT_ORDER else -1
    if a_ix >= 0 and b_ix >= 0:
        return a_ix - b_ix
    if a_ix >= 0:
        return _JS_SORT_FIRST
    if b_ix >= 0:
        return _JS_SORT_LAST
    return _js_cmp(a_clean, b_clean)


def raw_items(mon: JsonObj, prop: str) -> list[StatItem]:
    """The entries of `mon[prop]` as stat items."""
    return [
        StatItem(get_text(e, "name"), raw=e, sort=get_number(e, "sort"))
        for e in objects(mon.get(prop))
    ]


def spell_items(mon: JsonObj, prop: str, normalizer: Normalizer) -> list[StatItem]:
    """Port of `Renderer.monster.getSpellcastingRenderedTraits` for one `displayAs` section."""
    out: list[StatItem] = []
    for entry in objects(mon.get("spellcasting")):
        if (get_text(entry, "displayAs") or "trait") != prop:
            continue
        name = get_text(entry, "name")
        header = list_of(entry.get("headerEntries"))
        if prop in {"legendary", "mythic"} and header and prop in strings(entry.get("hidden")):
            out.append(StatItem(name, raw={"name": name, "entries": list(header)}))
            continue
        blocks = normalizer.entry({**entry, "type": "spellcasting"}, ITEM_DEPTH)
        if any(not isinstance(b, Sec) or b.b for b in blocks):
            out.append(StatItem(name, rendered=tuple(blocks)))
    return out


def ordered_traits(mon: JsonObj, normalizer: Normalizer) -> list[StatItem]:
    """Port of `Renderer.monster.getOrderedTraits`."""
    items = [*raw_items(mon, "trait"), *spell_items(mon, "trait", normalizer)]
    return sorted(items, key=cmp_to_key(trait_order))


def _is_attack(item: StatItem) -> bool:
    entries = list_of(item.raw.get("entries")) if item.raw is not None else ()
    return bool(entries) and isinstance(entries[0], str) and bool(_ATTACK.search(entries[0]))


def ordered_actions(mon: JsonObj, prop: str, normalizer: Normalizer) -> list[StatItem]:
    """Port of `Renderer.monster._getOrderedActionsBonusActions`."""
    actions = raw_items(mon, prop)
    spells = spell_items(mon, prop, normalizer)
    if not spells or not actions:
        return spells or actions
    last_attack = max((i for i, a in enumerate(actions) if _is_attack(a)), default=-1)
    attacks = actions[:last_attack] if last_attack >= 0 else []
    others = actions[last_attack:] if last_attack >= 0 else list(actions)
    for spell in spells:
        if not spell.name:
            others.append(spell)
            continue
        index = next(
            (
                i
                for i, action in enumerate(others)
                if action.name and _js_cmp(action.name.lower(), spell.name.lower()) >= 0
            ),
            None,
        )
        if index is None:
            others.append(spell)
        else:
            others.insert(index, spell)
    return [*attacks, *others]


# --- body: sections -------------------------------------------------------------------------


def _item_blocks(item: StatItem, normalizer: Normalizer) -> list[Block]:
    if item.raw is None:
        return list(item.rendered)
    raw = item.raw
    if get_text(raw, "type") == "item" and "name" in raw:
        entries = raw.get("entries") if "entries" in raw else [raw.get("entry")]
        raw = {"name": raw.get("name"), "entries": entries}
    return normalizer.entry(raw, ITEM_DEPTH)


def legendary_intro(mon: JsonObj, style: Edition) -> list[Json]:
    """Port of `Renderer.monster.getLegendaryActionIntroEntry` (its `entries`)."""
    header = list_of(mon.get("legendaryHeader"))
    if header:
        return list(header)
    uses = int(get_number(mon, "legendaryActions") or 3)
    lair_uses = int(get_number(mon, "legendaryActionsLair") or uses)
    title = short_name(mon, title=True)
    possessive = "their" if truthy(mon, "isNamedCreature") else "its"
    if style == "2014":
        condition = get_text(mon, "legendaryActionsLairCondition") or f"in {possessive} lair"
        lair = f" (or {lair_uses} when {condition})" if lair_uses != uses else ""
        return [
            f"{title} can take {uses} legendary action{'s' if uses > 1 else ''}{lair}, choosing "
            "from the options below. Only one legendary action can be used at a time and only at "
            f"the end of another creature's turn. {title} regains spent legendary actions at the "
            f"start of {possessive} turn."
        ]
    other = short_name(mon)
    condition = get_text(mon, "legendaryActionsLairCondition") or "in Lair"
    lair = f" ({lair_uses} {condition})" if lair_uses != uses else ""
    return [
        f"{{@note Legendary Action Uses: {uses}{lair}. Immediately after another creature's "
        f"turn, {other} can expend a use to take one of the following actions. {title} regains "
        f"all expended uses at the start of each of {possessive} turns.}}"
    ]


def _section(title: str, children: Sequence[Block], normalizer: Normalizer) -> Sec:
    return Sec(tuple(children), normalizer.inline.parse(title), "h", 1)


def stat_sections(mon: JsonObj, style: Edition, normalizer: Normalizer) -> list[Block]:
    """Traits (untitled), actions, bonus actions, reactions, legendary and mythic actions."""
    out: list[Block] = []
    traits = ordered_traits(mon, normalizer)
    if traits:
        blocks = [b for item in traits for b in _item_blocks(item, normalizer)]
        out.append(Sec(tuple(blocks), None, "h", 1))
    for prop, title in ACTION_SECTIONS:
        items = ordered_actions(mon, prop, normalizer)
        if not items:
            continue
        if prop == "legendary":
            intro = normalizer.blocks(legendary_intro(mon, style), ITEM_DEPTH)
        else:
            intro = normalizer.blocks(mon.get(f"{prop}Header"), ITEM_DEPTH)
        blocks = [b for item in items for b in _item_blocks(item, normalizer)]
        note = get_text(mon, f"{prop}Note")
        heading = f"{title} ({note})" if note else title
        out.append(_section(heading, [*intro, *blocks], normalizer))
    return out


def group_sections(mon: JsonObj, group: JsonObj | None, normalizer: Normalizer) -> list[Block]:
    """Lair actions, regional effects and mythic encounter of the creature's legendary group."""
    if group is None:
        return []
    out: list[Block] = []
    for prop, title in (
        ("lairActions", "Lair Actions"),
        ("regionalEffects", "Regional Effects"),
        ("mythicEncounter", f"{get_text(mon, 'name')} as a Mythic Encounter"),
    ):
        blocks = normalizer.blocks(group.get(prop), LAIR_DEPTH)
        if blocks:
            out.append(_section(title, blocks, normalizer))
    return out


def environment_markup(environments: Sequence[str]) -> str:
    """Port of `Renderer.monster.getRenderedEnvironment`."""
    parts = [
        f"{{@filter {_ENVIRONMENT_NAMES.get(env) or title_case(env)}|bestiary|"
        f"environment={env}|preserve}}"
        for env in environments
    ]
    return ", ".join(sorted(parts, key=str.lower))


def treasure_markup(treasure: Sequence[str]) -> str:
    """Port of `Renderer.monster.getRenderedTreasure` (`Parser.getTreasureTypeEntry`)."""
    parts = [
        f"{{@table Random Magic Items - {title_case(t)}|XDMG|{title_case(t)}}}"
        if t in _TREASURE_TABLES
        else title_case(t)
        for t in treasure
    ]
    return ", ".join(sorted(parts, key=str.lower))


def footer_blocks(mon: JsonObj, style: Edition, normalizer: Normalizer) -> list[Block]:
    """Variants (with the dragon casting variants), then the footer lines of the stat block."""
    variants = [*list_of(mon.get("variant")), *variant_entries(mon)]
    out = normalizer.blocks(variants, 1)
    out.extend(normalizer.blocks(mon.get("footer"), ITEM_DEPTH))
    lines: list[str] = []
    if summoned := get_text(mon, "summonedBySpell"):
        lines.append(f"{{@b Summoned By:}} {{@spell {summoned}}}")
    if environments := strings(mon.get("environment")):
        label = "Environment" if style == "2014" else "Habitat"
        lines.append(f"{{@b {label}:}} {environment_markup(environments)}")
    if treasure := strings(mon.get("treasure")):
        lines.append(f"{{@b Treasure:}} {treasure_markup(treasure)}")
    out.extend(Para(normalizer.inline.parse(line)) for line in lines)
    return out


# --- facets ---------------------------------------------------------------------------------


def _distinct(values: Sequence[str]) -> tuple[str, ...]:
    return tuple(dict.fromkeys(values))


def _flatten_imm(values: Json, prop: str) -> list[str]:
    """Damage types or conditions of an immunity/resistance list, nested objects flattened."""
    out: list[str] = []
    for value in list_of(values):
        if isinstance(value, str):
            out.append(value.lower())
            continue
        obj = obj_or_none(value) or {}
        nested = next((p for p in _IMM_PROPS if p in obj), None)
        if nested is not None:
            out.extend(_flatten_imm(obj.get(nested), prop))
    return out


def _alignment_codes(value: Json) -> list[str]:
    out: list[str] = []
    for item in list_of(value):
        if isinstance(item, str):
            out.append(item.upper())
        elif (obj := obj_or_none(item)) is not None and obj.get("special") is None:
            out.extend(_alignment_codes(obj.get("alignment")))
    return out


def facets(mon: JsonObj, group: JsonObj | None) -> dict[str, FacetValue]:
    """Monster facets (§6.2)."""
    out: dict[str, FacetValue] = {}
    cr = mt.cr_value(mon.get("cr"))
    if cr is not None:
        out["cr"] = cr
        number = mt.cr_to_number(cr)
        if number < mt.CR_CUSTOM:
            out["crValue"] = int(number) if number.is_integer() else number
    sizes = mon.get("size")
    size_list = [sizes] if isinstance(sizes, str) else strings(sizes)
    out["size"] = _distinct([mt.SIZE_FULL.get(s, s).lower() for s in size_list])
    out["type"] = _distinct([t.lower() for t in mt.type_types(mon.get("type"))])
    type_obj = obj_or_none(mon.get("type")) or {}
    tags = [
        (tag if isinstance(tag, str) else get_text(obj_or_none(tag) or {}, "tag")).lower()
        for tag in list_of(type_obj.get("tags"))
    ]
    out["typeTags"] = _distinct([t for t in tags if t])
    out["alignment"] = _distinct(
        [
            _ALIGNMENT_FACET[c]
            for c in _alignment_codes(mon.get("alignment"))
            if c in _ALIGNMENT_FACET
        ]
    )
    out["environment"] = _distinct(strings(mon.get("environment")))
    speed = mon.get("speed")
    speed_obj = obj_or_none(speed)
    if speed_obj is not None:
        choose = strings((obj_or_none(speed_obj.get("choose")) or {}).get("from"))
        speeds = [m for m in _SPEED_FACET if truthy(speed_obj, m) or m in choose]
        if truthy(speed_obj, "canHover"):
            speeds.append("hover")
    else:
        speeds = ["walk"] if isinstance(speed, int | float) and not isinstance(speed, bool) else []
    out["speeds"] = tuple(speeds)
    out["senses"] = _distinct(
        [_SENSE_FACET[t] for t in strings(mon.get("senseTags")) if t in _SENSE_FACET]
    )
    for prop in ("resist", "immune", "vulnerable", "conditionImmune"):
        out[prop] = _distinct(_flatten_imm(mon.get(prop), prop))
    out["damage"] = _distinct(
        [_DAMAGE_FACET[t] for t in strings(mon.get("damageTags")) if t in _DAMAGE_FACET]
    )
    out["conditions"] = _distinct(
        [
            c.lower()
            for prop in ("conditionInflict", "conditionInflictLegendary", "conditionInflictSpell")
            for c in strings(mon.get(prop))
        ]
    )
    out["legendary"] = truthy(mon, "legendary")
    out["mythic"] = truthy(mon, "mythic")
    out["lair"] = group is not None and truthy(group, "lairActions")
    out["spellcaster"] = truthy(mon, "spellcasting")
    out["npc"] = truthy(mon, "isNpc")
    out["named"] = truthy(mon, "isNamedCreature")
    out["languages"] = _distinct(strings(mon.get("languageTags")))
    return {k: v for k, v in out.items() if v != ()}


# --- legendary groups and versions ----------------------------------------------------------


@dataclass(frozen=True, slots=True)
class Group:
    """A resolved legendary group and the findings of its `_copy`/`_versions` resolution."""

    record: JsonObj
    findings: tuple[Finding, ...] = ()


type GroupIndex = Mapping[tuple[str, str], Group]


def _key(obj: JsonObj) -> tuple[str, str]:
    return get_text(obj, "name").lower(), get_text(obj, "source").lower()


def _expand_template(version: JsonObj) -> list[JsonObj]:
    """Port of `DataUtil.generic._getVersions_template` (`_abstract` + `_implementations`)."""
    abstract = obj_or_none(version.get("_abstract")) or {}
    out: list[JsonObj] = []
    for impl in objects(version.get("_implementations")):
        variables = obj_or_none(impl.get("_variables")) or {}

        def fill(value: Json, variables: JsonObj = variables) -> Json:
            if isinstance(value, str):
                return _TEMPLATE_VARIABLE.sub(lambda m: mt.js_number(variables.get(m[1])), value)
            if isinstance(value, list):
                return [fill(v) for v in value]
            if isinstance(value, dict):
                return {k: fill(v) for k, v in value.items()}
            return value

        filled = obj_or_none(fill(_as_copy(abstract))) or {}
        out.append({**filled, **{k: v for k, v in impl.items() if k != "_variables"}})
    return out


def _as_copy(version: JsonObj) -> JsonObj:
    """Port of `DataUtil.generic._getVersions_mutExpandCopy`."""
    meta: JsonObj = {"_preserve": version.get("_preserve") or {"*": True}}
    for key in ("_mod", "_templates"):
        if key in version:
            meta[key] = version[key]
    rest = {k: v for k, v in version.items() if k not in {"_mod", "_preserve"}}
    return {**rest, "_copy": meta}


def variant_versions(mon: JsonObj) -> list[JsonObj]:
    """Port of `DataUtil.monster._getAdditionalVersionsData` (variants with a `_version`)."""
    out: list[JsonObj] = []
    for variant in objects(mon.get("variant")):
        meta = obj_or_none(variant.get("_version"))
        if meta is None:
            continue
        to_add: JsonObj = {
            "name": get_text(meta, "name") or get_text(variant, "name"),
            "source": get_text(meta, "source")
            or get_text(variant, "source")
            or get_text(mon, "source"),
            "variant": None,
        }
        if add_as := get_text(meta, "addAs"):
            items = {
                k: v for k, v in variant.items() if k not in {"_version", "type", "source", "page"}
            }
            to_add["_mod"] = {add_as: {"mode": "appendArr", "items": items}}
        elif add_headers := get_text(meta, "addHeadersAs"):
            headers: list[Json] = [
                {k: v for k, v in e.items() if k not in {"type", "source"}}
                for e in objects(variant.get("entries"))
                if truthy(e, "name") and truthy(e, "entries")
            ]
            to_add["_mod"] = {add_headers: {"mode": "appendArr", "items": headers}}
        else:
            continue
        out.append(to_add)
    return out


def versions(
    parent: JsonObj, prop: str, templates: Sequence[JsonObj]
) -> list[tuple[JsonObj, tuple[CopyIssue, ...]]]:
    """Port of `DataUtil.generic.getVersions`: every version of `parent`, resolved."""
    raw = [*objects(parent.get("_versions"))]
    if prop == KIND:
        raw.extend(variant_versions(parent))
    expanded: list[JsonObj] = []
    for version in raw:
        if truthy(version, "_abstract") and list_of(version.get("_implementations")):
            expanded.extend(_expand_template(version))
        else:
            expanded.append(_as_copy(version))
    base = {
        k: v
        for k, v in parent.items()
        if k not in {"_versions", "hasToken", "hasFluff", "hasFluffImages"}
    }
    out: list[tuple[JsonObj, tuple[CopyIssue, ...]]] = []
    for version in expanded:
        source = get_text(version, "source")
        trimmed: JsonObj = dict(base)
        for key in ("additionalSources", "otherSources", "referenceSources"):
            kept: list[Json] = [
                s for s in objects(base.get(key)) if get_text(s, "source") != source
            ]
            if kept:
                trimmed[key] = kept
            else:
                trimmed.pop(key, None)
        resolved, issues = apply_copy(trimmed, version, prop, templates)
        if resolved is not None:
            out.append((resolved, issues))
    return out


def legendary_groups(files: RawFiles) -> GroupIndex:
    """Legendary groups by (name, source), copies and versions resolved."""
    group_templates = records(files, "legendaryGroupTemplate", [TEMPLATE_PATH])
    result = resolve_copies(
        records(files, "legendaryGroup", [LEGENDARY_PATH]),
        "legendaryGroup",
        templates=group_templates,
    )
    result.raise_on_fatal()
    resolved_templates = resolve_copies(group_templates, "legendaryGroupTemplate").records
    index: dict[tuple[str, str], Group] = {}
    for group in result.records:
        index.setdefault(_key(group), Group(group, result.findings_for(group)))
        for version, issues in versions(group, "legendaryGroup", resolved_templates):
            index.setdefault(_key(version), Group(version, tuple(i.finding() for i in issues)))
    return index


# --- entry ----------------------------------------------------------------------------------


@dataclass(frozen=True, slots=True)
class MonsterContext:
    """Everything a monster entry needs besides its record."""

    ctx: BuildContext
    groups: GroupIndex
    fluff: FluffIndex


def build_monster(mon: JsonObj, mctx: MonsterContext) -> Entry:
    """Build one monster entry from a resolved record."""
    source = get_text(mon, "source")
    edition = entity_edition(mon, source, mctx.ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    parse = normalizer.inline.parse
    group_ref = obj_or_none(mon.get("legendaryGroup"))
    group: JsonObj | None = None
    if group_ref is not None:
        found = mctx.groups.get(_key(group_ref))
        if found is None:
            detail = f"@legroup {get_text(group_ref, 'name')}|{get_text(group_ref, 'source')}"
            normalizer.note("unresolved_link", detail)
        else:
            group = found.record
            normalizer.inline.findings.extend(found.findings)
    header = Header(
        subtitle=parse(mt.type_alignment(mon)),
        fields=tuple(Field(k, parse(v)) for k, v in header_fields(mon, edition)),
        abilities=abilities(mon, parse),
    )
    blocks = (
        *stat_sections(mon, edition, normalizer),
        *group_sections(mon, group, normalizer),
        *footer_blocks(mon, edition, normalizer),
    )
    parts = EntryParts(header=header, blocks=blocks, facets=facets(mon, group))
    return make_entry(
        KIND, mon, edition=edition, parts=parts, normalizer=normalizer, fluff=mctx.fluff
    )


def duplicate_target(raw: JsonObj) -> Ref | None:
    """§2.6 rule 3: the `_copy` target of an `isReprinted` verbatim duplicate."""
    meta = obj_or_none(raw.get("_copy"))
    if meta is None or not truthy(raw, "isReprinted") or "reprintedAs" in raw:
        return None
    return make_ref(KIND, get_text(meta, "name"), get_text(meta, "source"))


def load(reader: Reader) -> RawFiles:
    """Read every bestiary file, the bestiary fluff, legendary groups and templates."""
    return {
        **read_indexed(reader, "bestiary", "index.json"),
        **read_indexed(reader, "bestiary", "fluff-index.json"),
        **read_files(reader, [LEGENDARY_PATH, TEMPLATE_PATH]),
    }


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every monster entry and every version of it."""
    raw = records(files, KIND, files_under(files, "data/bestiary/bestiary-"))
    templates = records(files, "monsterTemplate", [TEMPLATE_PATH])
    result = resolve_copies(raw, KIND, templates=templates)
    result.raise_on_fatal()
    resolved_templates = resolve_copies(templates, "monsterTemplate").records
    fluff_result = resolve_copies(
        records(files, "monsterFluff", files_under(files, "data/bestiary/fluff-bestiary-")),
        "monsterFluff",
    )
    fluff_result.raise_on_fatal()
    mctx = MonsterContext(ctx, legendary_groups(files), FluffIndex.of(fluff_result.records))
    entries: list[Entry] = []
    for original, mon in zip(raw, result.records, strict=True):
        entry = build_monster(mon, mctx)
        reprints = entry.reprinted_as
        if (target := duplicate_target(original)) is not None:
            reprints = (*reprints, target)
        findings = (*entry.findings, *result.findings_for(mon))
        entries.append(replace(entry, findings=findings, reprinted_as=reprints))
        for version, issues in versions(mon, KIND, resolved_templates):
            child = build_monster(version, mctx)
            entries.append(
                replace(
                    child,
                    parent_id=entry.id,
                    flags=child.flags | FLAG_GENERATED,
                    findings=(*child.findings, *(i.finding() for i in issues)),
                )
            )
    return entries


CATEGORY = Category(name="monsters", kinds=(KIND,), load=load, build=build)
