"""Item rules: armour, shields, weapons, bonuses, ability scores, defences (§11.9).

Weight and value are not repeated here: the item facets `weightLb` and `valueCp` hold them.
"""

import re
from typing import Final

from fivee_pipeline.categories.item_variants import DMG_TYPES, uid_of
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_str,
    get_text,
    list_of,
    obj_or_none,
)
from fivee_pipeline.ruledata.common import ABILITIES, Scope, positive_int, strings_of
from fivee_pipeline.ruledata.grants import defence_grants
from fivee_pipeline.ruledata.model import RuleObj, RuleValue, compact

ARMOR_TYPES: Final = {"LA": "light", "MA": "medium", "HA": "heavy"}
DEX_CAPS: Final = {"medium": 2, "heavy": 0}
"""The armour rule; an item's `dexterityMax` overrides it (`null` = no cap)."""
BONUS_KEYS: Final = (
    ("bonusWeaponAttack", "weaponAttack"),
    ("bonusWeaponDamage", "weaponDamage"),
    ("bonusAc", "ac"),
    ("bonusSpellAttack", "spellAttack"),
    ("bonusSpellSaveDc", "spellSaveDc"),
    ("bonusSpellDamage", "spellDamage"),
    ("bonusSavingThrow", "savingThrow"),
    ("bonusAbilityCheck", "abilityCheck"),
    ("bonusProficiencyBonus", "proficiencyBonus"),
)
SPEED_CHANGES: Final = ("static", "equal", "bonus", "multiply")
_RANGE: Final = re.compile(r"^(\d+)/(\d+)$")
_SIGNED: Final = re.compile(r"^[+-]?\d+$")


def _type_code(item: JsonObj) -> str:
    return get_text(item, "type").split("|")[0]


def _bonus(value: Json) -> int | None:
    if isinstance(value, int) and not isinstance(value, bool):
        return value
    if isinstance(value, str) and _SIGNED.match(value.strip()):
        return int(value.strip())
    return None


def _armor(item: JsonObj, category: str) -> RuleObj:
    dex_cap: int | None = DEX_CAPS.get(category)
    if "dexterityMax" in item:
        dex_cap = get_int(item, "dexterityMax")
    strength = item.get("strength")
    return compact(
        {
            "category": category,
            "ac": get_int(item, "ac"),
            "dexCap": dex_cap,
            "strength": int(strength) if isinstance(strength, str) and strength.isdigit() else None,
            "stealthDisadvantage": item.get("stealth") is True or None,
        }
    )


def _weapon(item: JsonObj, code: str, scope: Scope) -> RuleObj:
    properties: list[RuleValue] = [
        uid.split("|")[0] for prop in list_of(item.get("property")) if (uid := uid_of(prop))
    ]
    masteries: list[RuleValue] = [
        scope.ref("itemmastery", uid, "XPHB")
        for m in list_of(item.get("mastery"))
        if (uid := uid_of(m))
    ]
    range_match = _RANGE.match(get_str(item, "range") or "")
    ammo = get_str(item, "ammoType")
    category = get_str(item, "weaponCategory")
    dmg_type = get_text(item, "dmgType")
    return compact(
        {
            "category": category.lower() if category is not None else None,
            "ranged": code == "R" or None,
            "damage": get_str(item, "dmg1"),
            "damageType": DMG_TYPES.get(dmg_type, dmg_type) if dmg_type else None,
            "versatileDamage": get_str(item, "dmg2"),
            "properties": properties,
            "masteries": masteries,
            "range": {"normal": int(range_match[1]), "long": int(range_match[2])}
            if range_match
            else None,
            "ammunition": scope.ref("item", ammo, "DMG") if ammo is not None else None,
            "reload": get_int(item, "reload"),
        }
    )


def _abilities(value: Json, scope: Scope) -> RuleObj:
    """Item `ability`: `static` scores, or increases (`{"con": 2}`, `choose`, `from`)."""
    obj = obj_or_none(value)
    if obj is None:
        return {}
    if (static := obj_or_none(obj.get("static"))) is not None:
        scores: RuleObj = {k: v for k, v in static.items() if k in ABILITIES and isinstance(v, int)}
        return {"abilityScores": scores}
    fixed: RuleObj = {k: v for k, v in obj.items() if k in ABILITIES and isinstance(v, int)}
    choose_list = [*list_of(obj.get("choose"))]
    if "from" in obj:
        choose_list.append(obj)
    choices: list[RuleValue] = []
    for option in choose_list:
        options = obj_or_none(option) or {}
        abilities: list[RuleValue] = [a for a in strings_of(options.get("from")) if a in ABILITIES]
        amount = get_int(options, "amount") or 1
        if abilities:
            amounts: list[RuleValue] = [amount] * positive_int(options.get("count"))
            choices.append({"from": abilities, "amounts": amounts})
        else:
            scope.notes.unparsed(f"item ability {option!r}")
    built = compact({"fixed": fixed, "choices": choices})
    return {"abilities": [built]} if built else {}


def _speed(value: Json, scope: Scope) -> RuleObj:
    out: RuleObj = {}
    for change, modes in (obj_or_none(value) or {}).items():
        values = obj_or_none(modes)
        if change not in SPEED_CHANGES or values is None:
            scope.notes.unparsed(f"modifySpeed {change}={modes!r}")
            continue
        out[change] = {
            mode: v
            for mode, v in values.items()
            if isinstance(v, int | str) and not isinstance(v, bool)
        }
    return out


def item_rules(item: JsonObj, scope: Scope) -> RuleObj:
    """Rules of an item entry (§11.9); empty for an item without mechanics."""
    code = _type_code(item)
    bonuses: dict[str, int] = {}
    for prop, key in BONUS_KEYS:
        if (bonus := _bonus(item.get(prop))) is not None:
            bonuses[key] = bonus
    if (weapon_bonus := _bonus(item.get("bonusWeapon"))) is not None:
        for key in ("weaponAttack", "weaponDamage"):
            bonuses[key] = bonuses.get(key, 0) + weapon_bonus
    is_weapon = code in {"M", "R"} or "weaponCategory" in item
    base_item = get_str(item, "baseItem")
    return compact(
        {
            "baseItem": scope.ref("item", base_item) if base_item is not None else None,
            "armor": _armor(item, ARMOR_TYPES[code]) if code in ARMOR_TYPES else None,
            "shield": compact({"ac": get_int(item, "ac")}) if code == "S" else None,
            "weapon": _weapon(item, code, scope) if is_weapon else None,
            "bonuses": dict[str, RuleValue](bonuses),
            "critThreshold": get_int(item, "critThreshold"),
            **_abilities(item.get("ability"), scope),
            **defence_grants(item, scope),
            "speed": _speed(item.get("modifySpeed"), scope),
        }
    )
