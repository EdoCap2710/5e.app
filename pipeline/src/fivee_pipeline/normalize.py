"""Upstream `entries` trees → normalized blocks (data-format §4.3, §4.4)."""

import re
from collections.abc import Callable, Sequence
from dataclasses import dataclass
from typing import Literal

from fivee_pipeline.body import (
    Block,
    Blocks,
    Cell,
    Col,
    Dice,
    Hr,
    Img,
    Inl,
    Inset,
    ListBlock,
    ListItem,
    Para,
    PendingLink,
    Quote,
    Sec,
    Span,
    Styled,
    Table,
    join_inl,
    merge_text,
    text,
)
from fivee_pipeline.dice import normalize_sum
from fivee_pipeline.inline import (
    ABILITY_FULL,
    InlineParser,
    attack_tag_to_full,
    die_label_roll,
    ordinal_suffix,
)
from fivee_pipeline.jsonutil import (
    Json,
    JsonObj,
    get_int,
    get_number,
    get_str,
    get_text,
    list_of,
    number_text,
    obj_or_none,
    objects,
    truthy,
)
from fivee_pipeline.kinds import PROP_TO_KIND, TAG_TO_KIND, link_target
from fivee_pipeline.model import Edition, Finding, Ref
from fivee_pipeline.plaintext import inl_text

type Embed = Callable[[Ref, int], Blocks | None]
"""Returns the blocks of a referenced record (`ref*` entries) at the given depth, or None."""

_INLINE_TYPES = frozenset({"inline", "inlineBlock", "bonus", "bonusSpeed", "dice", "link"})
_GROUP_TYPES = frozenset({"optfeature", "patron", "flowchart", "flowBlock", "actions", "homebrew"})
_DROPPED_TYPES = frozenset({"ingredient", "code", "wrappedHtml"})
_LIST_ITEM_TYPES = frozenset({"item", "itemSub", "itemSpell"})
_REF_TYPES: dict[str, tuple[str, str]] = {
    "refClassFeature": ("classFeature", "classFeature"),
    "refSubclassFeature": ("subclassFeature", "subclassFeature"),
    "refOptionalfeature": ("optionalfeature", "optfeature"),
    "refFeat": ("feat", "feat"),
}
"""`ref*` entry type → (upstream prop holding the uid, link tag that parses it)."""
_HTML_TAG = re.compile(r"<[^>]+>")
_COL_WIDTH = re.compile(r"^col-(\d+)$")
_SPELL_USES_KEY = re.compile(r"^(\d+)(e?)$")
_MAX_LVL = 3
_RUN_IN_DEPTH = 2


@dataclass(frozen=True, slots=True)
class NormalizeOptions:
    """How to render one record: wording edition and how to embed `ref*` targets."""

    style: Edition = "2024"
    embed: Embed | None = None


def _sec_style(depth: int) -> Literal["h", "run"]:
    return "h" if depth < _RUN_IN_DEPTH else "run"


def _lvl(depth: int) -> int:
    return max(0, min(depth, _MAX_LVL))


def _attr_choose(attributes: Sequence[str]) -> str:
    """Port of `Parser.attrChooseToFull`."""
    full = [ABILITY_FULL.get(a, a.title()) for a in attributes]
    if len(full) == 1:
        suffix = " ability" if attributes[0] == "spellcasting" else ""
        return f"{full[0]}{suffix} modifier"
    return f"{' or '.join(full)} modifier (your choice)"


def _uses_sort_key(key: str) -> tuple[int, int]:
    match = _SPELL_USES_KEY.match(key)
    return (int(match[1]), 1 if match[2] else 0) if match else (0, 0)


