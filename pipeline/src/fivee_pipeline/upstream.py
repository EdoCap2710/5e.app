"""Release information for the 5etools-src mirror on GitHub."""

import json
import urllib.request
from typing import Any

from fivee_pipeline import UPSTREAM_REPO

API_LATEST = f"https://api.github.com/repos/{UPSTREAM_REPO}/releases/latest"


def parse_latest_tag(payload: dict[str, Any]) -> str:
    """Extract the tag (e.g. "v2.42.0") from the GitHub API response."""
    tag = payload.get("tag_name")
    if not isinstance(tag, str) or not tag:
        msg = "GitHub response has no tag_name"
        raise ValueError(msg)
    return tag


def latest_tag(timeout: float = 30) -> str:
    """Return the tag of the latest upstream release."""
    request = urllib.request.Request(
        API_LATEST,
        headers={"Accept": "application/vnd.github+json", "User-Agent": "fivee-pipeline"},
    )
    # API_LATEST is a constant https URL, so the S310 scheme concern does not apply.
    with urllib.request.urlopen(request, timeout=timeout) as response:  # noqa: S310
        return parse_latest_tag(json.load(response))
