"""Magic item variants: generic variants and the specific variants generated from base items.

Port of upstream `Renderer.item._genericVariants_addInheritedPropertiesToSelf`,
`_createSpecificVariants` and `Renderer.applyProperties` (`js/render.js`, data-format §2.5).
Every function works on copies: inputs are never mutated.
"""

import copy
import re
from dataclasses import dataclass
lazy from collections.abc import Mapping, Sequence

from fivee_pipeline.jsonutil import Json, JsonObj, get_text, list_of, obj_or_none, objects, truthy

DMG_TYPES = {
    "A": "acid",
    "B": "bludgeoning",
    "C": "cold",
    "F": "fire",
    "O": "force",
    "L": "lightning",
    "N": "necrotic",
    "P": "piercing",
    "I": "poison",
    "Y": "psychic",
    "R": "radiant",
    "S": "slashing",
    "T": "thunder",
}
"""Upstream `Parser.DMGTYPE_JSON_TO_FULL`."""

CORE_SOURCES = frozenset({"PHB", "XPHB", "DMG", "XDMG"})
"""Base items from other sources get a "can be found in" note on their variants."""

_INHERIT_BLOCKLIST = frozenset(
    {"entries", "propertyAdd", "namePrefix", "nameSuffix", "propertyRemove"}
)
_VULN_RES_IMMUNE = ("vulnerable", "resist", "immune")
_REMOVED_FROM_BASE = (
    "value",
    "srd",
    "srd52",
    "basicRules",
    "basicRules2024",
    "page",
    "reprintedAs",
    "referenceSources",
    "hasFluff",
    "hasFluffImages",
)
_PROP_TOKEN = re.compile(r"\{=([^}]*)\}")
_EXPR_VAR = re.compile(r"\[\[([^\]]+)]]")
_LEADING_AN = frozenset("aeiou")
_VULGAR = {
    "125": "⅛",
    "2": "⅕",
    "25": "¼",
    "375": "⅜",
    "4": "⅖",
    "5": "½",
    "6": "⅗",
    "625": "⅝",
    "75": "¾",
    "8": "⅘",
    "875": "⅞",
}
_SMALL_NUMBERS = [
    "zero",
    "one",
    "two",
    "three",
    "four",
    "five",
    "six",
    "seven",
    "eight",
    "nine",
    "ten",
    "eleven",
    "twelve",
    "thirteen",
    "fourteen",
    "fifteen",
    "sixteen",
    "seventeen",
    "eighteen",
    "nineteen",
    "twenty",
]


# --- JS value helpers -----------------------------------------------------------------------


def js_string(value: Json) -> str:  # noqa: PLR0911 - one return per JSON type
    """JavaScript `String(value)` for JSON values (arrays join with `,`)."""
    match value:
        case None:
            return "null"
        case bool():
            return "true" if value else "false"
        case int():
            return str(value)
        case float():
            return str(int(value)) if value.is_integer() else repr(value)
        case str():
            return value
        case list():
            return ",".join("" if v is None else js_string(v) for v in value)
        case _:
            return "[object Object]"


def js_truthy(value: Json) -> bool:
    """JavaScript truthiness of a JSON value (arrays and objects are truthy)."""
    if isinstance(value, list | dict):
        return True
    return bool(value)


def uid_of(value: Json) -> str:
    """`it?.uid || it` for property/mastery references."""
    obj = obj_or_none(value)
    if obj is not None:
        return get_text(obj, "uid")
    return value if isinstance(value, str) else ""


def number_to_vulgar(value: float) -> str:
    """Port of `Parser.numberToVulgar` (common fractions only)."""
    whole, _, frac = repr(value).lstrip("-").partition(".")
    if not frac or frac == "0":
        return js_string(value)
    pre = "" if whole == "0" else whole
    glyph = _VULGAR.get(frac)
    if glyph is None:
        return js_string(value)
    return f"{'-' if value < 0 else ''}{pre}{glyph}"