class Normalizer:
    """Converts upstream entries to blocks, recording findings."""

    def __init__(self, options: NormalizeOptions | None = None) -> None:
        """Create a normalizer for one record."""
        self.options = options or NormalizeOptions()
        self.inline = InlineParser()

    @property
    def findings(self) -> tuple[Finding, ...]:
        """Findings recorded so far."""
        return tuple(self.inline.findings)

    def note(self, kind: str, detail: str) -> None:
        """Record a finding."""
        self.inline.note(kind, detail)

    # --- inline -----------------------------------------------------------------------------

    def inl(self, value: Json) -> Inl:
        """Inline content of a string, number or inline-type entry."""
        result = self.inline_of(value)
        return result if result is not None else text(self.raw_text(value))

    def inline_of(self, value: Json) -> Inl | None:  # noqa: PLR0911 - one return per inline type
        """Inline content if `value` is inline (string, number, inline entry types), else None."""
        if isinstance(value, str):
            return self.inline.parse(value)
        if isinstance(value, bool) or value is None:
            return None
        if isinstance(value, int | float):
            return text(number_text(value))
        if not isinstance(value, dict):
            return None
        match get_text(value, "type"):
            case "inline" | "inlineBlock":
                return merge_text(
                    [s for child in list_of(value.get("entries")) for s in self.inl(child)]
                )
            case "bonus":
                number = get_int(value, "value") or 0
                return text(f"+{number}" if number >= 0 else str(number))
            case "bonusSpeed":
                number = get_int(value, "value") or 0
                if number == 0:
                    return text("—")
                return text(f"{'+' if number > 0 else ''}{number} ft.")
            case "dice":
                return self._dice_entry(value)
            case "link":
                return self.inl(value.get("text") or value.get("entry") or "")
            case _:
                return None

    def _dice_entry(self, entry: JsonObj) -> Inl:
        raw = entry.get("toRoll")
        if isinstance(raw, str):
            expr = raw
        else:
            terms: list[str] = []
            for part in objects(raw):
                number, faces = get_int(part, "number") or 1, get_int(part, "faces") or 0
                modifier = get_int(part, "modifier") or 0
                term = f"{number}d{faces}"
                if modifier:
                    term += f"+{modifier}" if modifier > 0 else str(modifier)
                terms.append(term)
            expr = "+".join(terms)
        e = normalize_sum(expr)
        if e is None:
            self.note("dice_unparsed", expr)
        display = get_text(entry, "displayText") or expr
        return (Dice(self.inline.parse(display), e=e),)

    def raw_text(self, value: Json) -> str:
        """Best-effort plain text of any upstream value (for unknown types)."""
        if isinstance(value, str):
            return inl_text(self.inline.parse(value))
        if isinstance(value, list):
            return " ".join(t for v in value if (t := self.raw_text(v)))
        if isinstance(value, dict):
            parts = [
                self.raw_text(v) for k, v in value.items() if k not in {"type", "page", "source"}
            ]
            return " ".join(p for p in parts if p)
        if isinstance(value, bool) or value is None:
            return ""
        return number_text(value)

    # --- blocks -----------------------------------------------------------------------------

    def blocks(self, entries: Json, depth: int) -> list[Block]:
        """Normalize an `entries` array (items at `depth`)."""
        return [b for entry in list_of(entries) for b in self.entry(entry, depth)]

    def entry(self, entry: Json, depth: int) -> list[Block]:  # noqa: PLR0911, PLR0912 - dispatch
        """Normalize one entry into zero or more blocks."""
        inline = self.inline_of(entry)
        if inline is not None:
            return [Para(inline)] if inline else []
        obj = obj_or_none(entry)
        if obj is None:
            return []
        kind = get_str(obj, "type")
        match kind:
            case None | "entries":
                return self._named(obj, depth)
            case "section":
                children = self.blocks(obj.get("entries"), 1)
                name = get_text(obj, "name")
                return [Sec(tuple(children), self.inl(name) if name else None, "h", 0)]
            case "inset" | "insetReadaloud":
                style: Literal["note", "readaloud"] = "note" if kind == "inset" else "readaloud"
                return [Inset(tuple(self.blocks(obj.get("entries"), 2)), style, self._title(obj))]
            case "variant":
                name = get_text(obj, "name")
                title = merge_text(["Variant: ", *self.inl(name)])
                return [Inset(tuple(self.blocks(obj.get("entries"), 2)), "variant", title)]
            case "variantInner" | "variantSub":
                return self._named(obj, max(depth, _RUN_IN_DEPTH))
            case "list":
                return self._list(obj, depth)
            case "table":
                return self._table(obj, depth)
            case "tableGroup":
                tables = [b for t in list_of(obj.get("tables")) for b in self.entry(t, depth)]
                return self._wrap_named(obj, tables, depth)
            case "quote":
                return [self._quote(obj, depth)]
            case "hr":
                return [Hr()]
            case "image":
                img = self.image(obj)
                return [img] if img else []
            case "gallery":
                return [img for i in objects(obj.get("images")) if (img := self.image(i))]
            case "spellcasting":
                return self._spellcasting(obj, depth)
            case "options":
                return self._options(obj, depth)
            case "statblock" | "statblockInline":
                return [Para(self._statblock(obj))]
            case "abilityDc" | "abilityAttackMod" | "abilityGeneric":
                return [Para(self._ability(obj, kind))]
            case "attack":
                return [Para(self._attack(obj))]
            case _ if kind in _REF_TYPES:
                return self._ref(obj, kind, depth)
            case _ if kind in _GROUP_TYPES:
                children = self.blocks(obj.get("entries") or obj.get("blocks"), depth + 1)
                return self._wrap_named(obj, children, depth)
            case _ if kind in _LIST_ITEM_TYPES:
                return [ListBlock((self._list_item(obj, depth),), "hang")]
            case _ if kind in _DROPPED_TYPES:
                self.note("dropped_content", kind)
                plain = _HTML_TAG.sub("", self.raw_text(obj))
                return [Para(text(plain))] if plain else []
            case _:
                self.note("unknown_entry_type", kind)
                plain = self.raw_text(obj)
                return [Para(text(plain))] if plain else []

    def _title(self, obj: JsonObj) -> Inl | None:
        name = get_text(obj, "name")
        return self.inl(name) if name else None

    def _named(self, obj: JsonObj, depth: int) -> list[Block]:
        name = get_text(obj, "name")
        if not name:
            return self.blocks(obj.get("entries"), depth)
        children = self.blocks(obj.get("entries"), depth + 1)
        return [Sec(tuple(children), self.inl(name), _sec_style(depth), _lvl(depth))]

    def _wrap_named(self, obj: JsonObj, children: list[Block], depth: int) -> list[Block]:
        name = get_text(obj, "name")
        if not name:
            return children
        return [Sec(tuple(children), self.inl(name), _sec_style(depth), _lvl(depth))]

    # --- lists ------------------------------------------------------------------------------

    def _list(self, obj: JsonObj, depth: int) -> list[Block]:
        tokens = (get_text(obj, "style")).split()
        style: Literal["bullet", "plain", "hang"] = "bullet"
        if any(t.startswith("list-hang") for t in tokens):
            style = "hang"
        elif "list-no-bullets" in tokens:
            style = "plain"
        items: list[ListItem] = []
        if name := get_text(obj, "name"):
            items.append(ListItem((), self.inl(name)))
        items.extend(self._list_item(item, depth) for item in list_of(obj.get("items")))
        return [ListBlock(tuple(items), style)]

    def _list_item(self, item: Json, depth: int) -> ListItem:
        obj = obj_or_none(item)
        if obj is None or get_text(obj, "type") not in _LIST_ITEM_TYPES:
            return ListItem(tuple(self.entry(item, depth + 1)))
        title = self._title(obj)
        if "entry" in obj:
            return ListItem(tuple(self.entry(obj["entry"], _RUN_IN_DEPTH)), title)
        return ListItem(tuple(self.blocks(obj.get("entries"), _RUN_IN_DEPTH)), title)

    # --- tables -----------------------------------------------------------------------------

    def _table(self, obj: JsonObj, depth: int) -> list[Block]:
        labels = list_of(obj.get("colLabels"))
        styles = [s if isinstance(s, str) else "" for s in list_of(obj.get("colStyles"))]
        cols = tuple(
            self._col(labels[i] if i < len(labels) else "", styles[i] if i < len(styles) else "")
            for i in range(max(len(labels), len(styles)))
        )
        header_rows = [
            tuple(self._header_cell(c) for c in list_of(row))
            for row in list_of(obj.get("colLabelRows"))
        ]
        rows = [self._row(row, depth) for row in list_of(obj.get("rows"))]
        caption = get_text(obj, "caption")
        roll = die_label_roll(inl_text(cols[0].label)) if cols and labels else None
        table = Table(
            cols=cols,
            rows=tuple(header_rows + rows),
            caption=self.inl(caption) if caption else None,
            roll=roll,
            foot=tuple(self.inl(f) for f in list_of(obj.get("footnotes"))),
        )
        intro = self.blocks(obj.get("intro"), depth)
        outro = self.blocks(obj.get("outro"), depth)
        return [*intro, table, *outro]

    def _col(self, label: Json, style: str) -> Col:
        align: Literal["l", "c", "r"] = "l"
        width: int | None = None
        for part in style.split():
            if part == "text-center":
                align = "c"
            elif part == "text-right":
                align = "r"
            elif (m := _COL_WIDTH.match(part)) and 1 <= int(m[1]) <= 12:  # noqa: PLR2004 - grid
                width = int(m[1])
        return Col(self.inl(label), align, width)

    def _header_cell(self, cell: Json) -> Cell:
        obj = obj_or_none(cell)
        if obj is not None and get_text(obj, "type") == "cellHeader":
            content = self.inl(obj.get("entry") or "")
            return Cell(c=(Styled("b", content),) if content else (), span=get_int(obj, "width"))
        content = self.inl(cell)
        return Cell(c=(Styled("b", content),) if content else ())

    def _row(self, row: Json, depth: int) -> tuple[Cell, ...]:
        obj = obj_or_none(row)
        cells = obj.get("row") if obj is not None and get_text(obj, "type") == "row" else row
        return tuple(self._cell(c, depth) for c in list_of(cells))

    def _cell(self, cell: Json, depth: int) -> Cell:
        inline = self.inline_of(cell)
        if inline is not None:
            return Cell(c=inline)
        obj = obj_or_none(cell)
        if obj is None:
            return Cell(c=())
        if get_text(obj, "type") == "cell":
            span = get_int(obj, "width")
            roll = obj_or_none(obj.get("roll"))
            parts: list[Span] = [_roll_text(roll)] if roll is not None else []
            if "entry" in obj:
                if parts:
                    parts.append(" ")
                parts.extend(self.inl(obj["entry"]))
            return Cell(c=merge_text(parts), span=span)
        return Cell(b=tuple(self.entry(obj, depth + 1)))

    # --- other block types ------------------------------------------------------------------

    def _quote(self, obj: JsonObj, depth: int) -> Quote:
        by_raw = obj.get("by")
        by_list = (
            list_of(by_raw) if isinstance(by_raw, list) else [b for b in (by_raw,) if b is not None]
        )
        by = join_inl([self.inl(b) for b in by_list], ", ") if by_list else None
        source = obj.get("from")
        return Quote(
            tuple(self.blocks(obj.get("entries"), depth)),
            by,
            None if source is None else self.inl(source),
        )

    def image(self, obj: JsonObj) -> Img | None:
        """Image block from an upstream `image` entry; external images are dropped."""
        href = obj_or_none(obj.get("href")) or {}
        path = get_text(href, "path")
        if get_text(href, "type") != "internal" or not path:
            self.note("dropped_content", f"image {get_text(href, 'type')}")
            return None
        title = get_text(obj, "title")
        return Img(
            path,
            get_int(obj, "width"),
            get_int(obj, "height"),
            self.inl(title) if title else None,
            get_text(obj, "credit"),
        )

    def _spellcasting(self, obj: JsonObj, depth: int) -> list[Block]:
        """Port of `Renderer._renderSpellcasting_getEntries`."""
        hidden = {h for h in list_of(obj.get("hidden")) if isinstance(h, str)}
        items: list[tuple[str, Json]] = []

        def spells_of(value: Json) -> Json:
            names: list[Json] = []
            for spell in list_of(value):
                spell_obj = obj_or_none(spell)
                if spell_obj is None:
                    names.append(spell)
                elif not truthy(spell_obj, "hidden"):
                    names.append(spell_obj.get("entry"))
            return ", ".join(s for s in names if isinstance(s, str))

        if "constant" in obj and "constant" not in hidden:
            items.append(("Constant:", spells_of(obj["constant"])))
        if "will" in obj and "will" not in hidden:
            items.append(("At will:", spells_of(obj["will"])))
        per_duration = (
            ("recharge", None),
            ("legendary", None),
            ("charges", None),
            ("rest", "/rest"),
            ("restLong", "/long rest"),
            ("daily", "/day"),
            ("weekly", "/week"),
            ("monthly", "/month"),
            ("yearly", "/year"),
        )
        for prop, suffix in per_duration:
            uses = obj_or_none(obj.get(prop))
            if uses is None or prop in hidden:
                continue
            for key in sorted(uses, key=_uses_sort_key, reverse=True):
                match = _SPELL_USES_KEY.match(key)
                if match is None:
                    continue
                number = int(match[1])
                label = _uses_label(prop, number, suffix) + (" each" if match[2] else "")
                items.append((f"{label}:", spells_of(uses[key])))
        if "ritual" in obj and "ritual" not in hidden:
            items.append(("Rituals:", spells_of(obj["ritual"])))
        items = [(label, spells) for label, spells in items if spells != ""]
        levels = obj_or_none(obj.get("spells"))
        if levels is not None and "spells" not in hidden:
            for key in sorted(levels, key=lambda k: int(k) if k.isdigit() else 0):
                level_obj = obj_or_none(levels[key])
                if level_obj is not None and key.isdigit():
                    label = _spell_level_label(int(key), level_obj)
                    items.append((label, spells_of(level_obj.get("spells")) or "—"))
        children = self.blocks(obj.get("headerEntries"), _RUN_IN_DEPTH)
        if items:
            list_items = tuple(
                ListItem(tuple(self.entry(spells, _RUN_IN_DEPTH)), self.inl(label))
                for label, spells in items
            )
            children.append(ListBlock(list_items, "hang"))
        children.extend(self.blocks(obj.get("footerEntries"), _RUN_IN_DEPTH))
        name = get_text(obj, "name")
        return [Sec(tuple(children), self.inl(name) if name else None, "run", _lvl(max(depth, 2)))]

    def _options(self, obj: JsonObj, depth: int) -> list[Block]:
        entries = list(list_of(obj.get("entries")))

        def sort_key(entry: Json) -> tuple[int, str]:
            name = get_text(entry, "name") if isinstance(entry, dict) else ""
            return (0, name) if name else (1, "")

        entries.sort(key=sort_key)
        return [b for e in entries for b in self.entry(e, depth)]

    def _ref(self, obj: JsonObj, kind: str, depth: int) -> list[Block]:
        prop, tag = _REF_TYPES[kind]
        uid = get_text(obj, prop)
        args = [a.strip() for a in uid.split("|")]
        target = link_target(tag, args)
        if target is None:
            self.note("unknown_entry_type", kind)
            return []
        title = (PendingLink(target.ref.kind, target.ref.key, self.inl(target.display), tag),)
        embed = self.options.embed
        children = embed(target.ref, depth + 1) if embed is not None else None
        return [Sec(children or (), title, _sec_style(depth), _lvl(depth))]

    def _statblock(self, obj: JsonObj) -> Inl:
        tag, prop = get_text(obj, "tag"), get_text(obj, "prop")
        kind = TAG_TO_KIND.get(tag or "") or PROP_TO_KIND.get(prop or "")
        name = get_text(obj, "name")
        source = get_text(obj, "source")
        if kind is None:
            self.note("unknown_entry_type", f"statblock {tag or prop}")
            return text(name)
        target = link_target(tag or "", [name, source])
        if target is not None:
            return (PendingLink(target.ref.kind, target.ref.key, text(name), tag or ""),)
        key = f"{name}|{source}".lower()
        return (PendingLink(kind, key, text(name), prop or ""),)

    def _ability(self, obj: JsonObj, kind: str) -> Inl:
        name = self.inl(get_text(obj, "name"))
        attributes = [a for a in list_of(obj.get("attributes")) if isinstance(a, str)]
        classic = self.options.style == "2014"
        if kind == "abilityGeneric":
            parts: list[Span] = [Styled("b", name), " = "] if name else []
            parts.extend(self.inl(obj.get("entry") or obj.get("text") or ""))
            if attributes:
                parts.append(f" {_attr_choose(attributes)}")
            return merge_text(parts)
        noun = "save DC" if kind == "abilityDc" else "attack modifier"
        attrs = _attr_choose(attributes) if attributes else ""
        label = Styled("b", merge_text([*name, f" {noun}"]))
        base = "8 + " if kind == "abilityDc" else ""
        if classic:
            return merge_text([label, f" = {base}your proficiency bonus + your {attrs}"])
        return merge_text([label, f" = {base}{attrs} + Proficiency Bonus"])

    def _attack(self, obj: JsonObj) -> Inl:
        attack_type = get_text(obj, "attackType")
        parts: list[Span] = [Styled("i", text(attack_tag_to_full(attack_type))), " "]
        parts.extend(join_inl([self.inl(e) for e in list_of(obj.get("attackEntries"))], " "))
        parts.extend([" ", Styled("i", text("Hit:")), " "])
        parts.extend(join_inl([self.inl(e) for e in list_of(obj.get("hitEntries"))], " "))
        return merge_text(parts)


