"""Item wording: type line, header fields and the entries upstream merges into item pages.

Ports `Renderer.item.getRenderableTypeEntriesMeta`, `getTransformedTypeEntriesMeta`,
`getAttunementHtmlMeta`, `getRenderedDamageAndProperties`, `getRenderedMastery`,
`enhanceItem` (`js/render.js`) and `Parser.itemWeightToFull` / `itemValueToFullMultiCurrency`
(`js/parser.js`). Values are markup strings, parsed into spans by the caller.
"""

import copy
import re
from dataclasses import dataclass
lazy from collections.abc import Callable, Mapping, Sequence

from fivee_pipeline.categories.item_variants import (
    DMG_TYPES,
    js_string,
    js_truthy,
    number_to_vulgar,
    title_case,
    uid_of,
    upper_first,
)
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

DEFAULT_SOURCE = "phb"
_TEMPLATE = re.compile(r"\{\{([^}]+)\}\}")
_HIDDEN_RARITY = frozenset({"none", "unknown", "unknown (magic)", "varies"})
_TOOL_TYPES = frozenset({"T", "AT", "INS", "GS"})
_ARMOR_TYPES = frozenset({"LA", "MA", "HA"})


def unpack_uid(uid: str) -> tuple[str, str]:
    """`abbreviation|source` → lowercase (abbreviation, source), source defaulting to PHB."""
    abbreviation, _, rest = uid.partition("|")
    source = rest.split("|")[0].strip()
    return abbreviation.strip().lower(), (source or DEFAULT_SOURCE).lower()


def type_abbreviation(uid: str) -> str:
    """The abbreviation of an item type uid, keeping its case (`M|XPHB` → `M`)."""
    return uid.partition("|")[0].strip()


def _first_entry_name(record: JsonObj) -> str:
    for key in ("entries", "entriesTemplate"):
        first = objects(record.get(key))
        if first:
            return get_text(first[0], "name")
    return ""


def property_name(record: JsonObj) -> str:
    """Port of `Renderer.item.getPropertyName`."""
    return get_text(record, "name") or _first_entry_name(record) or "Unknown"


@dataclass(frozen=True, slots=True)
class ItemRefs:
    """Item types, properties, masteries and item entries, keyed like upstream's maps."""

    types: Mapping[tuple[str, str], JsonObj]
    properties: Mapping[tuple[str, str], JsonObj]
    masteries: Mapping[tuple[str, str], JsonObj]
    item_entries: Mapping[tuple[str, str], JsonObj]
    additional_type_entries: Mapping[tuple[str, str], Json]

    @staticmethod
    def of(base: JsonObj) -> ItemRefs:
        """Index the records of `items-base.json` (ports `_addType`, `_addProperty`, …)."""
        types: dict[tuple[str, str], JsonObj] = {}
        for record in objects(base.get("itemType")):
            _add_type(types, record)
        properties: dict[tuple[str, str], JsonObj] = {}
        for record in objects(base.get("itemProperty")):
            key = (get_text(record, "abbreviation").lower() or "unk", _source_key(record))
            if key in properties:
                continue
            named = {**copy.deepcopy(record), "name": property_name(record)}
            properties[key] = named
            fallback = (key[0], DEFAULT_SOURCE)
            properties.setdefault(fallback, named)
        masteries: dict[tuple[str, str], JsonObj] = {}
        for record in objects(base.get("itemMastery")):
            masteries.setdefault((get_text(record, "name").lower(), _source_key(record)), record)
        item_entries: dict[tuple[str, str], JsonObj] = {}
        for record in objects(base.get("itemEntry")):
            item_entries.setdefault((get_text(record, "name").lower(), _source_key(record)), record)
        additional: dict[tuple[str, str], Json] = {}
        for record in objects(base.get("itemTypeAdditionalEntries")):
            additional.setdefault(unpack_uid(get_text(record, "appliesTo")), record.get("entries"))
        return ItemRefs(types, properties, masteries, item_entries, additional)

    def type(self, uid: str) -> JsonObj | None:
        """Port of `Renderer.item.getType`."""
        abbreviation, source = unpack_uid(uid)
        found = self.types.get((abbreviation, source))
        return found if found is not None else self.types.get((abbreviation, DEFAULT_SOURCE))

    def property(self, uid: str) -> JsonObj | None:
        """Port of `Renderer.item.getProperty`."""
        abbreviation, source = unpack_uid(uid)
        found = self.properties.get((abbreviation, source))
        if found is not None:
            return found
        return self.properties.get((abbreviation, DEFAULT_SOURCE))

    def mastery(self, uid: str) -> JsonObj | None:
        """Port of `Renderer.item._getMastery` (default source XPHB)."""
        name, _, rest = uid.partition("|")
        source = rest.split("|")[0].strip() or "xphb"
        return self.masteries.get((name.strip().lower(), source.lower()))

    def item_entry(self, uid: str) -> JsonObj | None:
        """An `itemEntry` record by `Name|SOURCE` (default source DMG)."""
        name, _, rest = uid.partition("|")
        source = rest.split("|")[0].strip() or "dmg"
        return self.item_entries.get((name.strip().lower(), source.lower()))

    def type_name(self, uid: str) -> str:
        """Port of `Renderer.item.getItemTypeName` (lowercase name, else the uid)."""
        found = self.type(uid)
        name = get_text(found, "name") if found is not None else ""
        return name.lower() or uid


