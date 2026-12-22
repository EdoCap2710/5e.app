"""Classes, subclasses, class features and subclass features, with progression tables.

Kinds `class`, `subclass`, `classfeature`, `subclassfeature`; `ref*` entries embed the
referenced feature or optional feature (data-format §2.5).

Records with `_copy` (WoW classes, subclasses re-attached to the 2024 classes, some subclass
features and fluff records) are resolved with the generic `_copy` resolver before building.
"""

import math
from dataclasses import dataclass, replace
lazy from collections.abc import Callable, Mapping, Sequence

from fivee_pipeline.body import (
    Block,
    Blocks,
    Cell,
    Col,
    Field,
    Header,
    Inl,
    Inset,
    ListBlock,
    ListItem,
    Para,
    PendingLink,
    Sec,
    Styled,
    Table,
    join_inl,
    merge_text,
    text,
)
from fivee_pipeline.categories import class_text, optfeatures
from fivee_pipeline.categories.subclass_progressions import table_groups
from fivee_pipeline.category import (
    BuildContext,
    Category,
    RawFiles,
    Reader,
    read_files,
    read_indexed,
)
from fivee_pipeline.copy_resolver import CopyResult, resolve_copies
from fivee_pipeline.inline import ordinal_suffix
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_text,
    list_of,
    obj_or_none,
    objects,
    require_str,
    strings,
    truthy,
)
from fivee_pipeline.kinds import link_target, make_id
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.ruledata.classes import FeatureLookup, class_rules, subclass_rules
from fivee_pipeline.ruledata.common import rules_of
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Edition, Entry, FacetValue, Finding, Ref
lazy from fivee_pipeline.sources import SourceCatalog

KINDS = ("class", "subclass", "classfeature", "subclassfeature")
CLASS_DIR = "class"
FEATURE_DEPTH = 1
"""Depth of a feature's own entries on its page."""
MAX_LEVEL = 20

_PROF_LABELS_2014 = (
    ("armor", "Armor:"),
    ("weapons", "Weapons:"),
    ("tools", "Tools:"),
    ("skills", "Skills:"),
)
_PROF_LABELS_2024 = (
    ("skills", "Skill Proficiencies:"),
    ("weapons", "Weapon Proficiencies:"),
    ("tools", "Tool Proficiencies:"),
    ("armor", "Armor Training:"),
)


def _level(record: JsonObj, what: str) -> int:
    level = get_int(record, "level")
    if level is None:
        msg = f"{what}: missing integer field 'level'"
        raise ValueError(msg)
    return level


def class_id(class_name: str, class_source: str) -> str:
    """Id of a class entry."""
    return make_id("class", class_name, class_source)


def subclass_id(record: JsonObj) -> str:
    """Id of a subclass entry (`shortName|className|classSource|source`)."""
    return make_id(
        "subclass",
        get_text(record, "shortName"),
        get_text(record, "className"),
        get_text(record, "classSource"),
        get_text(record, "source"),
    )


def class_feature_id(record: JsonObj) -> str:
    """Id of a class feature entry."""
    name = require_str(record, "name", "classFeature")
    return make_id(
        "classfeature",
        name,
        get_text(record, "className"),
        get_text(record, "classSource"),
        _level(record, f"classFeature {name}"),
        get_text(record, "source"),
    )


def subclass_feature_id(record: JsonObj) -> str:
    """Id of a subclass feature entry."""
    name = require_str(record, "name", "subclassFeature")
    return make_id(
        "subclassfeature",
        name,
        get_text(record, "className"),
        get_text(record, "classSource"),
        get_text(record, "subclassShortName"),
        get_text(record, "subclassSource"),
        _level(record, f"subclassFeature {name}"),
        get_text(record, "source"),
    )


def _bold(value: str) -> Styled:
    return Styled("b", text(value))


def _resolve(files: RawFiles, prop: str) -> CopyResult:
    """Resolve the `_copy` of every `prop` record; an unresolvable copy fails the build."""
    result = resolve_copies(records(files, prop), prop)
    result.raise_on_fatal()
    return result


