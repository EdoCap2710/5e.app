"""Species and races (kind `race`), with merged subraces and `_versions` (data-format §2.5, §5.1).

Every `race` record becomes an entry. A race that has subraces is also an entry of its own (the
*base race*, listing its subraces), and each subrace is merged into a copy of the race as upstream
`Renderer.race.mergeSubraces` does. `_versions` of a race or merged subrace become entries whose
parent is that race.
"""

import copy
from dataclasses import dataclass, replace
from typing import Final
lazy from collections.abc import Mapping, Sequence

from fivee_pipeline.body import Block, Field, Header, Hr, Inl, text
from fivee_pipeline.categories import race_text
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.copy_resolver import CopyResult, record_uid, resolve_copies
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_text,
    list_of,
    obj_or_none,
    objects,
    strings,
    truthy,
)
from fivee_pipeline.kinds import make_id
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.ruledata.common import rules_of
from fivee_pipeline.ruledata.options import race_rules
from fivee_pipeline.sources import SourceCatalog, entity_edition
from fivee_pipeline.versions import expand_versions
lazy from fivee_pipeline.model import Edition, Entry, FacetValue, Finding

KIND = "race"
DATA_PATH = "data/races.json"
FLUFF_PATH = "data/fluff-races.json"
BODY_DEPTH = 2
"""Upstream renders the entries inside a depth-1 wrapper, so named entries are run-in."""

_ABILITIES = tuple(race_text.ABILITIES)
_LINEAGE_WEIGHTS = {
    "VRGR": [[2, 1], [1, 1, 1]],
    "UA1": [[2, 1]],
}
"""Ability scores that upstream generates for legacy lineage races (`mergeSubraces`)."""
_LINEAGE_LANGUAGES: Final = (
    "You can speak, read, and write Common and one other language that you and your DM agree is"
    " appropriate for your character."
)
_DROPPED_FROM_SUBRACE: Final = (
    "subraces",
    "srd",
    "srd52",
    "basicRules",
    "basicRules2024",
    "_versions",
    "hasFluff",
    "hasFluffImages",
    "reprintedAs",
)


@dataclass(frozen=True, slots=True)
class RaceRecord:
    """A race record ready to build: merged, versions expanded, with its context."""

    record: JsonObj
    parent_id: str | None = None
    findings: tuple[Finding, ...] = ()
    fluff_names: tuple[tuple[str, str], ...] = ()
    """Extra `(name, source)` pairs whose fluff to use when the record has none of its own."""


def _has(obj: JsonObj, key: str) -> bool:
    """Whether `obj[key]` is present and truthy in the JavaScript sense."""
    return bool(obj.get(key))


def subrace_name(race_name: str, subrace_name: str | None) -> str:
    """Port of `Renderer.race.getSubraceName`: `Elf (High)`, `Elf (Drow; Descent)`."""
    if subrace_name is None or subrace_name == "":
        return race_name
    open_at = race_name.find("(")
    if race_name.endswith(")") and open_at >= 0:
        return f"{race_name[:open_at]}({race_name[open_at + 1 : -1]}; {subrace_name})"
    return f"{race_name} ({subrace_name})"


# --- legacy lineages ------------------------------------------------------------------------


def _with_lineage_defaults(race: JsonObj) -> JsonObj:
    lineage = race.get("lineage")
    if not isinstance(lineage, str) or get_text(race, "edition") not in ("", "classic"):
        return race
    out = copy.deepcopy(race)
    weights = _LINEAGE_WEIGHTS.get(lineage)
    if weights is not None and not _has(out, "ability"):
        abilities: list[Json] = [
            {"choose": {"weighted": {"from": list(_ABILITIES), "weights": list(w)}}}
            for w in weights
        ]
        out["ability"] = abilities
    if not _has(out, "languageProficiencies"):
        entries = list_of(out.get("entries"))
        out["entries"] = [
            *entries,
            {"type": "entries", "name": "Languages", "entries": [_LINEAGE_LANGUAGES]},
        ]
        out["languageProficiencies"] = [{"common": True, "anyStandard": 1}]
    return out


# --- merging subraces -----------------------------------------------------------------------


def _merge_skills(target: JsonObj, subrace: JsonObj, label: str) -> None:
    skills = subrace.pop("skillProficiencies", None)
    if skills is None:
        return
    overwrite = obj_or_none(subrace.get("overwrite")) or {}
    base = target.get("skillProficiencies")
    if not bool(base) or _has(overwrite, "skillProficiencies"):
        target["skillProficiencies"] = skills
        return
    if not isinstance(base, list) or not isinstance(skills, list) or len(base) != 1 != len(skills):
        msg = f"{label}: merging subrace skill proficiencies with choices is not supported"
        raise ValueError(msg)
    first = obj_or_none(base[0]) or {}
    first.update(obj_or_none(skills[0]) or {})
    target["skillProficiencies"] = [first]