def _has_entries(record: JsonObj) -> bool:
    return truthy(record, "entries") or truthy(record, "entriesTemplate")


def _source_key(record: JsonObj) -> str:
    return (get_text(record, "source") or DEFAULT_SOURCE).lower()


def _add_type(types: dict[tuple[str, str], JsonObj], record: JsonObj) -> None:
    key = (get_text(record, "abbreviation").lower() or "unk", _source_key(record))
    existing = types.get(key)
    if existing is not None and _has_entries(existing):
        return
    merged = {**copy.deepcopy(record), **(existing or {})}
    merged["name"] = get_text(merged, "name") or _first_entry_name(merged) or "Unknown"
    types[key] = merged
    if key[1] != DEFAULT_SOURCE:
        types.setdefault((key[0], DEFAULT_SOURCE), merged)


# --- templates ------------------------------------------------------------------------------


def _get_path(obj: JsonObj, path: Sequence[str]) -> Json:
    current: Json = obj
    for part in path:
        current_obj = obj_or_none(current)
        if current_obj is None:
            return None
        current = current_obj.get(part)
    return current


def full_imm_res(values: Json, *, title: bool) -> str:
    """Port of `Parser.getFullImmRes` for the plain damage-type lists items use."""
    parts: list[str] = []
    for value in list_of(values):
        if isinstance(value, str):
            parts.append(title_case(value) if title else value)
        elif (obj := obj_or_none(value)) is not None and (special := get_text(obj, "special")):
            parts.append(special)
    if len(parts) == len(DMG_TYPES) and set(parts) == set(DMG_TYPES.values()):
        return "All Damage" if title else "all damage"
    return ", ".join(parts)


def apply_template(
    item: JsonObj,
    template: str,
    *,
    classic: bool,
    custom: Mapping[str, Callable[[], str]] | None = None,
) -> str:
    """Port of `Renderer.utils.applyTemplate` (`{{item.path}}`, `{{getFullImmRes item.x}}`)."""

    def replace(match: re.Match[str]) -> str:
        expression = match[1]
        if custom is not None and expression in custom:
            return custom[expression]()
        args = expression.split()
        if len(args) == 2 and args[0] == "getFullImmRes":  # noqa: PLR2004 - function + argument
            return full_imm_res(_template_value(item, args[1]), title=not classic)
        if len(args) != 1:
            msg = f"unhandled item template {match[0]!r}"
            raise ValueError(msg)
        value = _template_value(item, args[0])
        if value is None:
            msg = f"item template {match[0]!r} has no value on {get_text(item, 'name')!r}"
            raise ValueError(msg)
        return js_string(value)

    return _TEMPLATE.sub(replace, template)


def _template_value(item: JsonObj, path: str) -> Json:
    root, *rest = path.split(".")
    if root != "item" or not rest:
        msg = f"unknown item template root in {path!r}"
        raise ValueError(msg)
    return _get_path(item, rest)


