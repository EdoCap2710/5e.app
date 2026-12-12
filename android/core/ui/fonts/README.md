# Bundled fonts

The heading fonts of the extra themes, in `src/main/res/font/`. All are licensed under the SIL Open
Font License 1.1 (texts next to this file); the licence and copyright notices also stay in each
file's `name` table. Source: the `ofl/` directory of [google/fonts](https://github.com/google/fonts)
(`main`, fetched 2026-12-12).

| Resource | Family | Theme | Change from upstream |
|---|---|---|---|
| `cinzel_semibold.ttf` | Cinzel | Dragon's Hoard | weight 600 instance, subset |
| `cormorant_garamond_semibold.ttf` | Cormorant Garamond | Grimoire | weight 600 instance, subset |
| `grenze_gotisch_semibold.ttf` | Grenze Gotisch | Wyrm | weight 600 instance, subset |
| `uncial_antiqua_regular.ttf` | Uncial Antiqua | Underdark | none (see below) |
| `almendra_bold.ttf` | Almendra | Tavern Board | none (`Almendra-Bold.ttf`, renamed file only) |

Only one weight per family is shipped: the fonts are used for display, headline and large title
styles, while body text stays in the system fonts. Instances and subsets were made with fontTools
(none of these three families has a Reserved Font Name, so modified copies may keep it):

```sh
U="U+0020-007E,U+00A0-017F,U+02C6,U+02DA,U+02DC,U+2013-2014,U+2018-201A,U+201C-201E,U+2022,U+2026,U+2032-2033,U+2039-203A,U+20AC,U+2122,U+2212"
fonttools varLib.instancer 'Cinzel[wght].ttf' wght=600 -o instance.ttf
pyftsubset instance.ttf --unicodes="$U" --name-IDs='*' --name-languages='*' --no-hinting \
    --desubroutinize --output-file=cinzel_semibold.ttf
```

Almendra is shipped unmodified: its licence reserves the font name "Almendra", so a subset would
have to be renamed, and the static Bold file is already small (36 KB, Latin-1 and Latin Extended-A).

Characters outside the subset (Basic Latin, Latin-1 and Latin Extended-A plus common punctuation)
fall back to the system font glyph by glyph.

Uncial Antiqua has a Reserved Font Name, which a modified copy may not keep, so it ships unmodified
(a static font with a single weight; subsetting it would save only about 7 KB).
