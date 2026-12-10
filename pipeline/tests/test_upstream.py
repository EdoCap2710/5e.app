import pytest

from fivee_pipeline.upstream import api_headers, parse_latest_tag


def test_parse_latest_tag():
    assert parse_latest_tag({"tag_name": "v2.42.0", "name": "v2.42.0"}) == "v2.42.0"


@pytest.mark.parametrize("payload", [{}, {"tag_name": ""}, {"tag_name": None}])
def test_parse_latest_tag_rejects_missing(payload):
    with pytest.raises(ValueError, match="no tag_name"):
        parse_latest_tag(payload)


def test_api_headers_without_token_are_anonymous():
    headers = api_headers(None)
    assert "Authorization" not in headers
    assert headers["Accept"] == "application/vnd.github+json"


def test_api_headers_send_bearer_token():
    assert api_headers("abc")["Authorization"] == "Bearer abc"


def test_api_headers_ignore_empty_token():
    assert "Authorization" not in api_headers("")