def map_strings(value: Json, fn: Callable[[str], str]) -> Json:
    """Apply `fn` to every string of an entries tree (returns a new tree)."""
    if isinstance(value, str):
        return fn(value)
    if isinstance(value, list):
        return [map_strings(v, fn) for v in value]
    if isinstance(value, dict):
        return {k: map_strings(v, fn) for k, v in value.items()}
    return value


def templated_entries(item: JsonObj, record: JsonObj, *, classic: bool) -> list[Json]:
    """Port of `_enhanceItem_getItemPropertyTypeEntries`."""
    template = record.get("entriesTemplate")
    if template is None:
        return copy.deepcopy(list(list_of(record.get("entries"))))
    applied = map_strings(template, lambda s: apply_template(item, s, classic=classic))
    return list(list_of(applied))


def expand_item_entries(entries: Json, item: JsonObj, refs: ItemRefs, *, classic: bool) -> Json:
    """Replace `{#itemEntry Name|SRC}` strings by the templated `itemEntry` (data-format §2.5)."""
    if isinstance(entries, list):
        out: list[Json] = []
        for entry in entries:
            if isinstance(entry, str) and entry.startswith("{#itemEntry ") and entry.endswith("}"):
                uid = entry[len("{#itemEntry ") : -1]
                record = refs.item_entry(uid)
                if record is None:
                    msg = f"item entry {uid!r} not found (in {get_text(item, 'name')!r})"
                    raise ValueError(msg)
                out.extend(templated_entries(item, record, classic=classic))
            else:
                out.append(expand_item_entries(entry, item, refs, classic=classic))
        return out
    if isinstance(entries, dict):
        return {k: expand_item_entries(v, item, refs, classic=classic) for k, v in entries.items()}
    return entries


# --- type, rarity and attunement ------------------------------------------------------------


def _type_part(
    item: JsonObj, uid: str, refs: ItemRefs, text_types: Sequence[str], *, showing_base: bool
) -> tuple[bool, str, str]:
    """Port of `_getHtmlAndTextTypes_type`: (is sub-type, shown part, full type name)."""
    full = refs.type_name(uid)
    is_sub = (any("weapon" in t for t in text_types) and "weapon" in full) or (
        any("armor" in t for t in text_types) and "armor" in full
    )
    base_item = get_text(item, "baseItem")
    if not showing_base and base_item:
        return is_sub, f"{full} ({{@item {base_item}}})", full
    if type_abbreviation(uid) == "S":
        return is_sub, "armor ({@item shield|phb})", full
    return is_sub, full, full


@dataclass(frozen=True, slots=True)
class TypeMeta:
    """Upstream `_entryType`, `_entrySubType` and `_textTypes` of an item."""

    entry_type: str
    entry_sub_type: str
    text_types: tuple[str, ...]


def type_meta(item: JsonObj, refs: ItemRefs, *, classic: bool) -> TypeMeta:
    """Port of `Renderer.item.getRenderableTypeEntriesMeta`."""
    text_types: list[str] = []
    entry_type: list[str] = []
    entry_sub_type: list[str] = []
    type_uid, type_alt = get_text(item, "type"), get_text(item, "typeAlt")
    showing_base = False
    if truthy(item, "wondrous"):
        entry_type.append(f"wondrous item{' (tattoo)' if truthy(item, 'tattoo') else ''}")
        text_types.append("wondrous item")
    if truthy(item, "tattoo"):
        text_types.append("tattoo")
    if truthy(item, "staff"):
        entry_type.append("staff")
        text_types.append("staff")
    if truthy(item, "ammo"):
        entry_type.append("ammunition")
        text_types.append("ammunition")
    if age := get_text(item, "age"):
        entry_sub_type.append(age)
        text_types.append(age)
    if category := get_text(item, "weaponCategory"):
        base_item = get_text(item, "baseItem")
        shown = base_item if classic else title_case(base_item)
        entry_type.append(f"weapon{f' ({{@item {shown}}})' if base_item else ''}")
        entry_sub_type.append(f"{category} weapon")
        text_types.append(f"{category} weapon")
        showing_base = True
    melee = {type_abbreviation(type_uid), type_abbreviation(type_alt)}
    if truthy(item, "staff") and "M" not in melee:
        entry_sub_type.append("melee weapon")
        text_types.append("melee weapon")
    for uid in (type_uid, type_alt):
        if uid:
            is_sub, part, full = _type_part(item, uid, refs, text_types, showing_base=showing_base)
            (entry_sub_type if is_sub else entry_type).append(part)
            text_types.append(full)
    if truthy(item, "firearm"):
        entry_sub_type.append("firearm")
        text_types.append("firearm")
    if truthy(item, "poison"):
        poison_types = strings(item.get("poisonTypes"))
        detail = f" ({_join_conjunct(poison_types, ', ', ' or ')})" if poison_types else ""
        entry_type.append(f"poison{detail}")
        text_types.append("poison")
    return TypeMeta(", ".join(entry_type), ", ".join(entry_sub_type), tuple(text_types))