def _with_findings(entry: Entry, findings: Sequence[Finding]) -> Entry:
    return replace(entry, findings=(*entry.findings, *findings)) if findings else entry


# --- embedding ------------------------------------------------------------------------------


@dataclass(frozen=True, slots=True)
class Target:
    """A record that `ref*` entries and class/subclass bodies can embed."""

    kind: str
    record: JsonObj


def target_index(
    class_features: Sequence[JsonObj],
    subclass_features: Sequence[JsonObj],
    optional_features: Sequence[JsonObj],
) -> dict[str, Target]:
    """Embeddable records by entry id."""
    out: dict[str, Target] = {}
    for record in class_features:
        out[class_feature_id(record)] = Target("classfeature", record)
    for record in subclass_features:
        out[subclass_feature_id(record)] = Target("subclassfeature", record)
    for record in optional_features:
        name, source = get_text(record, "name"), get_text(record, "source")
        out[make_id(optfeatures.KIND, name, source)] = Target(optfeatures.KIND, record)
    return out


def feature_blocks(record: JsonObj, normalizer: Normalizer, depth: int) -> list[Block]:
    """The entries of a class or subclass feature (inset features stay boxed)."""
    if get_text(record, "type") == "inset":
        return [Inset(tuple(normalizer.blocks(record.get("entries"), max(depth, 2))))]
    return normalizer.blocks(record.get("entries"), depth)


@dataclass(frozen=True, slots=True)
class Embedder:
    """The `embed` callback: renders a referenced feature at the requested depth.

    Each embedded record gets its own normalizer (its findings belong to its own entry);
    `stack` stops reference cycles.
    """

    targets: Mapping[str, Target]
    sources: SourceCatalog
    stack: tuple[str, ...] = ()

    def within(self, entry_id: str) -> Embedder:
        """The embedder used inside the entry or record `entry_id`."""
        return Embedder(self.targets, self.sources, (*self.stack, entry_id))

    def __call__(self, ref: Ref, depth: int) -> Blocks | None:
        """Blocks of the referenced record, or None if it is unknown or already embedding."""
        target = self.targets.get(ref.id)
        if target is None or ref.id in self.stack:
            return None
        style = entity_edition(target.record, get_text(target.record, "source"), self.sources)
        normalizer = Normalizer(NormalizeOptions(style=style, embed=self.within(ref.id)))
        if target.kind == optfeatures.KIND:
            blocks = optfeatures.body_blocks(
                target.record, normalizer, depth, with_prerequisite=True
            )
        else:
            blocks = feature_blocks(target.record, normalizer, depth)
        return tuple(blocks)


@dataclass(frozen=True, slots=True)
class FeatureRef:
    """One item of a `classFeatures` / `subclassFeatures` list."""

    ref: Ref
    tag: str
    level: int
    display: str


def feature_refs(items: Json, tag: str) -> list[FeatureRef]:
    """Parse a `classFeatures` (tag `classFeature`) or `subclassFeatures` list."""
    level_index = 3 if tag == "classFeature" else 5
    out: list[FeatureRef] = []
    for item in list_of(items):
        obj = obj_or_none(item)
        uid = item if isinstance(item, str) else get_text(obj or {}, tag)
        args = [a.strip() for a in uid.split("|")]
        target = link_target(tag, args)
        if target is None or len(args) <= level_index or not args[level_index].isdigit():
            continue
        table_name = get_text(obj, "tableDisplayName") if obj is not None else ""
        out.append(FeatureRef(target.ref, tag, int(args[level_index]), table_name or args[0]))
    return out


def _feature_link(feature: FeatureRef, display: str) -> PendingLink:
    return PendingLink(feature.ref.kind, feature.ref.key, text(display), feature.tag)


