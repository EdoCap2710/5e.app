"""Entries, references and build issues shared by every kind (data-format §2, §7)."""

from dataclasses import dataclass, field
from typing import Literal
lazy from collections.abc import Mapping

lazy from fivee_pipeline.body import Body, Header
lazy from fivee_pipeline.ruledata.model import RuleObj

type Edition = Literal["2014", "2024"]
type FacetValue = str | int | float | bool | tuple[str, ...]

FLAG_SRD = 1
FLAG_SRD52 = 2
FLAG_BASIC_RULES = 4
FLAG_BASIC_RULES_2024 = 8
FLAG_GENERATED = 16
FLAG_FLUFF_IMAGES = 32


class BuildError(Exception):
    """A problem that must stop the build (no DB is written)."""


@dataclass(frozen=True, slots=True)
class Ref:
    """Reference to an entry by kind and id key (`kind:key` is the entry id)."""

    kind: str
    key: str

    @property
    def id(self) -> str:
        """The referenced entry id."""
        return f"{self.kind}:{self.key}"


@dataclass(frozen=True, slots=True)
class Finding:
    """A report line found while transforming one record (no entry context yet)."""

    type: str
    detail: str


@dataclass(frozen=True, slots=True)
class Issue:
    """A report line (§7)."""

    type: str
    kind: str
    id: str
    detail: str


@dataclass(frozen=True, slots=True)
class Entry:
    """One page of the app, before pks are assigned and links resolved."""

    id: str
    kind: str
    name: str
    source: str
    page: int | None
    edition: Edition
    header: Header
    body: Body
    flags: int = 0
    parent_id: str | None = None
    facets: Mapping[str, FacetValue] = field(default_factory=dict)
    facet_refs: Mapping[str, tuple[Ref, ...]] = field(default_factory=dict)
    """Facets whose values are entry ids; only the ids that resolve are kept."""
    aliases: tuple[str, ...] = ()
    """Alternative names: indexed for search and matched by links."""
    reprinted_as: tuple[Ref, ...] = ()
    """Newer versions of this entry (§2.6)."""
    findings: tuple[Finding, ...] = ()
    rules: RuleObj | None = None
    """Rules data (data-format §11), references still pending."""


def issues_of(entry: Entry) -> list[Issue]:
    """Attach entry context to the findings recorded while building `entry`."""
    return [Issue(f.type, entry.kind, entry.id, f.detail) for f in entry.findings]
