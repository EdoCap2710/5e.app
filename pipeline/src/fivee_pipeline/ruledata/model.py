"""The rules tree, its pending entry references and their resolution (data-format §11.1)."""

from dataclasses import dataclass, field
from typing import TYPE_CHECKING

from fivee_pipeline.model import Finding, Ref
lazy from fivee_pipeline.jsonutil import Json

if TYPE_CHECKING:
    from collections.abc import Callable, Mapping

FINDING_UNPARSED = "rules_unparsed"
"""Report type of upstream mechanics the pipeline cannot normalise (they are left out)."""
FINDING_UNRESOLVED = "unresolved_rule_ref"
"""Report type of a rules reference that matches no entry (the first candidate id is kept)."""


@dataclass(frozen=True, slots=True)
class RuleRef:
    """A reference to an entry, resolved after all entries exist.

    The first candidate that names an existing entry wins; upstream often omits the source, so
    a reference may try the record's own source and the core books in turn. When none exists,
    `fallback` (default: the first candidate) is written and reported.
    """

    candidates: tuple[Ref, ...]
    fallback: Ref | None = None

    def __post_init__(self) -> None:
        """Reject an empty candidate list."""
        if not self.candidates:
            msg = "RuleRef needs at least one candidate"
            raise ValueError(msg)

    @property
    def unresolved_id(self) -> str:
        """The id written when no candidate exists."""
        return (self.fallback or self.candidates[0]).id


type RuleValue = bool | int | float | str | RuleRef | list[RuleValue] | dict[str, RuleValue]
"""A JSON value whose entry references may still be pending."""

type RuleObj = dict[str, RuleValue]
"""A JSON object of the rules tree."""


@dataclass(slots=True)
class Notes:
    """Findings collected while normalising one record (created and owned by one builder)."""

    findings: list[Finding] = field(default_factory=list)

    def unparsed(self, detail: str) -> None:
        """Record upstream mechanics that are left out."""
        self.findings.append(Finding(FINDING_UNPARSED, detail))


def compact(obj: Mapping[str, RuleValue | None]) -> RuleObj:
    """`obj` without absent parts: `None`, empty lists and empty objects are dropped."""
    out: RuleObj = {}
    for key, value in obj.items():
        if value is None or (isinstance(value, list | dict) and not value):
            continue
        out[key] = value
    return out


def resolve_rules(
    obj: RuleObj, resolve: Callable[[Ref], str | None]
) -> tuple[dict[str, Json], list[str]]:
    """Replace every `RuleRef` by an entry id.

    Returns the plain JSON and the ids of the references that matched no entry (for those the
    fallback id is written, so the app can show them as unavailable).
    """
    unresolved: list[str] = []

    def walk(value: RuleValue) -> Json:
        match value:
            case RuleRef():
                for candidate in value.candidates:
                    if (target := resolve(candidate)) is not None:
                        return target
                unresolved.append(value.unresolved_id)
                return value.unresolved_id
            case list():
                return [walk(v) for v in value]
            case dict():
                return {k: walk(v) for k, v in value.items()}
            case _:
                return value

    return {k: walk(v) for k, v in obj.items()}, unresolved


def refs_in(value: RuleValue) -> list[RuleRef]:
    """Every pending reference in a rules value, depth first."""
    if isinstance(value, RuleRef):
        return [value]
    if isinstance(value, list):
        return [r for v in value for r in refs_in(v)]
    if isinstance(value, dict):
        return [r for v in value.values() for r in refs_in(v)]
    return []