def level_prefixed(blocks: Blocks, targets: Mapping[str, Target]) -> Blocks:
    """Prefix `Level N: ` to embedded subclass feature titles.

    Port of `Renderer.class.getDisplayNamedSubclassFeatureEntry`.
    """
    out: list[Block] = []
    for block in blocks:
        title = block.title if isinstance(block, Sec) else None
        link = title[0] if title is not None and len(title) == 1 else None
        target = (
            targets.get(f"{link.kind}:{link.key}")
            if isinstance(link, PendingLink) and link.kind == "subclassfeature"
            else None
        )
        level = get_int(target.record, "level") if target is not None else None
        if isinstance(block, Sec) and isinstance(link, PendingLink) and level is not None:
            prefixed = replace(link, c=merge_text([f"Level {level}: ", *link.c]))
            block = replace(block, title=(prefixed,))  # noqa: PLW2901 - rebuilt block
        out.append(block)
    return tuple(out)


# --- progression tables ---------------------------------------------------------------------


def _group_cells(group: JsonObj, level: int, normalizer: Normalizer) -> list[Cell]:
    labels = list_of(group.get("colLabels"))
    spell_rows = list_of(group.get("rowsSpellProgression"))
    rows = spell_rows if level - 1 < len(spell_rows) else list_of(group.get("rows"))
    row = list_of(rows[level - 1]) if level - 1 < len(rows) else ()
    cells = [Cell(c=text("—") if value == 0 else normalizer.inl(value)) for value in row]
    cells.extend(Cell(c=()) for _ in range(len(labels) - len(cells)))
    return cells


def _group_rows(groups: Sequence[JsonObj]) -> int:
    return max(
        (
            max(len(list_of(g.get("rows"))), len(list_of(g.get("rowsSpellProgression"))))
            for g in groups
        ),
        default=0,
    )


def progression_table(
    groups: Sequence[JsonObj],
    levels: int,
    lead: Sequence[tuple[Col, Callable[[int], Inl]]],
    normalizer: Normalizer,
    caption: str | None = None,
) -> Table:
    """Port of `_render_renderClassTable`: lead columns, then each table group's columns.

    Group titles (e.g. *Spell Slots per Spell Level*) become a first bold row of spanning cells.
    """
    cols = [col for col, _ in lead]
    for group in groups:
        cols.extend(Col(normalizer.inl(label), "c") for label in list_of(group.get("colLabels")))
    rows: list[tuple[Cell, ...]] = []
    if any(get_text(g, "title") for g in groups):
        title_row = [Cell(c=(), span=len(lead))]
        for group in groups:
            title = get_text(group, "title")
            content: Inl = (Styled("b", normalizer.inl(title)),) if title else ()
            title_row.append(Cell(c=content, span=len(list_of(group.get("colLabels")))))
        rows.append(tuple(title_row))
    for level in range(1, levels + 1):
        cells = [Cell(c=cell(level)) for _, cell in lead]
        for group in groups:
            cells.extend(_group_cells(group, level, normalizer))
        rows.append(tuple(cells))
    return Table(
        cols=tuple(cols),
        rows=tuple(rows),
        caption=text(caption) if caption is not None else None,
    )


def _proficiency_bonus(level: int) -> Inl:
    return text(f"+{math.ceil(level / 4) + 1}")


def class_table(
    record: JsonObj,
    features: Sequence[FeatureRef],
    targets: Mapping[str, Target],
    normalizer: Normalizer,
) -> Table:
    """The class progression table: level, proficiency bonus, features, class columns."""
    groups = objects(record.get("classTableGroups"))
    levels = max([*(f.level for f in features), _group_rows(groups)], default=0) or MAX_LEVEL

    def feature_cell(level: int) -> Inl:
        links: list[Inl] = []
        for feature in features:
            target = targets.get(feature.ref.id)
            if feature.level != level or (
                target is not None and get_text(target.record, "type") == "inset"
            ):
                continue
            links.append((_feature_link(feature, feature.display),))
        return join_inl(links, ", ") if links else text("—")

    lead: list[tuple[Col, Callable[[int], Inl]]] = [
        (Col(text("Level"), "c"), lambda level: text(ordinal_suffix(level))),
        (Col(text("Proficiency Bonus"), "c"), _proficiency_bonus),
        (Col(text("Features")), feature_cell),
    ]
    return progression_table(groups, levels, lead, normalizer, get_text(record, "name"))


# --- class ----------------------------------------------------------------------------------


@dataclass(frozen=True, slots=True)
class ClassData:
    """Everything a class body needs besides the class record."""

    targets: Mapping[str, Target]
    subclasses: Sequence[JsonObj]
    embedder: Embedder


