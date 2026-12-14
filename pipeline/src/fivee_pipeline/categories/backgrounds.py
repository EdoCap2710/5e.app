"""Backgrounds (kind `background`), with their fluff and `_copy` (data-format §5.1, §6.2).

The upstream `entries` already list the ability scores, feat, proficiencies and equipment, so the
header carries only the subtitle.
"""

from dataclasses import replace

from fivee_pipeline.body import Header, text
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.copy_resolver import resolve_copies
from fivee_pipeline.jsonutil import JsonObj, get_text, obj_or_none, objects, strings
from fivee_pipeline.kinds import id_key
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, FluffIndex, make_entry, records
from fivee_pipeline.ruledata.common import rules_of
from fivee_pipeline.ruledata.options import background_rules
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Entry, FacetValue, Ref

KIND = "background"
DATA_PATH = "data/backgrounds.json"
FLUFF_PATH = "data/fluff-backgrounds.json"
BODY_DEPTH = 1
"""Upstream renders the entries inside a depth-0 wrapper."""
_ABILITIES = ("str", "dex", "con", "int", "wis", "cha")


def skill_facet(record: JsonObj) -> tuple[str, ...]:
    """Skills a background grants or offers: fixed ones and every `choose.from` option."""
    out: list[str] = []
    for group in objects(record.get("skillProficiencies")):
        out.extend(k.lower() for k, v in group.items() if v is True)
        out.extend(s.lower() for s in strings((obj_or_none(group.get("choose")) or {}).get("from")))
    return tuple(dict.fromkeys(out))


def ability_facet(record: JsonObj) -> tuple[str, ...]:
    """Abilities a background can raise (2024 `ability`): fixed keys and every option."""
    out: list[str] = []
    for group in objects(record.get("ability")):
        out.extend(a for a in _ABILITIES if a in group)
        choose = obj_or_none(group.get("choose")) or {}
        out.extend(strings(choose.get("from")))
        out.extend(strings((obj_or_none(choose.get("weighted")) or {}).get("from")))
    return tuple(dict.fromkeys(a for a in out if a in _ABILITIES))


def feat_refs(record: JsonObj) -> tuple[Ref, ...]:
    """Feats granted by `feats` (`name|source` keys; `anyFromCategory` and the like are skipped)."""
    keys: list[str] = []
    for group in objects(record.get("feats")):
        for key, granted in group.items():
            name, sep, source = key.partition("|")
            if bool(granted) and sep and name and source:
                keys.append(id_key(name, source))
    return tuple(Ref("feat", key) for key in dict.fromkeys(keys))


def build_background(record: JsonObj, ctx: BuildContext, fluff: FluffIndex) -> Entry:
    """Build one background entry."""
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    facets: dict[str, FacetValue] = {}
    if skills := skill_facet(record):
        facets["skills"] = skills
    if abilities := ability_facet(record):
        facets["abilities"] = abilities
    refs = feat_refs(record)
    rules, rule_findings = rules_of(background_rules, record, edition)
    parts = EntryParts(
        header=Header(text("Background")),
        blocks=tuple(normalizer.blocks(record.get("entries"), BODY_DEPTH)),
        facets=facets,
        facet_refs={"feats": refs} if refs else {},
        rules=rules,
        findings=rule_findings,
    )
    return make_entry(
        KIND, record, edition=edition, parts=parts, normalizer=normalizer, fluff=fluff
    )


def load(reader: Reader) -> RawFiles:
    """Read the backgrounds and their fluff."""
    return read_files(reader, [DATA_PATH, FLUFF_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every background entry."""
    result = resolve_copies(records(files, KIND, [DATA_PATH]), KIND)
    result.raise_on_fatal()
    fluff_result = resolve_copies(
        records(files, "backgroundFluff", [FLUFF_PATH]), "backgroundFluff"
    )
    fluff_result.raise_on_fatal()
    fluff = FluffIndex.of(fluff_result.records)
    out: list[Entry] = []
    for record in result.records:
        entry = build_background(record, ctx, fluff)
        out.append(replace(entry, findings=(*entry.findings, *result.findings_for(record))))
    return out


CATEGORY = Category(name="backgrounds", kinds=(KIND,), load=load, build=build)