def _roll_text(roll: JsonObj) -> str:
    pad = bool(roll.get("pad"))

    def fmt(value: int | float) -> str:
        out = number_text(value)
        return out.zfill(2) if pad else out

    exact = get_number(roll, "exact")
    if exact is not None:
        return fmt(exact)
    low = get_number(roll, "displayMin")
    low = low if low is not None else get_number(roll, "min")
    high = get_number(roll, "displayMax")
    high = high if high is not None else get_number(roll, "max")
    if low is None:
        return ""
    if high is None:
        return f"{fmt(low)}+"
    return f"{fmt(low)}\u2013{fmt(high)}"


def _uses_label(prop: str, number: int, suffix: str | None) -> str:
    match prop:
        case "recharge":
            return f"Recharge {number}" + ("\u20136" if number < 6 else "")  # noqa: PLR2004 - d6
        case "legendary":
            return f"{number} legendary action{'' if number == 1 else 's'}"
        case "charges":
            return f"{number} charge{'' if number == 1 else 's'}"
        case _:
            return f"{number}{suffix}"


def _spell_level_label(level: int, obj: JsonObj) -> str:
    def level_name(value: int) -> str:
        return "Cantrip" if value == 0 else ordinal_suffix(value)

    label = f"{level_name(level)}{'s' if level == 0 else ' level'}"
    slots = get_int(obj, "slots")
    at_will = " (at will)"
    if slots is not None and slots >= 0:
        at_will = f" ({slots} slot{'s' if slots > 1 else ''})" if slots > 0 else ""
    lower = get_int(obj, "lower")
    if lower is not None and lower not in {0, level}:
        label = f"{level_name(lower)}-{label}"
        if slots is not None and slots >= 0:
            plural = "s" if slots > 1 else ""
            at_will = f" ({slots} {level_name(level)}-level slot{plural})" if slots > 0 else ""
    return f"{label}{at_will}:"


def normalize_entries(
    entries: Json, depth: int, options: NormalizeOptions | None = None
) -> tuple[Blocks, tuple[Finding, ...]]:
    """Normalize an upstream `entries` array whose items are rendered at `depth`."""
    normalizer = Normalizer(options)
    return tuple(normalizer.blocks(entries, depth)), normalizer.findings
