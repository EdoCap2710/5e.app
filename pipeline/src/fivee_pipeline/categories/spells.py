"""Spells (kind `spell`): header ported from `js/parser.js`, facets per data-format §6.2."""

lazy from collections.abc import Sequence

from fivee_pipeline.body import Field, Header, Inl
from fivee_pipeline.category import (
    BuildContext,
    Category,
    RawFiles,
    Reader,
    read_files,
    read_indexed,
)
from fivee_pipeline.inline import ordinal_suffix
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    as_obj,
    get_int,
    get_number,
    get_text,
    obj_or_none,
    objects,
    strings,
    truthy,
)
from fivee_pipeline.kinds import make_ref
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Edition, Entry, FacetValue, Ref

KIND = "spell"
LOOKUP_PATH = "data/generated/gendata-spell-source-lookup.json"
BODY_DEPTH = 2
"""Upstream renders spell entries inside a depth-1 wrapper, so named entries are run-in."""

SCHOOLS = {
    "A": "Abjuration",
    "C": "Conjuration",
    "D": "Divination",
    "E": "Enchantment",
    "V": "Evocation",
    "I": "Illusion",
    "N": "Necromancy",
    "T": "Transmutation",
    "P": "Psionic",
}
_TIME_SHORTHAND = frozenset({"action", "bonus", "reaction", "ritual"})
_RANGE_TYPE_FULL = {
    "special": "Special",
    "self": "Self",
    "sight": "Sight",
    "unlimited": "Unlimited",
    "plane": "Unlimited on the same plane",
    "touch": "Touch",
}
_AREA_TYPES = frozenset(
    {"line", "cube", "cone", "emanation", "radius", "sphere", "hemisphere", "cylinder"}
)
_SINGULAR_UNITS = {"inches": "inch", "feet": "foot", "yards": "yard", "miles": "mile"}
_FEET_PER_UNIT = {"feet": 1.0, "miles": 5280.0, "yards": 3.0, "inches": 1 / 12}
_END_TYPES = {"dispel": "dispelled", "trigger": "triggered", "discharge": "discharged"}
_ATTACK_TYPES = {"M": "melee", "R": "ranged"}


def join_conjunct(parts: Sequence[str], joiner: str, last_joiner: str) -> str:
    """Port of upstream `Array.prototype.joinConjunct` (Oxford comma)."""
    if len(parts) <= 2:  # noqa: PLR2004 - "a or b"
        return last_joiner.join(parts)
    return joiner.join(parts[:-1]) + joiner.strip() + last_joiner + parts[-1]


def _upper_first(value: str) -> str:
    return value[:1].upper() + value[1:]


def _singular(unit: str) -> str:
    return _SINGULAR_UNITS.get(unit, unit.removesuffix("s"))


# --- header text (markup strings, parsed afterwards) ----------------------------------------


def level_school(record: JsonObj, style: Edition) -> str:
    """Port of `Parser.spLevelSchoolMetaToFull`."""
    level = get_int(record, "level") or 0
    school = SCHOOLS.get(get_text(record, "school"), get_text(record, "school"))
    classic = style == "2014"
    if classic:
        pt_level = "cantrip" if level == 0 else f"{ordinal_suffix(level)}-level"
    else:
        pt_level = "Cantrip" if level == 0 else f"Level {level}"
    if level == 0:
        level_school_text = f"{school} {pt_level}"
    else:
        level_school_text = f"{pt_level} {school.lower() if classic else school}"
    meta = obj_or_none(record.get("meta")) or {}
    meta_tags = sorted(k for k in meta if truthy(meta, k) and (classic or k != "ritual"))
    subschools = [SCHOOLS.get(s, s) for s in strings(record.get("subschools"))]
    extra = "; ".join(p for p in (", ".join(subschools), ", ".join(meta_tags)) if p)
    if not extra:
        return level_school_text
    return f"{level_school_text} ({extra.lower() if classic else extra})"


