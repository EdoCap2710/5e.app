"""Upstream `_copy` resolution with `_mod`, `_templates` and `_preserve` (data-format §2.5, §9).

A port of `DataUtil.generic._pMergeCopy` and `DataUtil.generic.copyApplier` (`js/utils.js`
5653-6375 at v2.42.0) and of the template variable resolver
`DataUtil.generic.variableResolver` (`js/utils.js:6386`).

API (pure functions; inputs are never mutated):

- `resolve_copies(records, prop, *, templates=(), lookup=()) -> CopyResult` resolves every
  `_copy` in `records`: all records of one upstream array (`prop`, e.g. `"monster"`,
  `"monsterFluff"`, `"race"`, `"subrace"`, `"background"`, `"item"`) from every file, in load
  order, so copies across files resolve. Chains are followed (a parent is resolved before its
  copies), cycles and missing targets are detected.

  - `prop` selects the identity fields that find a copy target (`IDENTITY_FIELDS`, default
    name + source; `source` falls back to `inherits.source` like `SourceUtil.getEntitySource`)
    and the props a copy only inherits when its `_preserve` names them (`PRESERVE_BASE`,
    `PRESERVE_BY_PROP`). Matching is case-insensitive; the first record with an identity wins.
  - `templates`: the raw `<prop>Template` records (`monsterTemplate`/`legendaryGroupTemplate`
    from `bestiary/template.json`) used by `_copy._templates`; their own `_copy`s are resolved
    first.
  - `lookup`: extra records that may be copied from but are not returned.

- `CopyResult.records`: the input records in order, copies resolved. A resolved record has no
  `_copy`, gains `_isCopy: true` and, if templates were applied, `_copy_templates` (as
  upstream). A record that is not a copy is returned as is. A `null` prop of the copy deletes
  the inherited one; a `null` set by `setProp` stays `null` (treat it as absent).
- `CopyResult.raise_on_fatal()`: raises `BuildError` when a copy could not be resolved at all
  (target missing, cycle, unknown template). Those records are left out of `records`.
- `CopyResult.findings_for(record)`: the non-fatal `unresolved_copy` findings (§7) of one output
  record — a `_mod` that could not be applied (upstream would throw), an unknown mode, an
  unknown `<$variable$>` (left verbatim), an unsupported `_copy` key such as the legacy
  `_trait` — to add to that record's entry findings.
- `apply_copy(parent, copier, prop, templates=())` applies one `_copy` to an already resolved
  parent; meant for `_versions`, which upstream expands into a `_copy` of the base record with
  `_preserve: {"*": true}`.

Example::

    templates = records(files, "monsterTemplate")
    result = resolve_copies(records(files, "monster"), "monster", templates=templates)
    result.raise_on_fatal()
    for record in result.records:
        entry = build_record(record)
        entry = replace(entry, findings=(*entry.findings, *result.findings_for(record)))

Every `_mod` mode upstream implements is supported: `remove` (bare string), `appendStr`,
`replaceName`, `replaceTxt`, `prependArr`, `appendArr`, `replaceArr`, `replaceOrAppendArr`,
`appendIfNotExistsArr`, `insertArr`, `removeArr`, `renameArr`, `calculateProp`,
`scalarAddProp`, `scalarMultProp`, `setProp`, `prefixSuffixStringProp`, and the creature modes
`addSenses`, `addSaves`, `addSkills`, `addAllSaves`, `addAllSkills`, `addSpells`,
`replaceSpells`, `removeSpells`, `maxSize`, `scalarMultXp`, `scalarAddHit`, `scalarAddDc`.
Mod targets: a prop path (`"trait"`, `"inherits.entries"`), `"_"` (the record itself) and `"*"`
(every prop of `COPY_ENTRY_PROPS`); `"_"` and `"*"` are applied last.
"""

import math
import re
from dataclasses import dataclass
from typing import Final
lazy from collections.abc import Callable, Iterable, Mapping, Sequence

from fivee_pipeline.jsonutil import Json, JsonObj, list_of, number_text, obj_or_none
from fivee_pipeline.model import BuildError, Finding
from fivee_pipeline.tags import split_by_tags

COPY_ISSUE: Final = "unresolved_copy"
"""Report issue type (§7) of every problem found while resolving copies."""

PRESERVE_BASE: Final = frozenset(
    {
        "page",
        "otherSources",
        "referenceSources",
        "srd",
        "srd52",
        "basicRules",
        "basicRules2024",
        "reprintedAs",
        "hasFluff",
        "hasFluffImages",
        "hasToken",
        "tokenCredit",
        "tokenCustom",
        "foundryTokenScale",
        "altArt",
        "_versions",
    }
)
"""Props inherited only when `_preserve`d (`DataUtil.generic._MERGE_REQUIRES_PRESERVE_BASE`)."""

_ITEM_PRESERVE: Final = frozenset({"lootTables", "tier"})
PRESERVE_BY_PROP: Final[Mapping[str, frozenset[str]]] = {
    "monster": frozenset(
        {
            "legendaryGroup",
            "environment",
            "soundClip",
            "altArt",
            "variant",
            "dragonCastingColor",
            "familiar",
        }
    ),
    "item": _ITEM_PRESERVE,
    "itemGroup": _ITEM_PRESERVE,
    "magicvariant": _ITEM_PRESERVE,
}
"""Extra preserve-only props per upstream array (`DataUtil.<prop>._MERGE_REQUIRES_PRESERVE`)."""

COPY_ENTRY_PROPS: Final = (
    "action",
    "bonus",
    "reaction",
    "trait",
    "legendary",
    "mythic",
    "variant",
    "spellcasting",
    "actionHeader",
    "bonusHeader",
    "reactionHeader",
    "legendaryHeader",
    "mythicHeader",
)
"""Props a `"*"` mod applies to (`DataUtil.generic.COPY_ENTRY_PROPS`)."""

type IdentityFields = tuple[tuple[str, ...], ...]
"""Fields identifying a record; each field lists alternatives tried in order."""

DEFAULT_IDENTITY: Final[IdentityFields] = (("name",), ("source",))
IDENTITY_FIELDS: Final[Mapping[str, IdentityFields]] = {
    "deity": (("name",), ("pantheon",), ("source",)),
    "subrace": (("name",), ("raceName",), ("source",)),
    "subclass": (("className",), ("classSource",), ("shortName", "name"), ("source",)),
    "subclassFluff": (("className",), ("classSource",), ("shortName", "name"), ("source",)),
    "classFeature": (("name",), ("className",), ("classSource",), ("level",), ("source",)),
    "subclassFeature": (
        ("name",),
        ("className",),
        ("classSource",),
        ("subclassShortName",),
        ("subclassSource",),
        ("level",),
        ("source",),
    ),
    "raceFeature": (("name",), ("raceName",), ("raceSource",), ("source",)),
    "itemType": (("abbreviation",), ("source",)),
    "itemProperty": (("abbreviation",), ("source",)),
}
"""Identity fields per upstream array, from `UrlUtil.URL_TO_HASH_BUILDER`."""

_KNOWN_COPY_KEYS: Final = frozenset({"_mod", "_templates", "_preserve"})


# region Results


@dataclass(frozen=True, slots=True)
class CopyIssue:
    """A problem found while resolving the copy identified by `uid` (`name|source`, …)."""

    uid: str
    detail: str
    fatal: bool = False

    def finding(self) -> Finding:
        """The report line of this issue."""
        return Finding(COPY_ISSUE, self.detail)


