"""Normalized body model (data-format §4): inline spans, blocks and their JSON form."""

from collections.abc import Callable, Sequence
from dataclasses import dataclass, field, replace
from typing import Literal

lazy from fivee_pipeline.jsonutil import Json

type StyleTag = Literal["b", "i", "s", "u", "sup", "sub", "code", "sc", "note"]


@dataclass(frozen=True, slots=True)
class Styled:
    """A formatting span (`b`, `i`, `s`, `u`, `sup`, `sub`, `code`, `sc`, `note`)."""

    t: StyleTag
    c: Inl


@dataclass(frozen=True, slots=True)
class Link:
    """A resolved internal link."""

    kind: str
    id: str
    c: Inl


@dataclass(frozen=True, slots=True)
class PendingLink:
    """A link that has not been resolved yet; never serialized.

    `kind` and `key` form the target entry id `kind:key`; `tag` is the upstream tag
    (for reports).
    """

    kind: str
    key: str
    c: Inl
    tag: str


@dataclass(frozen=True, slots=True)
class Url:
    """An external http(s) link."""

    href: str
    c: Inl


@dataclass(frozen=True, slots=True)
class Scale:
    """Spell scaling of a dice expression (`{@scaledice}`)."""

    base: str
    levels: tuple[int, ...]
    step: str


@dataclass(frozen=True, slots=True)
class Dice:
    """A rollable (or merely displayed) dice expression (§4.7)."""

    c: Inl
    e: str | None = None
    mul: int | None = None
    alt: tuple[str, ...] = ()
    mode: str | None = None
    tgt: int | None = None
    scale: Scale | None = None


type Span = str | Styled | Link | PendingLink | Url | Dice
type Inl = tuple[Span, ...]


@dataclass(frozen=True, slots=True)
class Para:
    """Paragraph."""

    c: Inl


@dataclass(frozen=True, slots=True)
class Sec:
    """Named group of blocks."""

    b: Blocks
    title: Inl | None = None
    style: Literal["h", "run"] = "h"
    lvl: int = 0


@dataclass(frozen=True, slots=True)
class ListItem:
    """One list item, optionally titled."""

    b: Blocks
    title: Inl | None = None


@dataclass(frozen=True, slots=True)
class ListBlock:
    """Bullet, plain or hanging list."""

    items: tuple[ListItem, ...]
    style: Literal["bullet", "plain", "hang"] = "bullet"


@dataclass(frozen=True, slots=True)
class Col:
    """Table column header."""

    label: Inl
    align: Literal["l", "c", "r"] = "l"
    w: int | None = None


@dataclass(frozen=True, slots=True)
class Cell:
    """Table cell: inline content (`c`) or blocks (`b`)."""

    c: Inl | None = None
    b: Blocks | None = None
    span: int | None = None


@dataclass(frozen=True, slots=True)
class Table:
    """Table."""

    cols: tuple[Col, ...]
    rows: tuple[tuple[Cell, ...], ...]
    caption: Inl | None = None
    roll: str | None = None
    foot: tuple[Inl, ...] = ()


@dataclass(frozen=True, slots=True)
class Inset:
    """Boxed sidebar."""

    b: Blocks
    style: Literal["note", "readaloud", "variant"] = "note"
    title: Inl | None = None


@dataclass(frozen=True, slots=True)
class Quote:
    """Quotation with optional attribution."""

    b: Blocks
    by: Inl | None = None
    from_: Inl | None = None


@dataclass(frozen=True, slots=True)
class Hr:
    """Horizontal rule."""


@dataclass(frozen=True, slots=True)
class Img:
    """Image, `path` relative to `meta.image_base_url`."""

    path: str
    w: int | None = None
    h: int | None = None
    title: Inl | None = None
    credit: str | None = None


type Block = Para | Sec | ListBlock | Table | Inset | Quote | Hr | Img
type Blocks = tuple[Block, ...]


@dataclass(frozen=True, slots=True)
class Field:
    """One header field (§5)."""

    k: str
    v: Inl


@dataclass(frozen=True, slots=True)
class Ability:
    """One monster ability score (§5.2): a number with its modifier, or special text."""

    key: str
    score: int | None = None
    mod: int | None = None
    save: str | None = None
    special: Inl | None = None


@dataclass(frozen=True, slots=True)
class Header:
    """Card header (§5)."""

    subtitle: Inl | None = None
    fields: tuple[Field, ...] = ()
    abilities: tuple[Ability, ...] = ()
    """Monster ability scores in `str`…`cha` order; empty for other kinds."""
    token: str | None = None
    """Monster token image, a path relative to `meta.image_base_url`."""


@dataclass(frozen=True, slots=True)
class Body:
    """Page body (§4.1)."""

    blocks: Blocks = ()
    fluff: Blocks = ()
    images: tuple[Img, ...] = field(default=())


# --- construction helpers -------------------------------------------------------------------


