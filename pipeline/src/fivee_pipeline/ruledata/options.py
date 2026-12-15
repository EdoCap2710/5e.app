"""Rules of species, backgrounds, feats and optional features (data-format §11.5 to §11.8)."""

from fivee_pipeline.jsonutil import Json, JsonObj, get_int, get_str, obj_or_none
from fivee_pipeline.ruledata.characteristics import characteristics
from fivee_pipeline.ruledata.classes import option_slots
from fivee_pipeline.ruledata.common import SIZES, Scope, strings_of
from fivee_pipeline.ruledata.equipment import equipment_groups
from fivee_pipeline.ruledata.grants import ability_grants, defence_grants, proficiency_grants
from fivee_pipeline.ruledata.model import RuleObj, RuleValue, compact
from fivee_pipeline.ruledata.prereqs import prerequisites
from fivee_pipeline.ruledata.spells import spell_grants

SPEED_MODES = ("walk", "burrow", "climb", "fly", "swim")
SENSES = ("darkvision", "blindsight", "tremorsense", "truesight")


def speed(value: Json, scope: Scope) -> RuleObj:
    """Speeds in feet by mode; upstream `true` means "equal to your walking speed"."""
    if isinstance(value, int) and not isinstance(value, bool):
        return {"walk": value}
    obj = obj_or_none(value)
    if obj is None:
        if value is not None:
            scope.notes.unparsed(f"speed {value!r}")
        return {}
    walk = get_int(obj, "walk")
    out: RuleObj = {}
    for mode, mode_speed in obj.items():
        if mode not in SPEED_MODES:
            scope.notes.unparsed(f"speed {mode}={mode_speed!r}")
        elif isinstance(mode_speed, int) and not isinstance(mode_speed, bool):
            out[mode] = mode_speed
        elif mode_speed is True and walk is not None:
            out[mode] = walk
        else:
            scope.notes.unparsed(f"speed {mode}={mode_speed!r}")
    return out


def _sizes(value: Json, scope: Scope) -> list[RuleValue]:
    out: list[RuleValue] = []
    for code in strings_of(value):
        if code in SIZES:
            out.append(SIZES[code])
        else:
            scope.notes.unparsed(f"size {code!r}")
    return out


def _common_grants(record: JsonObj, scope: Scope) -> RuleObj:
    return {
        **proficiency_grants(record, scope),
        **defence_grants(record, scope),
        "abilities": ability_grants(record.get("ability"), scope),
        "spells": spell_grants(record.get("additionalSpells"), scope),
    }


def race_rules(record: JsonObj, scope: Scope) -> RuleObj:
    """Rules of a species / race entry (§11.5)."""
    senses: RuleObj = {
        sense: value
        for sense in SENSES
        if isinstance(value := record.get(sense), int) and not isinstance(value, bool)
    }
    return compact(
        {
            "size": _sizes(record.get("size"), scope),
            "speed": speed(record.get("speed"), scope),
            "senses": senses,
            "creatureTypes": [t.lower() for t in strings_of(record.get("creatureTypes"))],
            **_common_grants(record, scope),
        }
    )


def background_rules(record: JsonObj, scope: Scope) -> RuleObj:
    """Rules of a background entry (§11.6)."""
    return compact(
        {
            **_common_grants(record, scope),
            "equipment": equipment_groups(record.get("startingEquipment"), scope),
            "characteristics": characteristics(record, scope),
        }
    )


def _option_slots(record: JsonObj, scope: Scope) -> RuleObj:
    return {
        "optionalFeatures": option_slots(
            record.get("optionalfeatureProgression"), "optfeature", scope, per_class_level=False
        ),
        "featSlots": option_slots(
            record.get("featProgression"), "feat", scope, per_class_level=False
        ),
    }


def feat_rules(record: JsonObj, scope: Scope) -> RuleObj:
    """Rules of a feat entry (§11.7)."""
    return compact(
        {
            "category": get_str(record, "category"),
            "repeatable": record.get("repeatable") is True or None,
            "prerequisites": prerequisites(record.get("prerequisite"), scope),
            **_common_grants(record, scope),
            **_option_slots(record, scope),
        }
    )


def optfeature_rules(record: JsonObj, scope: Scope) -> RuleObj:
    """Rules of an optional feature entry (§11.8)."""
    feature_types: list[RuleValue] = [*strings_of(record.get("featureType"))]
    return compact(
        {
            "featureType": feature_types,
            "prerequisites": prerequisites(record.get("prerequisite"), scope),
            **_common_grants(record, scope),
            **_option_slots(record, scope),
        }
    )
