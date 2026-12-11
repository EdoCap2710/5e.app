"""Language kind: header wording (§5.1), facets (§6.2), body and fluff images."""

import pytest

from conftest import TREE
from fivee_pipeline.body import Para, Styled
from fivee_pipeline.categories import languages
from fivee_pipeline.model import FLAG_FLUFF_IMAGES, Entry, Ref
from fivee_pipeline.plaintext import inl_text
from kind_helpers import entries_of, fields


@pytest.fixture
def language_entries() -> dict[str, Entry]:
    files = {p: TREE[p] for p in (languages.DATA_PATH, languages.FLUFF_PATH)}
    return entries_of(files, languages.build)


def test_language_header_and_facets(language_entries):
    common = language_entries["language:common|phb"]
    assert common.header.subtitle == ("Standard Language",)
    assert fields(common.header) == {"speakers": "humans", "script": "Common"}
    assert common.facets == {"type": "standard", "script": "common"}
    assert common.reprinted_as == (Ref("language", "common|xphb"),)


def test_language_without_type_is_just_language(language_entries):
    gith = language_entries["language:gith|mm"]
    assert gith.header.subtitle == ("Language",)
    assert gith.facets == {"script": "tir'su"}


def test_language_lists_dialects_after_entries(language_entries):
    blocks = language_entries["language:gith|mm"].body.blocks
    assert len(blocks) == 2
    assert isinstance(blocks[1], Para)
    assert inl_text(blocks[1].c).startswith(
        "This language is a family which includes the following dialects: Githyanki, Githzerai."
    )


def test_language_origin_is_a_labelled_paragraph(language_entries):
    abyssal = language_entries["language:abyssal|xphb"]
    first = abyssal.body.blocks[0]
    assert isinstance(first, Para)
    assert first.c[0] == Styled("b", ("Origin:",))
    assert inl_text(first.c) == "Origin: Demons of the Abyss"
    assert abyssal.header.subtitle == ("Rare Language",)


def test_language_fluff_images(language_entries):
    alzhedo = language_entries["language:alzhedo|scag"]
    assert alzhedo.flags & FLAG_FLUFF_IMAGES
    assert len(alzhedo.body.images) == 1


def test_language_scripts_are_not_entries(language_entries):
    assert len(language_entries) == 4