def class_fields(record: JsonObj, style: Edition, normalizer: Normalizer) -> list[Field]:
    """Header fields `hitDie`, `primaryAbility`, `saves`, `armor`, `weapons`, `tools`, `skills`."""
    parse = normalizer.inline.parse
    name = get_text(record, "name")
    profs = obj_or_none(record.get("startingProficiencies")) or {}
    markup: list[tuple[str, str]] = []
    if (hd := obj_or_none(record.get("hd"))) is not None:
        markup.append(("hitDie", class_text.hit_die_field(hd, name, style)))
    if "primaryAbility" in record:
        markup.append(("primaryAbility", class_text.primary_ability(record["primaryAbility"])))
    if "proficiency" in record:
        markup.append(("saves", class_text.saves(record["proficiency"])))
    if "armor" in profs:
        markup.append(("armor", class_text.armor(profs["armor"], style)))
    if "weapons" in profs:
        markup.append(("weapons", class_text.weapons(profs["weapons"], style)))
    if "tools" in profs:
        markup.append(("tools", class_text.tools(profs["tools"], style)))
    if "skills" in profs:
        markup.append(("skills", class_text.skills(profs["skills"], style)))
    return [Field(key, parse(value)) for key, value in markup if value]


def _labelled(label: str, value: Inl) -> Para:
    return Para(merge_text([_bold(label), " ", *value]))


def hit_points_blocks(record: JsonObj, style: Edition, normalizer: Normalizer) -> list[Block]:
    """The *Hit Points* section of the class sidebar."""
    hd = obj_or_none(record.get("hd"))
    if hd is None:
        return []
    lines = class_text.hit_points_lines(hd, get_text(record, "name"), style)
    paras = tuple(_labelled(label, normalizer.inline.parse(value)) for label, value in lines)
    return [Sec(paras, text("Hit Points"), "h", 0)]


def equipment_blocks(record: JsonObj, normalizer: Normalizer) -> list[Block]:
    """Port of `Renderer.class.getHtmlPtStartingEquipment` as a *Starting Equipment* section."""
    equip = obj_or_none(record.get("startingEquipment"))
    if equip is None:
        return []
    default = strings(equip.get("default"))
    children: list[Block] = []
    if truthy(equip, "additionalFromBackground") and default:
        intro = "You start with the following items, plus anything provided by your background."
        children.append(Para(text(intro)))
        items = tuple(ListItem((Para(normalizer.inline.parse(d)),)) for d in default)
        children.append(ListBlock(items))
        gold = equip.get("goldAlternative")
        if gold is not None:
            children.append(
                Para(
                    merge_text(
                        [
                            "Alternatively, you may start with ",
                            *normalizer.inl(gold),
                            " gp to buy your own equipment.",
                        ]
                    )
                )
            )
    else:
        children.extend(normalizer.blocks(equip.get("entries"), 2))
    return [Sec(tuple(children), text("Starting Equipment"), "h", 0)] if children else []


def multiclassing_blocks(record: JsonObj, style: Edition, normalizer: Normalizer) -> list[Block]:
    """Port of `_getCommonElements_multiclassing` as a *Multiclassing* section."""
    mc = obj_or_none(record.get("multiclassing"))
    if mc is None:
        return []
    parse = normalizer.inline.parse
    requirements = obj_or_none(mc.get("requirements"))
    special = get_text(mc, "requirementsSpecial")
    children: list[Block] = []
    if "primaryAbility" in record:
        children.append(
            Para(
                text(
                    "To qualify for a new class, you must have a score of at least 13 in the"
                    " primary ability of the new class and your current classes."
                )
            )
        )
    elif requirements is not None:
        if abilities := class_text.ability_requirements(requirements):
            children.append(_labelled("Ability Score Minimum:", parse(abilities)))
        children.extend(normalizer.blocks(requirements.get("entries"), 2))
    if special:
        children.append(
            Para(
                text(
                    "To qualify for a new class, you must meet the prerequisites for both your"
                    " current class and your new one."
                )
            )
        )
        children.append(_labelled("Other Prerequisites:", parse(special)))
    children.extend(normalizer.blocks(mc.get("entries"), 2))
    gained = obj_or_none(mc.get("proficienciesGained"))
    if gained is not None:
        if requirements is not None:
            children.append(
                Para(
                    text(
                        "When you gain a level in a class other than your first, you gain only"
                        " some of that class's starting proficiencies."
                    )
                )
            )
        renderers: dict[str, Callable[[Json], str]] = {
            "armor": lambda v: class_text.armor(v, style),
            "weapons": lambda v: class_text.weapons(v, style),
            "tools": lambda v: class_text.tools(v, style),
            "skills": lambda v: class_text.skills(v, style),
        }
        labels = _PROF_LABELS_2014 if style == "2014" else _PROF_LABELS_2024
        children.extend(
            _labelled(label, parse(renderers[key](gained[key])))
            for key, label in labels
            if key in gained
        )
    return [Sec(tuple(children), text("Multiclassing"), "h", 0)] if children else []