@dataclass(frozen=True, slots=True)
class CopyResult:
    """Resolved records of one upstream array and the issues found."""

    prop: str
    records: list[JsonObj]
    issues: tuple[CopyIssue, ...]

    @property
    def fatal(self) -> tuple[CopyIssue, ...]:
        """Issues that left a record out of `records`."""
        return tuple(i for i in self.issues if i.fatal)

    def raise_on_fatal(self) -> None:
        """Raise `BuildError` listing every copy that could not be resolved."""
        fatal = self.fatal
        if fatal:
            lines = "; ".join(f"{i.uid}: {i.detail}" for i in fatal[:20])
            msg = f"unresolved {self.prop} _copy ({len(fatal)}): {lines}"
            raise BuildError(msg)

    def findings_for(self, record: JsonObj) -> tuple[Finding, ...]:
        """Non-fatal findings of one output record."""
        uid = record_uid(record, self.prop)
        return tuple(i.finding() for i in self.issues if i.uid == uid and not i.fatal)


class ModError(Exception):
    """A `_mod`, template or variable that cannot be applied (upstream throws)."""


# endregion
# region Resolution


def _js_string(value: Json) -> str:
    """`String(value)` as JavaScript formats JSON values."""
    match value:
        case None:
            return "null"
        case bool():
            return "true" if value else "false"
        case int() | float():
            return _number_string(value)
        case str():
            return value
        case _:
            return "[object]"


def _field(record: JsonObj, names: tuple[str, ...]) -> str:
    """First non-empty field of `names` (`source` falls back to `inherits.source`)."""
    for name in names:
        value = record.get(name)
        if value is None and name == "source":
            value = (obj_or_none(record.get("inherits")) or {}).get("source")
        if value is not None and value not in ("", False):
            return _js_string(value)
    return ""


def record_uid(record: JsonObj, prop: str) -> str:
    """Identity of a record or of a `_copy` object (`Name|SOURCE`, more parts for some props)."""
    fields = IDENTITY_FIELDS.get(prop, DEFAULT_IDENTITY)
    return "|".join(_field(record, names) for names in fields)


def _identity(record: JsonObj, prop: str) -> str:
    return record_uid(record, prop).lower()


def resolve_copies(
    records: Sequence[JsonObj],
    prop: str,
    *,
    templates: Sequence[JsonObj] = (),
    lookup: Sequence[JsonObj] = (),
) -> CopyResult:
    """Resolve every `_copy` of `records` (see the module docstring)."""
    template_result = (
        resolve_copies(templates, f"{prop}Template") if templates else CopyResult(prop, [], ())
    )
    resolver = _Resolver(prop, [*records, *lookup], template_result.records)
    out: list[JsonObj] = []
    issues: list[CopyIssue] = list(template_result.issues)
    for index in range(len(records)):
        resolved = resolver.resolve(index, ())
        issues.extend(resolver.issues.get(index, ()))
        if resolved is not None:
            out.append(resolved)
    return CopyResult(prop, out, tuple(issues))


class _Resolver:
    """Memoized resolution of the copies of one pool of records."""

    def __init__(self, prop: str, pool: list[JsonObj], templates: Sequence[JsonObj]) -> None:
        self.prop = prop
        self.pool = pool
        self.templates = templates
        self.index: dict[str, int] = {}
        for i, record in enumerate(pool):
            self.index.setdefault(_identity(record, prop), i)
        self.done: dict[int, JsonObj | None] = {}
        self.issues: dict[int, tuple[CopyIssue, ...]] = {}

    def _fail(self, i: int, detail: str) -> None:
        self.done[i] = None
        self.issues[i] = (CopyIssue(record_uid(self.pool[i], self.prop), detail, fatal=True),)

    def resolve(self, i: int, stack: tuple[int, ...]) -> JsonObj | None:
        """The resolved record at pool index `i`, or None if its copy cannot be resolved."""
        if i in self.done:
            return self.done[i]
        record = self.pool[i]
        meta = obj_or_none(record.get("_copy"))
        if meta is None:
            self.done[i] = record
            return record
        target = _identity(meta, self.prop)
        parent_index = self.index.get(target)
        if target == _identity(record, self.prop):
            self._fail(i, "_copy references itself")
        elif parent_index is None:
            self._fail(i, f"_copy target not found: {record_uid(meta, self.prop)}")
        elif parent_index in (*stack, i):
            names = [record_uid(self.pool[j], self.prop) for j in (*stack, i, parent_index)]
            self._fail(i, f"_copy cycle: {' -> '.join(names)}")
        else:
            parent = self.resolve(parent_index, (*stack, i))
            if parent is None:
                self._fail(i, f"_copy target unresolved: {record_uid(meta, self.prop)}")
            else:
                resolved, issues = apply_copy(parent, record, self.prop, self.templates)
                self.done[i] = resolved
                self.issues[i] = issues
        return self.done[i]


def apply_copy(
    parent: JsonObj, copier: JsonObj, prop: str, templates: Sequence[JsonObj] = ()
) -> tuple[JsonObj | None, tuple[CopyIssue, ...]]:
    """Apply `copier["_copy"]` to `parent` (resolved); None if the copy cannot be applied.

    Port of `DataUtil.generic.copyApplier.getCopy`. `templates` must already be resolved.
    """
    copy_to = _clone_obj(copier)
    copy_from = _clone_obj(parent)
    meta = obj_or_none(copy_to.get("_copy")) or {}
    problems: list[tuple[str, bool]] = [
        (f"unsupported _copy key {key!r}", False)
        for key in meta
        if key.startswith("_") and key not in _KNOWN_COPY_KEYS
    ]
    mods = _normalise_mods(meta.get("_mod"))
    applied: list[JsonObj] = []
    template_refs = list_of(meta.get("_templates"))
    for ref in template_refs:
        template = _find_template(ref, templates)
        if template is None:
            problems.append((f"_copy template not found: {_ref_text(ref)}", True))
            continue
        applied.append(template)
        apply_obj = obj_or_none(template.get("apply")) or {}
        for key, infos in _normalise_mods(apply_obj.get("_mod")).items():
            mods[key] = [*mods.get(key, []), *infos]
    if any(fatal for _, fatal in problems):
        uid = record_uid(copier, prop)
        return None, tuple(CopyIssue(uid, detail, fatal) for detail, fatal in problems)
    if template_refs:
        copy_to["_copy_templates"] = [
            {"name": ref.get("name"), "source": ref.get("source")}
            for ref in template_refs
            if isinstance(ref, dict)
        ]
    own_keys = set(copy_to)
    _inherit(copy_to, copy_from, prop, obj_or_none(meta.get("_preserve")) or {})
    for template in applied:
        root = obj_or_none((obj_or_none(template.get("apply")) or {}).get("_root")) or {}
        for key, value in root.items():
            if key not in own_keys:
                copy_to[key] = _clone(value)
    resolved_mods: dict[str, list[Json]] = {}
    for key, infos in mods.items():
        resolved, variable_problems = resolve_variables(infos, copy_to)
        resolved_mods[key] = resolved if isinstance(resolved, list) else []
        problems.extend((p, False) for p in variable_problems)
    for key in sorted(resolved_mods, key=_prop_order):
        problems.extend((p, False) for p in _apply_mods(copy_to, key, resolved_mods[key]))
    copy_to["_isCopy"] = True
    copy_to.pop("_copy", None)
    uid = record_uid(copy_to, prop)
    return copy_to, tuple(CopyIssue(uid, detail, fatal) for detail, fatal in problems)


def _ref_text(ref: Json) -> str:
    obj = obj_or_none(ref) or {}
    return f"{_field(obj, ('name',))}|{_field(obj, ('source',))}"


