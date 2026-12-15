"""Choices that class features hold in a table: item plans, wild shapes (data-format §11.4)."""

import re
from dataclasses import dataclass
from typing import TYPE_CHECKING, Final

from fivee_pipeline.jsonutil import Json, JsonObj, get_text, list_of, strings
from fivee_pipeline.kinds import link_target
from fivee_pipeline.ruledata.common import Scope, filter_parts, plain, pool, tables_in, tags_in
from fivee_pipeline.ruledata.model import RuleObj, RuleRef, RuleValue, compact
lazy from fivee_pipeline.model import Ref

if TYPE_CHECKING:
    from collections.abc import Callable, Iterable

PLANS_COLUMN: Final = "Plans Known"
"""Class table column with the number of plans an artificer knows."""
_PLAN_TABLE: Final = re.compile(r"^Magic Item Plans \(\w+ Level (\d+)\+\)$")
_SHAPE_TABLE: Final = re.compile(r"\bBeast Shapes$")
_LEVEL: Final = re.compile(r"^(\d+)(?:st|nd|rd|th)?$")
_RATINGS: Final = ("0", "1/8", "1/4", "1/2", *(str(n) for n in range(1, 31)))
"""Challenge ratings in order, as the monster facet `cr` writes them."""
_RATING_RANGE: Final = re.compile(r"^\[&([\d/]+);&([\d/]+)\]$")
_ITEM_TYPES: Final = {"potion": "P", "scroll": "SC"}
"""Item types negated in upstream filters → facet code."""
_WHOLE_ITEMS: Final[list[RuleValue]] = ["item", "generic"]
"""Origins that name an item as a book does: not the variants generated from a generic one, nor
the groups whose members are items themselves."""


@dataclass(frozen=True, slots=True)
class FeatureText:
    """A feature's reference and its upstream record."""

    ref: Ref
    record: JsonObj


def with_nested(refs: Iterable[Ref], lookup: Callable[[Ref], JsonObj | None]) -> list[FeatureText]:
    """The features of `refs` and those they embed (`refClassFeature`, `refSubclassFeature`)."""
    out: dict[str, FeatureText] = {}

    def visit(ref: Ref) -> None:
        record = lookup(ref)
        if record is None or ref.id in out:
            return
        out[ref.id] = FeatureText(ref, record)
        for nested in _embedded(record.get("entries")):
            visit(nested)

    for ref in refs:
        visit(ref)
    return [*out.values()]


def _embedded(value: Json) -> list[Ref]:
    if isinstance(value, list):
        return [ref for item in value for ref in _embedded(item)]
    if not isinstance(value, dict):
        return []
    for tag in ("classFeature", "subclassFeature"):
        uid = get_text(value, tag)
        target = link_target(tag, [a.strip() for a in uid.split("|")]) if uid else None
        if target is not None:
            return [target.ref]
    return _embedded(value.get("entries"))


def _filter(markup: str, page: str) -> str | None:
    """The expression of the first `{@filter text|page|key=value|…}` of a cell."""
    for _, args in tags_in(markup, "filter"):
        _, _, rest = args.partition("|")
        target, _, expression = rest.partition("|")
        if target == page:
            return expression
    return None


# --- magic item plans -------------------------------------------------------------------------


def item_pool(expression: str, scope: Scope) -> RuleObj | None:
    """The magic items an upstream item filter selects (`rarity=common|type=!potion;!scroll`)."""
    filters: dict[str, list[RuleValue]] = {"origin": _WHOLE_ITEMS}
    excluded: list[RuleValue] = []
    for key, values in filter_parts(expression).items():
        lowered = [v.lower() for v in values]
        negated = [v.removeprefix("!") for v in lowered if v.startswith("!")]
        match key:
            case _ if not lowered:
                continue
            case "rarity" if not negated:
                filters["rarity"] = [*lowered]
            case "type" if lowered == ["wondrous item"]:
                filters["wondrous"] = [True]
            case "type" if len(negated) == len(lowered) and all(n in _ITEM_TYPES for n in negated):
                excluded = [_ITEM_TYPES[n] for n in negated]
            case "miscellaneous" if lowered == ["!cursed"]:
                filters["curse"] = [False]
            case _:
                scope.notes.unparsed(f"item filter {expression!r}")
                return None
    found = pool("item", **filters)
    if excluded:
        found["not"] = {"type": excluded}
    return found


