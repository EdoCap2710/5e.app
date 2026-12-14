"""Starting equipment choice groups of classes and backgrounds (data-format §11.3)."""

from typing import Final

from fivee_pipeline.dice import parse_dice
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_str,
    get_text,
    list_of,
    obj_or_none,
    objects,
)
from fivee_pipeline.ruledata.common import MUNDANE, Scope, plain, pool
from fivee_pipeline.ruledata.model import RuleObj, RuleValue, compact

_BASE: Final = MUNDANE
EQUIPMENT_POOLS: Final[dict[str, RuleObj]] = {
    "weaponSimple": pool("item", weapon=[True], weaponCategory=["simple"], **_BASE),
    "weaponMartial": pool("item", weapon=[True], weaponCategory=["martial"], **_BASE),
    "weaponSimpleMelee": pool("item", type=["M"], weaponCategory=["simple"], **_BASE),
    "weaponMartialMelee": pool("item", type=["M"], weaponCategory=["martial"], **_BASE),
    "setGaming": pool("item", type=["GS"], **_BASE),
    "toolArtisan": pool("item", type=["AT"], **_BASE),
    "instrumentMusical": pool("item", type=["INS"], **_BASE),
    "focusSpellcastingArcane": pool("item", type=["SCF"], focus=["arcane"], **_BASE),
    "focusSpellcastingHoly": pool("item", type=["SCF"], focus=["holy"], **_BASE),
    "focusSpellcastingDruidic": pool("item", type=["SCF"], focus=["druid"], **_BASE),
}
"""Upstream `equipmentType` → the items it stands for."""


def _quantity(item: JsonObj) -> int | None:
    quantity = get_int(item, "quantity")
    return quantity if quantity is not None and quantity != 1 else None


def equipment_item(item: Json, scope: Scope) -> RuleObj | None:  # noqa: PLR0911 - per item shape
    """One element of an equipment list."""
    if isinstance(item, str):
        return {"item": scope.ref("item", item)}
    obj = obj_or_none(item)
    if obj is None:
        scope.notes.unparsed(f"equipment item {item!r}")
        return None
    common: dict[str, RuleValue | None] = {
        "quantity": _quantity(obj),
        "containsCp": get_int(obj, "containsValue"),
        "worthCp": get_int(obj, "worthValue"),
    }
    if (uid := get_str(obj, "item")) is not None:
        return compact(
            {"item": scope.ref("item", uid), "name": get_str(obj, "displayName"), **common}
        )
    types = [t for t in [get_text(obj, "equipmentType"), *_strings(obj.get("equipmentTypes"))] if t]
    if types:
        if not all(t in EQUIPMENT_POOLS for t in types):
            scope.notes.unparsed(f"equipment types {types!r}")
            return None
        pools: list[RuleValue] = [EQUIPMENT_POOLS[t] for t in types]
        return compact({"pools": pools, **common})
    if (value := get_int(obj, "value")) is not None:
        return {"valueCp": value}
    if (special := get_str(obj, "special")) is not None:
        return compact({"special": plain(special), **common})
    scope.notes.unparsed(f"equipment item {item!r}")
    return None


def _strings(value: Json) -> list[str]:
    return [v for v in value if isinstance(v, str)] if isinstance(value, list) else []


def _items(value: Json, scope: Scope) -> list[RuleValue]:
    made = [equipment_item(item, scope) for item in list_of(value)]
    return [m for m in made if m is not None]


def equipment_groups(value: Json, scope: Scope) -> list[RuleValue]:
    """Upstream `startingEquipment` (backgrounds) / `defaultData` (classes) groups.

    `_` lists what everybody gets; every other key (`a`, `b` / `A`, `B`, `C`) is one option, in
    upstream order, of which the player takes one.
    """
    groups: list[RuleValue] = []
    for group in objects(value):
        options: list[RuleValue] = [
            {"label": key, "items": _items(items, scope)}
            for key, items in group.items()
            if key != "_"
        ]
        built = compact({"fixed": _items(group.get("_"), scope), "options": options})
        if built:
            groups.append(built)
    return groups


def gold_alternative(value: Json, scope: Scope) -> RuleObj | None:
    """`goldAlternative` (2014 classes, gold pieces) as `{"dice": "5d4", "multiplier": 10}`."""
    if not isinstance(value, str):
        return None
    text = plain(value)
    parsed = parse_dice(text)
    if parsed is None:
        scope.notes.unparsed(f"goldAlternative {text!r}")
        return None
    return compact({"dice": parsed.e, "multiplier": parsed.mul})


def class_equipment(value: Json, scope: Scope) -> RuleObj:
    """A class's `startingEquipment` (§11.4)."""
    equip = obj_or_none(value) or {}
    return compact(
        {
            "groups": equipment_groups(equip.get("defaultData"), scope),
            "goldAlternative": gold_alternative(equip.get("goldAlternative"), scope),
            "fromBackground": equip.get("additionalFromBackground") is True or None,
        }
    )