def _find_template(ref: Json, templates: Sequence[JsonObj]) -> JsonObj | None:
    """A deep copy of the template named by `ref` (case-insensitive name and source)."""
    obj = obj_or_none(ref) or {}
    name = _field(obj, ("name",)).lower().strip()
    source = _field(obj, ("source",)).lower().strip()
    for template in templates:
        if (
            _field(template, ("name",)).lower().strip() == name
            and _field(template, ("source",)).lower().strip() == source
        ):
            return _clone_obj(template)
    return None


def _normalise_mods(value: Json) -> dict[str, list[Json]]:
    """`_mod` with every value turned into a list (`copyApplier._normaliseMods`)."""
    mods = obj_or_none(value) or {}
    return {key: _clone_list(v) if isinstance(v, list) else [_clone(v)] for key, v in mods.items()}


def _inherit(copy_to: JsonObj, copy_from: JsonObj, prop: str, preserve: Mapping[str, Json]) -> None:
    """Copy the parent's props the copy does not set; a `null` prop deletes the inherited one."""
    preserve_only = PRESERVE_BASE | PRESERVE_BY_PROP.get(prop, frozenset())
    keep_all = _truthy(preserve.get("*"))
    for key, value in copy_from.items():
        if key in copy_to and copy_to[key] is None:
            del copy_to[key]
        elif key not in copy_to and (
            key not in preserve_only or keep_all or _truthy(preserve.get(key))
        ):
            copy_to[key] = value


_PROPS_TAIL: Final = ("_", "*")


def _prop_order(key: str) -> int:
    """Sort key putting `"_"` and then `"*"` after every other mod target (stable)."""
    return _PROPS_TAIL.index(key) if key in _PROPS_TAIL else -1


# endregion
# region JSON helpers


def _clone(value: Json) -> Json:
    """Deep copy of a JSON value."""
    if isinstance(value, dict):
        return _clone_obj(value)
    if isinstance(value, list):
        return _clone_list(value)
    return value


def _clone_obj(value: JsonObj) -> JsonObj:
    return {k: _clone(v) for k, v in value.items()}


def _clone_list(value: list[Json]) -> list[Json]:
    return [_clone(v) for v in value]


def _truthy(value: Json) -> bool:
    """JavaScript truthiness of a JSON value."""
    if isinstance(value, list | dict):
        return True
    return bool(value)


def _json_equal(a: Json, b: Json) -> bool:
    """`CollectionUtil.deepEquals` for JSON values (booleans never equal numbers)."""
    if isinstance(a, bool) or isinstance(b, bool):
        return isinstance(a, bool) and isinstance(b, bool) and a == b
    if isinstance(a, dict) and isinstance(b, dict):
        return a.keys() == b.keys() and all(_json_equal(a[k], b[k]) for k in a)
    if isinstance(a, list) and isinstance(b, list):
        return len(a) == len(b) and all(_json_equal(x, y) for x, y in zip(a, b, strict=True))
    if isinstance(a, dict | list) or isinstance(b, dict | list):
        return False
    return a == b


def _strict_equal(a: Json, b: Json) -> bool:
    """JavaScript `===` on JSON values (objects and arrays are never equal: no shared identity)."""
    if isinstance(a, dict | list) or isinstance(b, dict | list):
        return False
    if isinstance(a, bool) or isinstance(b, bool):
        return isinstance(a, bool) and isinstance(b, bool) and a == b
    return a == b


def _get(obj: JsonObj, path: Sequence[str]) -> Json:
    """`MiscUtil.get`: the value at `path`, or None when any step is missing."""
    current: Json = obj
    for part in path:
        if isinstance(current, dict):
            current = current.get(part)
        elif isinstance(current, list) and part.isdigit() and int(part) < len(current):
            current = current[int(part)]
        else:
            return None
        if current is None:
            return None
    return current


def _set(obj: JsonObj, path: Sequence[str], value: Json) -> None:
    """`MiscUtil.set`: set the value at `path`, creating (or replacing falsy) intermediates."""
    if not path:
        return
    current = obj
    for part in path[:-1]:
        nxt = current.get(part)
        if not isinstance(nxt, dict):
            if _truthy(nxt):
                msg = f"cannot set {'.'.join(path)}: {part!r} is not an object"
                raise ModError(msg)
            nxt = {}
            current[part] = nxt
        current = nxt
    current[path[-1]] = value


def _delete(obj: JsonObj, path: Sequence[str]) -> None:
    """`MiscUtil.delete`: remove the last key of `path` if its parent exists."""
    parent = _get(obj, path[:-1]) if len(path) > 1 else obj
    if isinstance(parent, dict):
        parent.pop(path[-1], None)


def _walk_strings(value: Json, fn: Callable[[str], str]) -> Json:
    """Apply `fn` to every string value, recursively (`MiscUtil.getWalker().walk`)."""
    if isinstance(value, str):
        return fn(value)
    if isinstance(value, list):
        return [_walk_strings(v, fn) for v in value]
    if isinstance(value, dict):
        return {k: _walk_strings(v, fn) for k, v in value.items()}
    return value


def _items(info: JsonObj, key: str) -> list[Json]:
    """`_doEnsureArray`: `info[key]` as a list (a single value is wrapped), deep-copied."""
    value = info.get(key)
    return _clone_list(value) if isinstance(value, list) else [_clone(value)]


def _require_list(value: Json, what: str) -> list[Json]:
    if not isinstance(value, list):
        msg = f"{what} is not an array"
        raise ModError(msg)
    return value


def _require_obj(value: Json, what: str) -> JsonObj:
    if not isinstance(value, dict):
        msg = f"{what} is not an object"
        raise ModError(msg)
    return value


def _number(value: Json) -> float:
    """JavaScript `Number(value)` for JSON values (NaN when not numeric)."""
    if value is None or isinstance(value, bool | int | float):
        return float(value or 0)
    if not isinstance(value, str):
        return math.nan
    text = value.strip()
    try:
        return float(text) if text else 0.0
    except ValueError:
        return math.nan


def _json_number(value: float) -> int | float:
    """A computed number as JSON stores it (integral values become ints, like JS)."""
    if math.isfinite(value) and value.is_integer():
        return int(value)
    return value


def _number_string(value: float) -> str:
    """`String(number)` as JavaScript formats it."""
    if math.isnan(value):
        return "NaN"
    if math.isinf(value):
        return "Infinity" if value > 0 else "-Infinity"
    return number_text(_json_number(value))


# endregion
# region Regular expressions and text


_JS_FLAGS: Final = {"i": re.IGNORECASE, "m": re.MULTILINE, "s": re.DOTALL, "g": 0, "u": 0}


def js_regex(pattern: str, flags: str = "") -> re.Pattern[str]:
    """Compile a JavaScript regular expression (`new RegExp(pattern, flags)`) for Python.

    Named groups become `(?P<name>…)`; without the `m` flag a bare `$` only matches at the very
    end, as in JavaScript.
    """
    py_flags = 0
    for flag in flags:
        if flag not in _JS_FLAGS:
            msg = f"unsupported regular expression flag {flag!r}"
            raise ModError(msg)
        py_flags |= _JS_FLAGS[flag]
    out: list[str] = []
    in_class = False
    i = 0
    while i < len(pattern):
        char = pattern[i]
        if char == "\\":
            out.append(pattern[i : i + 2])
            i += 2
            continue
        if char == "[":
            in_class = True
        elif char == "]":
            in_class = False
        elif not in_class and pattern.startswith("(?<", i) and pattern[i + 3 : i + 4] not in "=!":
            out.append("(?P<")
            i += 3
            continue
        elif char == "$" and not in_class and "m" not in flags:
            out.append(r"\Z")
            i += 1
            continue
        out.append(char)
        i += 1
    try:
        return re.compile("".join(out), py_flags)
    except re.error as e:
        msg = f"invalid regular expression {pattern!r}: {e}"
        raise ModError(msg) from e