def class_feature_blocks(
    record: JsonObj, style: Edition, features: Sequence[FeatureRef], data: ClassData
) -> list[Block]:
    """Every class feature by level, each a section titled with a link to its entry."""
    own_id = class_id(get_text(record, "name"), get_text(record, "source"))
    embed = data.embedder.within(own_id)
    secs: list[Block] = []
    for feature in features:
        name = feature.ref.key.split("|")[0]
        target = data.targets.get(feature.ref.id)
        if target is not None:
            name = get_text(target.record, "name")
        display = name if style == "2014" else f"Level {feature.level}: {name}"
        children = embed(feature.ref, 2) or ()
        secs.append(Sec(children, (_feature_link(feature, display),), "h", 1))
    return [Sec(tuple(secs), text("Class Features"), "h", 0)] if secs else []


def subclass_list_blocks(subclasses: Sequence[JsonObj]) -> list[Block]:
    """A *Subclasses* section listing links to the class's subclasses."""
    ordered = sorted(subclasses, key=lambda s: (get_text(s, "name").lower(), subclass_id(s)))
    items = tuple(
        ListItem(
            (
                Para(
                    (
                        PendingLink(
                            "subclass",
                            subclass_id(s).partition(":")[2],
                            text(get_text(s, "name")),
                            "subclass",
                        ),
                    )
                ),
            )
        )
        for s in ordered
    )
    return [Sec((ListBlock(items),), text("Subclasses"), "h", 0)] if items else []


def record_lookup(targets: Mapping[str, Target]) -> FeatureLookup:
    """The record behind a feature reference, for the rules data."""

    def lookup(ref: Ref) -> JsonObj | None:
        target = targets.get(ref.id)
        return target.record if target is not None else None

    return lookup


def class_facets(record: JsonObj) -> dict[str, FacetValue]:
    """Class facets (§6.2)."""
    out: dict[str, FacetValue] = {}
    hd = obj_or_none(record.get("hd"))
    faces = get_int(hd, "faces") if hd is not None else None
    if faces is not None:
        out["hitDie"] = faces
    if abilities := class_text.primary_abilities(record.get("primaryAbility")):
        out["primaryAbility"] = abilities
    if progression := get_text(record, "casterProgression"):
        out["casterProgression"] = progression
    if ability := get_text(record, "spellcastingAbility"):
        out["spellcastingAbility"] = ability
    return out


def build_class(record: JsonObj, ctx: BuildContext, data: ClassData, fluff: FluffIndex) -> Entry:
    """Build one class entry: header, progression table, sidebar sections, features."""
    source = get_text(record, "source")
    style = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=style))
    features = feature_refs(record.get("classFeatures"), "classFeature")
    blocks: list[Block] = [
        class_table(record, features, data.targets, normalizer),
        *hit_points_blocks(record, style, normalizer),
        *equipment_blocks(record, normalizer),
        *multiclassing_blocks(record, style, normalizer),
        *class_feature_blocks(record, style, features, data),
        *subclass_list_blocks(data.subclasses),
    ]
    lookup = record_lookup(data.targets)
    rules, rule_findings = rules_of(lambda r, scope: class_rules(r, scope, lookup), record, style)
    parts = EntryParts(
        header=Header(text("Class"), tuple(class_fields(record, style, normalizer))),
        blocks=tuple(blocks),
        facets=class_facets(record),
        rules=rules,
        findings=rule_findings,
    )
    return make_entry(
        "class", record, edition=style, parts=parts, normalizer=normalizer, fluff=fluff
    )


