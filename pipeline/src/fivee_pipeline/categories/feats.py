"""Feats (kind `feat`), with `_versions` and fluff images (data-format §5.1, §6.2).

2024 feats show their category and prerequisite in the subtitle (`General Feat (Prerequisite:
Level 4+)`, upstream `Renderer.feat.getJoinedCategoryPrerequisites`); 2014 feats keep the
subtitle `Feat` and list the prerequisite as a header field.
"""

from dataclasses import replace

from fivee_pipeline.body import Field, Header, Inl
from fivee_pipeline.categories import race_text
from fivee_pipeline.categories.spells import join_conjunct
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.copy_resolver import resolve_copies
from fivee_pipeline.inline import ABILITY_FULL
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_text,
    obj_or_none,
    objects,
    strings,
    truthy,
)
from fivee_pipeline.kinds import make_id
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.prerequisites import (
    feat_category_name,
    prereq_level,
    prerequisite_entry,
)
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.ruledata.common import rules_of
from fivee_pipeline.ruledata.options import feat_rules
from fivee_pipeline.sources import entity_edition
from fivee_pipeline.versions import expand_versions
lazy from fivee_pipeline.model import Edition, Entry, FacetValue, Finding

KIND = "feat"
DATA_PATH = "data/feats.json"
FLUFF_PATH = "data/fluff-feats.json"
BODY_DEPTH = 2
"""Upstream renders the entries inside a depth-1 wrapper, so named entries are run-in."""
_ABILITIES = tuple(ABILITY_FULL)
_NO_SUFFIX_CATEGORIES = frozenset({"FS:P", "FS:R"})


def ability_increase_text(abilities: Json) -> str:
    """Port of `Renderer.feat._mergeAbilityIncrease_getText` for every visible ability option."""
    texts: list[str] = []
    for option in objects(abilities):
        if option.get("hidden") is True:
            continue
        texts.append(_one_increase(option))
    return " ".join(texts)


def _one_increase(option: JsonObj) -> str:
    maximum = get_int(option, "max") or 20
    choose = obj_or_none(option.get("choose"))
    if choose is None:
        return " ".join(
            f"Increase your {ABILITY_FULL[a]} score by {option[a]}, to a maximum of {maximum}."
            for a in option
            if a in ABILITY_FULL
        )
    weighted = obj_or_none(choose.get("weighted"))
    if weighted is not None:
        weights = race_text.int_list(weighted.get("weights"))
        parts = [
            f"{'an' if i == 0 else 'another'} ability score to "
            f"{'increase' if w > 0 else 'decrease'} by {abs(w)}"
            for i, w in enumerate(weights)
        ]
        joined = join_conjunct(parts, ", ", " and ")
        from_ = strings(weighted.get("from"))
        if len(from_) == len(_ABILITIES):
            return f"Choose {joined}."
        names = join_conjunct([ABILITY_FULL[a] for a in from_], ", ", " and ")
        return f"Choose {joined} from among {names}."
    from_ = strings(choose.get("from"))
    amount = get_int(choose, "amount") or 1
    if len(from_) == len(_ABILITIES):
        entry = get_text(choose, "entry")
        if entry:
            return entry
        return f"Increase one ability score of your choice by {amount}, to a maximum of {maximum}."
    names = join_conjunct([ABILITY_FULL[a] for a in from_], ", ", " or ")
    return f"Increase your {names} by {amount}, to a maximum of {maximum}."


def ability_facet(record: JsonObj) -> tuple[str, ...]:
    """Abilities a feat can raise: fixed keys and every option of a choice."""
    out: list[str] = []
    for option in objects(record.get("ability")):
        out.extend(a for a in _ABILITIES if a in option)
        choose = obj_or_none(option.get("choose")) or {}
        out.extend(strings(choose.get("from")))
        out.extend(strings((obj_or_none(choose.get("weighted")) or {}).get("from")))
    return tuple(dict.fromkeys(a for a in out if a in _ABILITIES))


def category_text(category: str) -> str:
    """`General Feat`, `Fighting Style Replacement (Paladin)`; empty without a category."""
    if not category:
        return ""
    name = feat_category_name(category)
    return name if category in _NO_SUFFIX_CATEGORIES else f"{name} Feat"


