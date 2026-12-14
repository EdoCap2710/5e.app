"""Structured prerequisites of feats and optional features (data-format §11.3)."""

from typing import Final

from fivee_pipeline.jsonutil import Json, JsonObj, get_int, get_str, get_text, obj_or_none, objects
from fivee_pipeline.ruledata.common import ABILITIES, Scope, plain, spell_pool, strings_of
from fivee_pipeline.ruledata.model import RuleObj, RuleValue, compact

SPELLCASTING_KEYS: Final = {
    "spellcasting": "spell",
    "spellcasting2020": "spellcastingOrPactMagic",
    "spellcastingFeature": "spellcastingFeature",
    "spellcastingPrepared": "preparedCaster",
}
"""Upstream spellcasting prerequisite flags → `spellcasting` keyword."""


def _level(value: Json, out: RuleObj, scope: Scope) -> None:
    obj = obj_or_none(value) or {}
    level = (
        value if isinstance(value, int) and not isinstance(value, bool) else get_int(obj, "level")
    )
    if level is None:
        scope.notes.unparsed(f"prerequisite level {value!r}")
        return
    out["level"] = level
    for key in ("class", "subclass"):
        if name := get_text(obj_or_none(obj.get(key)) or {}, "name"):
            out[key] = name.lower()


def _abilities(value: Json) -> list[RuleValue]:
    out: list[RuleValue] = []
    for group in objects(value):
        scores: RuleObj = {k: v for k, v in group.items() if k in ABILITIES and isinstance(v, int)}
        if scores:
            out.append(scores)
    return out


def _races(value: Json) -> list[RuleValue]:
    out: list[RuleValue] = []
    for race in objects(value):
        name = get_text(race, "name")
        if name:
            out.append(
                compact(
                    {
                        "name": name.lower(),
                        "subrace": (get_str(race, "subrace") or "").lower() or None,
                    }
                )
            )
    return out


def _proficiencies(value: Json, scope: Scope) -> list[RuleValue]:
    out: list[RuleValue] = []
    for group in objects(value):
        made: RuleObj = {}
        for key, prof in group.items():
            match key, prof:
                case "armor" | "weapon" | "weaponGroup", str():
                    made["weapon" if key == "weaponGroup" else key] = prof.lower()
                case "tool", list():
                    made["tool"] = [scope.ref("item", t) for t in prof if isinstance(t, str)]
                case "skill", list():
                    made["skill"] = [s.lower() for s in prof if isinstance(s, str)]
                case _:
                    scope.notes.unparsed(f"prerequisite proficiency {key}={prof!r}")
        if made:
            out.append(made)
    return out


def _spells(value: Json, out: RuleObj, scope: Scope) -> None:
    ids: list[RuleValue] = []
    pools: list[RuleValue] = []
    for item in value if isinstance(value, list) else []:
        if isinstance(item, str) and item.endswith("#x"):
            # Upstream's marker for "hex spell or a warlock feature that curses".
            _add_text(out, plain("{@spell hex} spell or a warlock feature that curses"))
        elif isinstance(item, str):
            ids.append(scope.ref("spell", item))
        elif (choose := get_str(obj_or_none(item) or {}, "choose")) is not None:
            # The filter often only approximates the requirement ("a Warlock cantrip that
            # deals damage"): its wording is kept as text to confirm.
            if (found := spell_pool(choose, scope.notes)) is not None:
                pools.append(found)
            if summary := get_text(obj_or_none(item) or {}, "entrySummary"):
                _add_text(out, plain(summary))
    if ids:
        out["spells"] = ids
    if pools:
        out["spellPools"] = pools


def _add_text(out: RuleObj, text: str) -> None:
    current = out.get("text")
    texts: list[RuleValue] = [*current] if isinstance(current, list) else []
    texts.append(text)
    out["text"] = texts


def _alternative(group: JsonObj, scope: Scope) -> RuleObj:  # noqa: PLR0912 - one case per key
    out: RuleObj = {}
    spellcasting: list[RuleValue] = []
    for key, value in group.items():
        match key:
            case "level":
                _level(value, out, scope)
            case "ability":
                if abilities := _abilities(value):
                    out["abilities"] = abilities
            case _ if key in SPELLCASTING_KEYS:
                if value is True:
                    spellcasting.append(SPELLCASTING_KEYS[key])
            case "pact" | "patron" if isinstance(value, str):
                out[key] = value.lower()
            case "race":
                out["races"] = _races(value)
            case "background":
                out["backgrounds"] = [
                    n.lower() for b in objects(value) if (n := get_text(b, "name"))
                ]
            case "feat":
                out["feats"] = [scope.ref("feat", uid) for uid in strings_of(value)]
            case "optionalfeature":
                out["optionalFeatures"] = [
                    scope.ref("optfeature", uid) for uid in strings_of(value)
                ]
            case "feature":
                out["features"] = [name.lower() for name in strings_of(value)]
            case "spell":
                _spells(value, out, scope)
            case "proficiency":
                out["proficiencies"] = _proficiencies(value, scope)
            case "campaign":
                out["campaigns"] = [*strings_of(value)]
            case "featCategory":
                out["featCategories"] = [*strings_of(value)]
            case "exclusiveFeatCategory":
                out["exclusiveFeatCategories"] = [*strings_of(value)]
            case "other" if isinstance(value, str):
                _add_text(out, plain(value))
            case "otherSummary" if (summary := obj_or_none(value)) is not None:
                _add_text(
                    out, plain(get_str(summary, "entrySummary") or get_str(summary, "entry") or "")
                )
            case "item":
                for text in strings_of(value):
                    _add_text(out, plain(text))
            case _:
                scope.notes.unparsed(f"prerequisite {key}={value!r}")
    if spellcasting:
        out["spellcasting"] = spellcasting
    return compact(out)


def prerequisites(value: Json, scope: Scope) -> list[RuleValue]:
    """Upstream `prerequisite`: alternatives (any one suffices) whose keys must all hold."""
    return [alt for group in objects(value) if (alt := _alternative(group, scope))]