def time_to_full(time: JsonObj, style: Edition) -> str:
    """Port of `Parser.getTimeToFull` for one `{number, unit}` time."""
    number = get_int(time, "number") or 0
    unit = get_text(time, "unit")
    if not number:
        pt_number = ""
    elif style == "2014" or not (number == 1 and unit in _TIME_SHORTHAND):
        pt_number = f"{number} "
    else:
        pt_number = ""
    pt_unit = "bonus action" if unit == "bonus" else unit
    if style != "2014" and not pt_number:
        pt_unit = _upper_first(pt_unit)
    return f"{pt_number}{pt_unit}{'s' if number > 1 else ''}"


def casting_time(record: JsonObj, style: Edition) -> str:
    """Port of `Parser.spTimeListToFull`."""
    times = list(objects(record.get("time")))
    meta = obj_or_none(record.get("meta")) or {}
    if style != "2014" and truthy(meta, "ritual"):
        times.append({"number": 1, "unit": "ritual"})
    parts: list[str] = []
    for time in times:
        out = time_to_full(time, style)
        if condition := get_text(time, "condition"):
            out += f", {condition}"
        if note := get_text(time, "note"):
            out += f" ({note})"
        parts.append(out)
    return join_conjunct(parts, ", ", " or ")


def spell_range(record: JsonObj, style: Edition, *, display_self_area: bool) -> str:
    """Port of `Parser.spRangeToFull`."""
    rng = obj_or_none(record.get("range")) or {}
    range_type = get_text(rng, "type")
    dist = obj_or_none(rng.get("distance")) or {}
    dist_type = get_text(dist, "type")
    amount = get_number(dist, "amount")
    amount_text = "" if amount is None else f"{amount:g}"
    if range_type == "special":
        return "Special"
    if range_type == "point":
        if dist_type in _RANGE_TYPE_FULL:
            return _RANGE_TYPE_FULL[dist_type]
        return f"{amount_text} {_singular(dist_type) if amount == 1 else dist_type}"
    if range_type in _AREA_TYPES:
        if style != "2014" and not display_self_area:
            return "Self"
        match range_type:
            case "sphere":
                area = " radius"
            case "hemisphere":
                area = "-radius hemisphere"
            case "cylinder":
                area = "-radius"
            case _:
                area = f" {range_type}"
        cylinder = ""
        if range_type == "cylinder":
            second, second_type = (
                get_number(dist, "amountSecondary"),
                get_text(dist, "typeSecondary"),
            )
            if second is not None and second_type:
                cylinder = f", {second:g}-{_singular(second_type)}-high"
            cylinder += " cylinder"
        return f"Self ({amount_text}-{_singular(dist_type)}{area}{cylinder})"
    return _upper_first(range_type)


def components(record: JsonObj) -> str:
    """Port of `Parser.spComponentsToFull`."""
    comp = obj_or_none(record.get("components"))
    if comp is None:
        return "None"
    out: list[str] = []
    if truthy(comp, "v"):
        out.append("V")
    if truthy(comp, "s"):
        out.append("S")
    material = comp.get("m")
    if material is not None and material is not False:
        if material is True:
            out.append("M")
        else:
            material_obj = obj_or_none(material)
            material_text = None if material_obj is None else material_obj.get("text")
            out.append(f"M ({material_text if isinstance(material_text, str) else material})")
    if truthy(comp, "r"):
        out.append(f"R ({get_int(record, 'level') or 0} gp)")
    return ", ".join(out) or "None"


def duration(record: JsonObj, style: Edition) -> str:
    """Port of `Renderer.generic.getRenderableDurationEntriesMeta`."""
    durations = objects(record.get("duration"))
    status = "{@status Concentration" + ("" if style == "2014" else "|XPHB") + "}"
    has_sub_or = False
    parts: list[str] = []
    for item in durations:
        condition = get_text(item, "condition")
        pt_condition = f" ({condition})" if condition else ""
        concentration = truthy(item, "concentration")
        match get_text(item, "type"):
            case "special":
                parts.append(status if concentration else f"Special{pt_condition}")
            case "instant":
                parts.append(f"Instantaneous{pt_condition}")
            case "timed":
                inner = obj_or_none(item.get("duration")) or {}
                amount = get_number(inner, "amount") or 0
                unit = get_text(inner, "type")
                up_to = truthy(inner, "upTo")
                prefix = f"{status}, " if concentration else ""
                prefix += "u" if concentration else ("U" if up_to else "")
                prefix += "p to " if concentration or up_to else ""
                parts.append(
                    f"{prefix}{amount:g} {unit if amount == 1 else unit + 's'}{pt_condition}"
                )
            case "permanent":
                ends = [_END_TYPES.get(e, e) for e in strings(item.get("ends"))]
                if not ends:
                    parts.append(f"Permanent{pt_condition}")
                else:
                    has_sub_or = has_sub_or or len(ends) > 1
                    parts.append(f"Until {join_conjunct(ends, ', ', ' or ')}{pt_condition}")
            case _:
                continue
    out = join_conjunct(parts, "; " if has_sub_or else ", ", " or ")
    return out + (" (see below)" if len(durations) > 1 else "")