def _join_conjunct(parts: Sequence[str], joiner: str, last_joiner: str) -> str:
    if len(parts) <= 2:  # noqa: PLR2004 - "a or b"
        return last_joiner.join(parts)
    return joiner.join(parts[:-1]) + joiner.strip() + last_joiner + parts[-1]


def attunement(item: JsonObj, *, classic: bool) -> str:
    """Port of `Renderer.item.getAttunementHtmlMeta` (the text part)."""
    value = item.get("reqAttune")
    if value is None or value is False:
        return ""
    if value is True:
        return "(requires attunement)" if classic else "(Requires Attunement)"
    if value == "optional":
        return "(attunement optional)" if classic else "(Attunement Optional)"
    text = js_string(value)
    return (
        f"(requires attunement {text})" if classic else f"(Requires Attunement {title_case(text)})"
    )


def _transform(value: str, *, classic: bool) -> str:
    return upper_first(value) if classic else title_case(value)


def type_rarity_line(item: JsonObj, meta: TypeMeta, *, classic: bool) -> str:
    """Port of `getTransformedTypeEntriesMeta().entryTypeRarity` (the italic header line)."""
    rarity = get_text(item, "rarity")
    parts = [
        "" if meta.entry_type == "other" else _transform(meta.entry_type, classic=classic),
        _transform(rarity, classic=classic) if rarity and rarity not in _HIDDEN_RARITY else "",
    ]
    type_rarity = ", ".join(p for p in parts if p)
    pt_attunement = attunement(item, classic=classic)
    return " ".join(p for p in (type_rarity, pt_attunement) if p)


def sub_type_line(meta: TypeMeta, *, classic: bool) -> str:
    """The muted second header line (`Martial Weapon, Melee Weapon`)."""
    return _transform(meta.entry_sub_type, classic=classic)


def tier_line(item: JsonObj, *, classic: bool) -> str:
    """`Major tier` / `Minor Tier`."""
    tier = get_text(item, "tier")
    return _transform(f"{tier} tier", classic=classic) if tier else ""


# --- damage, armor, properties, mastery -----------------------------------------------------


def _item_type_abv(item: JsonObj) -> str:
    uid = get_text(item, "bardingType") or get_text(item, "type")
    return type_abbreviation(uid) if uid else ""


def ac_text(item: JsonObj) -> str:
    """The `AC …` part of `getRenderedDamageAndProperties`, without the `AC ` label."""
    abv = _item_type_abv(item)
    parts: list[str] = []
    ac = item.get("ac")
    if ac is not None:
        has_dex_max = "dexterityMax" in item
        dex_max = item.get("dexterityMax")
        if abv == "MA" and not has_dex_max:
            dex_max = 2
        add_dex = has_dex_max or abv not in {"HA", "S"}
        prefix = "+" if abv == "S" else ""
        suffix = (
            f" + Dex{f' (max {js_string(dex_max)})' if js_truthy(dex_max) else ''}"
            if add_dex
            else ""
        )
        parts.append(f"{prefix}{js_string(ac)}{suffix}")
    if (special := item.get("acSpecial")) is not None:
        parts.append(js_string(special))
    return ", ".join(parts)


