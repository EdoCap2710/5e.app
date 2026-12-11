"""Typed access to untrusted upstream JSON."""

import json
from typing import cast
lazy from collections.abc import Sequence

type Json = bool | int | float | str | list[Json] | dict[str, Json] | None
"""Any value produced by `json.loads`."""

type JsonObj = dict[str, Json]
"""A JSON object."""


def parse_json(text: str | bytes) -> Json:
    """Parse JSON text into a `Json` value."""
    # json.loads only produces the shapes `Json` describes; callers narrow from here.
    return cast("Json", json.loads(text))


def dumps_compact(value: Json) -> str:
    """Serialize as compact UTF-8 JSON (no spaces, non-ASCII kept)."""
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))


def as_obj(value: Json, what: str) -> JsonObj:
    """Return `value` as an object or raise `ValueError` naming `what`."""
    if not isinstance(value, dict):
        msg = f"{what}: expected a JSON object, got {type(value).__name__}"
        raise TypeError(msg)
    return value


def obj_or_none(value: Json) -> JsonObj | None:
    """Return `value` if it is an object, else None."""
    return value if isinstance(value, dict) else None


def list_of(value: Json) -> Sequence[Json]:
    """Return `value` if it is a list, else an empty tuple (absent or wrong shape)."""
    return value if isinstance(value, list) else ()


def objects(value: Json) -> list[JsonObj]:
    """Return the objects contained in a JSON list, skipping anything else."""
    return [item for item in list_of(value) if isinstance(item, dict)]


def strings(value: Json) -> list[str]:
    """Return the strings contained in a JSON list, skipping anything else."""
    return [item for item in list_of(value) if isinstance(item, str)]


def get_str(obj: JsonObj, key: str) -> str | None:
    """Return `obj[key]` if it is a string."""
    value = obj.get(key)
    return value if isinstance(value, str) else None


def get_text(obj: JsonObj, key: str) -> str:
    """Return `obj[key]` if it is a string, else the empty string."""
    value = obj.get(key)
    return value if isinstance(value, str) else ""


def require_str(obj: JsonObj, key: str, what: str) -> str:
    """Return `obj[key]` as a non-empty string or raise `ValueError`."""
    value = obj.get(key)
    if not isinstance(value, str) or not value:
        msg = f"{what}: missing string field {key!r}"
        raise ValueError(msg)
    return value


def get_int(obj: JsonObj, key: str) -> int | None:
    """Return `obj[key]` if it is an integer (booleans excluded)."""
    value = obj.get(key)
    if isinstance(value, bool) or not isinstance(value, int):
        return None
    return value


def get_number(obj: JsonObj, key: str) -> int | float | None:
    """Return `obj[key]` if it is a number (booleans excluded)."""
    value = obj.get(key)
    if isinstance(value, bool) or not isinstance(value, int | float):
        return None
    return value


def truthy(obj: JsonObj, key: str) -> bool:
    """Return the JavaScript truthiness of `obj[key]`."""
    value = obj.get(key)
    if isinstance(value, list | dict):
        return True
    return bool(value)


def number_text(value: float) -> str:
    """Return the shortest decimal text of a number (`3`, `0.125`)."""
    if isinstance(value, int):
        return str(value)
    if value.is_integer():
        return str(int(value))
    return repr(value)


def js_number(value: Json) -> str:
    """`String(value)` of a JSON scalar as JavaScript writes it (`""` for anything else)."""
    if isinstance(value, bool):
        return "true" if value else "false"
    if isinstance(value, int | float):
        return number_text(value)
    return value if isinstance(value, str) else ""
