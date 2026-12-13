# Bundled icons

The category icons in `src/main/res/drawable/` (`ic_kind_*.xml`, `ic_categories*.xml`) are
[Material Symbols](https://fonts.google.com/icons) (outlined, weight 400, grade 0, optical size 24;
`ic_categories_filled.xml` is the filled variant), licensed under the Apache License 2.0. Each SVG
was fetched on 2026-12-12 from
`https://fonts.gstatic.com/s/i/short-term/release/materialsymbolsoutlined/<name>/default/24px.svg`
(`fill1/` for the filled one) and converted to a vector drawable unchanged: the 960-unit viewport is
kept and the path is moved into it with `translateY="960"`. The comment in each file names its
symbol; `KindIcons.kt` maps kinds to them.