def _plan_table(table: JsonObj, level: int, scope: Scope) -> RuleObj:
    items: list[RuleValue] = []
    pools: list[RuleValue] = []
    for row in list_of(table.get("rows")):
        cell = next(iter(strings(row)), "")
        if (expression := _filter(cell, "items")) is not None:
            if (found := item_pool(expression, scope)) is not None:
                pools.append(found)
        elif tags := tags_in(cell, "item"):
            items.append(scope.ref("item", tags[0][1]))
        else:
            scope.notes.unparsed(f"magic item plan {plain(cell)!r}")
    return compact({"level": level, "from": items, "pools": pools})


def magic_item_plans(
    features: Iterable[FeatureText], columns: Iterable[RuleValue], scope: Scope
) -> RuleObj:
    """The plan tables of the feature that has them, with the number of plans known by level."""
    known = next(
        (c["values"] for c in columns if isinstance(c, dict) and c.get("label") == PLANS_COLUMN),
        None,
    )
    for feature in features:
        tables: list[RuleValue] = [
            _plan_table(table, int(match[1]), scope)
            for table in tables_in(feature.record.get("entries"))
            if (match := _PLAN_TABLE.match(get_text(table, "caption"))) is not None
        ]
        if tables:
            return compact({"id": RuleRef((feature.ref,)), "known": known, "tables": tables})
    return {}


# --- wild shape -------------------------------------------------------------------------------


def _rating_range(values: list[str]) -> list[RuleValue]:
    """`[&0;&1/4]` (split at its `;`) → every rating in it; empty when it is no such range."""
    match = _RATING_RANGE.match(";".join(values))
    if match is None or not {match[1], match[2]} <= set(_RATINGS):
        return []
    return [*_RATINGS[_RATINGS.index(match[1]) : _RATINGS.index(match[2]) + 1]]


def beast_pool(expression: str, scope: Scope) -> RuleObj | None:
    """The creatures an upstream bestiary filter selects (`challenge rating=[&0;&1/4]|…`)."""
    filters: dict[str, list[RuleValue]] = {}
    excluded: RuleObj = {}
    for key, values in filter_parts(expression).items():
        negated: list[RuleValue] = [v.removeprefix("!") for v in values if v.startswith("!")]
        match key:
            case "challenge rating" if ratings := _rating_range(values):
                filters["cr"] = ratings
            case "type" if not negated:
                filters["type"] = [*values]
            case "speed type" if len(negated) == len(values):
                excluded["speeds"] = negated
            case "miscellaneous" if negated == ["swarm"]:
                excluded["typeTags"] = negated
            case _:
                scope.notes.unparsed(f"bestiary filter {expression!r}")
                return None
    found = pool("monster", **filters)
    if excluded:
        found["not"] = excluded
    return found


def wild_shape(features: Iterable[FeatureText], scope: Scope) -> list[RuleValue]:
    """The "Beast Shapes" table: known forms and eligible creatures from each level on."""
    for feature in features:
        for table in tables_in(feature.record.get("entries")):
            if _SHAPE_TABLE.search(get_text(table, "caption")) is not None:
                labels = [label.lower() for label in strings(table.get("colLabels"))]
                return _shape_steps(table, labels, scope)
    return []


def _shape_steps(table: JsonObj, labels: list[str], scope: Scope) -> list[RuleValue]:
    out: list[RuleValue] = []
    for row in list_of(table.get("rows")):
        cells = strings(row)
        level = _LEVEL.match(cells[0]) if cells else None
        expression = next((e for c in cells if (e := _filter(c, "bestiary")) is not None), None)
        beasts = beast_pool(expression, scope) if expression is not None else None
        if level is None or beasts is None:
            scope.notes.unparsed(f"beast shape {cells!r}")
            continue
        known = cells[labels.index("known forms")] if "known forms" in labels else ""
        out.append(
            compact(
                {
                    "level": int(level[1]),
                    "known": int(known) if known.isdigit() else None,
                    "pool": beasts,
                }
            )
        )
    return out
