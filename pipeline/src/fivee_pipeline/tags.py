"""Tokenizer for upstream inline markup (`{@tag arg0|arg1}`), ported from `Renderer.splitByTags`."""

_LEADING = frozenset("@=")


def split_by_tags(value: str) -> list[str]:
    """Split a string into plain-text pieces and top-level `{@…}`/`{=…}` tag pieces."""
    out: list[str] = []
    current: list[str] = []
    depth = 0
    i = 0
    length = len(value)
    while i < length:
        char = value[i]
        nxt = value[i + 1] if i + 1 < length else ""
        if char == "{" and nxt in _LEADING:
            if depth == 0:
                if current:
                    out.append("".join(current))
                current = ["{", nxt]
                i += 1
            else:
                current.append("{")
            depth += 1
        elif char == "}":
            current.append("}")
            if depth:
                depth -= 1
                if depth == 0:
                    out.append("".join(current))
                    current = []
        else:
            current.append(char)
        i += 1
    if current:
        out.append("".join(current))
    return out


def split_first_space(value: str) -> tuple[str, str]:
    """Split `"@tag rest of text"` into `("@tag", "rest of text")`."""
    head, _, rest = value.partition(" ")
    return head, rest


def split_tag_by_pipe(value: str) -> list[str]:
    r"""Split tag text on `|` outside nested tags; `\|` is a literal pipe.

    Like upstream, a trailing empty argument is dropped.
    """
    out: list[str] = []
    current: list[str] = []
    depth = 0
    for i, char in enumerate(value):
        if char == "{" and value[i + 1 : i + 2] == "@":
            depth += 1
            current.append(char)
        elif char == "}":
            depth = max(0, depth - 1)
            current.append(char)
        elif char == "|" and not (i and value[i - 1] == "\\") and not depth:
            out.append("".join(current))
            current = []
        else:
            current.append(char)
    if current:
        out.append("".join(current))
    return out