def _merge_abilities(target: JsonObj, subrace: JsonObj, label: str) -> None:
    abilities = subrace.pop("ability", None)
    if abilities is None:
        return
    overwrite = obj_or_none(subrace.get("overwrite")) or {}
    own = list_of(abilities)
    if _has(overwrite, "ability") or not _has(target, "ability"):
        target["ability"] = [{} for _ in own]
    merged = list(list_of(target.get("ability")))
    if len(merged) != len(own):
        msg = f"{label}: race and subrace ability arrays differ in length"
        raise ValueError(msg)
    target["ability"] = [
        {**(obj_or_none(a) or {}), **(obj_or_none(b) or {})}
        for a, b in zip(merged, own, strict=True)
    ]


def _merge_entries(target: JsonObj, subrace: JsonObj) -> None:
    extra = subrace.pop("entries", None)
    if extra is None:
        return
    entries = list(list_of(target.get("entries")))
    for entry in list_of(extra):
        data = obj_or_none((obj_or_none(entry) or {}).get("data")) or {}
        overwrite = get_text(data, "overwrite").lower().strip()
        index = next(
            (
                i
                for i, e in enumerate(entries)
                if overwrite and get_text(obj_or_none(e) or {}, "name").lower().strip() == overwrite
            ),
            None,
        )
        if overwrite and index is not None:
            entries[index] = entry
        else:
            entries.append(entry)
    target["entries"] = entries


def merged_subrace(race: JsonObj, subrace: JsonObj) -> JsonObj:
    """Port of `Renderer.race._getMergedSubrace`: the race with one subrace applied."""
    merged = copy.deepcopy(race)
    sub = copy.deepcopy(subrace)
    label = f"{get_text(race, 'name')}|{get_text(race, 'source')} + {get_text(sub, 'name')}"
    merged["_baseName"] = get_text(race, "name")
    merged["_baseSource"] = get_text(race, "source")
    for key in _DROPPED_FROM_SUBRACE:
        merged.pop(key, None)
    if name := get_text(sub, "name"):
        merged["_subraceName"] = name
        merged["name"] = subrace_name(get_text(merged, "name"), name)
    sub.pop("name", None)
    _merge_abilities(merged, sub, label)
    _merge_entries(merged, sub)
    overwrite = obj_or_none(sub.get("overwrite")) or {}
    if (tags := sub.pop("traitTags", None)) is not None:
        merged["traitTags"] = (
            tags
            if _has(overwrite, "traitTags")
            else [*list_of(merged.get("traitTags")), *list_of(tags)]
        )
    if (languages := sub.pop("languageProficiencies", None)) is not None:
        merged["languageProficiencies"] = (
            languages
            if _has(overwrite, "languageProficiencies")
            else [*list_of(merged.get("languageProficiencies")), *list_of(languages)]
        )
    _merge_skills(merged, sub, label)
    merged.update(sub)
    return {k: v for k, v in merged.items() if v is not None}


def _base_race(race: JsonObj, subraces: Sequence[JsonObj], sources: SourceCatalog) -> JsonObj:
    """The entry of a race that has subraces, listing them (`isAddBaseRaces`)."""
    base = {k: v for k, v in copy.deepcopy(race).items() if k != "subraces"}
    base["_isBaseRace"] = True
    race_name = get_text(race, "name")
    if any(not get_text(s, "name") for s in subraces):
        base["_rawName"] = race_name
        base["name"] = f"{race_name} (Base)"
    counts: dict[str, int] = {}
    for sub in subraces:
        key = get_text(sub, "name").lower() or "_"
        counts[key] = counts.get(key, 0) + 1
    items: list[str] = []
    for sub in subraces:
        id_name = subrace_name(race_name, get_text(sub, "name") or None)
        source = get_text(sub, "source")
        if counts[get_text(sub, "name").lower() or "_"] > 1:
            abbreviation = sources.get(source).abbreviation
            items.append(f"{{@race {id_name}|{source}|{id_name} ({abbreviation})}}")
        else:
            items.append(f"{{@race {id_name}|{source}}}")
    entries = list_of(race.get("entries"))
    base_entries: list[Json] = [
        "This race has multiple subraces, as listed below:",
        {"type": "list", "items": list(items)},
    ]
    if entries:
        base_entries.append(
            {"type": "entries", "name": "Traits", "entries": copy.deepcopy(list(entries))}
        )
    base["_baseRaceEntries"] = base_entries
    return base


