"""Tables (kind `table`): the 13 of `tables.json` and the generated ones that `{@table}` points at.

`generated/gendata-tables.json` holds the tables extracted from books (`table`) and groups of
them (`tableGroup`); a group becomes one entry whose body is its tables, one after the other.
"""

from fivee_pipeline.body import Block, Header, text
from fivee_pipeline.category import BuildContext, Category, RawFiles, Reader, read_files
from fivee_pipeline.jsonutil import JsonObj, get_text, list_of, obj_or_none
from fivee_pipeline.normalize import NormalizeOptions, Normalizer
from fivee_pipeline.records import EntryParts, make_entry, records
from fivee_pipeline.sources import entity_edition
lazy from fivee_pipeline.model import Entry

KIND = "table"
DATA_PATH = "data/tables.json"
GENERATED_PATH = "data/generated/gendata-tables.json"
BODY_DEPTH = 1
DEFAULT_SUBTITLE = "Table"


def body_blocks(record: JsonObj, normalizer: Normalizer, *, is_group: bool) -> list[Block]:
    """The table, or the tables of a group, as blocks."""
    if is_group:
        return [
            block
            for table in list_of(record.get("tables"))
            if (table_obj := obj_or_none(table)) is not None
            for block in normalizer.entry({**table_obj, "type": "table"}, BODY_DEPTH)
        ]
    return normalizer.entry({**record, "type": "table"}, BODY_DEPTH)


def build_table(record: JsonObj, ctx: BuildContext, *, is_group: bool) -> Entry:
    """Build one table or table group entry."""
    source = get_text(record, "source")
    edition = entity_edition(record, source, ctx.sources)
    normalizer = Normalizer(NormalizeOptions(style=edition))
    caption = get_text(record, "caption")
    parts = EntryParts(
        header=Header(subtitle=normalizer.inline.parse(caption) or text(DEFAULT_SUBTITLE)),
        blocks=tuple(body_blocks(record, normalizer, is_group=is_group)),
    )
    return make_entry(KIND, record, edition=edition, parts=parts, normalizer=normalizer, fluff=None)


def load(reader: Reader) -> RawFiles:
    """Read `tables.json` and the generated tables."""
    return read_files(reader, [DATA_PATH, GENERATED_PATH])


def build(files: RawFiles, ctx: BuildContext) -> list[Entry]:
    """Build every table and table group entry."""
    paths = [DATA_PATH, GENERATED_PATH]
    entries = [
        build_table(r, ctx, is_group=False)
        for r in records(files, "table", paths)
        if "_copy" not in r
    ]
    entries.extend(
        build_table(r, ctx, is_group=True)
        for r in records(files, "tableGroup", paths)
        if "_copy" not in r
    )
    return entries


CATEGORY = Category(name="tables", kinds=(KIND,), load=load, build=build)