def _apply_modifier(value: Json, modifier: str) -> Json:  # noqa: PLR0911 - one return per modifier
    match modifier:
        case "a":
            first = js_string(value)[:1].lower()
            return "an" if first in _LEADING_AN else "a"
        case "l":
            return js_string(value).lower()
        case "t":
            return title_case(js_string(value))
        case "u":
            return js_string(value).upper()
        case "v" if isinstance(value, int | float) and not isinstance(value, bool):
            return number_to_vulgar(value)
        case "x" if isinstance(value, int) and 0 <= value < len(_SMALL_NUMBERS):
            return _SMALL_NUMBERS[value]
        case "r" | "f" | "c" if isinstance(value, int | float) and not isinstance(value, bool):
            return int(value)
        case _:
            msg = f"unhandled property modifier {modifier!r} for {value!r}"
            raise ValueError(msg)


def apply_properties(value: str, props: Mapping[str, Json]) -> str:
    """Port of `Renderer.applyProperties`: replace `{=path/modifiers}` with `props[path]`."""

    def replace(match: re.Match[str]) -> str:
        path, _, modifiers = match[1].partition("/")
        if path not in props or props[path] is None:
            msg = f"cannot apply {match[0]}: {path!r} has no value"
            raise ValueError(msg)
        result = props[path]
        for modifier in modifiers:
            result = _apply_modifier(result, modifier)
        return js_string(result)

    return _PROP_TOKEN.sub(replace, value)


def apply_all_properties(entries: Json, props: Mapping[str, Json]) -> Json:
    """Apply `apply_properties` to every string of an entries tree (returns a new tree)."""
    if isinstance(entries, str):
        return apply_properties(entries, props)
    if isinstance(entries, list):
        return [apply_all_properties(e, props) for e in entries]
    if isinstance(entries, dict):
        return {k: apply_all_properties(v, props) for k, v in entries.items()}
    return entries


# --- title case (port of `StrUtil.toTitleCase`) --------------------------------------------

_TITLE_LOWER = [
    "a",
    "an",
    "the",
    "and",
    "but",
    "or",
    "for",
    "nor",
    "as",
    "at",
    "by",
    "for",
    "from",
    "in",
    "into",
    "near",
    "of",
    "on",
    "onto",
    "to",
    "with",
    "over",
    "von",
    "between",
    "per",
    "beyond",
    "among",
]
_TITLE_UPPER = ["Id", "Tv", "Dm", "Ok", "Npc", "Pc", "Tpk", "Wip", "Dc", "D&d", "Ac", "Hp"]
_TITLE_UPPER_PLURAL = ["Ids", "Tvs", "Dms", "Oks", "Npcs", "Pcs", "Tpks", "Wips", "Dcs"]
_RE_INITIAL = re.compile(r"(?<!\{[@=])(\b\w+[^-—\s/|]*) *", re.ASCII)
_RE_LOWER = re.compile(rf"\s({'|'.join(_TITLE_LOWER)})(?=\s)", re.IGNORECASE)
_RE_UPPER = re.compile(rf"\b({'|'.join(map(re.escape, _TITLE_UPPER))})\b")
_RE_UPPER_PLURAL = re.compile(rf"\b({'|'.join(_TITLE_UPPER_PLURAL)})\b")
_RE_COMPOUND_LOWER = re.compile(r"([a-z]-(?:Like|Kreen|Toa))")
_RE_POST_PUNCT = re.compile(r"([;:?!.])(\s*)(\S)")


def title_case(value: str) -> str:
    """Port of upstream `String.prototype.toTitleCase`."""
    out = _RE_INITIAL.sub(lambda m: m[0][:1].upper() + m[0][1:].lower(), value)
    out = _RE_LOWER.sub(lambda m: m[0].lower(), out)
    out = _RE_UPPER.sub(lambda m: m[0].upper(), out)
    out = _RE_UPPER_PLURAL.sub(lambda m: m[0][:-1].upper() + m[0][-1:].lower(), out)
    out = _RE_COMPOUND_LOWER.sub(lambda m: m[0].lower(), out)
    return _RE_POST_PUNCT.sub(lambda m: m[1] + m[2] + m[3].upper(), out)


def upper_first(value: str) -> str:
    """Port of upstream `String.prototype.uppercaseFirst`."""
    return value[:1].upper() + value[1:]


# --- generic variants -----------------------------------------------------------------------


def inherits_of(generic: JsonObj) -> JsonObj:
    """The `inherits` object of a raw magic variant (`ValueError` when absent)."""
    inherits = obj_or_none(generic.get("inherits"))
    if inherits is None:
        msg = f"magic variant {get_text(generic, 'name')!r} has no inherits"
        raise ValueError(msg)
    return inherits


