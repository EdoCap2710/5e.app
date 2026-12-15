"""Storage format of the JSON columns `header`, `facets`, `body` of `entry` (data-format §3.5).

Each value is UTF-8 JSON compressed as raw DEFLATE (RFC 1951, no zlib header) with one preset
dictionary per database, stored base64-encoded in `meta.json_dictionary`. A per-row stream keeps
random access by primary key; the shared dictionary recovers most of what per-row compression
loses on short values (JSON keys, link spans and stock phrases recur in every row).

The dictionary is trained with zstd's trainer (`compression.zstd.train_dict`) and only its content
is kept: deflate reads the dictionary as plain bytes, and the last 32 KiB are what it can reach.
"""

import base64
import zlib
from compression import zstd
from typing import Final
lazy from collections.abc import Sequence

DICTIONARY_SIZE: Final = 32 * 1024
"""The deflate window: a longer dictionary would only be cut."""
_SHARES: Final = (("facets", 2 * 1024), ("header", 6 * 1024))
"""Bytes of the dictionary trained on each short column; the rest is trained on bodies."""
_LONGEST_HEADER_SAMPLE: Final = 4000
"""Headers longer than this many bytes are left out of the training.

The few of them (class progressions, suggestion tables of backgrounds) are mostly prose of their
own, which would take the place of what the other twenty thousand headers have in common.
"""
_ZSTD_HEADER_ROOM: Final = 2 * 1024
"""Extra size asked of the trainer so the requested tail is pure content (no zstd header)."""
_LEVEL: Final = 9
_RAW_DEFLATE: Final = -15


def _content(samples: Sequence[bytes], size: int) -> bytes:
    """The last `size` bytes of a dictionary trained on `samples` (empty when there are none).

    The trainer rejects inputs that are too small; then the samples themselves are the dictionary.
    """
    if not samples:
        return b""
    try:
        trained = zstd.train_dict(samples, size + _ZSTD_HEADER_ROOM).dict_content
    except zstd.ZstdError:
        trained = b"".join(samples)
    return trained[-size:]


def train_dictionary(
    headers: Sequence[bytes], facets: Sequence[bytes], bodies: Sequence[bytes]
) -> bytes:
    """A dictionary for all three columns: facet and header parts first, the body part last.

    Bodies are long, so their part sits at the end of the window where it stays reachable longest.
    """
    short_headers = [h for h in headers if len(h) <= _LONGEST_HEADER_SAMPLE]
    parts = {"header": short_headers, "facets": facets}
    out = b"".join(_content(parts[column], size) for column, size in _SHARES)
    return out + _content(bodies, DICTIONARY_SIZE - len(out))


def compress(text: str, dictionary: bytes) -> bytes:
    """Raw deflate of the UTF-8 `text` with the preset `dictionary`."""
    compressor = zlib.compressobj(_LEVEL, zlib.DEFLATED, _RAW_DEFLATE, zdict=dictionary)
    return compressor.compress(text.encode()) + compressor.flush()


def decompress(data: bytes, dictionary: bytes) -> str:
    """Inverse of `compress`; raises `ValueError` on a corrupt or truncated value."""
    decompressor = zlib.decompressobj(_RAW_DEFLATE, zdict=dictionary)
    try:
        raw = decompressor.decompress(data) + decompressor.flush()
    except zlib.error as error:
        msg = f"corrupt compressed JSON: {error}"
        raise ValueError(msg) from error
    if not decompressor.eof:
        msg = "truncated compressed JSON"
        raise ValueError(msg)
    return raw.decode()


def dictionary_text(dictionary: bytes) -> str:
    """`meta.json_dictionary`: the dictionary in standard base64."""
    return base64.b64encode(dictionary).decode("ascii")