_REPLACEMENT_TOKEN: Final = re.compile(r"\$(\$|&|`|'|\d{1,2}|<[^>]*>)")


def js_replace(regex: re.Pattern[str], replacement: str, text: str) -> str:
    """`text.replace(globalRegex, replacement)` with JavaScript `$` replacement patterns."""

    def expand(match: re.Match[str]) -> str:
        def group(ref: int | str) -> str:
            value = match.group(ref)
            return value if isinstance(value, str) else ""

        def token(t: re.Match[str]) -> str:
            code = str(t.group(1))
            fixed = {
                "$": "$",
                "&": group(0),
                "`": match.string[: match.start()],
                "'": match.string[match.end() :],
            }
            if code in fixed:
                out = fixed[code]
            elif code.startswith("<"):
                name = code[1:-1]
                literal = not regex.groupindex
                out = (
                    str(t.group(0)) if literal else group(name) if name in regex.groupindex else ""
                )
            elif 1 <= int(code) <= regex.groups:
                out = group(int(code))
            elif len(code) > 1 and 1 <= int(code[0]) <= regex.groups:
                out = group(int(code[0])) + code[1:]
            else:
                out = str(t.group(0))
            return out

        return _REPLACEMENT_TOKEN.sub(token, replacement)

    return regex.sub(expand, text)


def _replace_text(
    regex: re.Pattern[str], replacement: str, tag_insensitive: bool
) -> Callable[[str], str]:
    """`_doReplaceStringHandler`: replace outside `{@tags}` unless `tag_insensitive`."""

    def handler(text: str) -> str:
        if tag_insensitive:
            return js_replace(regex, replacement, text)
        return "".join(
            part if part.startswith("{@") else js_replace(regex, replacement, part)
            for part in split_by_tags(text)
        )

    return handler


_TITLE_LOWER_WORDS: Final = (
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
)
_TITLE_UPPER_WORDS: Final = (
    "Id",
    "Tv",
    "Dm",
    "Ok",
    "Npc",
    "Pc",
    "Tpk",
    "Wip",
    "Dc",
    "D&d",
    "Ac",
    "Hp",
)
_TITLE_UPPER_PLURAL: Final = ("Ids", "Tvs", "Dms", "Oks", "Npcs", "Pcs", "Tpks", "Wips", "Dcs")
_TITLE_INITIAL: Final = re.compile(r"(?<!{[@=])(\b\w+[^-—\s/|]*) *", re.ASCII)
_TITLE_LOWER: Final = re.compile(
    rf"\s({'|'.join(_TITLE_LOWER_WORDS)})(?=\s)", re.IGNORECASE | re.ASCII
)
_TITLE_UPPER: Final = re.compile(rf"\b({'|'.join(_TITLE_UPPER_WORDS)})\b", re.ASCII)
_TITLE_UPPER_PLURAL_RE: Final = re.compile(rf"\b({'|'.join(_TITLE_UPPER_PLURAL)})\b", re.ASCII)
_TITLE_COMPOUND: Final = re.compile(r"([a-z]-(?:Like|Kreen|Toa))")
_TITLE_POST_PUNCT: Final = re.compile(r"([;:?!.])(\s*)(\S)")


def title_case(text: str) -> str:
    """Upstream `StrUtil.toTitleCase`."""
    out = _TITLE_INITIAL.sub(lambda m: m[0][0].upper() + m[0][1:].lower(), text)
    out = _TITLE_LOWER.sub(lambda m: m[0].lower(), out)
    out = _TITLE_UPPER.sub(lambda m: m[0].upper(), out)
    out = _TITLE_UPPER_PLURAL_RE.sub(lambda m: m[0][:-1].upper() + m[0][-1:].lower(), out)
    out = _TITLE_COMPOUND.sub(lambda m: m[0].lower(), out)
    return _TITLE_POST_PUNCT.sub(lambda m: m[1] + m[2] + m[3].upper(), out)


_DRAGON_AGE: Final = re.compile(
    r"(?:adult|ancient|young) \w+ (dragon|dracolich)", re.IGNORECASE | re.ASCII
)


def short_name(creature: JsonObj, *, title: bool = False) -> str:
    """Upstream `Renderer.monster.getShortName` (`the bandit`, `The Bandit` when `title`)."""
    name = _field(creature, ("name",))
    named = _truthy(creature.get("isNamedCreature"))
    prefix = "" if named else ("The " if title else "the ")
    short = creature.get("shortName")
    if short is True:
        return f"{prefix}{name}"
    if isinstance(short, str) and short:
        if not prefix and title:
            return title_case(short)
        return f"{prefix}{short if named else short.lower()}"
    base = _DRAGON_AGE.sub(r"\1", name.split(",")[0])
    return f"{prefix}{base.split(' ')[0] if named else base.lower()}"


# endregion
# region Creature math


ABILITIES: Final = ("str", "dex", "con", "int", "wis", "cha")
SIZES: Final = ("T", "S", "M", "L", "H", "G", "V")
SKILL_ABILITY: Final[Mapping[str, str]] = {
    "athletics": "str",
    "acrobatics": "dex",
    "sleight of hand": "dex",
    "stealth": "dex",
    "arcana": "int",
    "history": "int",
    "investigation": "int",
    "nature": "int",
    "religion": "int",
    "animal handling": "wis",
    "insight": "wis",
    "medicine": "wis",
    "perception": "wis",
    "survival": "wis",
    "deception": "cha",
    "intimidation": "cha",
    "performance": "cha",
    "persuasion": "cha",
}
_CR_XP: Final[Mapping[str, int]] = {
    "0": 10,
    "1/8": 25,
    "1/4": 50,
    "1/2": 100,
    "1": 200,
    "2": 450,
    "3": 700,
    "4": 1100,
    "5": 1800,
    "6": 2300,
    "7": 2900,
    "8": 3900,
    "9": 5000,
    "10": 5900,
    "11": 7200,
    "12": 8400,
    "13": 10000,
    "14": 11500,
    "15": 13000,
    "16": 15000,
    "17": 18000,
    "18": 20000,
    "19": 22000,
    "20": 25000,
    "21": 33000,
    "22": 41000,
    "23": 50000,
    "24": 62000,
    "25": 75000,
    "26": 90000,
    "27": 105000,
    "28": 120000,
    "29": 135000,
    "30": 155000,
}
"""`Parser.XP_CHART_ALT`."""
_SIZE_MULT: Final[Mapping[str, int]] = {"L": 2, "H": 3, "G": 4}
_SPELL_USES_MAX: Final = 99
_SPELL_USE_KEYS: Final = frozenset(
    {str(n) for n in range(1, _SPELL_USES_MAX + 1)}
    | {f"{n}e" for n in range(1, _SPELL_USES_MAX + 1)}
)
"""`VeCt.SPELL_USES_KEYS` and `SPELL_USES_KEYS_EACH`."""


def ability_mod(score: float) -> float:
    """`Parser.getAbilityModNumber` (NaN stays NaN)."""
    return math.floor((score - 10) / 2) if math.isfinite(score) else math.nan


def _cr_number(cr: Json) -> float | None:
    """`Parser.crToNumber`: CR as a number, `inf` if unknown, None if custom."""
    if isinstance(cr, dict):
        inner = cr.get("cr")
        return _cr_number(inner) if _truthy(inner) else None
    if cr is None or cr in ("Unknown", "\u2014"):
        return math.inf
    parts = [p for p in cr.strip().split("/") if p] if isinstance(cr, str) else []
    numbers = [_number(p) for p in parts]
    if not numbers or len(numbers) > 2 or math.isnan(numbers[0]):  # noqa: PLR2004 - a / b
        return None
    return numbers[0] / numbers[1] if len(numbers) == 2 else numbers[0]  # noqa: PLR2004