def subtitle_and_prerequisite(record: JsonObj, style: Edition) -> tuple[str, str, tuple[str, ...]]:
    """`(subtitle markup, prerequisite markup for a field, prerequisite keys left out)`."""
    category = category_text(get_text(record, "category"))
    prerequisite, unknown = prerequisite_entry(record.get("prerequisite"), style)
    if style == "2014":
        field, _ = prerequisite_entry(record.get("prerequisite"), style, skip_prefix=True)
        return category or "Feat", field, unknown
    joined = (
        f"{category} ({prerequisite})" if category and prerequisite else category or prerequisite
    )
    return joined or "Feat", "", unknown


def header(record: JsonObj, style: Edition, normalizer: Normalizer) -> Header:
    """The subtitle and the fields `prerequisite` (2014), `abilityIncrease`, `repeatable`."""
    subtitle, prerequisite, unknown = subtitle_and_prerequisite(record, style)
    for key in unknown:
        normalizer.note("dropped_content", f"prerequisite {key}")
    parse = normalizer.inline.parse
    fields: list[Field] = []
    if prerequisite:
        fields.append(Field("prerequisite", parse(prerequisite)))
    if increase := ability_increase_text(record.get("ability")):
        fields.append(Field("abilityIncrease", parse(increase)))
    if truthy(record, "repeatable") and not truthy(record, "repeatableHidden"):
        note = get_text(record, "repeatableNote") or "Yes"
        fields.append(Field("repeatable", parse(note)))
    subtitle_inl: Inl = parse(subtitle)
    return Header(subtitle_inl, tuple(fields))


def facets(record: JsonObj) -> dict[str, FacetValue]:
    """Feat facets (§6.2)."""
    out: dict[str, FacetValue] = {}
    if category := get_text(record, "category"):
        out["category"] = category
    if (level := prereq_level(record.get("prerequisite"))) is not None:
        out["prereqLevel"] = level
    out["hasPrerequisite"] = bool(objects(record.get("prerequisite")))
    if increase := ability_facet(record):
        out["abilityIncrease"] = increase
    out["repeatable"] = truthy(record, "repeatable")
    return out


def build_feat(
    record: JsonObj,
    ctx: BuildContext,
    fluff: FluffIndex,
    parent_id: str | None = None,
    findings: tuple[Finding, ...] = (),
) -> Entry:
    """Build one feat entry."""
    source = get_text(record, "source")
    style = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=style))
    rules, rule_findings = rules_of(feat_rules, record, style)
    parts = EntryParts(
        header=header(record, style, normalizer),
        blocks=tuple(normalizer.blocks(record.get("entries"), BODY_DEPTH)),
        facets=facets(record),
        rules=rules,
        findings=rule_findings,
    )
    entry = make_entry(KIND, record, edition=style, parts=parts, normalizer=normalizer, fluff=fluff)
    return replace(entry, parent_id=parent_id, findings=(*entry.findings, *findings))


def load(reader: Reader) -> RawFiles:
    """Read the feats and their fluff."""
    return read_files(reader, [DATA_PATH, FLUFF_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every feat entry, each followed by the entries of its `_versions`."""
    result = resolve_copies(records(files, KIND, [DATA_PATH]), KIND)
    result.raise_on_fatal()
    fluff_prop = "featFluff"
    fluff_result = resolve_copies(records(files, fluff_prop, [FLUFF_PATH]), fluff_prop)
    fluff_result.raise_on_fatal()
    fluff = FluffIndex.of(fluff_result.records)
    out: list[Entry] = []
    for record in result.records:
        name, source = get_text(record, "name"), get_text(record, "source")
        out.append(build_feat(record, ctx, fluff, None, result.findings_for(record)))
        for version in expand_versions(record, KIND):
            versioned = dict(version.record)
            for flag in ("hasFluff", "hasFluffImages"):
                if flag in record:
                    versioned[flag] = record[flag]
            own = fluff
            if fluff.find(get_text(versioned, "name"), get_text(versioned, "source")) is None:
                parent_fluff = fluff.find(name, source)
                if parent_fluff is not None:
                    own = FluffIndex(
                        {
                            **fluff.by_key,
                            (
                                get_text(versioned, "name").lower(),
                                get_text(versioned, "source").lower(),
                            ): parent_fluff,
                        }
                    )
            parent_id = make_id(KIND, name, source)
            out.append(build_feat(versioned, ctx, own, parent_id, version.findings))
    return out


CATEGORY = Category(name="feats", kinds=(KIND,), load=load, build=build)