def _sort_key(sub: JsonObj, sources: SourceCatalog) -> tuple[str, str]:
    return (
        get_text(sub, "name").lower() or "_",
        sources.get(get_text(sub, "source")).abbreviation.lower(),
    )


def attach_subraces(races: Sequence[JsonObj], subraces: Sequence[JsonObj]) -> list[JsonObj]:
    """Races with their `subraces` list filled from the top-level `subrace` records."""
    out = [copy.deepcopy(r) for r in races]
    by_key = {(get_text(r, "name"), get_text(r, "source")): r for r in out}
    for sub in subraces:
        key = (get_text(sub, "raceName"), get_text(sub, "raceSource"))
        parent = by_key.get(key)
        if parent is None:
            msg = f"subrace {get_text(sub, 'name')!r} has no race {key[0]}|{key[1]}"
            raise ValueError(msg)
        own = copy.deepcopy(sub)
        own.pop("raceName", None)
        own.pop("raceSource", None)
        parent["subraces"] = [*list_of(parent.get("subraces")), own]
    return out


def race_records(
    races: Sequence[JsonObj],
    subraces: Sequence[JsonObj],
    sources: SourceCatalog,
    findings: Mapping[str, tuple[Finding, ...]],
) -> list[RaceRecord]:
    """Port of `DataUtil.race.getPostProcessedSiteJson` with base races, then `_versions`."""
    out: list[RaceRecord] = []
    for race in attach_subraces(races, subraces):
        race = _with_lineage_defaults(race)  # noqa: PLW2901 - legacy defaults
        race_findings = findings.get(f"race|{record_uid(race, 'race')}", ())
        subs = objects(race.get("subraces"))
        if not subs:
            out.append(RaceRecord(race, None, race_findings))
            continue
        for sub in subs:
            sub["source"] = get_text(sub, "source") or get_text(race, "source")
        subs.sort(key=lambda s: _sort_key(s, sources))
        base = _base_race(race, subs, sources)
        base_id = _record_id(base)
        out.append(RaceRecord(base, None, race_findings))
        for sub in subs:
            uid = record_uid({**sub, "raceName": get_text(race, "name")}, "subrace")
            out.append(
                RaceRecord(merged_subrace(race, sub), base_id, findings.get(f"subrace|{uid}", ()))
            )
    return out


def _record_id(record: JsonObj) -> str:
    return make_id(KIND, get_text(record, "name"), get_text(record, "source"))


def with_versions(items: Sequence[RaceRecord]) -> list[RaceRecord]:
    """Each record followed by the records of its `_versions`."""
    out: list[RaceRecord] = []
    for item in items:
        out.append(item)
        parent_id = _record_id(item.record)
        for version in expand_versions(item.record, KIND):
            record = dict(version.record)
            for flag in ("hasFluff", "hasFluffImages"):
                if flag in item.record:
                    record[flag] = item.record[flag]
            names = (
                (get_text(item.record, "name"), get_text(item.record, "source")),
                *item.fluff_names,
            )
            out.append(RaceRecord(record, parent_id, version.findings, names))
    return out


# --- header ---------------------------------------------------------------------------------


def _creature_types(record: JsonObj) -> Json:
    return record.get("creatureTypes") or ["humanoid"]


def header_fields(record: JsonObj, style: Edition, normalizer: Normalizer) -> list[Field]:
    """Header fields `creatureType`, `size`, `speed`, `abilityScores` (§5.1)."""
    parse = normalizer.inline.parse
    markup: list[tuple[str, str]] = []
    ability_entry = record.get("abilityEntry")
    if ability_entry is not None:
        markup.append(("abilityScores", race_text.entry_text(ability_entry)))
    elif _has(record, "ability"):
        markup.append(("abilityScores", race_text.ability_text(record["ability"])))
    if (entry := record.get("creatureTypesEntry")) is not None:
        markup.append(("creatureType", race_text.entry_text(entry)))
    else:
        types = _creature_types(record)
        if style == "2024":
            markup.append(("creatureType", race_text.creature_types_text(types)))
        else:
            shown = [
                t for t in list_of(record.get("creatureTypes")) if str(t).lower() != "humanoid"
            ]
            if shown:
                markup.append(("creatureType", race_text.creature_types_text(shown)))
    if (entry := record.get("sizeEntry")) is not None:
        markup.append(("size", race_text.entry_text(entry)))
    elif _has(record, "size"):
        markup.append(("size", race_text.size_text(record["size"])))
    if (entry := record.get("speedEntry")) is not None:
        markup.append(("speed", race_text.entry_text(entry)))
    elif record.get("speed") is not None:
        markup.append(("speed", race_text.speed_text(record["speed"], style)))
    order = {"creatureType": 0, "size": 1, "speed": 2, "abilityScores": 3}
    markup.sort(key=lambda kv: order[kv[0]])
    return [Field(key, parse(value)) for key, value in markup if value]