# --- class lookup ---------------------------------------------------------------------------


def lookup_entry(lookup: Json, name: str, source: str) -> JsonObj:
    """The spell's record in `gendata-spell-source-lookup.json` (empty if absent)."""
    by_source = obj_or_none(lookup) or {}
    by_name = obj_or_none(by_source.get(source.lower())) or {}
    return obj_or_none(by_name.get(name.lower())) or {}


def _class_pairs(value: Json) -> list[tuple[str, str]]:
    """(class name, class source) pairs of a lookup `class`/`classVariant` object."""
    pairs: list[tuple[str, str]] = []
    for class_source, by_name in (obj_or_none(value) or {}).items():
        pairs.extend((class_name, class_source) for class_name in obj_or_none(by_name) or {})
    return pairs


def _subclass_refs(value: Json) -> tuple[Ref, ...]:
    refs: list[Ref] = []
    for class_source, by_class in (obj_or_none(value) or {}).items():
        for class_name, by_sub_source in (obj_or_none(by_class) or {}).items():
            for sub_source, by_short in (obj_or_none(by_sub_source) or {}).items():
                refs.extend(
                    make_ref("subclass", short, class_name, class_source, sub_source)
                    for short in obj_or_none(by_short) or {}
                )
    return tuple(refs)


def _pick_per_name(
    pairs: list[tuple[str, str]], edition: Edition, ctx: BuildContext
) -> list[tuple[str, str]]:
    """One (name, source) per class name, preferring a class source of the spell's edition."""
    chosen: dict[str, tuple[str, str]] = {}
    for name, source in pairs:
        key = name.lower()
        current = chosen.get(key)
        if current is None or (
            ctx.sources.edition(current[1]) != edition and ctx.sources.edition(source) == edition
        ):
            chosen[key] = (name, source)
    return list(chosen.values())


def classes_markup(lookup: JsonObj, edition: Edition, ctx: BuildContext) -> str:
    """`{@class …}` links for the class lists, then the optional/expanded lists."""
    main = _pick_per_name(_class_pairs(lookup.get("class")), edition, ctx)
    main_names = {name.lower() for name, _ in main}
    optional = [
        pair
        for pair in _pick_per_name(_class_pairs(lookup.get("classVariant")), edition, ctx)
        if pair[0].lower() not in main_names
    ]
    out = ", ".join(f"{{@class {name}|{source}}}" for name, source in main)
    if optional:
        links = ", ".join(f"{{@class {name}|{source}}}" for name, source in optional)
        out = f"{out}; optional: {links}" if out else f"Optional: {links}"
    return out


# --- facets ---------------------------------------------------------------------------------


def _distinct(values: Sequence[str]) -> tuple[str, ...]:
    return tuple(dict.fromkeys(values))