def damage_text(item: JsonObj, *, classic: bool) -> str:
    """The weapon damage part of `getRenderedDamageAndProperties`."""
    dmg1 = get_text(item, "dmg1")
    if not dmg1:
        return ""
    dmg_type = get_text(item, "dmgType")
    full = DMG_TYPES.get(dmg_type, dmg_type)
    shown = full if classic else title_case(full)
    return " ".join(p for p in (f"{{@damage {dmg1.strip()}}}", shown) if p)


def _number_text(value: float) -> str:
    """Upstream `toLocaleStringVe` (en grouping, up to 5 decimals)."""
    if float(value).is_integer():
        return f"{int(value):,}"
    return f"{value:,.5f}".rstrip("0").rstrip(".")


def mount_fields(item: JsonObj) -> list[tuple[str, str]]:
    """Mount speed and carrying capacity."""
    out: list[tuple[str, str]] = []
    if (speed := item.get("speed")) is not None:
        out.append(("speed", f"{js_string(speed)} ft."))
    if (capacity := get_number(item, "carryingCapacity")) is not None and capacity != 0:
        out.append(("carryingCapacity", f"{_number_text(capacity)} lb."))
    return out


def vehicle_text(item: JsonObj) -> str:
    """The vehicle part of `getRenderedDamageAndProperties` (lines joined by `; `)."""
    keys = ("vehSpeed", "capCargo", "capPassenger", "crew", "crewMin", "crewMax", "vehAc")
    if not any(truthy(item, k) for k in (*keys, "vehHp", "vehDmgThresh")):
        return ""
    lines: list[str] = []
    if (speed := get_number(item, "vehSpeed")) is not None:
        lines.append(f"Speed: {number_to_vulgar(speed)} mph")
    cargo, passengers = get_number(item, "capCargo"), get_number(item, "capPassenger")
    capacity: list[str] = []
    if cargo is not None and cargo != 0:
        capacity.append(f"{_fraction(cargo)} ton{'s' if cargo > 1 else ''} cargo")
    if passengers is not None and passengers != 0:
        capacity.append(f"{js_string(passengers)} passenger{'' if passengers == 1 else 's'}")
    if capacity:
        lines.append(f"Carrying Capacity: {', '.join(capacity)}")
    lower: list[str] = []
    if truthy(item, "crew"):
        lower.append(f"Crew {js_string(item.get('crew'))}")
    if truthy(item, "crewMin") and truthy(item, "crewMax"):
        lower.append(f"Crew {js_string(item.get('crewMin'))}-{js_string(item.get('crewMax'))}")
    if truthy(item, "vehAc"):
        lower.append(f"AC {js_string(item.get('vehAc'))}")
    if truthy(item, "vehHp"):
        threshold = item.get("vehDmgThresh")
        extra = f", Damage Threshold {js_string(threshold)}" if js_truthy(threshold) else ""
        lower.append(f"HP {js_string(item.get('vehHp'))}{extra}")
    if lower:
        lines.append(", ".join(lower))
    return "; ".join(lines)


def _fraction(value: float) -> str:
    """Port of `Parser.numberToFractional` for the cargo values in use."""
    if float(value).is_integer():
        return str(int(value))
    from fractions import Fraction  # noqa: PLC0415 - only needed for fractional cargo

    frac = Fraction(value).limit_denominator(1000)
    return f"{frac.numerator}/{frac.denominator}"


def bar_dimensions(item: JsonObj) -> str:
    """Trade bar size: length, width and thickness in inches."""
    dims = obj_or_none(item.get("barDimensions"))
    if dims is None:
        return ""
    parts = []
    for key, label in (("l", "long"), ("w", "wide"), ("h", "thick")):
        if (value := get_number(dims, key)) is not None and value != 0:
            parts.append(f"{number_to_vulgar(value)} in. {label}")
    return " \u00d7 ".join(parts)


def _property_link(record: JsonObj, display: str) -> str:
    abbreviation, source = get_text(record, "abbreviation"), get_text(record, "source") or "PHB"
    return f"{{@itemProperty {abbreviation}|{source}|{display}}}"


