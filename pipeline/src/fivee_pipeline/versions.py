"""Expansion of upstream `_versions` into full records (data-format §2.5).

Port of `DataUtil.generic.getVersions` (`js/utils.js:6584`): every version of a record becomes a
`_copy` of that record with `_preserve: {"*": true}`, so it keeps everything it does not change.
A version with `_abstract` and `_implementations` is a template: each implementation fills the
`{{variable}}` placeholders of the abstract and overrides its props. Monsters pass the versions
upstream derives from their variants (`DataUtil.monster.getVersions`) as `extra`.
"""

import re
from dataclasses import dataclass
from typing import Final
lazy from collections.abc import Sequence

from fivee_pipeline.copy_resolver import CopyIssue, apply_copy
from fivee_pipeline.jsonutil import Json, JsonObj, js_number, list_of, obj_or_none
from fivee_pipeline.model import BuildError, Finding

_VARIABLE: Final = re.compile(r"\{\{([^}]+)\}\}")
_SOURCE_LISTS: Final = ("additionalSources", "otherSources", "referenceSources")
_DROPPED: Final = ("_versions", "hasToken", "hasFluff", "hasFluffImages")


@dataclass(frozen=True, slots=True)
class Version:
    """One expanded version: its resolved record and the problems found while applying it."""

    record: JsonObj
    findings: tuple[Finding, ...]


def _expand_copy(version: JsonObj) -> JsonObj:
    """Move `_mod`, `_templates` and `_preserve` under `_copy` (`_getVersions_mutExpandCopy`)."""
    out = {k: v for k, v in version.items() if k not in ("_mod", "_templates", "_preserve")}
    meta: JsonObj = {"_preserve": version.get("_preserve") or {"*": True}}
    if "_mod" in version:
        meta["_mod"] = version["_mod"]
    if "_templates" in version:
        meta["_templates"] = version["_templates"]
    out["_copy"] = meta
    return out


def _fill_variables(value: Json, variables: JsonObj, what: str) -> Json:
    def replace(match: re.Match[str]) -> str:
        name = match[1]
        if name not in variables:
            msg = f"{what}: undefined version variable {{{{{name}}}}}"
            raise BuildError(msg)
        return js_number(variables[name])

    if isinstance(value, str):
        return _VARIABLE.sub(replace, value)
    if isinstance(value, list):
        return [_fill_variables(v, variables, what) for v in value]
    if isinstance(value, dict):
        return {k: _fill_variables(v, variables, what) for k, v in value.items()}
    return value


def _basic(version: JsonObj) -> list[JsonObj]:
    return [_expand_copy(version)]


def _template(version: JsonObj, what: str) -> list[JsonObj]:
    abstract = obj_or_none(version.get("_abstract")) or {}
    out: list[JsonObj] = []
    for implementation in list_of(version.get("_implementations")):
        impl = dict(obj_or_none(implementation) or {})
        variables = obj_or_none(impl.pop("_variables", None)) or {}
        filled = _fill_variables(_expand_copy(abstract), variables, what)
        merged = dict(filled) if isinstance(filled, dict) else {}
        merged.update(impl)
        out.append(merged)
    return out


def _parent_without_versions(parent: JsonObj, version: JsonObj) -> JsonObj:
    clean = {k: v for k, v in parent.items() if k not in _DROPPED}
    for key in _SOURCE_LISTS:
        remaining = [
            ref
            for ref in list_of(clean.get(key))
            if (obj_or_none(ref) or {}).get("source") != version.get("source")
        ]
        if remaining:
            clean[key] = remaining
        else:
            clean.pop(key, None)
    return clean


def expand_versions(
    parent: JsonObj,
    prop: str,
    templates: Sequence[JsonObj] = (),
    extra: Sequence[JsonObj] = (),
) -> list[Version]:
    """The versions of `parent` (a record whose own `_copy` is already resolved).

    `extra` are further raw versions, applied after the parent's own `_versions`. Each result is a
    full record: the parent's props (`_versions`, `hasFluff`, `hasFluffImages` and `hasToken`
    removed) with the version's changes applied. Raises `BuildError` when a version cannot be
    applied at all.
    """
    versions: list[JsonObj] = []
    label = f"{parent.get('name')}|{parent.get('source')}"
    for version in (*list_of(parent.get("_versions")), *extra):
        obj = obj_or_none(version)
        if obj is None:
            continue
        if obj_or_none(obj.get("_abstract")) is not None and list_of(obj.get("_implementations")):
            versions.extend(_template(obj, f"{label} _versions"))
        else:
            versions.extend(_basic(obj))
    out: list[Version] = []
    for version in versions:
        resolved, issues = apply_copy(
            _parent_without_versions(parent, version), version, prop, templates
        )
        fatal = [i for i in issues if i.fatal]
        if resolved is None or fatal:
            lines = "; ".join(i.detail for i in fatal)
            msg = f"{label}: version {version.get('name')!r} cannot be applied: {lines}"
            raise BuildError(msg)
        out.append(Version(resolved, _findings(issues)))
    return out


def _findings(issues: Sequence[CopyIssue]) -> tuple[Finding, ...]:
    return tuple(i.finding() for i in issues if not i.fatal)