def resolve_generic(raw: JsonObj) -> JsonObj:
    """Port of `_genericVariants_addInheritedPropertiesToSelf`: the generic variant entity."""
    generic = copy.deepcopy(raw)
    inherits = inherits_of(raw)
    for prop, value in inherits.items():
        if prop in _INHERIT_BLOCKLIST:
            continue
        current = generic.get(prop)
        if value is None:
            generic.pop(prop, None)
        elif js_truthy(current) and isinstance(current, list) and isinstance(value, list):
            generic[prop] = [*current, *copy.deepcopy(value)]
        else:
            generic[prop] = copy.deepcopy(value)
    if not truthy(generic, "entries") and truthy(inherits, "entries"):
        generic["entries"] = apply_all_properties(inherits.get("entries"), inherits)
    if added := list_of(inherits.get("propertyAdd")):
        generic["property"] = [*list_of(generic.get("property")), *copy.deepcopy(list(added))]
    return generic


# --- requires / excludes --------------------------------------------------------------------


def _is_matching(candidate_val: Json, requirement: Json, *, is_every: bool) -> bool:
    if isinstance(requirement, list):
        if isinstance(candidate_val, list):
            return any(v in requirement for v in candidate_val)
        return candidate_val in requirement
    if isinstance(requirement, dict):
        return requirements_match(candidate_val, requirement, is_every=is_every)
    if isinstance(candidate_val, list):
        return any(_js_strict_equal(v, requirement) for v in candidate_val)
    return _js_strict_equal(requirement, candidate_val)


def _js_strict_equal(a: Json, b: Json) -> bool:
    if isinstance(a, bool) != isinstance(b, bool):
        return False
    return a == b


def requirements_match(candidate: Json, requirements: Json, *, is_every: bool) -> bool:
    """Port of `_createSpecificVariants_isRequiresExcludesMatch`."""
    cand = obj_or_none(candidate)
    reqs = obj_or_none(requirements)
    if cand is None or reqs is None:
        return False
    for key, requirement in reqs.items():
        matched = _is_matching(cand.get(key), requirement, is_every=is_every)
        if is_every and not matched:
            return False
        if not is_every and matched:
            return True
    return is_every


def edition_matches(base: JsonObj, generic: JsonObj) -> bool:
    """Port of `_createSpecificVariants_isEditionMatch` (non-VTT table, §2.5)."""
    base_edition = base.get("edition")
    generic_edition = generic.get("edition")
    if base_edition == generic_edition:
        return True
    match base_edition:
        case "classic":
            return False
        case None:
            return True
        case "one":
            return generic_edition != "classic"
        case _:
            msg = f"unhandled edition {base_edition!r} on base item {get_text(base, 'name')!r}"
            raise ValueError(msg)


def applies_to(base: JsonObj, raw_generic: JsonObj) -> bool:
    """Whether upstream creates a specific variant of `raw_generic` for `base`."""
    if truthy(base, "packContents"):
        return False
    if not edition_matches(base, raw_generic):
        return False
    required = any(
        requirements_match(base, r, is_every=True) for r in objects(raw_generic.get("requires"))
    )
    if not required:
        return False
    return not requirements_match(base, raw_generic.get("excludes"), is_every=False)


# --- specific variants ----------------------------------------------------------------------


@dataclass(frozen=True, slots=True)
class SpecificVariant:
    """A generated item plus what it was made from."""

    item: JsonObj
    base_name: str
    base_source: str
    generic_name: str
    generic_source: str


def _dmg_type_full(code: str, *, classic: bool) -> str:
    full = DMG_TYPES.get(code, code)
    return full if classic else title_case(full)


def injectable_props(base: JsonObj, inherits: JsonObj, *, classic: bool) -> dict[str, Json]:
    """Port of `_getInjectableProps`: what `{=…}` may reference in variant entries."""
    dmg_type = get_text(base, "dmgType")
    props: dict[str, Json] = {
        "baseName": base.get("name"),
        "dmgType": _dmg_type_full(dmg_type, classic=classic) if dmg_type else None,
    }
    for key in (
        "bonusAc",
        "bonusWeapon",
        "bonusWeaponAttack",
        "bonusWeaponDamage",
        "bonusWeaponCritDamage",
        "bonusSpellAttack",
        "bonusSpellSaveDc",
        "bonusSavingThrow",
    ):
        props[key] = inherits.get(key)
    return props