def properties_text(item: JsonObj, refs: ItemRefs, *, classic: bool) -> str:
    """Port of `_getPropertiesText`; property names link to their `itemproperty` entries."""
    used = {"dmg2": False, "range": False}
    rendered: list[str] = []

    def sort_key(prop: Json) -> str:
        found = refs.property(uid_of(prop))
        return get_text(found, "name") if found is not None else ""

    for prop in sorted(list_of(item.get("property")), key=sort_key):
        found = refs.property(uid_of(prop))
        if found is None:
            continue
        note = get_text(obj_or_none(prop) or {}, "note")
        pt_note = f" ({note})" if note else ""
        name = get_text(found, "name").replace("-", "\u2011")
        template = get_text(found, "template")
        if not template:
            rendered.append(f"{_property_link(found, name)}{pt_note}")
            continue
        if "{{item.dmg2}}" in template:
            used["dmg2"] = True
        if "{{item.range}}" in template or "{{range_with_unit}}" in template:
            used["range"] = True
        custom: dict[str, Callable[[], str]] = {
            "prop_name": lambda found=found, name=name: _property_link(found, name),
            "prop_name_lower": lambda found=found, name=name: _property_link(found, name.lower()),
            "item.dmg1": lambda: _tagged_damage(get_text(item, "dmg1")),
            "item.dmg2": lambda: _tagged_damage(get_text(item, "dmg2")),
            "item.ammoType": lambda: _ammo_link(get_text(item, "ammoType")),
            "range_with_unit": lambda: apply_template(
                item, "{{item.range}}\u00a0ft.", classic=classic
            ),
        }
        rendered.append(
            f"{apply_template(item, template, classic=classic, custom=custom)}{pt_note}"
        )
    if not used["dmg2"] and (dmg2 := get_text(item, "dmg2")):
        rendered.insert(0, f"alt. {_tagged_damage(dmg2)}")
    if not used["range"] and js_truthy(rng := item.get("range")):
        rendered.append(f"range {js_string(rng)} ft.")
    return upper_first_display(", ".join(r for r in rendered if r))


def _tagged_damage(dmg: str) -> str:
    return f"{{@damage {dmg.strip()}}}" if dmg else ""


def _ammo_link(ammo_type: str) -> str:
    return f"{{@item {title_case(ammo_type)}}}" if ammo_type else ""


_LEADING_LINK = re.compile(r"^(\{@\w+ [^|}]*\|[^|}]*\|)(.)")


def upper_first_display(value: str) -> str:
    """`uppercaseFirst` of what is displayed, also when the text starts with a link tag."""
    if value.startswith("{@"):
        return _LEADING_LINK.sub(lambda m: m[1] + m[2].upper(), value, count=1)
    return upper_first(value)


def mastery_text(item: JsonObj) -> str:
    """Port of `getRenderedMastery` without the `Mastery: ` prefix."""
    parts: list[str] = []
    for info in list_of(item.get("mastery")):
        obj = obj_or_none(info)
        if obj is None:
            parts.append(f"{{@itemMastery {js_string(info)}}}")
        else:
            parts.append(f"{{@itemMastery {get_text(obj, 'uid')}}} ({get_text(obj, 'note')})")
    return ", ".join(parts)


# --- weight and value -----------------------------------------------------------------------


