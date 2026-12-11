"""Shared test helpers: real upstream fixtures (v2.42.0 excerpts) and an upstream file tree."""

import json
import shutil
from datetime import UTC, datetime
from pathlib import Path

import pytest

from fivee_pipeline.assemble import BuildInfo
from fivee_pipeline.build import BuildResult, run_build
from fivee_pipeline.build_db import OutputPaths
from fivee_pipeline.fetch import UpstreamFiles
from fivee_pipeline.jsonutil import Json, JsonObj, as_obj, objects, parse_json

FIXTURES = Path(__file__).parent / "fixtures" / "upstream"

TREE: dict[str, str] = {
    "data/spells/spells-fixture.json": "spells.json",
    "data/spells/fluff-spells-fixture.json": "fluff-spells.json",
    "data/generated/gendata-spell-source-lookup.json": "gendata-spell-source-lookup.json",
    "data/conditionsdiseases.json": "conditionsdiseases.json",
    "data/fluff-conditionsdiseases.json": "fluff-conditionsdiseases.json",
    "data/class/class-wizard.json": "class-wizard.json",
    "data/class/fluff-class-wizard.json": "fluff-class-wizard.json",
    "data/races.json": "races.json",
    "data/fluff-races.json": "fluff-races.json",
    "data/backgrounds.json": "backgrounds.json",
    "data/fluff-backgrounds.json": "fluff-backgrounds.json",
    "data/feats.json": "feats.json",
    "data/fluff-feats.json": "fluff-feats.json",
    "data/optionalfeatures.json": "optionalfeatures.json",
    "data/fluff-optionalfeatures.json": "fluff-optionalfeatures.json",
    "data/variantrules.json": "variantrules.json",
    "data/generated/gendata-variantrules.json": "gendata-variantrules.json",
    "data/actions.json": "actions.json",
    "data/skills.json": "skills.json",
    "data/senses.json": "senses.json",
    "data/languages.json": "languages.json",
    "data/fluff-languages.json": "fluff-languages.json",
    "data/deities.json": "deities.json",
    "data/tables.json": "tables.json",
    "data/generated/gendata-tables.json": "gendata-tables.json",
    "data/trapshazards.json": "trapshazards.json",
    "data/fluff-trapshazards.json": "fluff-trapshazards.json",
    "data/items.json": "items.json",
    "data/items-base.json": "items-base.json",
    "data/magicvariants.json": "magicvariants.json",
    "data/fluff-items.json": "fluff-items.json",
    "data/bestiary/bestiary-fixture.json": "bestiary.json",
    "data/bestiary/bestiary-monsters.json": "bestiary-monsters.json",
    "data/bestiary/fluff-bestiary-fixture.json": "fluff-bestiary.json",
    "data/bestiary/legendarygroups.json": "legendarygroups.json",
    "data/bestiary/template.json": "bestiary-template.json",
    "data/books.json": "books.json",
    "data/adventures.json": "adventures.json",
    "js/parser.js": "parser.js",
}
"""Repository path → fixture file, mirroring the upstream layout."""


def fixture(name: str) -> Json:
    """Parse one fixture file."""
    return parse_json((FIXTURES / name).read_bytes())


def record(name: str, prop: str, entity: str, source: str) -> JsonObj:
    """One record of a fixture file by name and source."""
    for item in objects(as_obj(fixture(name), name).get(prop)):
        if item.get("name") == entity and item.get("source") == source:
            return item
    msg = f"{entity}|{source} not in {name}"
    raise KeyError(msg)


@pytest.fixture
def upstream_root(tmp_path: Path) -> Path:
    """A local copy of the upstream repository layout built from the fixtures."""
    root = tmp_path / "upstream"
    for repo_path, name in TREE.items():
        target = root / repo_path
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(FIXTURES / name, target)
    (root / "data/spells/index.json").write_text(json.dumps({"FX": "spells-fixture.json"}))
    (root / "data/spells/fluff-index.json").write_text(
        json.dumps({"FX": "fluff-spells-fixture.json"})
    )
    (root / "data/class/index.json").write_text(json.dumps({"wizard": "class-wizard.json"}))
    (root / "data/class/fluff-index.json").write_text(
        json.dumps({"wizard": "fluff-class-wizard.json"})
    )
    (root / "data/bestiary/index.json").write_text(
        json.dumps({"FX": "bestiary-fixture.json", "MON": "bestiary-monsters.json"})
    )
    (root / "data/bestiary/fluff-index.json").write_text(
        json.dumps({"FX": "fluff-bestiary-fixture.json"})
    )
    return root


BUILD_INFO = BuildInfo("v2.42.0", datetime(2026, 12, 10, 19, 0, tzinfo=UTC), "0.1.0")


@pytest.fixture
def built(upstream_root: Path, tmp_path: Path) -> BuildResult:
    """A database built from the fixture tree, without network."""
    reader = UpstreamFiles(upstream_root, "v2.42.0")
    paths = OutputPaths(tmp_path / "build" / "5e.sqlite", tmp_path / "build", tmp_path / "assets")
    return run_build(reader, paths, BUILD_INFO)