def merge_text(spans: Sequence[Span]) -> Inl:
    """Merge adjacent strings and drop empty ones."""
    out: list[Span] = []
    for span in spans:
        if isinstance(span, str):
            if not span:
                continue
            if out and isinstance(out[-1], str):
                out[-1] += span
                continue
        out.append(span)
    return tuple(out)


def text(value: str) -> Inl:
    """Inline content made of a single text span."""
    return (value,) if value else ()


def join_inl(parts: Sequence[Inl], sep: str) -> Inl:
    """Join inline sequences with a text separator."""
    out: list[Span] = []
    for i, part in enumerate(parts):
        if i:
            out.append(sep)
        out.extend(part)
    return merge_text(out)


# --- traversal ------------------------------------------------------------------------------

type InlMap = Callable[[Inl], Inl]


def _map_opt(value: Inl | None, fn: InlMap) -> Inl | None:
    return None if value is None else fn(value)


def map_block_inl(block: Block, fn: InlMap) -> Block:  # noqa: PLR0911 - one return per block type
    """Apply `fn` to every inline sequence of a block, recursively."""
    match block:
        case Para(c=c):
            return Para(fn(c))
        case Sec():
            return replace(block, b=map_blocks_inl(block.b, fn), title=_map_opt(block.title, fn))
        case ListBlock():
            items = tuple(
                ListItem(map_blocks_inl(it.b, fn), _map_opt(it.title, fn)) for it in block.items
            )
            return replace(block, items=items)
        case Table():
            return replace(
                block,
                cols=tuple(replace(col, label=fn(col.label)) for col in block.cols),
                rows=tuple(tuple(_map_cell(cell, fn) for cell in row) for row in block.rows),
                caption=_map_opt(block.caption, fn),
                foot=tuple(fn(f) for f in block.foot),
            )
        case Inset():
            return replace(block, b=map_blocks_inl(block.b, fn), title=_map_opt(block.title, fn))
        case Quote():
            return Quote(
                map_blocks_inl(block.b, fn), _map_opt(block.by, fn), _map_opt(block.from_, fn)
            )
        case Img():
            return replace(block, title=_map_opt(block.title, fn))
        case Hr():
            return block


def _map_cell(cell: Cell, fn: InlMap) -> Cell:
    return Cell(
        c=_map_opt(cell.c, fn),
        b=None if cell.b is None else map_blocks_inl(cell.b, fn),
        span=cell.span,
    )


def map_blocks_inl(blocks: Blocks, fn: InlMap) -> Blocks:
    """Apply `fn` to every inline sequence of `blocks`."""
    return tuple(map_block_inl(b, fn) for b in blocks)


def map_header_inl(header: Header, fn: InlMap) -> Header:
    """Apply `fn` to every inline sequence of a header."""
    return replace(
        header,
        subtitle=_map_opt(header.subtitle, fn),
        fields=tuple(Field(f.k, fn(f.v)) for f in header.fields),
        abilities=tuple(replace(a, special=_map_opt(a.special, fn)) for a in header.abilities),
    )


def map_body_inl(body: Body, fn: InlMap) -> Body:
    """Apply `fn` to every inline sequence of a body."""
    return Body(
        blocks=map_blocks_inl(body.blocks, fn),
        fluff=map_blocks_inl(body.fluff, fn),
        images=tuple(Img(i.path, i.w, i.h, _map_opt(i.title, fn), i.credit) for i in body.images),
    )


def map_spans(inl: Inl, fn: Callable[[Span], Inl]) -> Inl:
    """Replace every span (recursively, children first) by `fn(span)`."""
    out: list[Span] = []
    for span in inl:
        match span:
            case Styled(t=t, c=c):
                out.extend(fn(Styled(t, map_spans(c, fn))))
            case Link(kind=k, id=i, c=c):
                out.extend(fn(Link(k, i, map_spans(c, fn))))
            case PendingLink(kind=k, key=key, c=c, tag=tag):
                out.extend(fn(PendingLink(k, key, map_spans(c, fn), tag)))
            case Url(href=h, c=c):
                out.extend(fn(Url(h, map_spans(c, fn))))
            case Dice():
                out.extend(fn(replace(span, c=map_spans(span.c, fn))))
            case str():
                out.extend(fn(span))
    return merge_text(out)


def iter_inl(blocks: Blocks) -> list[Inl]:
    """Collect every inline sequence of `blocks` (document order)."""
    found: list[Inl] = []

    def collect(inl: Inl) -> Inl:
        found.append(inl)
        return inl

    map_blocks_inl(blocks, collect)
    return found


# --- JSON -----------------------------------------------------------------------------------


def span_json(span: Span) -> Json:
    """JSON form of one span (§4.2)."""
    match span:
        case str():
            return span
        case Styled(t=t, c=c):
            return {"t": t, "c": inl_json(c)}
        case Link(kind=k, id=i, c=c):
            return {"t": "a", "k": k, "id": i, "c": inl_json(c)}
        case Url(href=h, c=c):
            return {"t": "url", "href": h, "c": inl_json(c)}
        case Dice():
            return _dice_json(span)
        case PendingLink():
            msg = f"unresolved link left in output: {span.kind}:{span.key}"
            raise ValueError(msg)