def weight_text(item: JsonObj) -> str:
    """Port of `Parser.itemWeightToFull`."""
    weight = get_number(item, "weight")
    note = get_text(item, "weightNote")
    pt_note = f" {note}" if note else ""
    if weight is not None and weight != 0:
        if float(weight).is_integer():
            return f"{js_string(weight)} lb.{pt_note}"
        whole = int(weight // 1)
        glyph = number_to_vulgar(round(weight - whole, 6))
        if glyph and not glyph[-1].isdigit():
            return f"{whole or ''}{glyph} lb.{pt_note}"
        shown = weight * 16 if weight < 1 else weight
        return f"{_number_text(shown)} {'oz' if weight < 1 else 'lb'}.{pt_note}"
    if js_truthy(mult := item.get("weightMult")):
        return f"base weight \u00d7{js_string(mult)}"
    return ""


_COINS = (("gp", 100), ("sp", 10), ("cp", 1))


def value_text(item: JsonObj, *, classic: bool) -> str:
    """Port of `Parser.itemValueToFullMultiCurrency` (default cp/sp/gp table)."""
    value = get_number(item, "value")
    if value is not None and value != 0:
        remaining = value
        parts: list[str] = []
        for coin, cp in _COINS:
            amount = remaining // cp if coin != "cp" else remaining
            remaining = remaining - amount * cp if coin != "cp" else 0
            if amount:
                parts.append(f"{_number_text(amount)} {coin if classic else coin.upper()}")
        return ", ".join(parts)
    if value == 0 and "value" in item:
        return "0 gp" if classic else "0 GP"
    if js_truthy(mult := item.get("valueMult")):
        return f"base value \u00d7{js_string(mult)}"
    return ""


# --- entries merged into the page (`enhanceItem`) -------------------------------------------

_SCF_TEXT: dict[tuple[str, bool], str] = {
    ("arcane", True): "An arcane focus is a special item\u2014an orb, a crystal, a rod, a "
    "specially constructed staff, a wand-like length of wood, or some similar item\u2014designed "
    "to channel the power of arcane spells. A {@class sorcerer}, {@class warlock}, or "
    "{@class wizard} can use such an item as a spellcasting focus.",
    ("arcane", False): "An arcane focus is a special item designed to channel the power of "
    "arcane spells. A {@class sorcerer}, {@class warlock}, or {@class wizard} can use such an "
    "item as a spellcasting focus.",
    ("druid", True): "A druidic focus might be a sprig of mistletoe or holly, a wand or scepter "
    "made of yew or another special wood, a staff drawn whole out of a living tree, or a totem "
    "object incorporating feathers, fur, bones, and teeth from sacred animals. A {@class druid} "
    "can use such an object as a spellcasting focus.",
    ("druid", False): "A {@class druid} can use this object as a spellcasting focus.",
    ("holy", True): "A holy symbol is a representation of a god or pantheon. It might be an "
    "amulet depicting a symbol representing a deity, the same symbol carefully engraved or inlaid "
    "as an emblem on a shield, or a tiny box holding a fragment of a sacred relic. A cleric or "
    "paladin can use a holy symbol as a spellcasting focus. To use the symbol in this way, the "
    "caster must hold it in hand, wear it visibly, or bear it on a shield.",
    ("holy", False): "A holy symbol is a representation of a god or pantheon. A {@class cleric} "
    "or {@class paladin} can use a holy symbol as a spellcasting focus. To use the symbol in this "
    "way, the caster must hold it in hand, wear it visibly, or bear it on a shield.",
}
"""Upstream `enhanceItem` focus texts, 2014 wording, keyed by (scfType, is item group)."""
_SCF_TEXT_ONE = {
    "arcane": "An Arcane Focus takes a specific form and is bejeweled or carved to channel arcane "
    "magic. A {@class Sorcerer|XPHB}, {@class Warlock|XPHB}, or {@class Wizard|XPHB} can use such "
    "an item as a {@variantrule Spellcasting Focus|XPHB}.",
    "druid": "A Druidic Focus takes a specific form and is carved, tied with ribbon, or painted "
    "to channel primal magic. A {@class Druid|XPHB} or {@class Ranger|XPHB} can use such an "
    "object as a {@variantrule Spellcasting Focus|XPHB}.",
    "holy": "A Holy Symbol takes a specific form and is bejeweled or painted to channel divine "
    "magic. A {@class Cleric|XPHB} or {@class Paladin|XPHB} can use a Holy Symbol as a "
    "{@variantrule Spellcasting Focus|XPHB}.",
}


def _focus_text(item: JsonObj, *, classic: bool, is_group: bool) -> str:
    scf_type = get_text(item, "scfType")
    if is_group and scf_type == "arcane" and get_text(item, "source") == "ERLW":
        return ""
    if not classic:
        return _SCF_TEXT_ONE.get(scf_type, "")
    return _SCF_TEXT.get((scf_type, is_group), "")


@dataclass(frozen=True, slots=True)
class FullEntries:
    """Upstream `_fullEntries` and `_fullAdditionalEntries` of an item."""

    entries: list[Json]
    additional: list[Json]


def enhanced_entries(
    item: JsonObj,
    refs: ItemRefs,
    *,
    classic: bool,
    is_group: bool,
    trailing: Sequence[Json] = (),
) -> FullEntries:
    """Port of `Renderer.item.enhanceItem`: the item's entries plus the merged ones.

    `trailing` holds the group/variant lists upstream appends last.
    """
    entries: list[Json] = copy.deepcopy(list(list_of(item.get("entries"))))
    additional: list[Json] = copy.deepcopy(list(list_of(item.get("additionalEntries"))))
    type_uid = get_text(item, "type")
    abv = type_abbreviation(type_uid) if type_uid else ""
    item_type = refs.type(type_uid) if type_uid else None
    if item_type is not None and _has_entries(item_type):
        entries.extend(templated_entries(item, item_type, classic=classic))
    for prop in list_of(item.get("property")):
        found = refs.property(uid_of(prop))
        if found is not None and _has_entries(found):
            entries.extend(templated_entries(item, found, classic=classic))
    if abv in _ARMOR_TYPES:
        if truthy(item, "stealth"):
            entries.append(
                "The wearer has disadvantage on Dexterity ({@skill Stealth}) checks."
                if classic
                else "The wearer has {@variantrule Disadvantage|XPHB} on Dexterity "
                "({@skill Stealth|XPHB}) checks."
            )
        if abv == "HA" and truthy(item, "strength"):
            entries.append(
                f"If the wearer has a Strength score lower than {js_string(item.get('strength'))}"
                ", their speed is reduced by 10 feet."
            )
    if abv == "SCF" and (focus := _focus_text(item, classic=classic, is_group=is_group)):
        entries.append(focus)
    for info in list_of(item.get("mastery")):
        mastery = refs.mastery(uid_of(info))
        if mastery is None:
            msg = f"item mastery {uid_of(info)!r} not found ({get_text(item, 'name')!r})"
            raise ValueError(msg)
        if _has_entries(mastery):
            entries.append(
                {
                    "type": "entries",
                    "name": f"Mastery: {get_text(mastery, 'name')}",
                    "entries": templated_entries(item, mastery, classic=classic),
                }
            )
    if type_uid in _TOOL_TYPES:
        additional.append({"type": "hr"})
        additional.append(
            "{@note See the {@variantrule Tool Proficiencies|XGE} entry for more information.}"
        )
    extra = refs.additional_type_entries.get(unpack_uid(type_uid)) if type_uid else None
    if js_truthy(extra):
        additional.append({"type": "entries", "entries": copy.deepcopy(extra)})
    entries.extend(trailing)
    return FullEntries(entries, additional)


def group_list(item: JsonObj) -> list[Json]:
    """The "Multiple variations of this item exist" list of an item group."""
    names = list_of(item.get("items"))
    if not names or truthy(item, "itemsHidden"):
        return []
    links: list[Json] = []
    for entry in names:
        obj = obj_or_none(entry)
        if obj is None:
            links.append(f"{{@item {js_string(entry)}}}")
        else:
            links.append(f"{{@item {get_text(obj, 'name')}|{get_text(obj, 'source')}}}")
    return [
        "Multiple variations of this item exist, as listed below:",
        {"type": "list", "items": links},
    ]


def base_items_section(variants: Sequence[tuple[str, str, str, str]]) -> list[Json]:
    """The "Base items" section of a generic variant: (base name, base source, name, source)."""
    if not variants:
        return []
    ordered = sorted(variants, key=lambda v: (v[0].lower(), v[1].lower()))
    items: list[Json] = [
        f"{{@item {b_name}|{b_source}}} ({{@item {name}|{source}}})"
        for b_name, b_source, name, source in ordered
    ]
    return [
        {
            "type": "entries",
            "name": "Base items",
            "entries": [
                "This item variant can be applied to the following base items:",
                {"type": "list", "items": items},
            ],
        }
    ]