def proficiency_bonus(cr: Json) -> int:
    """`Parser.crToPb`; unknown CR is 0 and a custom CR counts as 0 (`null` in arithmetic)."""
    number = _cr_number(cr)
    if number is None or math.isnan(number) or number < 0:
        return 0
    if math.isinf(number):
        return 0
    if number < 5:  # noqa: PLR2004
        return 2
    return math.ceil(number / 4) + 1


def _cr_xp(cr: Json) -> int | float | None:
    """`Parser.crToXpNumber`."""
    if isinstance(cr, dict):
        xp = cr.get("xp")
        if _truthy(xp) and isinstance(xp, int | float) and not isinstance(xp, bool):
            return xp
        inner = cr.get("cr") if _truthy(cr.get("cr")) else None
        return _CR_XP.get(inner) if isinstance(inner, str) else None
    return _CR_XP.get(cr) if isinstance(cr, str) else None


def _ability_score(creature: JsonObj, ability: str) -> float:
    score = _number(creature.get(ability)) if creature.get(ability) is not None else math.nan
    if math.isnan(score):
        msg = f"ability score {ability!r} is not a number"
        raise ModError(msg)
    return score


def _signed(total: float) -> Json:
    """`total >= 0 ? "+N" : N` as upstream writes bonuses."""
    return f"+{_number_string(total)}" if total >= 0 else _json_number(total)


_MATH_CLEAN: Final = re.compile(r"[^-+/*0-9.,]+")
_MATH_TOKEN: Final = re.compile(r"\d+\.?\d*|\.\d+|[-+*/]")


def eval_math(expression: str) -> float:
    """Evaluate `getCleanMathExpression(expression)` like JavaScript `eval` would."""
    clean = _MATH_CLEAN.sub("", expression)
    if "++" in clean or "--" in clean:
        msg = f"invalid expression {expression!r}"
        raise ModError(msg)
    result = math.nan
    for part in clean.split(","):
        result = _eval_sum(part, expression)
    return result


def _eval_sum(text: str, original: str) -> float:
    tokens = _MATH_TOKEN.findall(text)
    if "".join(tokens) != text or not tokens:
        msg = f"invalid expression {original!r}"
        raise ModError(msg)
    pos = 0

    def unary() -> float:
        nonlocal pos
        if pos >= len(tokens):
            msg = f"invalid expression {original!r}"
            raise ModError(msg)
        current = tokens[pos]
        pos += 1
        if current == "-":
            return -unary()
        if current == "+":
            return unary()
        if current in "*/":
            msg = f"invalid expression {original!r}"
            raise ModError(msg)
        return float(current)

    def product() -> float:
        nonlocal pos
        value = unary()
        while pos < len(tokens) and tokens[pos] in "*/":
            op = tokens[pos]
            pos += 1
            right = unary()
            if op == "*":
                value *= right
            elif right == 0:
                value = math.nan if value == 0 else math.copysign(math.inf, value)
            else:
                value /= right
        return value

    value = product()
    while pos < len(tokens):
        op = tokens[pos]
        pos += 1
        right = product()
        value = value + right if op == "+" else value - right
    return value


def _size_mult(creature: JsonObj) -> int:
    sizes = list_of(creature.get("size"))
    size = sizes[0] if sizes and isinstance(sizes[0], str) and sizes[0] else "M"
    return _SIZE_MULT.get(size, 1)


# endregion
# region Template variables

_VARIABLE: Final = re.compile(r"<\$([^$]+)\$>")


def _ability_detail(creature: JsonObj, detail: str) -> float:
    """Modifier of the ability named by a variable detail (`_ResolverAbilityScore`)."""
    if detail not in ABILITIES:
        msg = f"unknown ability score {detail!r}"
        raise ModError(msg)
    return ability_mod(_ability_score(creature, detail))


def _var_dc(creature: JsonObj, detail: str) -> str:
    mod = _ability_detail(creature, detail)
    return _number_string(8 + mod + proficiency_bonus(creature.get("cr")))


def _var_to_hit(creature: JsonObj, detail: str) -> str:
    mod = _ability_detail(creature, detail)
    return _js_string(_signed(proficiency_bonus(creature.get("cr")) + mod))


def _var_damage_mod(creature: JsonObj, detail: str) -> str:
    mod = _ability_detail(creature, detail)
    if mod == 0:
        return ""
    return f" + {_number_string(mod)}" if mod > 0 else f" - {_number_string(-mod)}"


def _var_damage_avg(creature: JsonObj, detail: str) -> str:
    text = re.sub(
        r"\b(str|dex|con|int|wis|cha)\b",
        lambda m: _number_string(ability_mod(_ability_score(creature, m[0]))),
        detail,
        flags=re.IGNORECASE | re.ASCII,
    )
    text = re.sub(r"\bsize_mult\b", str(_size_mult(creature)), text, flags=re.ASCII)
    return _number_string(math.floor(eval_math(text)))


def _var_size_mult(creature: JsonObj, detail: str) -> str:
    mult = _size_mult(creature)
    if not detail:
        return str(mult)
    return _number_string(math.floor(eval_math(f"{mult}*{detail}")))


_VARIABLE_RESOLVERS: Final[Mapping[str, Callable[[JsonObj, str], str]]] = {
    "name": lambda creature, _detail: _field(creature, ("name",)),
    "short_name": lambda creature, _detail: short_name(creature),
    "title_short_name": lambda creature, _detail: short_name(creature, title=True),
    "dc": _var_dc,
    "spell_dc": _var_dc,
    "to_hit": _var_to_hit,
    "damage_mod": _var_damage_mod,
    "damage_avg": _var_damage_avg,
    "size_mult": _var_size_mult,
}
"""`<$mode__detail$>` resolvers (`variableResolver._RESOLVERS`)."""


def _variable_value(variable: str, creature: JsonObj) -> str | None:
    """Value of one `<$mode__detail$>` variable, None if its mode is unknown."""
    mode, _, detail = variable.partition("__")
    resolver = _VARIABLE_RESOLVERS.get(mode)
    return None if resolver is None else resolver(creature, detail.split("__")[0])


def resolve_variables(value: Json, creature: JsonObj) -> tuple[Json, list[str]]:
    """Replace `<$…$>` variables in every string of `value`; problems are listed, text kept."""
    problems: list[str] = []

    def replace(match: re.Match[str]) -> str:
        try:
            resolved = _variable_value(match[1], creature)
        except ModError as e:
            problems.append(str(e))
            return match[0]
        if resolved is None:
            problems.append(f"unknown template variable {match[0]}")
            return match[0]
        return resolved

    return _walk_strings(value, lambda text: _VARIABLE.sub(replace, text)), problems


# endregion
# region Mods


type Path = tuple[str, ...]
type ModHandler = Callable[[JsonObj, JsonObj, Path | None], None]


def _apply_mods(copy_to: JsonObj, key: str, infos: Iterable[Json]) -> list[str]:
    """`_doMod`: apply the mods of one target (`"*"` = every `COPY_ENTRY_PROPS` prop)."""
    problems: list[str] = []
    paths: list[Path | None]
    if key == "*":
        paths = [(p,) for p in COPY_ENTRY_PROPS]
    elif key == "_":
        paths = [None]
    else:
        paths = [tuple(key.split("."))]
    for path in paths:
        for info in infos:
            try:
                _apply_mod(copy_to, info, path)
            except ModError as e:
                problems.append(f"_mod {_mode_name(info)} on {key!r}: {e}")
    return problems


