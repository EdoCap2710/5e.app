"""Plain text of normalized content (data-format §4.8), used for search and list subtitles."""

from fivee_pipeline.body import (
    Block,
    Blocks,
    Cell,
    Dice,
    Header,
    Hr,
    Img,
    Inl,
    Inset,
    Link,
    ListBlock,
    Para,
    PendingLink,
    Quote,
    Sec,
    Styled,
    Table,
    Url,
)


def inl_text(inl: Inl) -> str:
    """Concatenate the text of every span."""
    parts: list[str] = []
    for span in inl:
        match span:
            case str():
                parts.append(span)
            case Styled(c=c) | Link(c=c) | PendingLink(c=c) | Url(c=c) | Dice(c=c):
                parts.append(inl_text(c))
    return "".join(parts)


def opt_text(inl: Inl | None) -> str:
    """Plain text of optional inline content ("" when absent)."""
    return "" if inl is None else inl_text(inl)


def _cell_text(cell: Cell) -> str:
    if cell.b is not None:
        return " ".join(blocks_text(cell.b).split("\n"))
    return opt_text(cell.c)


def _list_lines(items: ListBlock) -> list[str]:
    lines: list[str] = []
    for item in items.items:
        body = blocks_lines(item.b)
        title = opt_text(item.title)
        if title:
            if body:
                title = f"{title} {body[0]}"
                body = body[1:]
            lines.append(title)
        lines.extend(body)
    return lines


def block_lines(block: Block) -> list[str]:
    """Plain-text lines of one block."""
    match block:
        case Para(c=c):
            lines = [inl_text(c)]
        case Sec(title=title, b=b) | Inset(title=title, b=b):
            lines = [opt_text(title), *blocks_lines(b)]
        case ListBlock():
            lines = _list_lines(block)
        case Table():
            lines = _table_lines(block)
        case Quote(b=b, by=by, from_=from_):
            attribution = ", ".join(t for t in (opt_text(by), opt_text(from_)) if t)
            lines = [*blocks_lines(b), attribution]
        case Img(title=title):
            lines = [opt_text(title)]
        case Hr():
            lines = []
    return [line for line in lines if line]


def _table_lines(table: Table) -> list[str]:
    lines = [opt_text(table.caption)]
    if any(col.label for col in table.cols):
        lines.append("\t".join(inl_text(col.label) for col in table.cols))
    lines.extend("\t".join(_cell_text(cell) for cell in row) for row in table.rows)
    lines.extend(inl_text(f) for f in table.foot)
    return lines


def blocks_lines(blocks: Blocks) -> list[str]:
    """Plain-text lines of a block sequence, empty lines dropped."""
    return [line for block in blocks for line in block_lines(block) if line]


def blocks_text(blocks: Blocks) -> str:
    """Plain text of a block sequence, lines joined by newlines."""
    return "\n".join(blocks_lines(blocks))


def header_lines(header: Header) -> list[str]:
    """Plain-text lines of the subtitle and every field value."""
    lines = [opt_text(header.subtitle)]
    lines.extend(inl_text(f.v) for f in header.fields)
    return [line for line in lines if line]
