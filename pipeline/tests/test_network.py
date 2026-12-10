"""Live upstream tests; deselected by default (run with `uv run pytest -m network`)."""

import re

import pytest

from fivee_pipeline.fetch import UpstreamFiles, http_get
from fivee_pipeline.jsonutil import as_obj
from fivee_pipeline.upstream import latest_tag

pytestmark = pytest.mark.network


def test_latest_tag_looks_like_a_version():
    assert re.fullmatch(r"v\d+\.\d+\.\d+", latest_tag())


def test_downloads_spell_index_into_cache(tmp_path):
    reader = UpstreamFiles(tmp_path, latest_tag(), http_get)
    index = as_obj(reader.read_json("data/spells/index.json"), "index")
    assert "XPHB" in index
    assert (tmp_path / "data" / "spells" / "index.json").is_file()
