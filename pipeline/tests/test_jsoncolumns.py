"""Compressed JSON columns (data-format §3.5)."""

import base64

import pytest

from fivee_pipeline.jsoncolumns import (
    DICTIONARY_SIZE,
    compress,
    decompress,
    dictionary_text,
    train_dictionary,
)

BODY = '{"blocks":[{"t":"p","c":["Some text."]}]}'
HEADER = '{"fields":[{"k":"time","v":["Action"]}]}'
FACETS = '{"level":3,"school":"evocation"}'


def test_round_trip_with_a_dictionary():
    zdict = (HEADER + FACETS + BODY).encode()
    assert decompress(compress(BODY, zdict), zdict) == BODY


def test_dictionary_shortens_values_it_contains():
    zdict = (HEADER + FACETS + BODY).encode()
    assert len(compress(BODY, zdict)) < len(compress(BODY, b""))


def test_truncated_value_is_rejected():
    data = compress(BODY, b"")
    with pytest.raises(ValueError, match="truncated compressed JSON"):
        decompress(data[:-2], b"")


def test_too_few_samples_fall_back_to_the_samples_themselves():
    zdict = train_dictionary([HEADER.encode()], [FACETS.encode()], [BODY.encode()])
    assert zdict == (FACETS + HEADER + BODY).encode()


def test_trained_dictionary_fills_the_window():
    bodies = [f'{{"blocks":[{{"t":"p","c":["Entry {i}: {"word " * (i % 50)}"]}}]}}'.encode()
              for i in range(3000)]  # fmt: skip
    zdict = train_dictionary([HEADER.encode()] * 100, [FACETS.encode()] * 100, bodies)
    assert len(zdict) == DICTIONARY_SIZE


def test_very_long_headers_are_not_training_samples():
    prose = f'{{"rules":"{"unique prose " * 400}"}}'.encode()
    zdict = train_dictionary([HEADER.encode(), prose], [FACETS.encode()], [BODY.encode()])
    assert zdict == (FACETS + HEADER + BODY).encode()


def test_dictionary_text_is_standard_base64():
    assert base64.b64decode(dictionary_text(b"\xff\x00ab")) == b"\xff\x00ab"
