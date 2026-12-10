"""Entry kinds, entry ids and link tags (data-format §2.2, §2.3, §4.5, §4.6)."""

from dataclasses import dataclass
lazy from collections.abc import Sequence

from fivee_pipeline.model import BuildError, Ref

KINDS: tuple[str, ...] = (
    "spell",
    "monster",
    "item",
    "itemproperty",
    "itemmastery",
    "class",
    "subclass",
    "classfeature",
    "subclassfeature",
    "race",
    "background",
    "feat",
    "optfeature",
    "condition",
    "disease",
    "status",
    "variantrule",
    "action",
    "sense",
    "skill",
    "table",
    "trap",
    "hazard",
    "language",
    "deity",
)
"""Every kind of the contract (§2.2), in display order."""


def id_key(*parts: str | int) -> str:
    """Build the id key (`part1|part2|…`, lowercased) and reject parts containing `|`."""
    texts = [str(p) for p in parts]
    for part in texts:
        if "|" in part:
            msg = f"id part contains '|': {part!r}"
            raise BuildError(msg)
    return "|".join(t.lower() for t in texts)


def make_ref(kind: str, *parts: str | int) -> Ref:
    """Reference to the entry of `kind` identified by `parts`."""
    return Ref(kind, id_key(*parts))


def make_id(kind: str, *parts: str | int) -> str:
    """Entry id `<kind>:<part1>|<part2>|…` (§2.3)."""
    return make_ref(kind, *parts).id


@dataclass(frozen=True, slots=True)
class LinkTag:
    """A link tag with `name|source|display` arguments."""

    kind: str
    default_source: str
    display_index: int = 2


LINK_TAGS: dict[str, LinkTag] = {
    "spell": LinkTag("spell", "PHB"),
    "creature": LinkTag("monster", "MM"),
    "item": LinkTag("item", "DMG"),
    "condition": LinkTag("condition", "PHB"),
    "disease": LinkTag("disease", "DMG"),
    "status": LinkTag("status", "PHB"),
    "variantrule": LinkTag("variantrule", "DMG"),
    "action": LinkTag("action", "PHB"),
    "skill": LinkTag("skill", "PHB"),
    "sense": LinkTag("sense", "PHB"),
    "feat": LinkTag("feat", "PHB"),
    "race": LinkTag("race", "PHB"),
    "background": LinkTag("background", "PHB"),
    "language": LinkTag("language", "PHB"),
    "optfeature": LinkTag("optfeature", "PHB"),
    "table": LinkTag("table", "DMG"),
    "trap": LinkTag("trap", "DMG"),
    "hazard": LinkTag("hazard", "DMG"),
    "itemMastery": LinkTag("itemmastery", "XPHB"),
    "itemProperty": LinkTag("itemproperty", "PHB"),
}
"""Simple link tags (§4.5); `class`, `subclass`, `classFeature`, `subclassFeature` and `deity`
have their own argument layouts (see `link_target`)."""

SPECIAL_LINK_TAGS = frozenset({"class", "subclass", "classFeature", "subclassFeature", "deity"})

TAG_TO_KIND: dict[str, str] = {
    **{tag: spec.kind for tag, spec in LINK_TAGS.items()},
    "class": "class",
    "subclass": "subclass",
    "classFeature": "classfeature",
    "subclassFeature": "subclassfeature",
    "deity": "deity",
}
"""Tag → kind, for links, `reprintedAs` objects and `statblock` entries (§4.6)."""

PROP_TO_KIND: dict[str, str] = {
    "monster": "monster",
    "baseitem": "item",
    "itemGroup": "item",
    "magicvariant": "item",
    "optionalfeature": "optfeature",
    "classFeature": "classfeature",
    "subclassFeature": "subclassfeature",
    "itemProperty": "itemproperty",
    "itemMastery": "itemmastery",
    "tableGroup": "table",
    **{kind: kind for kind in KINDS},
}
"""Upstream prop name → kind (used by `statblock` entries that name a `prop`)."""


def _arg(args: Sequence[str], index: int) -> str:
    return args[index] if index < len(args) else ""


def _display(args: Sequence[str], index: int) -> str:
    return _arg(args, index) or _arg(args, 0)


@dataclass(frozen=True, slots=True)
class LinkTarget:
    """Where a link tag points and what it displays."""

    ref: Ref
    display: str


def link_target(tag: str, args: Sequence[str]) -> LinkTarget | None:  # noqa: PLR0911 - per tag
    """Parse link tag arguments (already trimmed) into a target; None if not a link tag."""
    if tag in LINK_TAGS:
        spec = LINK_TAGS[tag]
        source = _arg(args, 1) or spec.default_source
        ref = make_ref(spec.kind, _arg(args, 0), source)
        return LinkTarget(ref, _display(args, spec.display_index))
    match tag:
        case "class":
            class_source = _arg(args, 1) or "PHB"
            if short := _arg(args, 3):
                sub_source = _arg(args, 4) or class_source
                ref = make_ref("subclass", short, _arg(args, 0), class_source, sub_source)
            else:
                ref = make_ref("class", _arg(args, 0), class_source)
            return LinkTarget(ref, _display(args, 2))
        case "subclass":
            class_source = _arg(args, 2) or "PHB"
            source = _arg(args, 3) or "PHB"
            ref = make_ref("subclass", _arg(args, 0), _arg(args, 1), class_source, source)
            return LinkTarget(ref, _display(args, 4))
        case "classFeature":
            class_source = _arg(args, 2) or "PHB"
            source = _arg(args, 4) or class_source
            name, class_name, level = _arg(args, 0), _arg(args, 1), _arg(args, 3)
            ref = make_ref("classfeature", name, class_name, class_source, level, source)
            return LinkTarget(ref, _display(args, 5))
        case "subclassFeature":
            class_source = _arg(args, 2) or "PHB"
            sub_source = _arg(args, 4) or "PHB"
            source = _arg(args, 6) or sub_source
            parts = (_arg(args, 0), _arg(args, 1), class_source, _arg(args, 3), sub_source)
            ref = make_ref("subclassfeature", *parts, _arg(args, 5), source)
            return LinkTarget(ref, _display(args, 7))
        case "deity":
            pantheon = _arg(args, 1) or "forgotten realms"
            source = _arg(args, 2) or "PHB"
            ref = make_ref("deity", _arg(args, 0), pantheon, source)
            return LinkTarget(ref, _display(args, 3))
        case _:
            return None