def _get_path(obj: Json, path: Sequence[str]) -> Json:
    current = obj
    for part in path:
        current_obj = obj_or_none(current)
        if current_obj is None:
            return None
        current = current_obj.get(part)
    return current


_EXPR_TOKEN = re.compile(r"\s*(\d+(?:\.\d+)?|[-+*/()])")


def evaluate_expression(expression: str) -> float | None:
    """Evaluate `+ - * /` arithmetic on numbers (upstream `parseRandomise2` on constants)."""
    tokens: list[str] = []
    pos = 0
    stripped = expression.strip()
    while pos < len(stripped):
        match = _EXPR_TOKEN.match(stripped, pos)
        if match is None:
            return None
        tokens.append(match[1])
        pos = match.end()
    result, rest = _sum(tokens)
    return result if not rest else None


def _sum(tokens: list[str]) -> tuple[float | None, list[str]]:
    left, rest = _product(tokens)
    while left is not None and rest and rest[0] in "+-":
        op, (right, rest) = rest[0], _product(rest[1:])
        if right is None:
            return None, rest
        left = left + right if op == "+" else left - right
    return left, rest


def _product(tokens: list[str]) -> tuple[float | None, list[str]]:
    left, rest = _atom(tokens)
    while left is not None and rest and rest[0] in "*/":
        op, (right, rest) = rest[0], _atom(rest[1:])
        if right is None or (op == "/" and right == 0):
            return None, rest
        left = left * right if op == "*" else left / right
    return left, rest


def _atom(tokens: list[str]) -> tuple[float | None, list[str]]:
    if not tokens:
        return None, tokens
    head, rest = tokens[0], tokens[1:]
    if head == "(":
        value, rest = _sum(rest)
        if not rest or rest[0] != ")":
            return None, rest
        return value, rest[1:]
    if head == "-":
        value, rest = _atom(rest)
        return (None if value is None else -value), rest
    try:
        return float(head), rest
    except ValueError:
        return None, rest


def _expression_value(expression: str, base: JsonObj, variant: JsonObj) -> int | float | None:
    def substitute(match: re.Match[str]) -> str:
        path = match[1].split(".")
        root, rest = path[0], path[1:]
        if root == "item":
            value = _get_path(variant, rest)
        elif root == "baseItem":
            value = _get_path(base, rest)
        else:
            value = _get_path(variant, path)
        return "undefined" if value is None else js_string(value)

    result = evaluate_expression(_EXPR_VAR.sub(substitute, expression))
    if result is None:
        return None
    return int(result) if result.is_integer() else result


def _inherited_values(value: Json, prop: str) -> set[str]:
    values: set[str] = set()
    for item in list_of(value):
        if isinstance(item, str):
            values.add(item)
        elif (obj := obj_or_none(item)) is not None:
            values.update(s for s in list_of(obj.get(prop)) if isinstance(s, str))
    return values


def _without(items: Sequence[Json], prop: str, values: set[str]) -> list[Json]:
    """Drop `values` from a damage list, also inside nested `{prop: [...]}` groups."""
    kept: list[Json] = []
    for item in items:
        obj = obj_or_none(item)
        if isinstance(item, str):
            if item not in values:
                kept.append(item)
        elif obj is not None and list_of(obj.get(prop)):
            nested = [s for s in list_of(obj.get(prop)) if not (isinstance(s, str) and s in values)]
            kept.append({**obj, prop: nested})
        else:
            kept.append(item)
    return kept


def merged_vuln_res_immune(variant: JsonObj, inherits: JsonObj) -> dict[str, list[Json] | None]:
    """Port of `_createSpecificVariants_mergeVulnerableResistImmune`.

    Returns the new `vulnerable`/`resist`/`immune` values (None = delete the prop).
    """
    from_base: dict[str, list[Json]] = {
        prop: copy.deepcopy(list(list_of(variant.get(prop))))
        for prop in _VULN_RES_IMMUNE
        if truthy(variant, prop)
    }
    for prop in _VULN_RES_IMMUNE:
        if prop not in inherits:
            continue
        if inherits[prop] is None:
            from_base.pop(prop, None)
            continue
        values = _inherited_values(inherits[prop], prop)
        for other in _VULN_RES_IMMUNE:
            if other != prop and other in from_base:
                kept = _without(from_base[other], other, values)
                if kept:
                    from_base[other] = kept
                else:
                    del from_base[other]
    out: dict[str, list[Json] | None] = {}
    for prop in _VULN_RES_IMMUNE:
        inherited = list_of(inherits.get(prop))
        if prop in from_base or inherited:
            out[prop] = _unique([*from_base.get(prop, []), *copy.deepcopy(list(inherited))])
        else:
            out[prop] = None
    return out


