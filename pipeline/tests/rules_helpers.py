"""Helpers of the rules data tests: run a kind's builder on a fixture record."""

lazy from collections.abc import Callable

from fivee_pipeline.jsonutil import Json, JsonObj, as_obj
from fivee_pipeline.ruledata.common import rules_of
from fivee_pipeline.ruledata.model import resolve_rules
lazy from fivee_pipeline.model import Edition, Finding
lazy from fivee_pipeline.ruledata.common import Scope
lazy from fivee_pipeline.ruledata.model import RuleObj


def plain_rules(
    build: Callable[[JsonObj, Scope], RuleObj], record: JsonObj, edition: Edition
) -> tuple[dict[str, Json], tuple[Finding, ...]]:
    """The rules of `record` as JSON (every reference written as its fallback id)."""
    rules, findings = rules_of(build, record, edition)
    resolved, _ = resolve_rules(rules or {}, lambda _ref: None)
    return resolved, findings


def at(value: Json, *path: str | int) -> Json:
    """The JSON value at `path` (object keys and list indexes); fails on a wrong shape."""
    for key in path:
        if isinstance(key, int):
            if not isinstance(value, list):
                msg = f"expected a list at {key}, got {value!r}"
                raise TypeError(msg)
            value = value[key]
        else:
            value = as_obj(value, key)[key]
    return value


def items_at(value: Json, *path: str | int) -> list[Json]:
    """The JSON list at `path`; fails when it is not a list."""
    found = at(value, *path)
    if not isinstance(found, list):
        msg = f"expected a list at {path}, got {found!r}"
        raise TypeError(msg)
    return found