# --- subclass -------------------------------------------------------------------------------


def subclass_blocks(
    record: JsonObj, normalizer: Normalizer, targets: Mapping[str, Target], embed: Embedder
) -> list[Block]:
    """The progression table (`table_groups`), then every subclass feature by level.

    The first feature, when named like the subclass, is its introduction: its blocks are
    inlined. Every other feature is a section titled `Level N: <link>`.
    """
    features = feature_refs(record.get("subclassFeatures"), "subclassFeature")
    groups = table_groups(record, min((f.level for f in features), default=1))
    blocks: list[Block] = []
    if groups:
        lead: list[tuple[Col, Callable[[int], Inl]]] = [
            (Col(text("Level"), "c"), lambda level: text(ordinal_suffix(level)))
        ]
        blocks.append(progression_table(groups, _group_rows(groups), lead, normalizer))
    for index, feature in enumerate(features):
        target = targets.get(feature.ref.id)
        name = get_text(target.record, "name") if target is not None else feature.display
        if index == 0 and name == get_text(record, "name"):
            blocks.extend(level_prefixed(embed(feature.ref, 1) or (), targets))
            continue
        children = level_prefixed(embed(feature.ref, 2) or (), targets)
        title = (_feature_link(feature, f"Level {feature.level}: {name}"),)
        blocks.append(Sec(children, title, "h", 1))
    return blocks


def subclass_fluff_key(record: JsonObj) -> tuple[str, str, str, str]:
    """Fluff lookup key: `(shortName, className, classSource, source)`, lowercase."""
    return (
        get_text(record, "shortName").lower(),
        get_text(record, "className").lower(),
        get_text(record, "classSource").lower(),
        get_text(record, "source").lower(),
    )


def build_subclass(
    record: JsonObj,
    ctx: BuildContext,
    data: ClassData,
    parent: JsonObj | None,
    fluff: Mapping[tuple[str, str, str, str], JsonObj],
) -> Entry:
    """Build one subclass entry."""
    source = get_text(record, "source")
    style = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=style))
    own_id = subclass_id(record)
    class_name, class_source = get_text(record, "className"), get_text(record, "classSource")
    title = get_text(parent, "subclassTitle") if parent is not None else ""
    facets: dict[str, FacetValue] = {"class": class_id(class_name, class_source)}
    if progression := get_text(record, "casterProgression"):
        facets["casterProgression"] = progression
    lookup = record_lookup(data.targets)
    rules, rule_findings = rules_of(
        lambda r, scope: subclass_rules(r, scope, lookup, parent), record, style
    )
    parts = EntryParts(
        header=Header(text(title or f"{class_name} Subclass")),
        blocks=tuple(
            subclass_blocks(record, normalizer, data.targets, data.embedder.within(own_id))
        ),
        facets=facets,
        rules=rules,
        findings=rule_findings,
    )
    fluff_ref = obj_or_none((obj_or_none(record.get("fluff")) or {}).get("_subclassFluff"))
    fluff_record = fluff.get(subclass_fluff_key(fluff_ref or record))
    entry_fluff = FluffIndex(
        {}
        if fluff_record is None
        else {(get_text(record, "name").lower(), source.lower()): fluff_record}
    )
    entry = make_entry(
        "subclass", record, edition=style, parts=parts, normalizer=normalizer, fluff=entry_fluff
    )
    return replace(entry, id=own_id, parent_id=class_id(class_name, class_source))


# --- features -------------------------------------------------------------------------------