def _unique(values: Sequence[Json]) -> list[Json]:
    out: list[Json] = []
    for value in values:
        if value not in out:
            out.append(value)
    return out


def _sorted_inherits(inherits: JsonObj) -> list[tuple[str, Json]]:
    """Upstream applies the `…Remove` keys first (stable sort)."""
    items = list(inherits.items())
    return sorted(items, key=lambda kv: 0 if "Remove" in kv[0] else 1)


def create_specific(  # noqa: PLR0912, PLR0915 - one case per inherited property, as upstream
    base: JsonObj, raw_generic: JsonObj, source_names: Mapping[str, str], *, classic: bool
) -> SpecificVariant:
    """Port of `_createSpecificVariants_createSpecificVariant`."""
    inherits = inherits_of(raw_generic)
    variant = copy.deepcopy(base)
    for key in _REMOVED_FROM_BASE:
        variant.pop(key, None)
    base_name, base_source = get_text(base, "name"), get_text(base, "source")
    variant["baseItem"] = f"{base_name}|{base_source}".lower()
    entries: list[Json] = copy.deepcopy(list(list_of(base.get("entries"))))
    for prop, value in _sorted_inherits(inherits):
        match prop:
            case "namePrefix":
                variant["name"] = f"{js_string(value)}{get_text(variant, 'name')}"
            case "nameSuffix":
                variant["name"] = f"{get_text(variant, 'name')}{js_string(value)}"
            case "nameRemove":
                variant["name"] = get_text(variant, "name").replace(js_string(value), "")
            case "entries":
                applied = apply_all_properties(
                    value, injectable_props(base, inherits, classic=classic)
                )
                entries = [*list_of(applied), *entries]
            case "vulnerable" | "resist" | "immune":
                pass
            case "conditionImmune":
                variant[prop] = _unique([*list_of(variant.get(prop)), *list_of(value)])
            case "weightExpression" | "valueExpression":
                result = _expression_value(js_string(value), base, variant)
                if result is not None:
                    variant["weight" if prop == "weightExpression" else "value"] = result
            case "barding":
                variant["bardingType"] = base.get("type")
            case "propertyAdd":
                existing = list(list_of(variant.get("property")))
                uids = {uid_of(p) for p in existing}
                added = [p for p in list_of(value) if uid_of(p) not in uids]
                variant["property"] = [*existing, *copy.deepcopy(added)]
            case "propertyRemove":
                if "property" in variant:
                    removed = {v for v in list_of(value) if isinstance(v, str)}
                    kept = [p for p in list_of(variant.get("property")) if uid_of(p) not in removed]
                    if kept:
                        variant["property"] = kept
                    else:
                        del variant["property"]
            case _:
                variant[prop] = copy.deepcopy(value)
    for prop, merged in merged_vuln_res_immune(variant, inherits).items():
        if merged is None:
            variant.pop(prop, None)
        else:
            variant[prop] = merged
    for flag in ("hasFluff", "hasFluffImages"):
        if truthy(raw_generic, flag):
            variant[flag] = raw_generic[flag]
    if base_source not in CORE_SOURCES:
        page = base.get("page")
        where = source_names.get(base_source, base_source)
        page_part = f", page {js_string(page)}" if js_truthy(page) else ""
        note = (
            f"{{@note The {{@item {base_name}|{base_source}|base item}} can be found in "
            f"{where}{page_part}.}}"
        )
        entries = [note, *entries]
    variant["entries"] = entries
    return SpecificVariant(
        item=variant,
        base_name=base_name,
        base_source=base_source,
        generic_name=get_text(raw_generic, "name"),
        generic_source=get_text(inherits, "source"),
    )
