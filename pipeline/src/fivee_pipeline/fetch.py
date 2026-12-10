"""Upstream files at a release tag, downloaded on demand into a local cache."""

import re
import urllib.request
from collections.abc import Callable, Iterable
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path, PurePosixPath

from fivee_pipeline import UPSTREAM_REPO
from fivee_pipeline.jsonutil import Json, parse_json

RAW_URL = "https://raw.githubusercontent.com/{repo}/{tag}/{path}"
_TAG = re.compile(r"^[A-Za-z0-9._-]+$")
_PARALLEL_DOWNLOADS = 8

type Download = Callable[[str], bytes]
"""Fetches the bytes of one URL."""


def http_get(url: str, timeout: float = 60) -> bytes:
    """Download one URL."""
    if not url.startswith("https://"):
        msg = f"refusing non-https URL: {url}"
        raise ValueError(msg)
    # Only https URLs reach this point (checked above), so the S310 scheme concern does not apply.
    request = urllib.request.Request(url, headers={"User-Agent": "fivee-pipeline"})  # noqa: S310
    with urllib.request.urlopen(request, timeout=timeout) as response:  # noqa: S310
        body = response.read()
    if not isinstance(body, bytes):
        msg = f"unexpected response body type from {url}"
        raise TypeError(msg)
    return body


def check_tag(tag: str) -> str:
    """Validate a release tag before using it in paths and URLs."""
    if not _TAG.match(tag):
        msg = f"invalid upstream tag: {tag!r}"
        raise ValueError(msg)
    return tag


def check_path(path: str) -> PurePosixPath:
    """Validate a repository-relative path (`data/…`, `js/…`)."""
    pure = PurePosixPath(path)
    if pure.is_absolute() or ".." in pure.parts or not pure.parts:
        msg = f"invalid upstream path: {path!r}"
        raise ValueError(msg)
    return pure


class UpstreamFiles:
    """Reads upstream files from `<root>`, downloading missing ones when a downloader is set.

    For a real build `root` is `<cache>/<tag>`; tests point it at a fixture tree and pass no
    downloader, so nothing touches the network.
    """

    def __init__(self, root: Path, tag: str, download: Download | None = None) -> None:
        """Serve files of `tag` from `root`."""
        self.root = root
        self.tag = check_tag(tag)
        self.download = download

    def url(self, path: str) -> str:
        """Raw GitHub URL of a repository file at this tag."""
        return RAW_URL.format(repo=UPSTREAM_REPO, tag=self.tag, path=check_path(path))

    def local(self, path: str) -> Path:
        """Cache location of a repository file."""
        return self.root.joinpath(*check_path(path).parts)

    def ensure(self, path: str) -> Path:
        """Return the local file, downloading it first if needed and possible."""
        local = self.local(path)
        if local.exists():
            return local
        if self.download is None:
            msg = f"upstream file not available offline: {path}"
            raise FileNotFoundError(msg)
        content = self.download(self.url(path))
        local.parent.mkdir(parents=True, exist_ok=True)
        tmp = local.with_name(f"{local.name}.part")
        tmp.write_bytes(content)
        tmp.replace(local)
        return local

    def prefetch(self, paths: Iterable[str]) -> None:
        """Download every missing file, in parallel."""
        missing = [p for p in paths if not self.local(p).exists()]
        if not missing or self.download is None:
            return
        with ThreadPoolExecutor(max_workers=_PARALLEL_DOWNLOADS) as pool:
            list(pool.map(self.ensure, missing))

    def read_text(self, path: str) -> str:
        """Read one file as UTF-8 text."""
        return self.ensure(path).read_text(encoding="utf-8")

    def read_json(self, path: str) -> Json:
        """Parse one JSON file."""
        return parse_json(self.ensure(path).read_bytes())