def _mode_name(info: Json) -> str:
    if isinstance(info, str):
        return info
    mode = (obj_or_none(info) or {}).get("mode")
    return mode if isinstance(mode, str) else "?"


def _apply_mod(copy_to: JsonObj, info: Json, path: Path | None) -> None:
    """`_doMod_handleProp` for one mod."""
    if isinstance(info, str):
        if info != "remove":
            msg = "unknown mode"
            raise ModError(msg)
        if path is None:
            msg = "needs a target property"
            raise ModError(msg)
        _delete(copy_to, path)
        return
    mod = _require_obj(info, "the mod")
    mode = mod.get("mode")
    handler = _HANDLERS.get(mode) if isinstance(mode, str) else None
    if handler is None:
        msg = "unknown mode"
        raise ModError(msg)
    handler(copy_to, mod, path)


def _need_path(path: Path | None) -> Path:
    if path is None:
        msg = "needs a target property"
        raise ModError(msg)
    return path


def _mod_append_str(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    target = _need_path(path)
    existing = _get(copy_to, target)
    addition = _js_string(mod.get("str"))
    if _truthy(existing):
        joiner = mod.get("joiner")
        sep = _js_string(joiner) if _truthy(joiner) else ""
        _set(copy_to, target, f"{_js_string(existing)}{sep}{addition}")
    else:
        _set(copy_to, target, addition)


def _replace_handler(mod: JsonObj) -> Callable[[str], str]:
    flags = mod.get("flags")
    regex = js_regex(_js_string(mod.get("replace")), f"g{flags if isinstance(flags, str) else ''}")
    return _replace_text(regex, _js_string(mod.get("with")), _truthy(mod.get("tagInsensitive")))


def _mod_replace_name(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    existing = _get(copy_to, _need_path(path))
    if not _truthy(existing):
        return
    handler = _replace_handler(mod)
    for item in _require_list(existing, "the target"):
        if isinstance(item, dict) and _truthy(item.get("name")):
            item["name"] = _walk_strings(item["name"], handler)


_REPLACE_TXT_PROPS: Final[tuple[str | None, ...]] = (
    None,
    "entries",
    "headerEntries",
    "footerEntries",
)


def _mod_replace_txt(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    target = _need_path(path)
    existing = _get(copy_to, target)
    if not _truthy(existing):
        return
    handler = _replace_handler(mod)
    raw_props = mod.get("props")
    props: Sequence[Json] = raw_props if isinstance(raw_props, list) else _REPLACE_TXT_PROPS
    if not props:
        return
    items = _require_list(existing, "the target")
    if None in props:
        items = [_walk_strings(it, handler) if isinstance(it, str) else it for it in items]
        _set(copy_to, target, items)
    for item in items:
        if not isinstance(item, dict):
            continue
        for prop in props:
            if isinstance(prop, str) and _truthy(item.get(prop)):
                item[prop] = _walk_strings(item[prop], handler)


def _mod_prepend_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    target = _need_path(path)
    existing = _get(copy_to, target)
    items = _items(mod, "items")
    if _truthy(existing):
        items = [*items, *_require_list(existing, "the target")]
    _set(copy_to, target, items)


def _mod_append_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    target = _need_path(path)
    existing = _get(copy_to, target)
    items = _items(mod, "items")
    if _truthy(existing):
        items = [*_require_list(existing, "the target"), *items]
    _set(copy_to, target, items)


def _mod_append_if_not_exists_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    target = _need_path(path)
    existing = _get(copy_to, target)
    items = _items(mod, "items")
    if not _truthy(existing):
        _set(copy_to, target, items)
        return
    current = _require_list(existing, "the target")
    new = [it for it in items if not any(_json_equal(it, old) for old in current)]
    _set(copy_to, target, [*current, *new])


def _splice_start(start: int, length: int) -> int:
    """JavaScript `Array.prototype.splice` start index."""
    if start < 0:
        return max(length + start, 0)
    return min(start, length)


def _find_replace_index(items: list[Json], replace: Json) -> int:
    """Index named by a `replaceArr` `replace` (name, `{index}` or `{regex, flags}`), or -1."""
    if isinstance(replace, dict) and isinstance(replace.get("regex"), str):
        flags = replace.get("flags")
        regex = js_regex(_js_string(replace.get("regex")), flags if isinstance(flags, str) else "")
        for i, item in enumerate(items):
            name = item.get("name") if isinstance(item, dict) else None
            if _truthy(name):
                if regex.search(_js_string(name)):
                    return i
            elif isinstance(item, str) and regex.search(item):
                return i
        return -1
    if isinstance(replace, dict) and replace.get("index") is not None:
        index = replace.get("index")
        if not isinstance(index, int) or isinstance(index, bool):
            msg = "replace.index is not an integer"
            raise ModError(msg)
        return index
    for i, item in enumerate(items):
        name = item.get("name") if isinstance(item, dict) else None
        if _strict_equal(name if _truthy(name) else item, replace):
            return i
    return -1


def _replace_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> bool:
    """`_doMod_replaceArr` without throwing: whether an item was replaced."""
    existing = _get(copy_to, _need_path(path))
    if not _truthy(existing):
        return False
    current = _require_list(existing, "the target")
    index = _find_replace_index(current, mod.get("replace"))
    if index == -1:
        return False
    start = _splice_start(index, len(current))
    current[start : start + 1] = _items(mod, "items")
    return True


def _mod_replace_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    if not _replace_arr(copy_to, mod, path):
        msg = f"no item {_js_string(mod.get('replace'))!r} to replace"
        raise ModError(msg)


def _mod_replace_or_append_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    if not _replace_arr(copy_to, mod, path):
        _mod_append_arr(copy_to, mod, path)


def _mod_insert_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    current = _require_list(_get(copy_to, _need_path(path)), "the target")
    index = mod.get("index")
    if not isinstance(index, int) or isinstance(index, bool):
        msg = "index is not an integer"
        raise ModError(msg)
    start = len(current) if index == -1 else _splice_start(index, len(current))
    current[start:start] = _items(mod, "items")


def _mod_remove_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    current = _require_list(_get(copy_to, _need_path(path)), "the target")
    if mod.get("names") is not None:
        for name in _items(mod, "names"):
            index = next(
                (
                    i
                    for i, it in enumerate(current)
                    if isinstance(it, dict) and _strict_equal(it.get("name"), name)
                ),
                -1,
            )
            if index != -1:
                del current[index]
            elif not _truthy(mod.get("force")):
                msg = f"no item named {_js_string(name)!r} to remove"
                raise ModError(msg)
    elif mod.get("items") is not None:
        for value in _items(mod, "items"):
            index = next((i for i, it in enumerate(current) if _strict_equal(it, value)), -1)
            if index == -1:
                msg = f"no item {_js_string(value)!r} to remove"
                raise ModError(msg)
            del current[index]
    else:
        msg = 'one of "names" or "items" is required'
        raise ModError(msg)


def _mod_rename_arr(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    current = _require_list(_get(copy_to, _need_path(path)), "the target")
    for rename in _items(mod, "renames"):
        spec = _require_obj(rename, "a rename")
        found = next(
            (
                it
                for it in current
                if isinstance(it, dict) and _strict_equal(it.get("name"), spec.get("rename"))
            ),
            None,
        )
        if found is None:
            msg = f"no item named {_js_string(spec.get('rename'))!r} to rename"
            raise ModError(msg)
        found["name"] = _clone(spec.get("with"))


def _mod_calculate_prop(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    target_path = _need_path(path)
    target = _get(copy_to, target_path)
    if target is None:
        target = {}
        _set(copy_to, target_path, target)
    target_obj = _require_obj(target, "the target")

    def variable(match: re.Match[str]) -> str:
        match match[1]:
            case "prof_bonus":
                return str(proficiency_bonus(copy_to.get("cr")))
            case "dex_mod":
                return _number_string(ability_mod(_number(copy_to.get("dex"))))
            case other:
                msg = f"unknown variable {other!r}"
                raise ModError(msg)

    formula = _VARIABLE.sub(variable, _js_string(mod.get("formula")))
    target_obj[_js_string(mod.get("prop"))] = _json_number(eval_math(formula))


def _scalar_props(
    copy_to: JsonObj, mod: JsonObj, path: Path | None, op: Callable[[float], float]
) -> None:
    """Shared body of `scalarAddProp`/`scalarMultProp`."""
    target = _get(copy_to, _need_path(path))
    if not _truthy(target):
        return
    target_obj = _require_obj(target, "the target")
    prop = _js_string(mod.get("prop"))
    for key in list(target_obj) if prop == "*" else [prop]:
        value = target_obj.get(key)
        out = op(_number(value))
        if math.isnan(out):
            msg = f"{key!r} is not a number"
            raise ModError(msg)
        if isinstance(value, str):
            target_obj[key] = f"{'+' if out >= 0 else ''}{_number_string(out)}"
        else:
            target_obj[key] = _json_number(out)


def _scalar(mod: JsonObj) -> float:
    value = mod.get("scalar")
    if not isinstance(value, int | float) or isinstance(value, bool):
        msg = "scalar is not a number"
        raise ModError(msg)
    return float(value)


def _mod_scalar_add_prop(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    scalar = _scalar(mod)
    _scalar_props(copy_to, mod, path, lambda v: v + scalar)


def _mod_scalar_mult_prop(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    scalar, floor = _scalar(mod), _truthy(mod.get("floor"))
    _scalar_props(copy_to, mod, path, lambda v: math.floor(v * scalar) if floor else v * scalar)


def _combined_path(mod: JsonObj, path: Path | None) -> Path:
    """`setProp`/`prefixSuffixStringProp` path: target prop path + dotted `mod.prop`."""
    prop = mod.get("prop")
    own = tuple(prop.split(".")) if isinstance(prop, str) and prop else ()
    return (*path, *own) if path is not None and path != ("*",) else own


def _mod_set_prop(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    _set(copy_to, _combined_path(mod, path), _clone(mod.get("value")))


def _mod_prefix_suffix_string_prop(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    combined = _combined_path(mod, path)
    value = _get(copy_to, combined)
    if isinstance(value, str):
        prefix, suffix = mod.get("prefix"), mod.get("suffix")
        prefix_text = _js_string(prefix) if _truthy(prefix) else ""
        suffix_text = _js_string(suffix) if _truthy(suffix) else ""
        _set(copy_to, combined, f"{prefix_text}{value}{suffix_text}")


def _mod_add_senses(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    existing = copy_to.get("senses")
    senses = _require_list(existing, "senses") if _truthy(existing) else []
    copy_to["senses"] = senses
    for raw in _items(mod, "senses"):
        sense = _require_obj(raw, "a sense")
        kind, sense_range = _js_string(sense.get("type")), _number(sense.get("range"))
        text = f"{kind} {_number_string(sense_range)} ft."
        pattern = re.compile(rf"{kind} (\d+)", re.IGNORECASE)
        for i, current in enumerate(senses):
            found = pattern.search(_js_string(current))
            if found:
                if _number(found[1]) < sense_range:
                    senses[i] = text
                break
        else:
            senses.append(text)


def _add_bonuses(
    copy_to: JsonObj, prop: str, modes: Mapping[str, Json], ability: Callable[[str], str]
) -> None:
    """Shared body of `addSaves`/`addSkills` (mode 1 = proficient, 2 = expertise)."""
    existing = copy_to.get(prop)
    bonuses = _require_obj(existing, prop) if _truthy(existing) else {}
    copy_to[prop] = bonuses
    pb = proficiency_bonus(copy_to.get("cr"))
    for key, mode in modes.items():
        total = _number(mode) * pb + ability_mod(_number(copy_to.get(ability(key))))
        if math.isnan(total):
            msg = f"cannot compute the bonus of {key!r}"
            raise ModError(msg)
        current = bonuses.get(key)
        if not _truthy(current) or _number(current) < total:
            bonuses[key] = _signed(total)


def _skill_ability(skill: str) -> str:
    if skill not in SKILL_ABILITY:
        msg = f"unknown skill {skill!r}"
        raise ModError(msg)
    return SKILL_ABILITY[skill]


def _mod_add_saves(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    saves = _require_obj(mod.get("saves"), "saves")
    _add_bonuses(copy_to, "save", saves, lambda key: key)


def _mod_add_skills(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    skills = _require_obj(mod.get("skills"), "skills")
    _add_bonuses(copy_to, "skill", skills, _skill_ability)


def _mod_add_all_saves(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    modes: dict[str, Json] = dict.fromkeys(ABILITIES, mod.get("saves"))
    _add_bonuses(copy_to, "save", modes, lambda key: key)


def _mod_add_all_skills(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    modes: dict[str, Json] = dict.fromkeys(SKILL_ABILITY, mod.get("skills"))
    _add_bonuses(copy_to, "skill", modes, _skill_ability)


def _sort_spells(spells: list[Json]) -> None:
    """Sort in place like `SortUtil.ascSortLower` (case-insensitive, uppercase first on ties)."""
    texts = [s for s in spells if isinstance(s, str)]
    if len(texts) != len(spells):
        msg = "spell list contains non-string items"
        raise ModError(msg)
    texts.sort(key=lambda s: (s.lower(), [not c.isupper() for c in s]))
    spells[:] = texts


def _spellcasting(copy_to: JsonObj, name: Json = None) -> JsonObj:
    """The first (or the named) spellcasting trait."""
    traits = copy_to.get("spellcasting")
    if not _truthy(traits):
        msg = "creature has no spellcasting"
        raise ModError(msg)
    items = _require_list(traits, "spellcasting")
    if _truthy(name):
        for trait in items:
            if isinstance(trait, dict) and _strict_equal(trait.get("name"), name):
                return trait
        msg = f"no spellcasting trait named {_js_string(name)!r}"
        raise ModError(msg)
    if not items:
        msg = "creature has no spellcasting"
        raise ModError(msg)
    return _require_obj(items[0], "spellcasting")


_FREQUENCY_PROPS: Final = (
    "recharge",
    "legendary",
    "charges",
    "rest",
    "restLong",
    "daily",
    "weekly",
    "monthly",
    "yearly",
)
_AT_WILL_PROPS: Final = ("constant", "will", "ritual")


def _merge_spell_levels(trait: JsonObj, levels: JsonObj) -> None:
    """`addSpells` on `spells`: add levels, merge the keys of existing levels."""
    spells = _require_obj(trait.get("spells"), "spells")
    for level, raw in levels.items():
        if not _truthy(spells.get(level)):
            spells[level] = _clone(raw)
            continue
        old = _require_obj(spells[level], f"spells level {level}")
        for key, value in _require_obj(raw, f"spells level {level}").items():
            current = old.get(key)
            if not _truthy(current):
                old[key] = _clone(value)
            elif isinstance(current, list):
                merged = [*current, *_clone_list(_require_list(value, key))]
                _sort_spells(merged)
                old[key] = merged
            elif isinstance(current, dict):
                msg = f"spells level {level} key {key!r} is not an array"
                raise ModError(msg)
            else:
                old[key] = _clone(value)


def _mod_add_spells(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    trait = _spellcasting(copy_to, mod.get("name"))
    if _truthy(mod.get("spells")):
        _merge_spell_levels(trait, _require_obj(mod.get("spells"), "spells"))
    for prop in _AT_WILL_PROPS:
        if _truthy(mod.get(prop)):
            existing = trait.get(prop)
            current = _require_list(existing, prop) if _truthy(existing) else []
            trait[prop] = [*current, *_clone_list(_require_list(mod.get(prop), prop))]
    for prop in _FREQUENCY_PROPS:
        if not _truthy(mod.get(prop)):
            continue
        for key, spells in _require_obj(mod.get(prop), prop).items():
            if key not in _SPELL_USE_KEYS:
                continue
            existing = trait.get(prop)
            uses = _require_obj(existing, prop) if _truthy(existing) else {}
            trait[prop] = uses
            current = uses.get(key)
            listed = _require_list(current, f"{prop}.{key}") if _truthy(current) else []
            uses[key] = [*listed, *_clone_list(_require_list(spells, f"{prop}.{key}"))]


def _replace_spell(spells: list[Json], meta: Json) -> None:
    spec = _require_obj(meta, "a spell replacement")
    replace = spec.get("replace")
    index = next((i for i, s in enumerate(spells) if _strict_equal(s, replace)), -1)
    if index == -1:
        msg = f"no spell {_js_string(replace)!r} to replace"
        raise ModError(msg)
    spells[index : index + 1] = _items(spec, "with")
    _sort_spells(spells)


def _mod_replace_spells(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    trait = _spellcasting(copy_to)
    if _truthy(mod.get("spells")):
        levels = _require_obj(trait.get("spells"), "spells")
        for level, metas in _require_obj(mod.get("spells"), "spells").items():
            if not _truthy(levels.get(level)):
                continue
            current = _require_obj(levels[level], f"spells level {level}")
            for meta in _require_list(metas, f"spells level {level}"):
                _replace_spell(_require_list(current.get("spells"), "spells"), meta)
    if _truthy(mod.get("daily")):
        for key, metas in _require_obj(mod.get("daily"), "daily").items():
            if key not in _SPELL_USE_KEYS:
                continue
            daily = _require_obj(trait.get("daily"), "daily")
            for meta in _require_list(metas, f"daily.{key}"):
                _replace_spell(_require_list(daily.get(key), f"daily.{key}"), meta)


def _without(spells: Json, removed: Json, what: str) -> list[Json]:
    drop = _require_list(removed, what)
    return [s for s in _require_list(spells, what) if not any(_strict_equal(s, d) for d in drop)]


def _mod_remove_spells(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    trait = _spellcasting(copy_to)
    if _truthy(mod.get("spells")):
        levels = _require_obj(trait.get("spells"), "spells")
        for level, removed in _require_obj(mod.get("spells"), "spells").items():
            current = obj_or_none(levels.get(level))
            if current is not None and _truthy(current.get("spells")):
                current["spells"] = _without(current["spells"], removed, f"spells level {level}")
    # Upstream computes the filtered constant/will/ritual lists but discards them (no data uses
    # it at v2.42.0); this port keeps the evident intent and removes the spells.
    for prop in _AT_WILL_PROPS:
        if _truthy(mod.get(prop)):
            trait[prop] = _without(trait.get(prop), mod.get(prop), prop)
    for prop in _FREQUENCY_PROPS:
        if not _truthy(mod.get(prop)):
            continue
        for key, removed in _require_obj(mod.get(prop), prop).items():
            if key not in _SPELL_USE_KEYS:
                continue
            existing = trait.get(prop)
            uses = _require_obj(existing, prop) if _truthy(existing) else {}
            trait[prop] = uses
            uses[key] = _without(uses.get(key), removed, f"{prop}.{key}")


_HIT: Final = re.compile(r"{@hit ([-+]?\d+)}")
_DC: Final = re.compile(r"{@dc (\d+)(?:\|[^}]+)?}")


def _walk_target(
    copy_to: JsonObj, path: Path | None, regex: re.Pattern[str], fn: Callable[[int], str]
) -> None:
    target = _need_path(path)
    existing = _get(copy_to, target)
    if _truthy(existing):
        replaced = _walk_strings(existing, lambda text: regex.sub(lambda m: fn(int(m[1])), text))
        _set(copy_to, target, replaced)


def _mod_scalar_add_hit(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    scalar = _scalar(mod)
    _walk_target(copy_to, path, _HIT, lambda n: f"{{@hit {_number_string(n + scalar)}}}")


def _mod_scalar_add_dc(copy_to: JsonObj, mod: JsonObj, path: Path | None) -> None:
    scalar = _scalar(mod)
    _walk_target(copy_to, path, _DC, lambda n: f"{{@dc {_number_string(n + scalar)}}}")


def _mod_max_size(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    sizes = _require_list(copy_to.get("size"), "size")
    current = [SIZES.index(s) if isinstance(s, str) and s in SIZES else -1 for s in sizes]
    maximum = mod.get("max")
    if not isinstance(maximum, str) or maximum not in SIZES or -1 in current:
        msg = "unhandled size"
        raise ModError(msg)
    limit = SIZES.index(maximum)
    kept = [i for i in sorted(current) if i <= limit] or [limit]
    copy_to["size"] = [SIZES[i] for i in kept]


def _mod_scalar_mult_xp(copy_to: JsonObj, mod: JsonObj, _path: Path | None) -> None:
    scalar, floor = _scalar(mod), _truthy(mod.get("floor"))

    def scaled(xp: float) -> int | float:
        out = xp * scalar
        return _json_number(math.floor(out) if floor else out)

    cr = copy_to.get("cr")
    if cr is None:
        msg = "creature has no cr"
        raise ModError(msg)
    if isinstance(cr, dict) and _truthy(cr.get("xp")):
        cr["xp"] = scaled(_number(cr.get("xp")))
        return
    xp = _cr_xp(cr)
    cr_obj = cr if isinstance(cr, dict) and _truthy(cr.get("cr")) else {"cr": cr}
    cr_obj["xp"] = scaled(float(xp or 0))
    copy_to["cr"] = cr_obj


_HANDLERS: Final[Mapping[str, ModHandler]] = {
    "appendStr": _mod_append_str,
    "replaceName": _mod_replace_name,
    "replaceTxt": _mod_replace_txt,
    "prependArr": _mod_prepend_arr,
    "appendArr": _mod_append_arr,
    "replaceArr": _mod_replace_arr,
    "replaceOrAppendArr": _mod_replace_or_append_arr,
    "appendIfNotExistsArr": _mod_append_if_not_exists_arr,
    "insertArr": _mod_insert_arr,
    "removeArr": _mod_remove_arr,
    "renameArr": _mod_rename_arr,
    "calculateProp": _mod_calculate_prop,
    "scalarAddProp": _mod_scalar_add_prop,
    "scalarMultProp": _mod_scalar_mult_prop,
    "setProp": _mod_set_prop,
    "prefixSuffixStringProp": _mod_prefix_suffix_string_prop,
    "addSenses": _mod_add_senses,
    "addSaves": _mod_add_saves,
    "addSkills": _mod_add_skills,
    "addAllSaves": _mod_add_all_saves,
    "addAllSkills": _mod_add_all_skills,
    "addSpells": _mod_add_spells,
    "replaceSpells": _mod_replace_spells,
    "removeSpells": _mod_remove_spells,
    "maxSize": _mod_max_size,
    "scalarMultXp": _mod_scalar_mult_xp,
    "scalarAddHit": _mod_scalar_add_hit,
    "scalarAddDc": _mod_scalar_add_dc,
}
"""Every object `_mod` mode upstream implements (`_doMod_handleProp`); `remove` is a string."""

MOD_MODES: Final = frozenset({*_HANDLERS, "remove"})
"""Every `_mod` mode this module applies."""

# endregion