def build_feature(kind: str, record: JsonObj, ctx: BuildContext, embedder: Embedder) -> Entry:
    """Build one class feature (`classfeature`) or subclass feature (`subclassfeature`)."""
    source = get_text(record, "source")
    style = entity_edition(record, source, ctx.sources)
    is_class = kind == "classfeature"
    own_id = class_feature_id(record) if is_class else subclass_feature_id(record)
    normalizer = Normalizer(NormalizeOptions(style=style, embed=embedder.within(own_id)))
    level = _level(record, own_id)
    class_name, class_source = get_text(record, "className"), get_text(record, "classSource")
    if is_class:
        owner_name = class_name
        parent_id = class_id(class_name, class_source)
        facets: dict[str, FacetValue] = {"class": parent_id, "level": level}
    else:
        owner_name = get_text(record, "subclassShortName")
        parent_id = make_id(
            "subclass", owner_name, class_name, class_source, get_text(record, "subclassSource")
        )
        facets = {"subclass": parent_id, "level": level}
    parts = EntryParts(
        header=Header(text(f"{owner_name} Feature, Level {level}")),
        blocks=tuple(feature_blocks(record, normalizer, FEATURE_DEPTH)),
        facets=facets,
    )
    entry = make_entry(kind, record, edition=style, parts=parts, normalizer=normalizer, fluff=None)
    return replace(entry, id=own_id, parent_id=parent_id)


# --- category -------------------------------------------------------------------------------


def _class_key(name: str, source: str) -> tuple[str, str]:
    return name.lower(), source.lower()


def subclasses_of(record: JsonObj, subclasses: Sequence[JsonObj]) -> list[JsonObj]:
    """The class's own subclasses plus those of `includeSubclassesFrom` classes."""
    keys = {_class_key(get_text(record, "name"), get_text(record, "source"))}
    for uid in strings(record.get("includeSubclassesFrom")):
        name, _, source = uid.partition("|")
        keys.add(_class_key(name, source or "PHB"))
    return [
        s
        for s in subclasses
        if _class_key(get_text(s, "className"), get_text(s, "classSource")) in keys
    ]


def load(reader: Reader) -> RawFiles:
    """Read the class files, their fluff and the optional features (for `refOptionalfeature`)."""
    return {
        **read_indexed(reader, CLASS_DIR, "index.json"),
        **read_indexed(reader, CLASS_DIR, "fluff-index.json"),
        **read_files(reader, [optfeatures.DATA_PATH]),
    }


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every class, subclass, class feature and subclass feature entry."""
    class_copies = _resolve(files, "class")
    subclass_copies = _resolve(files, "subclass")
    class_feature_copies = _resolve(files, "classFeature")
    subclass_feature_copies = _resolve(files, "subclassFeature")
    classes = class_copies.records
    subclasses = subclass_copies.records
    class_features = class_feature_copies.records
    subclass_features = subclass_feature_copies.records
    targets = target_index(class_features, subclass_features, optfeatures.optfeature_records(files))
    embedder = Embedder(targets, ctx.sources)
    class_fluff = FluffIndex.of(_resolve(files, "classFluff").records)
    subclass_fluff = {subclass_fluff_key(f): f for f in _resolve(files, "subclassFluff").records}
    by_key = {_class_key(get_text(c, "name"), get_text(c, "source")): c for c in classes}
    entries: list[Entry] = []
    for record in classes:
        data = ClassData(targets, subclasses_of(record, subclasses), embedder)
        entry = build_class(record, ctx, data, class_fluff)
        entries.append(_with_findings(entry, class_copies.findings_for(record)))
    base = ClassData(targets, (), embedder)
    for record in subclasses:
        parent = by_key.get(
            _class_key(get_text(record, "className"), get_text(record, "classSource"))
        )
        entry = build_subclass(record, ctx, base, parent, subclass_fluff)
        entries.append(_with_findings(entry, subclass_copies.findings_for(record)))
    for record in class_features:
        entry = build_feature("classfeature", record, ctx, embedder)
        entries.append(_with_findings(entry, class_feature_copies.findings_for(record)))
    for record in subclass_features:
        entry = build_feature("subclassfeature", record, ctx, embedder)
        entries.append(_with_findings(entry, subclass_feature_copies.findings_for(record)))
    return entries


CATEGORY = Category(name="classes", kinds=KINDS, load=load, build=build)