def facets(record: JsonObj, lookup: JsonObj) -> dict[str, FacetValue]:
    """Spell facets (§6.2)."""
    out: dict[str, FacetValue] = {}
    out["level"] = get_int(record, "level") or 0
    school = get_text(record, "school")
    if school:
        out["school"] = SCHOOLS.get(school, school).lower()
    meta = obj_or_none(record.get("meta")) or {}
    out["ritual"] = truthy(meta, "ritual")
    durations = objects(record.get("duration"))
    out["concentration"] = any(truthy(d, "concentration") for d in durations)
    out["castingTime"] = _distinct(
        [u for t in objects(record.get("time")) if (u := get_text(t, "unit"))]
    )
    out |= _range_facets(obj_or_none(record.get("range")) or {})
    comp = obj_or_none(record.get("components")) or {}
    out["components"] = tuple(k for k in ("v", "s", "m", "r") if comp.get(k) not in (None, False))
    material = obj_or_none(comp.get("m"))
    out["materialCost"] = material is not None and "cost" in material
    out["materialConsumed"] = material is not None and truthy(material, "consume")
    out["duration"] = _distinct([t for d in durations if (t := get_text(d, "type"))])
    out["classes"] = _distinct([n.lower() for n, _ in _class_pairs(lookup.get("class"))])
    out["classesOptional"] = _distinct(
        [n.lower() for n, _ in _class_pairs(lookup.get("classVariant"))]
    )
    out["damage"] = _distinct(strings(record.get("damageInflict")))
    out["saves"] = _distinct(strings(record.get("savingThrow")))
    out["conditions"] = _distinct(strings(record.get("conditionInflict")))
    out["attack"] = _distinct(
        [_ATTACK_TYPES[a] for a in strings(record.get("spellAttack")) if a in _ATTACK_TYPES]
    )
    return {k: v for k, v in out.items() if v != ()}


def _range_facets(rng: JsonObj) -> dict[str, FacetValue]:
    range_type = get_text(rng, "type")
    dist = obj_or_none(rng.get("distance")) or {}
    dist_type = get_text(dist, "type")
    if range_type == "special":
        return {"rangeType": "special"}
    if range_type in _AREA_TYPES:
        return {"rangeType": "self", "area": (range_type,)}
    if dist_type in _FEET_PER_UNIT:
        amount = get_number(dist, "amount")
        out: dict[str, FacetValue] = {"rangeType": "miles" if dist_type == "miles" else "feet"}
        if amount is not None:
            feet = amount * _FEET_PER_UNIT[dist_type]
            out["rangeFeet"] = int(feet) if float(feet).is_integer() else feet
        return out
    return {"rangeType": dist_type} if dist_type else {}


# --- entry ----------------------------------------------------------------------------------


def build_spell(record: JsonObj, ctx: BuildContext, lookup: Json, fluff: FluffIndex) -> Entry:
    """Build one spell entry."""
    name = get_text(record, "name")
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    parse = normalizer.inline.parse
    spell_lookup = lookup_entry(lookup, name, source)
    fields = [
        Field("time", parse(casting_time(record, edition))),
        Field("range", parse(spell_range(record, edition, display_self_area=edition == "2014"))),
        Field("components", parse(components(record))),
        Field("duration", parse(duration(record, edition))),
    ]
    classes: Inl = parse(classes_markup(spell_lookup, edition, ctx))
    if classes:
        fields.append(Field("classes", classes))
    header = Header(parse(level_school(record, edition)), tuple(fields))
    blocks = (
        *normalizer.blocks(record.get("entries"), BODY_DEPTH),
        *normalizer.blocks(record.get("entriesHigherLevel"), BODY_DEPTH),
    )
    subclass_refs = _subclass_refs(spell_lookup.get("subclass"))
    parts = EntryParts(
        header=header,
        blocks=blocks,
        facets=facets(record, spell_lookup),
        facet_refs={"subclasses": subclass_refs} if subclass_refs else {},
    )
    return make_entry(
        KIND, record, edition=edition, parts=parts, normalizer=normalizer, fluff=fluff
    )


def load(reader: Reader) -> RawFiles:
    """Read the spell files, the spell fluff and the class lookup."""
    return {
        **read_indexed(reader, "spells", "index.json"),
        **read_indexed(reader, "spells", "fluff-index.json"),
        **read_files(reader, [LOOKUP_PATH]),
    }


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every spell entry."""
    lookup = files.get(LOOKUP_PATH)
    as_obj(lookup, LOOKUP_PATH)
    fluff = FluffIndex.of(records(files, "spellFluff"))
    return [build_spell(r, ctx, lookup, fluff) for r in records(files, "spell")]


CATEGORY = Category(name="spells", kinds=(KIND,), load=load, build=build)