def facets(record: JsonObj) -> dict[str, FacetValue]:
    """Race facets (§6.2)."""
    out: dict[str, FacetValue] = {}
    sizes = {
        race_text.SIZES[s].lower() for s in strings(record.get("size")) if s in race_text.SIZES
    }
    if sizes:
        out["size"] = tuple(sorted(sizes, key=race_text.SIZE_NAMES.index))
    if (walk := race_text.walk_speed(record.get("speed"))) is not None:
        out["speed"] = walk
    if (darkvision := get_int(record, "darkvision")) is not None:
        out["darkvision"] = darkvision
    out["creatureType"] = race_text.creature_type_list(_creature_types(record))
    out["lineage"] = truthy(record, "lineage") or isinstance(record.get("lineage"), str)
    bonuses = [
        a
        for ability in objects(record.get("ability"))
        for a in _ABILITIES
        if (get_int(ability, a) or 0) > 0
    ]
    if bonuses:
        out["abilityBonus"] = tuple(dict.fromkeys(bonuses))
    return out


# --- body -----------------------------------------------------------------------------------


def body_blocks(record: JsonObj, normalizer: Normalizer) -> list[Block]:
    """The entries (or, for a base race, the subrace list and traits) plus height and weight."""
    if truthy(record, "_isBaseRace"):
        return normalizer.blocks(record.get("_baseRaceEntries"), BODY_DEPTH)
    blocks = normalizer.blocks(record.get("entries"), BODY_DEPTH)
    height_weight = obj_or_none(record.get("heightAndWeight"))
    if height_weight is not None:
        blocks.append(Hr())
        blocks.extend(normalizer.blocks(race_text.height_weight_entries(height_weight), 1))
    return blocks


def subtitle(style: Edition) -> Inl:
    """`Species` (2024) or `Race` (2014)."""
    return text("Species" if style == "2024" else "Race")


def build_race(item: RaceRecord, ctx: BuildContext, fluff: FluffIndex) -> Entry:
    """Build one race entry."""
    record = item.record
    source = get_text(record, "source")
    style = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=style))
    rules, rule_findings = rules_of(race_rules, record, style)
    parts = EntryParts(
        header=Header(subtitle(style), tuple(header_fields(record, style, normalizer))),
        blocks=tuple(body_blocks(record, normalizer)),
        facets=facets(record),
        rules=rules,
        findings=rule_findings,
    )
    entry = make_entry(
        KIND,
        record,
        edition=style,
        parts=parts,
        normalizer=normalizer,
        fluff=fluff_for(item, fluff),
    )
    return replace(entry, parent_id=item.parent_id, findings=(*entry.findings, *item.findings))


def fluff_for(item: RaceRecord, fluff: FluffIndex) -> FluffIndex:
    """A fluff index that also answers for the base race and the parent of a version."""
    record = item.record
    name, source = get_text(record, "name"), get_text(record, "source")
    if fluff.find(name, source) is not None:
        return fluff
    candidates = [(get_text(record, "_rawName"), source), *item.fluff_names]
    for candidate_name, candidate_source in candidates:
        found = fluff.find(candidate_name, candidate_source) if candidate_name else None
        if found is not None:
            return FluffIndex({**fluff.by_key, (name.lower(), source.lower()): found})
    return fluff


# --- category -------------------------------------------------------------------------------


def resolved(files: RawFiles, prop: str) -> CopyResult:
    """Resolve the `_copy` of every `prop` record; an unresolvable copy fails the build."""
    result = resolve_copies(records(files, prop), prop)
    result.raise_on_fatal()
    return result


def load(reader: Reader) -> RawFiles:
    """Read the races and their fluff."""
    return read_files(reader, [DATA_PATH, FLUFF_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every race entry: races, base races, merged subraces and versions."""
    races = resolved(files, "race")
    subraces = resolved(files, "subrace")
    fluff = FluffIndex.of(resolved(files, "raceFluff").records)
    findings = {
        **{f"race|{record_uid(r, 'race')}": races.findings_for(r) for r in races.records},
        **{
            f"subrace|{record_uid(s, 'subrace')}": subraces.findings_for(s)
            for s in subraces.records
        },
    }
    items = with_versions(race_records(races.records, subraces.records, ctx.sources, findings))
    return [build_race(item, ctx, fluff) for item in items]


CATEGORY = Category(name="races", kinds=(KIND,), load=load, build=build)
