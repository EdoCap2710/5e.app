"""Category registry: every module in this package that defines `CATEGORY` is built.

Adding a kind means adding one module here with a module-level `CATEGORY = Category(...)`.
"""

import importlib
import pkgutil

from fivee_pipeline.category import Category


def discover() -> tuple[Category, ...]:
    """Import every module of this package and return their categories, by module name."""
    found: list[Category] = []
    for info in sorted(pkgutil.iter_modules(__path__), key=lambda m: m.name):
        module = importlib.import_module(f"{__name__}.{info.name}")
        category = getattr(module, "CATEGORY", None)
        if isinstance(category, Category):
            found.append(category)
    kinds = [kind for category in found for kind in category.kinds]
    duplicates = sorted({k for k in kinds if kinds.count(k) > 1})
    if duplicates:
        msg = f"kinds produced by more than one category: {duplicates}"
        raise ValueError(msg)
    return tuple(found)