def _dice_json(d: Dice) -> Json:
    out: dict[str, Json] = {"t": "dice", "c": inl_json(d.c)}
    if d.e is not None:
        out["e"] = d.e
    if d.mul is not None:
        out["mul"] = d.mul
    if d.alt:
        out["alt"] = list(d.alt)
    if d.mode is not None:
        out["mode"] = d.mode
    if d.tgt is not None:
        out["tgt"] = d.tgt
    if d.scale is not None:
        out["scale"] = {
            "base": d.scale.base,
            "levels": list(d.scale.levels),
            "step": d.scale.step,
        }
    return out


def inl_json(inl: Inl) -> list[Json]:
    """JSON form of an inline sequence."""
    return [span_json(s) for s in merge_text(inl)]


def block_json(block: Block) -> dict[str, Json]:  # noqa: PLR0911 - one return per block type
    """JSON form of one block (§4.3)."""
    match block:
        case Para(c=c):
            return {"t": "p", "c": inl_json(c)}
        case Sec():
            out: dict[str, Json] = {"t": "sec"}
            if block.title is not None:
                out["title"] = inl_json(block.title)
            out |= {"style": block.style, "lvl": block.lvl, "b": blocks_json(block.b)}
            return out
        case ListBlock():
            return {
                "t": "list",
                "style": block.style,
                "items": [_item_json(it) for it in block.items],
            }
        case Table():
            return _table_json(block)
        case Inset():
            out = {"t": "inset", "style": block.style}
            if block.title is not None:
                out["title"] = inl_json(block.title)
            out["b"] = blocks_json(block.b)
            return out
        case Quote():
            out = {"t": "quote", "b": blocks_json(block.b)}
            if block.by is not None:
                out["by"] = inl_json(block.by)
            if block.from_ is not None:
                out["from"] = inl_json(block.from_)
            return out
        case Hr():
            return {"t": "hr"}
        case Img():
            return img_json(block)


def _item_json(item: ListItem) -> Json:
    out: dict[str, Json] = {}
    if item.title is not None:
        out["title"] = inl_json(item.title)
    out["b"] = blocks_json(item.b)
    return out


def _table_json(table: Table) -> dict[str, Json]:
    out: dict[str, Json] = {"t": "table"}
    if table.caption is not None:
        out["caption"] = inl_json(table.caption)
    if table.roll is not None:
        out["roll"] = table.roll
    cols: list[Json] = []
    for col in table.cols:
        c: dict[str, Json] = {"label": inl_json(col.label), "align": col.align}
        if col.w is not None:
            c["w"] = col.w
        cols.append(c)
    out["cols"] = cols
    out["rows"] = [[_cell_json(cell) for cell in row] for row in table.rows]
    if table.foot:
        out["foot"] = [inl_json(f) for f in table.foot]
    return out


def _cell_json(cell: Cell) -> Json:
    out: dict[str, Json] = {}
    if cell.b is not None:
        out["b"] = blocks_json(cell.b)
    else:
        out["c"] = inl_json(cell.c or ())
    if cell.span is not None:
        out["span"] = cell.span
    return out


def img_json(img: Img) -> dict[str, Json]:
    """JSON form of an image block."""
    out: dict[str, Json] = {"t": "img", "path": img.path}
    if img.w is not None:
        out["w"] = img.w
    if img.h is not None:
        out["h"] = img.h
    if img.title is not None:
        out["title"] = inl_json(img.title)
    if img.credit is not None:
        out["credit"] = img.credit
    return out


def blocks_json(blocks: Blocks) -> list[Json]:
    """JSON form of a block sequence."""
    return [block_json(b) for b in blocks]


def body_json(body: Body) -> dict[str, Json]:
    """JSON form of a body; `fluff` and `images` omitted when empty."""
    out: dict[str, Json] = {"blocks": blocks_json(body.blocks)}
    if body.fluff:
        out["fluff"] = blocks_json(body.fluff)
    if body.images:
        out["images"] = [img_json(i) for i in body.images]
    return out


def header_json(header: Header) -> dict[str, Json]:
    """JSON form of a header; empty parts omitted."""
    out: dict[str, Json] = {}
    if header.subtitle is not None:
        out["subtitle"] = inl_json(header.subtitle)
    if header.fields:
        out["fields"] = [{"k": f.k, "v": inl_json(f.v)} for f in header.fields]
    if header.abilities:
        out["abilities"] = {a.key: _ability_json(a) for a in header.abilities}
    if header.token is not None:
        out["token"] = header.token
    return out


def _ability_json(ability: Ability) -> Json:
    if ability.special is not None:
        return {"special": inl_json(ability.special)}
    out: dict[str, Json] = {"score": ability.score, "mod": ability.mod}
    if ability.save is not None:
        out["save"] = ability.save
    return out
