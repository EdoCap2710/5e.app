import pytest

from fivee_pipeline.upstream import parse_latest_tag


def test_parse_latest_tag():
    assert parse_latest_tag({"tag_name": "v2.42.0", "name": "v2.42.0"}) == "v2.42.0"


@pytest.mark.parametrize("payload", [{}, {"tag_name": ""}, {"tag_name": None}])
def test_parse_latest_tag_rejects_missing(payload):
    with pytest.raises(ValueError, match="no tag_name"):
        parse_latest_tag(payload)
