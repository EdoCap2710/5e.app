# 5e.app data format

The contract between the Python pipeline (`pipeline/`) and the Android app (`android/`).
The pipeline turns upstream 5etools JSON into one SQLite file plus a `manifest.json`;
the app opens that file read-only through Room and renders the JSON stored in it.

**Change rule.** Never change one side without the other. Any change to this document that is
not purely additive (see §8.2) bumps `schema_version` and lands in the same commit as the matching
pipeline and app changes.

Upstream reference for everything below: `5etools-mirror-3/5etools-src` at tag **v2.42.0**.
When this document points at upstream code (`js/render.js:13233`) it means the file at that tag;
those functions are the reference behaviour to port, not code to run.

Contents:
1. [Inputs](#1-inputs)
2. [Entries: kinds, ids, editions, reprints](#2-entries-kinds-ids-editions-reprints)
3. [SQLite schema](#3-sqlite-schema)
4. [Body JSON (blocks and inline spans)](#4-body-json)
5. [Header JSON (card fields)](#5-header-json)
6. [Facets (filters)](#6-facets)
7. [Pipeline reports](#7-pipeline-reports)
8. [manifest.json and compatibility](#8-manifestjson-and-compatibility)
9. [Upstream quirks](#9-upstream-quirks)
10. [Test fixtures](#10-test-fixtures)
11. [Rules data (`header.rules`)](#11-rules-data-headerrules)

---

## 1. Inputs

All paths are relative to `data/` in the upstream repo, downloaded from
`https://raw.githubusercontent.com/5etools-mirror-3/5etools-src/<tag>/data/<path>` into the
gitignored cache.

| Kind(s) produced | Files (upstream top-level props used) |
|---|---|
| `spell` | `spells/index.json` → every `spells/spells-*.json` (`spell`); `spells/fluff-index.json` → `spells/fluff-spells-*.json` (`spellFluff`); `generated/gendata-spell-source-lookup.json` (class lists) |
| `monster` | `bestiary/index.json` → every `bestiary/bestiary-*.json` (`monster`); `bestiary/legendarygroups.json` (`legendaryGroup`, merged into monsters); `bestiary/template.json` (`monsterTemplate`, used by `_copy._templates`); `bestiary/fluff-index.json` → `bestiary/fluff-bestiary-*.json` (`monsterFluff`) |
| `item`, `itemproperty`, `itemmastery` | `items.json` (`item`, `itemGroup`); `items-base.json` (`baseitem`, `itemProperty`, `itemType`, `itemTypeAdditionalEntries`, `itemEntry`, `itemMastery`); `magicvariants.json` (`magicvariant`, `linkedLootTables`); `fluff-items.json` (`itemFluff`) |
| `class`, `subclass`, `classfeature`, `subclassfeature` | `class/index.json` → every `class/class-*.json` (`class`, `subclass`, `classFeature`, `subclassFeature`); `class/fluff-index.json` → `class/fluff-class-*.json` (`classFluff`, `subclassFluff`) |
| `race` | `races.json` (`race`, `subrace`); `fluff-races.json` (`raceFluff`) |
| `background` | `backgrounds.json`; `fluff-backgrounds.json` |
| `feat` | `feats.json`; `fluff-feats.json` |
| `optfeature` | `optionalfeatures.json`; `fluff-optionalfeatures.json` |
| `condition`, `disease`, `status` | `conditionsdiseases.json` (`condition`, `disease`, `status`); `fluff-conditionsdiseases.json` (`conditionFluff`) |
| `variantrule`, `action`, `sense`, `skill` | `variantrules.json` **and** `generated/gendata-variantrules.json` (14 rules extracted from books, e.g. *Diagonal Movement\|XDMG*); `actions.json`; `senses.json`; `skills.json` |
| `table` | `tables.json` (13 tables) **and** `generated/gendata-tables.json` (`table` 2450, `tableGroup` 22 — the tables that `{@table}` tags actually point at) |
| `trap`, `hazard` | `trapshazards.json` (`trap`, `hazard`); `fluff-trapshazards.json` |
| `language`, `deity` | `languages.json` (`language`; `languageScript` is ignored); `fluff-languages.json`; `deities.json` |
| `source` table | `books.json`, `adventures.json` (names, `published`, `group`); `js/parser.js` as a fallback for 14 sources missing there (§2.3) |

Everything else in `data/` is out of scope for v1 (see PROJECT.md §4.1). `foundry*.json` files are
never read. All sources are included (core books, supplements, adventures, partnered and
"Universes Beyond" books); the app lets the user disable books.

---

## 2. Entries: kinds, ids, editions, reprints

### 2.1 What is an entry

One row of the `entry` table = one page the app can open. After `_copy`/`_mod`, `_versions`,
subrace merging and item variant generation, every upstream record of the props above becomes
exactly one entry, except:

- `legendaryGroup` → merged into the body of each monster that references it (lair actions,
  regional effects, mythic encounter). No entry of its own.
- `monsterTemplate`, `itemEntry`, `itemType`, `itemTypeAdditionalEntries`, `languageScript`,
  `linkedLootTables`, all `*Fluff` records → consumed while building other entries.
- `subrace` → merged into `race` entries (§2.5).

### 2.2 `kind` enum

Lowercase, stable strings. The app maps them to localized labels and to home-screen groups.

| `kind` | Upstream prop(s) | Home group | Notes |
|---|---|---|---|
| `spell` | `spell` | Character | |
| `monster` | `monster` (+ `_versions`) | Game master | |
| `item` | `item`, `baseitem`, `itemGroup`, `magicvariant` (generic variants), generated specific variants | Character, Game master | |
| `itemproperty` | `itemProperty` | Rules | weapon/armor properties (`{@itemProperty}`) |
| `itemmastery` | `itemMastery` | Rules | weapon mastery properties |
| `class` | `class` | Character | |
| `subclass` | `subclass` | — (listed inside its class) | searchable, openable |
| `classfeature` | `classFeature` | — | searchable, openable, also embedded in the class body |
| `subclassfeature` | `subclassFeature` | — | searchable, openable, also embedded in the subclass body |
| `race` | `race` (+ merged `subrace`, `_versions`) | Character | UI label "Species" |
| `background` | `background` | Character | |
| `feat` | `feat` (+ `_versions`) | Character | |
| `optfeature` | `optionalfeature` | Character | invocations, maneuvers, metamagic… |
| `condition` | `condition` | Rules | |
| `disease` | `disease` | Rules | |
| `status` | `status` | Rules | e.g. *Concentration*, *Bloodied*, *Surprised* |
| `variantrule` | `variantrule` (both files) | Rules | |
| `action` | `action` | Rules | |
| `sense` | `sense` | Rules | |
| `skill` | `skill` | Rules | |
| `table` | `table`, `tableGroup` (both files) | Game master | |
| `trap` | `trap` | Game master | |
| `hazard` | `hazard` | Game master | |
| `language` | `language` | Rules | |
| `deity` | `deity` | Game master | |

Adding a kind is additive (§8.2). Removing or renaming one is a schema bump.

### 2.3 Entry id

`entry.id` is the stable, human-readable identity used for links, favorites (the user DB stores
ids, never `pk`) and update diffs. Format:

```
<kind>:<part1>|<part2>|...
```

Each part is the upstream value converted with Python `str.lower()`; nothing else is normalized
(no trimming of inner spaces, no accent folding, `'` and `:` kept as they are). The app treats ids
as opaque strings and never builds one itself.

| kind | Parts | Example |
|---|---|---|
| default (`spell`, `monster`, `item`, `itemmastery`, `class`, `race`, `background`, `feat`, `optfeature`, `condition`, `disease`, `status`, `variantrule`, `action`, `sense`, `skill`, `table`, `trap`, `hazard`, `language`) | `name`, `source` | `spell:fireball\|xphb`, `monster:ankheg\|xmm`, `race:elf (high)\|phb` |
| `itemproperty` | `abbreviation`, `source` | `itemproperty:v\|xphb` |
| `subclass` | `shortName`, `className`, `classSource`, `source` | `subclass:evoker\|wizard\|xphb\|xphb` |
| `classfeature` | `name`, `className`, `classSource`, `level`, `source` | `classfeature:divine order\|cleric\|xphb\|1\|xphb` |
| `subclassfeature` | `name`, `className`, `classSource`, `subclassShortName`, `subclassSource`, `level`, `source` | `subclassfeature:circle forms\|druid\|xphb\|moon\|xphb\|3\|xphb` |
| `deity` | `name`, `pantheon`, `source` | `deity:myrkul\|faerûnian\|phb` |

Rules:
- `source` is the entity's own source. For `magicvariant` and generated specific variants it is
  `inherits.source` (upstream `SourceUtil.getEntitySource`); magic variants have no top-level `source`.
- Names of generated entries are the generated names: merged subraces use upstream
  `Renderer.race.getSubraceName` (`js/render.js:9376`, e.g. `Elf (High)`, `Genasi (Air)`);
  `_versions` use the version's `name` (e.g. `Magic Initiate; Cleric`); specific item variants use
  the name built by `namePrefix`/`nameSuffix`/`nameRemove` (e.g. `+1 Longsword`).
- No upstream name contains `|`. The pipeline asserts this and asserts that ids are unique; a
  collision is a build error, not a silent overwrite.

### 2.4 Edition

Every entry has `edition` = `"2014"` or `"2024"`:

1. If the record has an `edition` field (races, backgrounds, base items, generic variants,
   classes, subclasses): `"classic"` → `"2014"`, `"one"` → `"2024"`.
2. Otherwise by source date, exactly like upstream `SourceUtil.isClassicSource`
   (`js/utils.js:747`): the source is 2024 iff its publication date is on or after
   **2024-09-17** (the XPHB date); otherwise 2014.

Both rules agree on every record that has the field (checked at v2.42.0). Source dates come from
`books.json`/`adventures.json` `published`; for the 14 sources missing there (`TftYP`, `RoTOS`,
`MisMV1`, `MisMV2`, `HAT-LMI`, `MCV2DC`, `MCV3MC`, `EET`, `EEPC`, `ESK`, `SADS`, `MFF`, `VD`,
`UATheMysticClass`) the pipeline reads `Parser.SOURCE_JSON_TO_DATE`/`SOURCE_JSON_TO_FULL`/
`SOURCE_JSON_TO_ABV` from `js/parser.js` with a regex. A source with no date anywhere
(5 of these: `MisMV1`, `MisMV2`, `MCV2DC`, `MCV3MC`, `UATheMysticClass`) is 2014 and is listed
in the report.

At v2.42.0 the 2024 sources are: XPHB, UtHftLH, XDMG, XMM, DrDe-BD, HotB, WttHC, FRHoF, NF,
FRAiF, ABH, LFL, EFA, RHW, AU, AUD, RWG, PL, WoW, ICC. Everything else is 2014.

Generated entries: a specific item variant has the edition of its generic variant (rule 1 on
the generic's `edition`, else rule 2 on `inherits.source`; the matching table in §2.5 guarantees
the base item does not contradict it); a merged subrace uses the subrace's `source`; a
`_versions` entry uses its own `source`.

### 2.5 Derived entries

| Derived from | Rule | `parent_id` |
|---|---|---|
| `_copy` (+`_mod`, `_templates`, `_preserve`) | Resolve before anything else, recursively (monster chains reach depth 2, e.g. *Derro\|OotA* → *Derro\|MTF* → *Derro\|MPMM*). Port upstream `DataUtil.generic.copyApplier.getCopy` and its `_doMod_*` methods (`js/utils.js:5709–6100`), including every mode listed in §9. A `null` value in the copying record deletes the inherited prop. Fluff records have their own `_copy`. | none |
| `_versions` (monster, race, subrace, feat, legendaryGroup) | Each version becomes its own entry. `_abstract` + `_implementations` expand `{{variable}}` placeholders (e.g. `Dragonborn ({{color}})`). Monsters also get a version for every `variant` with a `_version` (`addAs`/`addHeadersAs`, e.g. *Balor (Summoner)\|MM*; port `DataUtil.monster._getAdditionalVersionsData`). Like upstream, a version drops the base's `hasFluff`/`hasFluffImages`, so it has no fluff of its own. Legendary group versions are not entries; monsters reference them by name. | id of the base entry |
| `subrace` | Port `Renderer.race.mergeSubraces` (`js/render.js:9225`): each subrace merged into its base race becomes an entry named with `getSubraceName`; a subrace without `name` modifies the base race. The base race stays an entry too. | id of the base race |
| `magicvariant` × `baseitem` | Port `Renderer.item._createSpecificVariants` (`js/render.js:13233`) with the non-VTT edition table at `js/render.js:13260` (`classic`+`classic` ✓, `one`+`one` ✓, `null` base + any ✓, `classic` base + `one`/`null` variant ✗, `one` base + `classic` variant ✗). Apply `requires`/`excludes`, `namePrefix`/`nameSuffix`/`nameRemove`, `entries` (with `{=prop}` templating), `propertyAdd`/`propertyRemove`, `vulnerable`/`resist`/`immune` merging. Base items with `packContents` get no variants. The generic variant itself is also an entry (item type `GV`). A generated variant whose id is already taken by an upstream record is dropped (*Stygian Spear\|CoA* applied to a spear is named like its generic). | id of the generic variant |
| `{#itemEntry name\|source}` strings in item entries | Replace with the referenced `itemEntry.entriesTemplate`, resolving `{{item.<prop>}}` against the item. | — |
| `itemType` / `itemTypeAdditionalEntries` / `itemProperty` | Upstream merges type entries (`itemType.entries`, `itemTypeAdditionalEntries`) and property explanations into the item's full entries; the pipeline does the same, appending them as blocks (port `Renderer.item.enhanceItem`, `js/render.js:13675`). | — |
| `classFeature` / `subclassFeature` | Own entries. The class body embeds all class features by level; the subclass body embeds its features. `refClassFeature`, `refSubclassFeature`, `refOptionalfeature`, `refFeat` blocks are replaced by the referenced record rendered as a `sec` block (§4.3) whose title links to it. | class id / subclass id |
| `class` with `_copy` (e.g. WoW *Death Knight* copies *Paladin\|XPHB*) | Normal `_copy`. Its own `classFeatures` list mixes its features with the copied class's (`Spellcasting\|Paladin\|XPHB\|1`); embed whatever the list names. `includeSubclassesFrom: ["Paladin\|XPHB"]` → list those subclasses under this class too (they keep their own ids and parent). | none |
| Fluff | Records with `hasFluff`/`hasFluffImages` get the matching `*Fluff` record (same name+source, after fluff `_copy`). Its `entries` → `body.fluff`, its `images` → `body.images`. | — |

### 2.6 Reprints and duplicates

Upstream marks old records with `reprintedAs`: a list of `"Name|SOURCE"` strings (subclass:
`"shortName|className|classSource|source"`, itemProperty: `"ABBR|SOURCE"`) or objects
`{"uid": "Name|SOURCE", "tag": "<tag>"}` when the target is a different kind
(e.g. optional feature *Archery\|PHB* → feat *Archery\|XPHB*).

The pipeline builds a directed graph old → new:

1. For every `reprintedAs` target that resolves to an entry (target kind = `tag` mapped through
   §4.6, else the record's own kind; item targets may be base items, item groups, generic or
   generated variants), add an edge. Unresolved targets go to the report.
2. Specific item variants inherit the generic's `reprintedAs`, which names the *generic*
   (`+1 Weapon|DMG` → `+1 Weapon|XDMG`). Rewrite: for variant V = G applied to B, if G → G' and
   B → B' (or B has no edition), the edge is V → (G' applied to B') when that entry exists
   (`+1 Longsword|DMG` → `+1 Longsword|XDMG`); otherwise no edge and a report line.
3. A monster with `isReprinted: true` and a `_copy` but no `reprintedAs` (17 *WttHC* creatures)
   is a verbatim duplicate: add the edge copy → copied entry (*Ankheg\|WttHC* → *Ankheg\|XMM*),
   so the canonical entry wins. `isReprinted` on a subclass (*Knowledge Domain (PSA)*) means
   "has been reprinted" without a target: no edge, report line.
4. Store the **transitive closure** in table `reprint(old_pk, new_pk)`. Multi-target reprints
   (*Aasimar\|VGM* → *Aasimar\|MPMM* and *Aasimar\|XPHB*; *Gith\|MTF* → *Githyanki\|MPMM* and
   *Githzerai\|MPMM*) simply produce several rows. A cycle is a build error.

**Display rule** (app, per query; `S` = enabled sources, `M` = edition setting). An entry `e` with
`e.source ∈ S` is hidden when:

- `M = 2024`: some newer version `n` (row `reprint(e, n)`) has `n.source ∈ S`.
- `M = 2014`: some newer version `n` with `n.source ∈ S` exists and it is not the case that
  `e.edition = '2014' AND n.edition = '2024'`; **or** `e.edition = '2024'` and some older version
  `o` (row `reprint(o, e)`) has `o.edition = '2014'` and `o.source ∈ S`.

Everything without reprint rows is always shown. Same-name entries in different sources that
upstream does not mark as reprints (e.g. adventure NPCs) are all shown. Examples:
*Fireball\|PHB* is hidden in 2024 mode, *Fireball\|XPHB* in 2014 mode; for *Aasimar* only
*XPHB* shows in 2024 mode and only *MPMM* in 2014 mode.

```sql
-- :ed = '2014' or '2024'; :sources = enabled source ids
SELECT e.* FROM entry e
WHERE e.kind = :kind AND e.source IN (:sources)
  AND NOT EXISTS (
    SELECT 1 FROM reprint r JOIN entry n ON n.pk = r.new_pk
    WHERE r.old_pk = e.pk AND n.source IN (:sources)
      AND (:ed = '2024' OR NOT (e.edition = '2014' AND n.edition = '2024')))
  AND NOT (:ed = '2014' AND e.edition = '2024' AND EXISTS (
    SELECT 1 FROM reprint r JOIN entry o ON o.pk = r.old_pk
    WHERE r.new_pk = e.pk AND o.edition = '2014' AND o.source IN (:sources)))
ORDER BY e.name COLLATE NOCASE;
```

**Links to hidden entries.** Links always point at the exact upstream target (the pipeline never
rewrites them). When the user opens a link whose target is hidden under the current settings,
the app opens the visible member of the same reprint group instead (the `n`/`o` that hides it,
preferring the newest); it shows the original if none is visible.

**Merged rows** (app only, no data change). After the display rule, lists, searches and counts show
one row per `(kind, name)` among the visible entries, the name compared ignoring ASCII case
(SQLite `COLLATE NOCASE` / `lower()`): *Paladin\|XPHB* and *Paladin\|WoW* are one row in 2024 mode.
`subclass`, `classfeature` and `subclassfeature` also need the same `subtitle` (ASCII case
ignored), which names the class and level (`Fighter Feature, Level 5`) or the class's subclass
title, so features of different classes or levels never merge. A row opens its preferred version:
core books first, then supplements, settings and the rest (`source.group_name` /
`is_adventure`), then the edition setting, then the earliest `published`, then the source id. The
detail page offers the row's other versions; favorites, collections and links keep concrete ids.
Grouping runs in the app's queries (`GROUP BY kind, name COLLATE NOCASE, <subtitle key>` with
`group_concat` of the versions): on the real database it adds at most a few milliseconds to a
list page, a search or the per-kind counts, so the pipeline emits no group key.

---

## 3. SQLite schema

### 3.1 Constraints that shaped it

- **Runs on the framework SQLite of API 26** (SQLite 3.18; minSdk 26): no window functions
  (3.25), no `UPSERT` (3.24), no generated columns, no `STRICT` tables, and no reliance on JSON1
  (not guaranteed on the framework build). Everything filterable is in ordinary columns/rows.
  The same file also works with Room's `BundledSQLiteDriver`.
- **FTS4, not FTS5.** Room 2.8.5 (latest `androidx.room`) has only `@Fts3`/`@Fts4`. Room 3.0.3
  (`androidx.room3`, latest stable) adds `@Fts5`, but its own docs state FTS5 is only available
  with `BundledSQLiteDriver` on Android; the framework SQLite does not ship it. FTS4 works with
  both Room lines and both drivers, so the contract uses FTS4 with the `unicode61` tokenizer
  (available since API 21; `remove_diacritics=2` needs SQLite 3.27, so the default `=1` is used:
  "Syluné" matches "sylune").
- **Room validates the prepackaged DB** (`createFromAsset`/`createFromFile`): when the file has
  no `room_master_table`, Room compares every entity table (columns, affinity, NOT NULL, primary
  key, indices, foreign keys) and FTS table (columns, options) with its compiled schema and
  refuses a mismatch. Therefore:
  - the pipeline creates **exactly** the tables, columns and indices below, with Room's naming
    (`index_<table>_<col>[_<col>]`), no `DEFAULT`, no `CHECK`, no foreign keys;
  - the pipeline does **not** create `room_master_table` (Room adds it after validating);
  - `PRAGMA user_version` = `schema_version` = Room `@Database(version = …)`;
  - once the app exports its Room schema (`exportSchema = true`, `room.schemaDirectory`),
    that JSON is the authority for the DDL text: a pipeline test loads it and compares each
    `createSql` (with `${TABLE_NAME}` substituted) and each index with `sqlite_master`.
- Write the file with `PRAGMA page_size = 4096`, `journal_mode = DELETE` (no `-wal` file in the
  release), then `INSERT INTO entry_fts(entry_fts) VALUES('optimize')`, `ANALYZE`, `VACUUM`.
- **Size** (the APK carries the file and the app copies it to internal storage, so every byte
  counts twice): the JSON columns are compressed (§3.5), `entry_fts` keeps only its index
  (external content, §3.3), `entry_facet` and `link` are `WITHOUT ROWID` tables whose primary
  key order serves their queries without a second index, and `entry_facet` has no rows for false
  booleans (§6.1). At v2.42.0 this took the file from 150.6 MB (schema 1) to 41.4 MB.
- **In the APK** the asset is `assets/databases/5e.sqlite.zst`, a byte-for-byte copy of the
  release file (§8.1, zstd level 19), stored without deflate (`noCompress "zst"`), plus
  `5e.sqlite.build_id` (§8.2). The app already ships zstd-jni for downloads, so the asset costs no
  extra decoder. `PrepackagedDatabaseInstaller` streams it through the decoder into a temporary
  file and renames it into place. At v2.42.0 the asset is 19.4 MB, against 22.6 MB for the plain
  `.sqlite` deflated by aapt: the debug APK went from 47.9 to 44.7 MB, the release APK from 31.2
  to 28.8 MB, and the first-run install from about 145 ms to 75 ms on the phone emulator.
- **`WITHOUT ROWID` tables have no secondary index**: Room 3.0.3 reads such an index with the
  primary key columns SQLite appends to it (`index_xinfo`) and then refuses the prepackaged file.
  `reprint` (both directions are queried, and it is small) stays an ordinary table.
- `PRAGMA integrity_check` / `quick_check` and the FTS `'integrity-check'` command report
  `entry_fts` as malformed **by design**: they compare the index with `entry.name`/`entry.body`,
  which are not the indexed texts (§3.3). Check the ordinary tables one by one instead
  (`PRAGMA integrity_check(entry)`, …).

### 3.2 DDL (schema_version 2)

```sql
CREATE TABLE IF NOT EXISTS `entry` (
  `pk` INTEGER NOT NULL,          -- rowid alias; FTS docid; only stable within one DB file
  `id` TEXT NOT NULL,             -- §2.3
  `kind` TEXT NOT NULL,           -- §2.2
  `name` TEXT NOT NULL,           -- display name, upstream casing
  `source` TEXT NOT NULL,         -- source.id, upstream casing, e.g. 'XPHB'
  `page` INTEGER,                 -- page in the source book, NULL if unknown
  `edition` TEXT NOT NULL,        -- '2014' | '2024' (§2.4)
  `parent_id` TEXT,               -- §2.5, NULL for top-level entries
  `subtitle` TEXT,                -- plain-text second line for lists (§5.1)
  `flags` INTEGER NOT NULL,       -- bit set, see below
  `header` BLOB NOT NULL,         -- compressed (§3.5) JSON §5
  `facets` BLOB NOT NULL,         -- compressed (§3.5) JSON §6, '{}' when empty
  `body` BLOB NOT NULL,           -- compressed (§3.5) JSON §4
  PRIMARY KEY(`pk`)
);
CREATE UNIQUE INDEX IF NOT EXISTS `index_entry_id` ON `entry` (`id`);
CREATE INDEX IF NOT EXISTS `index_entry_kind_name` ON `entry` (`kind`, `name`);
CREATE INDEX IF NOT EXISTS `index_entry_source` ON `entry` (`source`);
CREATE INDEX IF NOT EXISTS `index_entry_parent_id` ON `entry` (`parent_id`);

-- Full-text search, index only (external content, §3.3). rowid = entry.pk.
CREATE VIRTUAL TABLE IF NOT EXISTS `entry_fts` USING FTS4(`name` TEXT NOT NULL, `body` TEXT NOT NULL, tokenize=unicode61, content=`entry`, matchinfo=fts3);

-- Filter index: one row per (entry, facet key, value). Generated from entry.facets (§6.1).
-- Keyed (key, entry_pk, value): serves "this entry's values of a key" and "all values of a key".
CREATE TABLE IF NOT EXISTS `entry_facet` (
  `entry_pk` INTEGER NOT NULL,
  `key` TEXT NOT NULL,
  `value` TEXT NOT NULL,
  `num` REAL,
  PRIMARY KEY(`key`, `entry_pk`, `value`)
) WITHOUT ROWID;

-- Transitive closure of reprints (§2.6).
CREATE TABLE IF NOT EXISTS `reprint` (
  `old_pk` INTEGER NOT NULL,
  `new_pk` INTEGER NOT NULL,
  PRIMARY KEY(`old_pk`, `new_pk`)
);
CREATE INDEX IF NOT EXISTS `index_reprint_new_pk` ON `reprint` (`new_pk`);

-- Resolved links between entries (body + header), deduplicated. For "referenced by", so keyed
-- by target first.
CREATE TABLE IF NOT EXISTS `link` (
  `from_pk` INTEGER NOT NULL,
  `to_pk` INTEGER NOT NULL,
  PRIMARY KEY(`to_pk`, `from_pk`)
) WITHOUT ROWID;

CREATE TABLE IF NOT EXISTS `source` (
  `id` TEXT NOT NULL,             -- upstream source id, e.g. 'XPHB', 'AitFR-AVT'
  `name` TEXT NOT NULL,           -- "Player's Handbook (2024)"; falls back to id
  `abbreviation` TEXT NOT NULL,   -- Parser.SOURCE_JSON_TO_ABV, e.g. "PHB'24"; falls back to id
  `edition` TEXT NOT NULL,        -- '2014' | '2024' by date rule (§2.4)
  `published` TEXT,               -- ISO date 'YYYY-MM-DD' or NULL
  `group_name` TEXT NOT NULL,     -- books.json/adventures.json `group` (core, supplement, supplement-alt,
                                  --   setting, setting-alt, screen, organized-play, other, …) or 'other'
  `is_adventure` INTEGER NOT NULL,-- 1 if listed in adventures.json
  `entry_count` INTEGER NOT NULL, -- entries with this source (only sources with ≥1 entry are stored)
  PRIMARY KEY(`id`)
);

CREATE TABLE IF NOT EXISTS `meta` (
  `key` TEXT NOT NULL,
  `value` TEXT NOT NULL,
  PRIMARY KEY(`key`)
);
PRAGMA user_version = 2;
```

`entry.flags` bits: `1` in SRD 5.1 (`srd`), `2` in SRD 5.2 (`srd52`), `4` in Basic Rules 2014
(`basicRules`), `8` in Free Rules 2024 (`basicRules2024`), `16` generated by the pipeline
(subrace merge, `_versions`, item variant), `32` has fluff images. Upstream `srd`/`srd52` may be a
string (the SRD name, e.g. *Instant Fortress* for *Daern's Instant Fortress*): that still sets
the bit.

Room mapping: `pk`, `page`, `flags`, `entry_pk`, … → `Long`/`Int` (nullable for nullable
columns); `TEXT` → `String`; `BLOB` → `ByteArray`; `num` → `Double?`; `WITHOUT ROWID` →
`@Entity(withoutRowId = true)`. The FTS entity:

```kotlin
@Fts4(
    contentEntity = EntryEntity::class,
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
    matchInfo = FtsOptions.MatchInfo.FTS3,
)
@Entity(tableName = "entry_fts")
data class EntryFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val rowid: Long,
    val name: String,
    val body: String,
)
```

Room adds four `room_fts_content_sync_entry_fts_*` triggers on `entry` when it opens the file
(`CREATE TRIGGER IF NOT EXISTS`); the pipeline does not create them. They only fire on writes to
`entry`, which never happen in the read-only content database.

Changes from schema 1: JSON columns `TEXT` → compressed `BLOB` (§3.5) with `meta.json_dictionary`;
`entry_fts` is external-content with columns `name`, `body` (was `body_text`) and
`matchinfo=fts3`, and its body text has no number tokens; `entry_facet` is `WITHOUT ROWID`
keyed `(key, entry_pk, value)` and has no secondary index; `link` is `WITHOUT ROWID` keyed
`(to_pk, from_pk)` without `index_link_to_pk`; false booleans have no `entry_facet` row.

### 3.3 `entry_fts` content and queries

`entry_fts` is an FTS4 **external-content** table (`content=entry`): it stores only the full-text
index, built from the texts below, and no copy of them (schema 1 stored both, 28 MB). Only `rowid`
and `MATCH` may be used: reading a column (`SELECT name FROM entry_fts`, `snippet()`,
`offsets()`) returns `entry`'s column of the same name instead, which for `body` is compressed
JSON. The app shows `entry.name`/`entry.subtitle` and never needs snippets.

- `name`: `entry.name` plus, separated by `\n`, any `alias`/`altNames` upstream gives
  (e.g. spell *Fire Bolt* alias *Firebolt*).
- `body`: plain text (§4.8) of `header.subtitle`, every header field value, and `body.blocks`,
  without standalone number and dice tokens (`19`, `2d6`; ordinals such as `3rd` stay): they
  never help a text search and took 9% of the index. `body.fluff` is not indexed. Names keep
  their numbers (`+1 Longsword`), and query 2 matches names too.

Recommended search: split the user input into tokens, keep only `[\p{L}\p{N}]+` runs, suffix each
with `*` (prefix match), join with spaces (implicit AND). Run two queries and concatenate,
dropping duplicates:

```sql
-- 1. name hits (:q = 'name:fire* name:bol*')
SELECT e.pk, e.id, e.kind, e.name, e.source, e.subtitle
FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid
WHERE entry_fts MATCH :q
ORDER BY (e.name = :raw COLLATE NOCASE) DESC, length(e.name), e.name;
-- 2. anywhere (:q = 'fire* bol*'), same SELECT, ORDER BY e.name
```

`MATCH` cannot be used in the SELECT list of an FTS4 query ("unable to use function MATCH in the
requested context"), hence two queries; `name:` column filters work. Apply the display rule of
§2.6 to the results. Verified with FTS4 + `unicode61`: `sylune*` finds *Syluné's Viper*.

### 3.4 `meta` keys

| key | value |
|---|---|
| `schema_version` | same integer as `PRAGMA user_version`, as text |
| `build_id` | monotonically increasing integer (UTC `YYYYMMDDhhmmss` of the build), as text |
| `data_version` | `<upstream_tag>+<build_id>`, e.g. `v2.42.0+20261210190000` |
| `upstream_repo` | `5etools-mirror-3/5etools-src` |
| `upstream_tag` | e.g. `v2.42.0` |
| `built_at` | ISO-8601 UTC timestamp |
| `pipeline_version` | `fivee-pipeline` package version |
| `image_base_url` | `https://raw.githubusercontent.com/5etools-mirror-3/5etools-img/<upstream_tag>/` — prefix for every image `path` (§4.3) |
| `edition_cutoff` | `2024-09-17` |
| `entry_count` | total entries, as text |
| `json_dictionary` | standard base64 of the preset dictionary of the compressed JSON columns (§3.5) |

Unknown keys must be ignored by the app.

### 3.5 Compressed JSON columns

`entry.header`, `entry.facets` and `entry.body` hold the UTF-8 JSON of §5, §6 and §4 compressed
as **raw DEFLATE** (RFC 1951: no zlib header or checksum, `wbits = -15`) with the **preset
dictionary** `meta.json_dictionary` (base64, at most 32 KiB, one per database file). Every value is
its own stream, so one row is decoded without touching the others; the shared dictionary makes
the short values compress almost as well as the whole column would (header, facets and body
together: 58 MB of JSON → 14 MB at v2.42.0, against 23 MB without a dictionary).

- Decode (Kotlin): `Inflater(nowrap = true)`, `setDictionary(dictionary)` before the first
  `inflate`, then inflate until `finished()`; decode the bytes as UTF-8. No dependency beyond
  `java.util.zip`.
- Encode (pipeline, `jsoncolumns.py`): `zlib.compressobj(9, DEFLATED, -15, zdict=dictionary)`.
  The dictionary is trained with zstd's trainer on the database's own values (2 KiB from facets,
  then 6 KiB from headers, then 24 KiB from bodies: the end of a deflate dictionary stays in reach
  longest, and bodies are the long values); only the trained content is kept. Headers over 4 000
  bytes are not training samples: their prose would crowd out what all headers share.
- Raw deflate has no checksum: a value read with the wrong dictionary decodes to garbage or fails.
  The dictionary always comes from the same file as the value.

---

## 4. Body JSON

### 4.1 Top level

```json
{
  "blocks": [ /* Block, the page content */ ],
  "fluff":  [ /* Block, optional: lore shown in an "Info" tab */ ],
  "images": [ /* Image block objects, optional: fluff images */ ]
}
```

`fluff` and `images` are omitted when empty. JSON is compact (no spaces), UTF-8, no HTML, and stored compressed (§3.5).

Deserialization (kotlinx.serialization, `Json { ignoreUnknownKeys = true }`):
- `Block` is a sealed interface discriminated by the `"t"` key
  (`@JsonClassDiscriminator("t")` or `classDiscriminator = "t"`).
- `Inline` needs a `JsonContentPolymorphicSerializer`: a JSON **string** is a `Text` span;
  an object is discriminated by `"t"`.
- Optional fields are absent rather than `null` (give them defaults).

### 4.2 Inline spans (`Inl` = array of spans)

| Span | JSON | Meaning |
|---|---|---|
| Text | `"Plain text"` | Literal text. Adjacent strings are always merged by the pipeline. |
| Bold | `{"t":"b","c":Inl}` | |
| Italic | `{"t":"i","c":Inl}` | |
| Strike | `{"t":"s","c":Inl}` | |
| Underline | `{"t":"u","c":Inl}` | |
| Superscript | `{"t":"sup","c":Inl}` | |
| Subscript | `{"t":"sub","c":Inl}` | |
| Code | `{"t":"code","c":Inl}` | monospace (`{@code}`, `{@kbd}`) |
| Small caps | `{"t":"sc","c":Inl}` | `{@style …\|small-caps}` |
| Note | `{"t":"note","c":Inl}` | editorial note, render muted/italic |
| Link | `{"t":"a","k":"<kind>","id":"<entry id>","c":Inl}` | internal link; `c` is the display text |
| External link | `{"t":"url","href":"https://…","c":Inl}` | only `http(s)` |
| Dice | `{"t":"dice","c":Inl, "e":"2d6+3", "mul":1000, "alt":["1d20"], "mode":"d20", "tgt":5, "scale":{…}}` | fields per tag in §4.5, expression grammar in §4.7; only `t` and `c` are mandatory |

Examples:

From *Fireball\|XPHB* (`… 20-foot-radius {@variantrule Sphere [Area of Effect]|XPHB|Sphere}
centered on that point makes a Dexterity saving throw, taking {@damage 8d6} Fire damage …`):

```json
["Each creature in a 20-foot-radius ",
 {"t":"a","k":"variantrule","id":"variantrule:sphere [area of effect]|xphb","c":["Sphere"]},
 " centered on that point makes a Dexterity saving throw, taking ",
 {"t":"dice","c":["8d6"],"e":"8d6"}, " Fire damage …"]
```

```json
[{"t":"i","c":["Melee Attack Roll:"]}, " ",
 {"t":"dice","c":["+7"],"e":"1d20+7","mode":"d20"}, ", reach 5 ft. ",
 {"t":"i","c":["Hit: "]}, "10 (",
 {"t":"dice","c":["2d6 + 3"],"e":"2d6+3"}, ") Slashing damage."]
```

### 4.3 Blocks

| Block | JSON | Notes |
|---|---|---|
| Paragraph | `{"t":"p","c":Inl}` | |
| Section | `{"t":"sec","title":Inl,"style":"h"\|"run","lvl":0..3,"b":[Block]}` | Named group. `title` optional. `style:"h"` → heading line (size by `lvl`); `style:"run"` → run-in title: render `title` bold-italic followed by `". "` (unless it already ends in `.`, `:`, `!` or `?`) at the start of the first child paragraph. |
| List | `{"t":"list","style":"bullet"\|"plain"\|"hang","items":[{"title":Inl,"b":[Block]}]}` | `title` optional per item, rendered run-in like a section. |
| Table | `{"t":"table","caption":Inl,"roll":"1d100","cols":[{"label":Inl,"align":"l"\|"c"\|"r","w":1..12}],"rows":[[Cell]],"foot":[Inl]}` | `caption`, `roll`, `w`, `foot` optional; `align` default `"l"`. `Cell` = `{"c":Inl}` or `{"b":[Block]}`, optional `"span":n`. Rows may be shorter than `cols` (pad). `roll` is set when the first column label is a die (`d4`…`d100`, `1d6`, `2d6`…): the app may roll it and highlight the row whose first cell range contains the result. |
| Inset | `{"t":"inset","style":"note"\|"readaloud"\|"variant","title":Inl,"b":[Block]}` | Boxed sidebar. `title` optional. |
| Quote | `{"t":"quote","b":[Block],"by":Inl,"from":Inl}` | `by`/`from` optional; render `— by, from`. |
| Rule | `{"t":"hr"}` | |
| Image | `{"t":"img","path":"bestiary/MM/Aboleth.webp","w":792,"h":1000,"title":Inl,"credit":"Name"}` | `path` relative to `meta.image_base_url`, not URL-encoded (the app percent-encodes each segment); all optional except `path` (`credit` is omitted when upstream's is empty; `w`/`h` are missing on a few images, e.g. some deity symbols). The image files are never bundled: the app downloads them. |

Depth (`lvl`) and style for named upstream `entries`: the pipeline tracks depth starting at 0 for
the record's top-level `entries`; nested named `entries`/`section`/`variantInner` increase it.
`lvl 0..1` → `"h"`, `lvl ≥ 2` → `"run"` (upstream `rd__h--2`/`--3` are run-in). Monster stat
block items (`trait`, `action`, `bonus`, `reaction`, `legendary`, `mythic` elements) are always
`"run"`. The pipeline caps `lvl` at 3.

Monster bodies use top-level `sec` blocks with `style:"h"`, `lvl:1` and these exact titles, in
order, each present only if non-empty: *(untitled traits section — no `title`)*, `Actions`,
`Bonus Actions`, `Reactions`, `Legendary Actions`, `Mythic Actions`, `Lair Actions`,
`Regional Effects`, `<Name> as a Mythic Encounter` (legendary group `mythicEncounter`, which
upstream shows in the fluff), then variant insets (including upstream's generated *Dragons as
Innate Spellcasters* variants, `Renderer.monster.dragonCasterVariant`), then footer paragraphs
(`footer` entries, **Summoned By:**, **Environment:** (2014) / **Habitat:** (2024), **Treasure:**).
The app may make these collapsible. A `<prop>Note` is appended to the title as `Actions (note)`;
`<prop>Header` entries (and the generated legendary action intro, `{@note …}` in 2024) open their
section as paragraphs. Items are ordered as upstream: traits by `SortUtil.monTraitSort`,
spellcasting woven into actions by `_getOrderedActionsBonusActions`.

Class bodies (port of the class page, `js/classes.js:1174`): first a progression `table`
(`caption` = class name; columns `Level` (`1st`…), `Proficiency Bonus` (`+2`…), `Features` (links
to that level's class features, `—` when none), then every `classTableGroups` column; when a group
has a `title` (*Spell Slots per Spell Level*) the first row holds bold spanning title cells; a `0`
cell is `—`). Then top-level `sec` blocks (`style:"h"`, `lvl:0`), each present only if non-empty:
`Hit Points`, `Starting Equipment`, `Multiclassing`, `Class Features` (one `lvl:1` section per
listed feature, title = link to the `classfeature`, prefixed `Level N: ` in 2024 classes),
`Subclasses` (bullet list of links). Subclass bodies: a `Level` + `subclassTableGroups` table when
present, or else, for the subclasses in `subclass_progressions.py`, a table of the same shape (20
rows, `—` before the first value) with what upstream tells only in the text: superiority dice,
Divine Strike, runes known and the like, copied by hand from the features. Then the blocks of the introductory feature (the first feature, named like the subclass)
inlined, then one `lvl:1` section per further listed feature titled `Level N: <link>`; embedded
subclass features directly inside those get the same `Level N: ` prefix (upstream
`getDisplayNamedSubclassFeatureEntry`). An embedded optional feature starts with an italic
`Prerequisite: …` paragraph when it has one.

The app's class page relies on this structure (no extra data): it finds the `Class Features` and
`Subclasses` sections by these exact titles, reads each feature's level from the `level` facet
(§6.2) of the `classfeature` / `subclassfeature` its section title links to, takes the class's
subclass levels from the levels of its listed subclasses' features, and inlines the chosen
subclass's body split by level (introduction blocks belong to the lowest level). The table that opens
the class body takes in the chosen subclass: its features in the `Features` column and the columns of
the table that opens its body, matched by the number in the `Level` cells. Renaming these titles or
columns or dropping the title links is therefore a contract change.

### 4.4 Mapping of upstream entry types

"Unknown" means the pipeline writes the plain text it can extract as a `p`, and logs
`unknown_entry_type` (§7). Types marked "absent" do not occur in v1 data at v2.42.0 but have a
defined mapping so a new upstream release does not break.

| Upstream `type` | Count in v1 data | Normalized |
|---|---|---|
| string | — | `p` (each string in an `entries` array is one paragraph) |
| `entries`, or object with `name`+`entries` but no `type` | 13 419 + 19 004 | `sec` (`title` = name if present; no name → children are inlined into the parent without a wrapper) |
| `section` | 1 236 | `sec` (`style:"h"`) |
| `list` | 1 919 | `list`; `style`: none → `bullet`; `list-no-bullets` → `plain`; `list-hang`, `list-hang-notitle`, `list-hang-subtrait` → `hang`; `columns` ignored |
| `item`, `itemSub` | 3 448, 131 | list item: `name` → `title`; `entry` → one `p`, `entries` → blocks |
| `itemSpell` | 2 | list item (`title` = name, body = entry) |
| `table` | 1 374 (+2 463 records) | `table`; `colLabels` → `cols[].label`; `colStyles` tokens `text-center` → `c`, `text-right` → `r`, `col-N` → `w:N` (`col-1-2` style tokens → ignored); `rows` → cells; `footnotes` → `foot`; `caption` → `caption`; `colLabelRows` → extra header rows rendered as the first rows with bold cells |
| `row` (row wrapper `{"type":"row","row":[…]}`) | 21 | its `row` array is the row |
| `cell` | 384 | `{"c":Inl}`: `roll.exact` → `"N"`, `roll.min`/`max` → `"min–max"` (en dash), `roll.pad` → zero-pad to 2 digits, `entry` → text after the roll; numbers in rows → their decimal text |
| non-string cell object (`entries`, `list`…) | 67 | `{"b":[Block]}` |
| `tableGroup` | 1 (+22 records) | its `tables` as consecutive `table` blocks; the group `name` becomes a `sec` title |
| `inset` | 319 | `inset` `style:"note"` |
| `insetReadaloud` | 200 | `inset` `style:"readaloud"` |
| `variant` | 125 | `inset` `style:"variant"`, title = `"Variant: " + name` |
| `variantInner`, `variantSub` | 3, 3 | `sec` `style:"run"` |
| `quote` | 559 | `quote` (`skipMarks` ignored) |
| `hr` | 4 | `hr` |
| `image` | 5 198 (mostly fluff) | `img` (only `href.type:"internal"` occurs; an `external` href → dropped + report) |
| `gallery` | absent | consecutive `img` blocks |
| `spellcasting` | 1 392 (monster `spellcasting` prop) | Port `Renderer.monster.getSpellcastingRenderedTraits` (`js/render.js:11827`): one `sec` `style:"run"` titled with `name`; `headerEntries` → `p`; `will`/`daily`/`rest`/`weekly`/`spells` (by slot level)/`ritual`/`recharge`… → a `list` `style:"hang"` whose item titles are `At will:`, `1/day each:`, `Cantrips (at will):`, `1st level (4 slots):`, …; `footerEntries` → `p`. Placed in the section named by `displayAs` (`trait` default, `action`, `bonus`, `reaction`, `legendary`, `mythic`). |
| `options` | 43 | its `entries` resolved in place (typically `ref*`); `count` → leading `p` "Choose N:" only if upstream renders it (count > 1) |
| `refClassFeature`, `refSubclassFeature`, `refOptionalfeature`, `refFeat` | 32, 575, 173, 4 | referenced record embedded as `sec` (`title` = link span to its entry, body = its blocks) |
| `statblock`, `statblockInline` | 2, absent | `p` containing one link span to the referenced entry (`tag` → kind via §4.6); report if the target kind is not in v1 |
| `abilityDc` | 16 | `p`: `[{"t":"b","c":["<name> save DC"]}, " = 8 + your proficiency bonus + your <Ability> modifier"]` (2024 entries: "Proficiency Bonus", "<Ability> modifier" — port `js/render.js:1600`) |
| `abilityAttackMod` | 13 | `p`: `<name> attack modifier = your proficiency bonus + your <Ability> modifier` (same pattern) |
| `abilityGeneric` | absent | `p` with its `text` |
| `dice` (class tables) | 100 | dice span: `toRoll` `[{number,faces,modifier}]` → `e` |
| `bonus`, `bonusSpeed` | 40, 40 | text `"+N"` / `"+N ft."` (`0` → `"—"`) |
| `link` | 1 | its `entry` text as plain text (internal site links such as `statgen.html` are dropped) |
| `inline`, `inlineBlock` | 1, absent | children concatenated into the current paragraph |
| `optfeature`, `patron`, `flowchart`, `flowBlock`, `actions`, `homebrew` | absent | `sec` with their `name`/`entries` |
| `attack` | absent | `p`: italic attack type + `entries` |
| `ingredient`, `code`, `wrappedHtml` | absent | plain text `p` + report |
| anything else | — | `p` with extracted text + `unknown_entry_type` |

### 4.5 Mapping of inline `{@tag …}`

Tag syntax: `{@tag arg0|arg1|…}`; args are trimmed; args may contain nested tags (parse with a
brace-depth scanner, upstream `Renderer.splitByTags`); display text is never itself parsed as
pipe-separated. `{@tag}` with no args is valid (e.g. `{@h}`).

**Link tags** — become `{"t":"a",…}` when the target resolves (§4.6), otherwise their display
text as plain text plus an `unresolved_link` report line. "Display" = the arg at the given index
if non-empty, else `arg0` (upstream `_getStripped`).

| Tag (count in v1 data) | Args | Default source | Kind | Display arg |
|---|---|---|---|---|
| `spell` (16 466) | name\|source\|display | PHB | spell | 2 |
| `creature` (2 588) | name\|source\|display | MM | monster | 2 |
| `item` (4 007) | name\|source\|display | DMG | item | 2 |
| `condition` (8 524) | name\|source\|display | PHB | condition | 2 |
| `disease` (7) | name\|source\|display | DMG | disease | 2 |
| `status` (644) | name\|source\|display | PHB | status | 2 |
| `variantrule` (6 523) | name\|source\|display | DMG | variantrule | 2 |
| `action` (1 431) | name\|source\|display | PHB | action | 2 |
| `skill` (2 495) | name\|source\|display | PHB | skill | 2 |
| `sense` (717) | name\|source\|display | PHB | sense | 2 |
| `feat` (192) | name\|source\|display | PHB | feat | 2 |
| `race` (98) | name\|source\|display | PHB | race | 2 |
| `background` (45) | name\|source\|display | PHB | background | 2 |
| `language` (53) | name\|source\|display | PHB | language | 2 |
| `optfeature` (6) | name\|source\|display | PHB | optfeature | 2 |
| `table` (428) | name\|source\|display | DMG | table | 2 |
| `trap` (4) | name\|source\|display | DMG | trap | 2 |
| `hazard` (67) | name\|source\|display | DMG | hazard | 2 |
| `itemMastery` (10) | name\|source\|display | XPHB | itemmastery | 2 |
| `itemProperty` (35) | abbreviation\|source\|display | PHB | itemproperty | 2 |
| `class` (117) | name\|source\|display\|subclassShortName\|subclassSource\|featurePart | PHB | `class`; `subclass` when arg3 is set (subclass source defaults to the class source) | 2 |
| `subclass` (6) | shortName\|className\|classSource\|source\|display | PHB / PHB | subclass | 4 |
| `classFeature` (70) | name\|className\|classSource\|level\|source\|display | classSource PHB; source = classSource | classfeature | 5 |
| `subclassFeature` (39) | name\|className\|classSource\|subclassShortName\|subclassSource\|level\|source\|display | PHB / PHB; source = subclassSource | subclassfeature | 7 |
| `deity` (162) | name\|pantheon\|source\|display | pantheon `forgotten realms`, source PHB | deity | 3 |

**Tags rendered as plain text by rule** (known, not linkable in v1; no report). Display text
as upstream `_getStripped`:
- arg2 if set, else arg0: `legroup`, `deck`, `cult`, `boon`, `reward`, `vehicle`, `vehupgrade`,
  `object`, `psionic`, `recipe`, `crochet`, `charoption`, `facility`, `cite`, and every `*Fluff`
  tag (`spellFluff`, `creatureFluff`, `itemFluff`, `raceFluff`, `classFluff`, `subclassFluff`
  (arg4), `backgroundFluff`, `recipeFluff`, `crochetFluff`);
- arg3 if set, else arg0: `card`;
- arg4 if set, else arg0: `quickref` (`name|source|chapter|header|display`);
- arg0: `book`, `adventure`, `5etools`, `5etoolsImg`, `5etoolsAudio`, `filter`, `loader`,
  `help`, `tip`, `color`, `highlight`, `font`, `comic`, `comicH1`–`comicH4`, `comicNote`;
- `unit` (amount\|singular\|plural) → singular, or plural (default singular + "s") when
  amount > 1.

**Formatting tags**: `b`, `bold` → `b`; `i`, `italic` → `i`; `s`, `strike`, `s2`,
`strikeDouble` → `s`; `u`, `underline`, `u2`, `underlineDouble` → `u`; `sup`; `sub`; `code`,
`kbd` → `code`; `style` → `sc` if arg1 contains `small-caps`, else children only; `note` → `note`;
`link` (text\|url) → `url` (`http(s)` only, else plain text); `footnote` (text\|note) → text
followed by a `note` span with the note.

**Stat-block text tags** (become an `i` span with fixed English text, as upstream
`js/render.js:5937–6050`):

| Tag | Text |
|---|---|
| `atk` mw / rw / ms / rs / mw,rw / … | `Melee Weapon Attack:`, `Ranged Weapon Attack:`, `Melee Spell Attack:`, `Melee or Ranged Weapon Attack:` … (port `Renderer.attackTagToFull`, `js/render.js:2831`) |
| `atkr` m / r / m,r | `Melee Attack Roll:`, `Ranged Attack Roll:`, `Melee or Ranged Attack Roll:` |
| `h` / `m` / `hom` | `Hit: ` / `Miss: ` / `Hit or Miss: ` |
| `actSave` str…cha | `Strength Saving Throw:` … |
| `actSaveSuccess` | `Success:` |
| `actSaveFail` [n] | `Failure:` or `First Failure:`, `Second Failure:` … |
| `actSaveFailBy` n | `Failure by n or More:` |
| `actSaveSuccessOrFail` | `Failure or Success:` |
| `actTrigger` | `Trigger:` |
| `actResponse` [d] | `Response:` (`Response—` when the arg contains `d`) |

Plain-text tags: `area` (name\|id\|flags; book map reference) → the name when flags contain `x`,
else `area name` (`Area name` when they contain `u`); `dc` (n\|display) → `DC n` (or
`DC display`); `dcYourSpellSave` → arg0 or `your spell save DC`; `hitYourSpellAttack` → arg0 or
`your spell attack modifier`.

**Dice tags** → dice span (§4.7 for `e`):

| Tag | `c` (display) | `e` | `mode` / extra |
|---|---|---|---|
| `dice`, `damage`, `autodice` (roll\|display) | display or roll text (`;` shown as `/`) | roll | `sum` (default, omitted) |
| `hit`, `d20`, `initiative` (n\|display) | display or `+n`/`-n` | `1d20+n` | `d20` |
| `chance` (n\|display) | display or `n percent` | `1d100` | `chance`, `tgt:n` (success if roll ≤ n) |
| `recharge` (n\|flags) | `(Recharge n–6)`, `(Recharge 6)` when n = 6 or empty; no brackets if flags contain `m` | `1d6` | `recharge`, `tgt:n` (success if roll ≥ n) |
| `ability` (abl score\|display) | display or `score (±mod)` | `1d20±mod` | `d20` |
| `savingThrow`, `skillCheck` (… n\|display) | display or `+n` | `1d20+n` | `d20` |
| `scaledice`, `scaledamage` (base\|levels\|step\|…\|display) | display or step | step | `scale: {"base":"8d6","levels":[3,4,5,6,7,8,9],"step":"1d6"}` (levels from `a-b` ranges or comma lists) |
| `coinflip` (display) | display or `flip a coin` | `1d2` | — |

In `c`, `summonSpellLevel` is replaced by "the spell's level" and `summonClassLevel` by "your
class level" (upstream does the same). Template tags `{=bonusWeapon}`, `{=dmgType}`,
`{=baseName/at}`, … and `{#itemEntry …}` must be gone after item generation; any left over is a
build error.

Any tag not listed in this section → its arg0 as plain text + `unknown_tag` report.

### 4.6 Link resolution

1. Parse the args per the table above; empty source → the tag's default source (upstream
   `defaultSource`, `js/render.js:6225–6510`). This is the upstream rule even inside 2024
   records; at v2.42.0 every link in 2024 records names its source explicitly except 104
   `{@itemMastery}` (default XPHB anyway) and 2 `{@creature}` in 2024 tables (→ MM).
2. Look the key up case-insensitively (all parts lowercased, as in §2.3) among entries of the
   target kind **after** all derived entries exist (185 item links point at generated variants
   such as `{@item +1 shortsword|dmg}`). Also match `alias` names.
3. Item tag targets search `item` entries of every origin (item, base item, group, generic,
   specific variant). `race` targets also match merged subrace names.
4. Not found → plain text + `unresolved_link`. At v2.42.0, with steps 1–3, every link in the v1
   files resolves except those needing generated variants, so the expected report is empty once
   variants exist.
5. Every resolved link adds a `link(from_pk, to_pk)` row (self-links excluded).

Tag → kind for `reprintedAs` objects and `statblock` uses the same table (`creature` → monster,
`optfeature` → optfeature, `item` → item, `feat` → feat, `hazard` → hazard, `variantrule` →
variantrule, …).

### 4.7 Dice expressions

`e` is normalized to: `sum := term (("+"|"-") term)*`, `term := COUNT "d" FACES | INT`, ASCII,
no spaces, explicit count (`d20` → `1d20`, `D8` → `1d8`). Normalization: lowercase, remove spaces,
remove thousands separators (`1,000` → `1000`).

- A trailing multiplier (`2d6 × 1,000`, `(1d6 + 1) × 10`) → `e` = the sum, `mul` = the integer.
- `;`-separated alternatives (`d12;d20`, `4d8;2d8`) → `e` = first, `alt` = the rest.
- Anything else — variables (`summonSpellLevel`, `PB`), prompts
  (`#$prompt_number:…$#`), functions (`ceil(…)`), division — → no `e` (shown, not rollable) and a
  `dice_unparsed` report line (≈100 occurrences at v2.42.0, all in summons, treasure and
  carrying-capacity text).

The roller: sum of `count` rolls of a `faces`-sided die plus constants, times `mul`; `d20` mode
shows the natural roll; `chance`/`recharge` compare with `tgt`.

### 4.8 Plain text

Plain text of an `Inl` = concatenation of strings and the plain text of every span's `c`.
Of blocks: paragraphs joined by `\n`, section titles on their own line, list items prefixed by
nothing, table cells joined by `\t` and rows by `\n`. Used for `entry_fts.body` and
`entry.subtitle`.

---

## 5. Header JSON

Shown at the top of the detail page and in link preview sheets. Same shape for every kind:

```json
{
  "subtitle": Inl,
  "fields": [ {"k": "<field key>", "v": Inl} ],
  "abilities": { ... },     // monsters only
  "token": "bestiary/tokens/MM/Aboleth.webp",  // monsters only
  "rules": { ... }          // class, subclass, race, background, feat, optfeature, item (§11)
}
```

All five are optional (`{}` is valid). The pipeline renders field values in English with the
upstream wording of the entry's edition (`styleHint` `classic` for 2014 entries, `one` for 2024),
so the app only supplies localized **labels** for keys. Unknown keys: show the key itself as the
label (adding keys is additive). `fields` order is the display order.

### 5.1 Field keys

| Kind | `subtitle` (example) | `fields` keys in order | Upstream reference |
|---|---|---|---|
| `spell` | `Level 3 Evocation` / `3rd-level evocation (ritual)` | `time`, `range`, `components`, `duration`, `classes` | `Parser.spLevelSchoolMetaToFull`, `spTimeListToFull`, `spRangeToFull`, `spComponentsToFull`, `spDurationToFull` (`js/parser.js`); `classes` = links to the classes of §6 `classes`, then optional/expanded lists |
| `monster` | `Large Monstrosity, Unaligned` | `ac`, `initiative` (2024; 2014 only when upstream gives `initiative`), `hp`, `speed`, `saves` (2014; 2024 saves go in `abilities`, except `save.special`), `skills`, `tools`, `vulnerabilities`, `resistances`, `immunities` (2024: damage and condition immunities combined), `conditionImmunities` (2014), `gear` (2024), `senses`, `languages`, `cr` (2024 includes XP and PB), `pb` (2014 `Proficiency Bonus`) | `Renderer.monster.getTypeAlignmentPart` (11369), `getInitiativePart` (11402), `getRenderedHp` (11631), `Parser.acToFull`, `Parser.getSpeedString`, `getSavesPart` (11430), `getSkillsString` (11929), `Parser.getFullImmRes`, `Parser.getFullCondImm`, `getSensesPart` (11432), `getRenderedLanguages` (12070), `getChallengeRatingPart` (11458) |
| `item` | `Weapon (longsword), Uncommon (requires attunement by a wizard)` | `subtype` (`Martial weapon, melee weapon`), `tier` (`Major tier`), `damage`, `properties`, `mastery`, `ac`, `strength`, `stealth`, `weight`, `value`, `charges`, `speed` and `carryingCapacity` (mounts), `vehicle` (vehicle stats on one line), `dimensions` (trade bars) | `Renderer.item.getTypeRarityAndAttunementHtmlParts` (12723), `getRenderedDamageAndProperties` (12592), `getRenderedMastery`; property names link to their `itemproperty` |
| `class` | `Class` | `hitDie`, `primaryAbility`, `saves`, `armor`, `weapons`, `tools`, `skills` | class sidebar in `js/render-class.js` |
| `subclass` | `Wizard Subclass` (`subclassTitle` of the class) | — | |
| `classfeature` | `Wizard Feature, Level 2` | — | |
| `subclassfeature` | `Evoker Feature, Level 3` | — | |
| `race` | `Species` / `Race` | `creatureType`, `size`, `speed`, `abilityScores` (2014) | `Renderer.race.getRenderedSize` (9155), `Renderer.getAbilityData` |
| `background` | `Background` | — (the entries already list ability scores, feat, skills, tools, equipment) | |
| `feat` | `Origin Feat` / `General Feat (Prerequisite: Level 4+)` 2024 (category and prerequisite joined as `Renderer.feat.getJoinedCategoryPrerequisites`); `Feat` or the category name (`Dragonmark Feat`) 2014 | `prerequisite` (2014 only: the 2024 subtitle already carries it), `abilityIncrease`, `repeatable` (the `repeatableNote`, else `Yes`; absent with `repeatableHidden`) | `Renderer.utils.prerequisite.getHtml` (4214), `Parser.featCategoryToFull` |
| `optfeature` | `Eldritch Invocation` (all `featureType` names joined by `, `) | `prerequisite` | `Parser.optFeatureTypeToFull` |
| `condition` / `disease` / `status` | `Condition` / `Disease` (or upstream `type`) / `Status` | — | |
| `variantrule` | `Core Rule` / `Optional Rule` / `Variant Rule` … | — | `Parser.ruleTypeToFull` |
| `action` | `Action` | `time` | |
| `sense` | `Sense` | — | |
| `skill` | `Skill` | `ability` | |
| `table` | caption or `Table` | — | |
| `trap` / `hazard` | `Mechanical Trap`, `Environmental Hazard` … | `threat` (`rating`, e.g. `Nuisance (levels 1–4)`) | `Parser.TRAP_HAZARD_TYPE_TO_FULL`, `Parser.tierToFullLevel` |
| `language` | `Standard Language` / `Exotic Language` … | `speakers`, `script` | |
| `deity` | title (e.g. `God of death`) | `pantheon`, `alignment`, `domains`, `province`, `symbol` | |
| `itemproperty` | `Weapon Property` | — | name = first named entry (`Versatile`) |
| `itemmastery` | `Weapon Mastery Property` | — | |

A `subtitle` that only names the kind (`Class`, `Species` / `Race`, `Background`, `Feat`,
`Condition`, `Disease`, `Status`, `Action`, `Sense`, `Skill`, `Table`, `Trap`, `Hazard`,
`Language`) is a placeholder: the app shows its localised kind label instead, in list rows and in
the header card.

Notes on the rules and reference kinds:
- `variantrule`: the subtitle is `Parser.ruleTypeToFull` + ` Rule`; absent when the record has no
  `ruleType`.
- `action`: `time` joins the entries of `time` with `/` (`1 action/1 bonus action`, or free text
  such as `Varies`); the `time` facet holds each entry's `unit` or text, lowercased.
- `table`: the subtitle is the caption, else `Table`. A `tableGroup` entry's body is its tables one
  after the other (no title block: the page title is the group name).
- `trap` / `hazard`: the subtitle is the type name (`Parser.TRAP_HAZARD_TYPE_TO_FULL`; none for
  `GEN`; a record without type is a `HAZ` hazard, also in the `trapHazType` facet). `threat` joins
  the ratings as `Nuisance (Levels 1–4)` (2014: `Nuisance (1st–4th Level)`) with `or`. The body
  follows `Renderer.trap`: mechanical, magical, simple (`TRP`) and haunted traps open with a hang
  list (`Trigger:`, `Duration:`, `Haunt Bonus:`, `Detection:`); the others show their entries first,
  then run-in sections `Trigger`, `Effect`, `Initiative`, `Active Elements`, `Dynamic Elements`,
  `Constant Elements`, `Countermeasures`.
- `language`: `speakers` is `typicalSpeakers` joined with `, `. `origin` is the first body
  paragraph (`Origin:` in bold); `dialects` become a closing paragraph.
- `deity`: `symbolImg` and `piety` are not shown; `altNames`, `category`, `plane` and `worshipers`
  open the body as bold-labelled paragraphs (`Alternate Names:`, `Category:`, `Home Plane:`,
  `Typical Worshipers:`), since they have no header field.
- Records with `_copy` in these files (six *VGM* orc deities) are skipped until the generic
  resolver exists.

`entry.subtitle` is the plain text of `header.subtitle` (§4.8). For list rows the app shows
`subtitle` only, so list queries never parse JSON.

### 5.2 Monster `abilities`

```json
"abilities": {
  "str": {"score": 21, "mod": 5, "save": "+9"},
  "dex": {"score": 9,  "mod": -1},
  "con": {"score": 17, "mod": 3, "save": "+7"},
  "int": {"score": 7,  "mod": -2},
  "wis": {"score": 12, "mod": 1},
  "cha": {"score": 8,  "mod": -1}
}
```

`save` is the upstream `save.<abl>` string when present. When upstream gives
`{"special": "…"}` instead of a number (3 creatures), the object is `{"special": Inl}`. Absent
when the creature has no ability scores at all.

### 5.3 Monster `token`

The creature's token image (a square portrait with a transparent background), a path relative to
`meta.image_base_url` like the `img` block's `path` (§4.3). Port of `Renderer.generic.getTokenUrl`
(`js/render.js:16476`): an explicit `token` object gives
`bestiary/tokens/<token.source>/<token name>.webp`, an internal `tokenHref` gives its `path`, and
`hasToken` gives `bestiary/tokens/<source>/<name>.webp`; the name goes through
`Parser.nameToTokenName` (diacritics removed, `Æ`/`æ` → `AE`/`ae`, `"` removed: *Môrgæn\|AI* →
`bestiary/tokens/AI/Morgaen.webp`). `_versions` drop `hasToken` (§2.5), so versions have no token
unless they set one. Absent when the creature has none (an external `tokenHref` is dropped).
Added in schema 2 as an additive key (§8.2).

Like every image path it is not URL-encoded: the app percent-encodes each `/`-separated segment
(spaces, `+`, `'`…) when it builds the URL.

### 5.4 Example (Fireball|XPHB)

```json
{"subtitle":["Level 3 Evocation"],
 "fields":[
  {"k":"time","v":["Action"]},
  {"k":"range","v":["150 feet"]},
  {"k":"components","v":["V, S, M (a ball of bat guano and sulfur)"]},
  {"k":"duration","v":["Instantaneous"]},
  {"k":"classes","v":[{"t":"a","k":"class","id":"class:sorcerer|xphb","c":["Sorcerer"]},", ",
                      {"t":"a","k":"class","id":"class:wizard|xphb","c":["Wizard"]},", ",
                      {"t":"a","k":"class","id":"class:evoker|wow","c":["Evoker"]},", ",
                      {"t":"a","k":"class","id":"class:mage|wow","c":["Mage"]}]}]}
```

(The lookup lists *Evoker* and *Mage* from *WoW* for this spell; their value is
`{"definedInSources": ["WoW"]}` instead of `true` — both mean "on the list".)

---

## 6. Facets

`entry.facets` is a **flat** JSON object per kind (values: string, number, boolean, or array of
strings). It is the input for filters, sorting and list badges. Keys absent when unknown. String
values are lowercase unless noted. Codes listed as "upstream code" keep upstream spelling.

### 6.1 Flattening into `entry_facet`

For each key: string → one row (`value` = the string, `num` NULL); number → one row (`value` =
shortest decimal text, e.g. `"0.125"`, `num` = the number); boolean `true` → one row (`value`
`"true"`, `num` 1), boolean `false` → **no row** (filter "not X" with `NOT EXISTS (… value =
'true')`; schema 1 stored 94 000 `false` rows); array → one row per distinct element. The JSON
`entry.facets` keeps false booleans. Every query below is a seek on the primary key
`(key, entry_pk, value)`: per entry (`key` + `entry_pk`), or per key for chip options (`key`).
Filter queries:

```sql
-- spells of level 1–3 that are on the wizard list and are rituals
... AND EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = 'level' AND f.num BETWEEN 1 AND 3)
    AND EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = 'classes' AND f.value = 'wizard')
    AND EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = 'ritual' AND f.value = 'true')
-- options for a chip group
SELECT f.value, count(*) FROM entry_facet f JOIN entry e ON e.pk = f.entry_pk
WHERE e.kind = 'monster' AND f.key = 'type' GROUP BY f.value ORDER BY f.value;
```

Sort by a numeric facet: `ORDER BY (SELECT num FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = 'crValue')`.

### 6.2 Keys per kind

**spell**
| key | type | source / values |
|---|---|---|
| `level` | number | 0–9 |
| `school` | string | `abjuration`, `conjuration`, `divination`, `enchantment`, `evocation`, `illusion`, `necromancy`, `transmutation` (from codes A C D E V I N T; `P` → `psionic`) |
| `ritual` | boolean | `meta.ritual` |
| `concentration` | boolean | any `duration[].concentration` |
| `castingTime` | string[] | `time[].unit`: `action`, `bonus`, `reaction`, `minute`, `hour` (+ `round`, `special` if they appear) |
| `rangeType` | string | `self`, `touch`, `sight`, `unlimited`, `special`, `feet`, `miles` (from `range.distance.type`, or `special` when `range.type` is `special`); area shapes (`cone`, `emanation`, …) go to `area` |
| `rangeFeet` | number | distance in feet (miles × 5280); absent for non-distance ranges |
| `area` | string[] | `range.type` when it is a shape: `cone`, `cube`, `cylinder`, `emanation`, `hemisphere`, `line`, `radius`, `sphere` |
| `components` | string[] | `v`, `s`, `m`, `r` (royalty) |
| `materialCost` | boolean | `components.m.cost` present |
| `materialConsumed` | boolean | `components.m.consume` |
| `duration` | string[] | `duration[].type`: `instant`, `timed`, `permanent`, `special` |
| `classes` | string[] | lowercase class names from the spell-source lookup `class` (all class sources): e.g. `wizard`, `sorcerer` |
| `classesOptional` | string[] | names from the lookup `classVariant` (expanded/optional lists) |
| `subclasses` | string[] | subclass ids from the lookup `subclass` that resolve |
| `damage` | string[] | `damageInflict` |
| `saves` | string[] | `savingThrow` (`strength` … `charisma`) |
| `conditions` | string[] | `conditionInflict` |
| `attack` | string[] | `spellAttack` M → `melee`, R → `ranged` |

The spell-source lookup is keyed `lookup[source.lower()][name.lower()]`; inside, `class` is
`{classSource: {className: true | {...}}}`, `classVariant` likewise, `subclass` is
`{classSource: {className: {subclassSource: {shortName: {"name": ...}}}}}`.

**monster**
| key | type | source / values |
|---|---|---|
| `cr` | string | `0`, `1/8`, `1/4`, `1/2`, `1` … `30` (from `cr` or `cr.cr`) |
| `crValue` | number | numeric CR (`1/8` → 0.125); absent when no CR (summons) |
| `size` | string[] | `tiny`, `small`, `medium`, `large`, `huge`, `gargantuan` (codes T S M L H G; `V` → `varies`) |
| `type` | string[] | creature type(s); `{"choose": [...]}` expands to all options |
| `typeTags` | string[] | `type.tags` (strings or `{tag}` objects), e.g. `demon` |
| `alignment` | string[] | `lawful`, `neutral`, `chaotic`, `good`, `evil`, `unaligned`, `any` (codes L N NX NY C G E U A; objects contribute their `alignment` codes; `special` → nothing) |
| `environment` | string[] | `environment` |
| `speeds` | string[] | keys of `speed` with a value: `walk`, `fly`, `swim`, `climb`, `burrow` (also the options of `speed.choose`), plus `hover` if `canHover` |
| `senses` | string[] | `senseTags`: B → `blindsight`, D → `darkvision`, SD → `superior darkvision`, T → `tremorsense`, U → `truesight` |
| `resist`, `immune`, `vulnerable` | string[] | damage types, flattened from nested `{resist: [...], note}` objects |
| `conditionImmune` | string[] | flattened likewise |
| `damage` | string[] | `damageTags` codes → types (A acid, B bludgeoning, C cold, F fire, I poison, L lightning, N necrotic, O force, P piercing, R radiant, S slashing, T thunder, Y psychic) |
| `conditions` | string[] | `conditionInflict` ∪ `conditionInflictLegendary` ∪ `conditionInflictSpell` |
| `legendary` | boolean | has `legendary` |
| `mythic` | boolean | has `mythic` |
| `lair` | boolean | `legendaryGroup` has lair actions |
| `spellcaster` | boolean | has `spellcasting` |
| `npc` | boolean | `isNpc` |
| `named` | boolean | `isNamedCreature` |
| `languages` | string[] | `languageTags` (upstream codes, e.g. `C`, `DR`) — keep case |

**item**
| key | type | source / values |
|---|---|---|
| `rarity` | string | `none`, `common`, `uncommon`, `rare`, `very rare`, `legendary`, `artifact`, `varies`, `unknown`, `unknown (magic)` |
| `rarityRank` | number | 0 none, 1 common, 2 uncommon, 3 rare, 4 very rare, 5 legendary, 6 artifact; absent otherwise |
| `type` | string | item type abbreviation without its source (`M|XPHB` → `M`); upstream code, keep case: `M`, `R`, `A`, `AF`, `LA`, `MA`, `HA`, `S`, `SCF`, `G`, `AT`, `T`, `GS`, `INS`, `P`, `RD`, `RG`, `WD`, `SC`, `$A`, `$C`, `$G`, `GV`, `TG`, `MNT`, `VEH`, `SHP`, `AIR`, `SPC`, `FD`, `EXP`, `TAH`, `OTH`, `TB` |
| `origin` | string | `base` (baseitem), `item`, `group` (itemGroup), `generic` (magicvariant), `variant` (generated) |
| `magic` | boolean | rarity not `none`/`unknown` (upstream `Renderer.item.isMundane`), or `wondrous`, `charges`, generic/specific variant |
| `wondrous`, `weapon`, `armor`, `shield`, `tattoo`, `sentient`, `curse`, `poison`, `firearm` | boolean | upstream flags/type (`armor` = LA/MA/HA, `shield` = S, `weapon` = M/R or `weapon`) |
| `attunement` | boolean | `reqAttune` truthy |
| `attunementBy` | string[] | `reqAttuneTags[].class` etc., lowercase |
| `weaponCategory` | string | `simple` / `martial` |
| `damage` | string[] | `dmgType` code → type |
| `properties` | string[] | property abbreviations without source (`V|XPHB` → `V`; object `{uid}` → its abbreviation), upstream case |
| `mastery` | string[] | mastery names lowercase (`sap`) |
| `tier` | string | `major` / `minor` |
| `valueCp` | number | `value` (copper pieces) |
| `weightLb` | number | `weight` |
| `charges` | boolean | `charges` present |
| `focus` | string[] | `focus` classes / `scfType` |

**class** — `hitDie` number; `primaryAbility` string[] (`str`…`cha`); `casterProgression`
string (`full`, `1/2`, `1/3`, `pact`, `artificer`); `spellcastingAbility` string.
**subclass** — `class` string (class id); `casterProgression` string.
**classfeature** — `class` (class id), `level` number.
**subclassfeature** — `subclass` (subclass id), `level` number.
**race** — `size` string[]; `speed` number (walk); `darkvision` number; `creatureType`
string[]; `lineage` boolean; `abilityBonus` string[] (abilities with a fixed bonus).
**background** — `skills` string[]; `feats` string[] (feat ids); `abilities` string[] (2024
ability choices).
**feat** — `category` string (upstream code: `G`, `O`, `EB`, `FS`, `FS:P`, `FS:R`, `D`, `DG`);
`prereqLevel` number; `hasPrerequisite` boolean; `abilityIncrease` string[] (`str`…`cha`,
`choose` options expanded); `repeatable` boolean.
**optfeature** — `featureType` string[] (upstream codes: `EI`, `MV:B`, `MM`, `ED`, `AI`, `AS`,
`FS:F`, `FS:R`, `FS:P`, `FS:B`, `RN`, `RP`, `PB`, …); `prereqLevel` number.
**variantrule** — `ruleType` string (upstream code `C`, `O`, `V`, `VO`, …).
**action** — `time` string[] (`action`, `bonus`, `reaction`, …).
**skill** — `ability` string (`dex` …).
**trap**, **hazard** — `trapHazType` string (upstream code `MECH`, `MAG`, `SMPL`, `CMPX`, `TRP`,
`HAUNT`, `ENV`, `WLD`, `WTH`, `EST`, `GEN`).
**language** — `type` string (`standard`, `exotic`, `rare`, `secret`); `script` string.
**deity** — `pantheon` string (as upstream, keep case); `domains` string[] (lowercase);
`alignment` string[] (as monster); `category` string (keep case).
**condition**, **disease**, **status**, **sense**, **table**, **itemproperty**, **itemmastery** —
`{}`.

Adding keys is additive. Changing a key's meaning or type is a schema bump.

---

## 7. Pipeline reports

`fivee build` writes `build-report.json` next to the DB (not shipped in the release):

```json
{
  "upstream_tag": "v2.42.0",
  "counts": {"spell": 1038, "...": 0},
  "issues": [
    {"type": "unknown_tag", "kind": "spell", "id": "spell:...", "detail": "@newtag arg"},
    ...
  ]
}
```

Issue types: `unknown_tag`, `unknown_entry_type`, `unresolved_link`, `unresolved_reprint`,
`dice_unparsed`, `dropped_content` (external image, wrappedHtml…), `missing_source_date`,
`fluff_not_found`, `unresolved_copy` (a `_copy` that resolved only partly: a `_mod` that
cannot be applied and was skipped, an unknown mode, an unknown `<$…$>` variable left verbatim,
an unsupported `_copy` key such as the legacy `_trait`), `rules_unparsed` (upstream mechanics the
rules data leaves out, §11.10), `unresolved_rule_ref` (a rules reference that matches no entry; the
detail is the id written in its place, §11.1). Build errors (no DB written): id
collision, reprint cycle, leftover `{=…}`/`{#…}`/`<$…$>`/`{{…}}` template, `_copy` that cannot
be resolved at all (target missing, self-reference, cycle, unknown `_templates` entry), JSON
that fails the schema checks.

`_copy` resolution lives in `pipeline/src/fivee_pipeline/copy_resolver.py` (API in its module
docstring): categories call `resolve_copies(records, prop, templates=…)` once per upstream
array with the records of every file, then `raise_on_fatal()`, and add
`findings_for(record)` to each entry's findings.
Phase gate (PROJECT.md §6): zero `unknown_tag` and `unknown_entry_type` for the kinds in the DB.

---

## 8. manifest.json and compatibility

### 8.1 Format

Published next to the compressed DB in each data release:

```json
{
  "schema_version": 2,
  "build_id": 20261210190000,
  "data_version": "v2.42.0+20261210190000",
  "upstream_tag": "v2.42.0",
  "built_at": "2026-12-10T19:00:00Z",
  "db": {"size": 41234567, "sha256": "<hex of the uncompressed 5e.sqlite>"},
  "file": {
    "name": "5e.sqlite.zst",
    "url": "https://github.com/<owner>/<repo>/releases/download/<release tag>/5e.sqlite.zst",
    "compression": "zstd",
    "size": 9876543,
    "sha256": "<hex of the compressed file>"
  },
  "counts": {"spell": 1038, "monster": 4980}
}
```

`schema_version`, `build_id` and `data_version` equal the DB's `meta` values. Unknown keys are
ignored by the app.

`fivee build` writes the plain DB, `5e.sqlite.zst` (zstd level 19, Python `compression.zstd`),
`manifest.json` and `build-report.json` to `pipeline/build/`, and the app assets (a copy of
`5e.sqlite.zst` and `5e.sqlite.build_id`, §3.1) to `android/core/data/src/main/assets/databases/`. `file.url` is the download URL of the asset of the release tag of this build
(§8.3); `file.size` and `file.sha256` describe the compressed file, `db.*` the decompressed one.

### 8.2 Compatibility rule

- The app has one compiled `SCHEMA_VERSION` (= Room database version). It **accepts a DB only if
  `schema_version == SCHEMA_VERSION`**, checked first in the manifest and again in
  `PRAGMA user_version`/`meta` after download, before swapping. A newer schema means "update the
  app"; an older one is ignored.
- It installs a downloaded DB only if `build_id` is greater than the current DB's `build_id`, the
  size and both SHA-256 values match, and the file opens and passes Room validation; otherwise
  it keeps the current DB.
- Room copies the asset only when no database file exists yet (or on a destructive fallback
  migration to the asset's version). An app update that bundles a newer DB with the same
  `schema_version` is therefore **not** picked up by `createFromAsset` alone: at startup the app
  compares the bundled DB's `build_id` (shipped next to it as
  `assets/databases/5e.sqlite.build_id`, a one-line text file written by the pipeline, so the
  check needs no decompression) with the installed DB's `meta.build_id` and swaps in the bundled
  file when it is newer, using the same atomic swap as downloads.
- **Additive changes do not bump `schema_version`**: new `meta` keys, new optional JSON keys,
  new facet keys, new header field keys, new `kind` values (unknown kinds: the app hides them
  from browse lists and opens them with the generic renderer), new values of open string sets.
- **Everything else bumps it**: any DDL change (Room validates exactly), new block or inline
  `t` values, removed or renamed JSON keys, changed meaning or type of a key, changed id format.

### 8.3 Releases and discovery

Every data build is one GitHub Release of `EdoCap2710/5e.app`, created by
`.github/workflows/data.yml` (daily, or on demand with `force`):

- Tag: **`data-s<schema_version>-<upstream_tag>-<build_id>`**, e.g.
  `data-s2-v2.42.0-20261211120000` (`fivee release-tag`). Assets: `5e.sqlite.zst` and
  `manifest.json` (§8.1). The release is never marked "latest" (`--latest=false`): that belongs to
  the app's own releases.
- Skip rule: the workflow builds only when no release whose tag starts with
  `data-s<SCHEMA_VERSION>-<upstream_tag>-` exists (`fivee release-prefix --upstream-tag <tag>`),
  unless `force` is set. A schema bump therefore triggers a rebuild of the current upstream
  version.
- Discovery (app): an unauthenticated `GET
  https://api.github.com/repos/EdoCap2710/5e.app/releases?per_page=30`; the newest release that is
  neither a draft nor a prerelease and whose `tag_name` starts with `data-s<SCHEMA_VERSION>-`
  (`fivee release-prefix`) is the candidate. The app downloads its `manifest.json` asset, applies
  §8.2, then downloads `file.url`. Releases of other schemas and the app's own releases are
  ignored.

### 8.4 Publish gates

`fivee verify` runs these on the build; any failure stops the workflow before a release is
created, so the app keeps the data it has:

1. **Database integrity**: `PRAGMA integrity_check(<table>)` for every ordinary table (the
   whole-file check and the FTS4 `'integrity-check'` command always fail on `entry_fts`, §3.1),
   and for `entry_fts` itself: the whole index is read through `fts4aux`, and every entry must
   be found by a prefix query on the first letter or digit of its name.
2. **Build report**: no `unknown_tag`, `unknown_entry_type` or `unresolved_link` issue (§7).
3. **Release files**: the compressed file matches `file.size` and `file.sha256`, decompresses to
   `db.size` / `db.sha256` and to the DB the checks ran on, `file.url` ends with
   `/<release tag>/5e.sqlite.zst`, and `schema_version`, `build_id`, `data_version`,
   `upstream_tag`, `PRAGMA user_version` and the per-kind counts agree with the DB.
4. **Entry counts** (`--previous-manifest`): against the `counts` of the newest published release
   of the same schema, a kind that disappears or loses more than 10% fails. Without a release of
   this schema the guard is skipped.

---

## 9. Upstream quirks

Concrete cases at v2.42.0 the pipeline must handle (fixtures in §10 cover the starred ones).

- **Editions are implicit.** Only races, backgrounds, base items, generic variants, classes and
  subclasses carry `edition` (`classic`/`one`); everything else is classified by source date.
  14 sources used in v1 data are missing from `books.json`/`adventures.json` (list in §2.4), and
  `books.json` dates differ from `parser.js` for 11 books (FTD 2021-10-26 vs 2021-11-26, …) —
  irrelevant for the edition cutoff.
- **Reprint markers are irregular** ★. `reprintedAs` is mostly `"Name|SOURCE"` but 49 targets are
  `{"uid","tag"}` objects, mostly for cross-kind targets (optional feature *Archery\|PHB* → feat
  *Archery\|XPHB*; subrace *Mark of Warding* → feat *Mark of Warding\|EFA*; actions
  *Grapple\|PHB* and *Shove\|PHB* → variant rule *Unarmed Strike\|XPHB*; variant rule
  *Falling\|XGE* → hazard *Falling\|XPHB*). Subclass uids have 4 parts. Targets can be generated
  entries (*Armor of Vulnerability (Bludgeoning)\|XDMG*, generic-variant names) or gendata
  variant rules (*Diagonals\|DMG* → *Diagonal Movement\|XDMG*). Chains exist (*Derro\|OotA* →
  *MTF* → *MPMM*) and multi-target lists (*Aasimar\|VGM*, *Gith\|MTF*, *Spell Scroll\|DMG* →
  *XPHB* and *XDMG*).
- **`isReprinted` has two meanings** ★: on 17 *WttHC* monsters it marks a verbatim `_copy` of an
  *XMM* creature (`Ankheg|WttHC` = `_copy` of `Ankheg|XMM`, nothing else); on the subclass
  *Knowledge Domain (PSA)* it means "this was reprinted elsewhere".
- **Generic variants inherit a misleading `reprintedAs`** ★: `+1 Weapon|DMG` has
  `inherits.reprintedAs: ["+1 Weapon|XDMG"]`, which every generated `+1 <weapon>|DMG` copies.
  Magic variants have no top-level `source` (only `inherits.source`), and 5 *AU* variants are
  `_copy`s without `inherits` of their own.
- **`_copy`/`_mod` modes** ★ used in v1 data: `replaceTxt` (810, mostly on target `"*"` = every
  string, with `replace`/`with`/`flags`/`props`), `replaceArr`, `appendArr`, `removeArr`,
  `renameArr`, `prependArr`, `insertArr` (with `index`, `-1` = end), `appendIfNotExistsArr`,
  `setProp` (dotted `prop` path), `remove` (bare string, not an object), and on target `"_"`:
  `addSpells`, `replaceSpells`, `removeSpells`, `addSkills`. `_preserve` lists props not to copy
  back (`page`, `reprintedAs`, `srd`, `otherSources`…). A `null` prop in the copying record
  deletes the inherited one (`"action": null`, 15 monsters). Monster templates add `addSenses`
  (44), `scalarAddHit`/`scalarAddDc` (6 each), `scalarAddProp` (2), `scalarMultProp`,
  `scalarMultXp`, `maxSize` and `prefixSuffixStringProp` (1 each, all in *Reduced Threat*);
  `replaceSpells` (14) and `removeSpells` (1) appear on monsters. The resolver also implements
  the upstream modes no v2.42.0 record uses (`appendStr`, `replaceName`, `replaceOrAppendArr`,
  `calculateProp`, `addSaves`, `addAllSaves`, `addAllSkills`). `subclassFluff` copies are keyed
  like subclasses (class name and source included): two WoW records copy a same-named record of
  another class.
- **Monster templates** ★: `_copy._templates` (187 monsters) apply `monsterTemplate` records
  from `bestiary/template.json` through their `apply._root` (props set on the creature) and
  `apply._mod` (e.g. *Vistana Spy\|CoS* = *Spy\|MM* + template *Vistana\|CoS*, which appends a
  *Curse* action). Template text contains computed variables — `<$spell_dc__cha$>`,
  `<$to_hit__str$>`, `<$damage_mod__str$>`, `<$short_name$>`, `<$title_short_name$>` — that must
  be resolved against the resulting creature (port `DataUtil.generic.variableResolver`,
  `js/utils.js:6386`). A leftover `<$…$>` is a build error. Three templates `_copy` other
  templates.
- **Stat block fields are polymorphic**: `ac` items are numbers or `{ac, from, condition,
  braces}`; `hp` may be `{special}`; ability scores may be `{special}`; `type` may be a string,
  `{type, tags, swarmSize}` or `{type: {choose: [...]}}`; `cr` a string or `{cr, lair, coven,
  xp, xpLair, xpMythic}`; `alignment` mixes codes and objects (`{"special": "lawful grumpy"}`);
  `speed` has `alternate` and `choose`; summons have no `cr` and use `pbNote`/`summonedBySpell`.
- **`disease` as a condition immunity**: four monsters (*Dragonbait\|ToA*, *Hlam\|WDH*, *The Lord
  of Blades\|ERLW*, *Warforged Soldier\|ERLW*) list `disease` in `conditionImmune`; upstream
  `Parser.getFullCondImm` turns it into `{@condition disease}`, a link to a condition that does
  not exist (diseases are separate records, and there is no generic "disease" entry). The
  pipeline writes it as plain text, without a link or an `unresolved_link` report.
- **Spellcasting placement**: 2024 monsters put spellcasting under actions via
  `displayAs: "action"`; 2014 ones under traits.
- **Links omit sources** ★: `{@spell fireball}` means *Fireball\|PHB* even when written in
  2024-era text; `{@creature Cult Fanatic||Cult Fanatics}` has an empty source with a display
  text; sources appear in any case (`{@table …|dmg|…}`); table names contain `;`
  (`Artifact Properties; Major Beneficial Properties`).
- **`{@quickref}` points at book sections** ★ (`{@quickref Cover||3||half cover}` in
  *Earthquake\|PHB*), not at a v1 kind: plain text.
- **`{@filter}` in class features** ★ (`{@filter Martial weapons|items|type=martial weapon}`):
  plain text (a future version could map it to an in-app filtered list).
- **Dice argument syntax** varies: `D8`, `d12;d20`, `2d6 × 1,000`, `(1d6 + 1) × 10`,
  `1d8 + 3 + summonSpellLevel`, `1d6 + PB`, `#$prompt_number:title=Enter Strength Score$# × 15`,
  `ceil(...)`, `+8` (with sign) for `{@hit}`, and `{@recharge}` with no argument (= 6, 174
  times) or flags (`5|m`).
- **Tables** ★: rows mix strings, numbers (257 cells), `{"type":"cell","roll":{exact|min,max,pad}}`
  (*Prismatic Spray\|XPHB*), `{"type":"row","row":[…]}` wrappers and full `entries` objects in
  cells; `colStyles` use Bootstrap tokens (`col-2 text-center`).
- **Item data** ★: item `type` carries the source of the type definition (`M|XPHB`, `$G|XDMG`);
  properties are `"V|XPHB"` strings or `{"uid": "2H|XPHB", "note": "unless mounted"}`; property
  records are keyed by `abbreviation` and get their name from `entries[0].name`; property
  templates use `{{prop_name}}`/`{{range_with_unit}}` (`{{item.range}}` and a literal unit before
  v2.42.1); magic variant entries use `{=bonusWeapon}`;
  items use `{#itemEntry Name|SRC}` with `{{item.detail1}}` placeholders.
- **`srd` / `srd52` may be strings** (the SRD's name for the item, e.g. *Handy Haversack*).
- **Subraces**: some subraces have no `name` (they modify the base race); merged names nest
  brackets (`Elf (Drow; Descent)` style via `getSubraceName`); `_versions` with `_abstract` and
  `{{color}}` placeholders (Dragonborn).
- **Classes from other games**: *World of Warcraft (WoW, 2026-11-17)* adds 13 classes like
  *Death Knight* as `_copy` of *Paladin\|XPHB* with `replaceTxt` on `classTableGroups`, plus
  `reskinOf`, `includeSubclassesFrom`, and a `classFeatures` list that references the copied
  class's features (`Spellcasting|Paladin|XPHB|1`). Treat like any book. Class files also contain
  a UA class (*Mystic*, `UATheMysticClass`) and sidekick classes (`isSidekick`).
- **Deity ids need the pantheon** (`{@deity Lliira|Faerûnian|scag}`, default pantheon
  `forgotten realms`); deities have `reprintAlias` instead of `reprintedAs` (ignored in v1).
- **Gendata records**: `gendata-variantrules.json` records carry `"type": "section"` at the top
  level; `gendata-tables.json` tables carry `chapter` and sometimes `parentEntity`.
- **Upstream string escapes**: names contain non-ASCII (`Syluné's Viper`, `Faerûnian`), curly and
  straight apostrophes, and ` `/`–`/`—`; keep them verbatim in names and text.

---

## 10. Test fixtures

Real upstream records (v2.42.0, unmodified, trimmed to the listed objects) live in
`pipeline/tests/fixtures/upstream/`, each with the same top-level shape as the upstream file:

| File | Contents | Exercises |
|---|---|---|
| `spells.json` | *Fireball\|PHB*, *Earthquake\|PHB*, *Chaos Bolt\|XGE*, *Fireball\|XPHB*, *Prismatic Spray\|XPHB* | reprint pair, `scaledamage`, `entriesHigherLevel`, `{@quickref}`, table with `cell` rolls (Chaos Bolt), d8 table with `{@dice}`/`{@b}` (Prismatic Spray) |
| `conditionsdiseases.json` | *Blinded* PHB/XPHB, *Cackle Fever\|DMG*, status *Concentration* PHB/XPHB | conditions, lists, `reprintedAs`, statuses |
| `bestiary.json` | *Quipper\|MM*, *Spy\|MM*, *Fish\|GoS*, *Vistana Spy\|CoS*, *Ankheg\|XMM*, *Ankheg\|WttHC*, template *Vistana\|CoS* | `_copy` + `_mod` on `"*"` (case-insensitive `replaceTxt`) and `trait` (`removeArr`), `"action": null` deletion, `_templates` with `<$spell_dc__cha$>` variables, `isReprinted` duplicate |
| `items-base.json` | base items *Longsword* PHB/XPHB and *Plate Armor\|XPHB*, item properties *V* PHB/XPHB, item types *M*, *HA*, *GV*, *WD*, item entry *Armor of Resistance\|XDMG*, mastery *Sap\|XPHB* | property/type/mastery lookup, `{{getFullImmRes item.resist}}` templates |
| `items-base-ranges.json` (v2.42.1) | base items *Dagger* and *Longbow* PHB/XPHB, item properties *A*, *T*, *F*, *L*, *H*, *2H* PHB/XPHB | `{{range_with_unit}}` in property templates |
| `magicvariants.json` | generic variants *+1 Weapon* DMG/XDMG, *Armor of Acid Resistance\|XDMG* | edition-matched variant generation, `{=bonusWeapon}`, `{#itemEntry}`, inherited `reprintedAs` |
| `items.json` | items *Wand of Magic Missiles\|DMG* and *Charred Wand of Magic Missiles\|WDH*, item group *Wraps of Unarmed Power\|XDMG* | charges, item `_copy`, item group list |
| `fluff-items.json` | item fluff *+1 Weapon\|DMG*, *Longsword\|XPHB* | specific variants falling back to their generic's fluff |
| `class-cleric-features.json` | class features *Divine Order*, *Protector*, *Thaumaturge* (Cleric, XPHB, level 1) | `options` + `refClassFeature`, `{@filter}` |
| `class-wizard.json` | class *Wizard\|XPHB* with its 16 class features, subclass *Evoker\|XPHB* with its 6 features, `_copy` subclass *School of Abjuration\|PHB* | progression table with a titled group, `gainSubclassFeature`, `refSubclassFeature`, skipped `_copy` |
| `fluff-class-wizard.json` | class fluff *Wizard\|XPHB*, subclass fluff *Evoker\|XPHB* | class and subclass fluff lookup |
| `class-sorcerer-features.json` | class feature *Metamagic Options* (Sorcerer, XPHB, level 2) | `refOptionalfeature` |
| `optionalfeatures.json` | *Agonizing Blast* PHB/XPHB, *Archery\|PHB*, *Careful Spell\|XPHB*, *Call of the Void\|WoW* | prerequisites (2014 spell, 2024 level+class), reprint pair, cross-kind `reprintedAs` (→ feat), named entries run in at depth 2 |
| `fluff-optionalfeatures.json` | the only optional feature fluff record | fluff images |
| `copy-bestiary.json` | monsters *Wight\|MM* → *Reduced-Threat Wight\|TftYP*, *Guard\|MM* → *Shield Dwarf Guard\|SKT*, *Spy\|MM* → *Two Dry Cloaks\|OoW*, *Ultroloth\|MM* → *Jijibisha Manivarshi\|JttRC*, *Archmage\|MM* → *Animated Statue\|WDMM*, *Efreeti\|MM* → *Navid\|JttRC*, *Tribal Warrior\|MM* → *Reghed Warrior\|IDRotF*, *Cat\|MM* → *Cat Skeleton\|CoS*, *Revenant\|MM* → *Knight of the Order\|CoS*, *Nalfeshnee\|MM* → *Archfiend of Ifnir\|PSA*, *Stone Giant\|MM* → *Hill Giant Subchief\|TftYP* and → *Boulderfoot Giant\|PSZ* → *Shatterskull Giant\|PSZ*, *Witchlight Hand* Medium → Small (WBtW), *Celestial Spirit\|TCE*; templates *Reduced Threat\|TftYP*, *Mountain Dwarf\|PHB*, *Shield Dwarf\|PHB* (a `_copy` of Mountain Dwarf), *Tabaxi\|VGM*, *Skeleton\|DMG* | `_copy` chains, `_preserve`, `null` deletion, `remove`, `replaceArr`/`insertArr`, templates with `_root` and every `<$…$>` variable family, scalar modes (`scalarAddHit`/`Dc`/`Prop`, `scalarMultProp`/`Xp`, `maxSize`, `prefixSuffixStringProp`), `addSenses`/`addSkills`, `addSpells`/`replaceSpells`/`removeSpells`, `setProp` after template mods, `_versions` with `renameArr` |
| `bestiary-monsters.json`, `legendarygroups.json`, `fluff-bestiary.json`, `bestiary-template.json` | monsters *Adult Red Dragon* MM/XMM, *Balor\|MM*, *Green Hag\|MM*, *Adult Oblex\|MTF*, *Archmage\|XMM*, *Swarm of Insects\|XMM*, *Draconic Spirit\|XPHB*; legendary groups *Red Dragon* MM/XMM; fluff *Adult Red Dragon\|XMM* (a `_copy` of *Red Dragons\|XMM*); template *Vistana\|CoS* | stat block header in both styles, coven CR, `skill.other`, `speed.choose`, swarm type, spellcasting woven into actions/bonus/reactions, legendary intros, lair actions and regional effects, dragon casting variants, variant `_version`, `_abstract` versions, fluff `_copy` |
| `copy-races.json`, `copy-backgrounds.json`, `copy-items.json`, `copy-magicvariants.json` | races *Human* XPHB → WoW, *Hobgoblin* VGM → ERLW; subraces *Variant\|PHB* (Human) → *Amonkhet\|PSA*; backgrounds *Sailor\|PHB* → *Variant Sailor (Pirate)\|PHB*, *Revelry Pirate (Sailor)\|EGW*; items *Staff of Light and Shadow\|WoW* → *(Benediction)*; magic variants *Armor of Psychic Resistance\|XDMG* → *Regal Breastplate of the Tyrant (\*)\|AU* | `_copy` outside the bestiary: `replaceArr`/`appendArr`/`removeArr`, `_preserve`, subrace identity with `raceName`, `inherits.source` identity and dotted `setProp`/`remove` paths |
| `races.json`, `fluff-races.json` | races *Elf*, *Human* (PHB, XPHB, WoW), *Hobgoblin* VGM/ERLW, *Aasimar* XPHB, *Dragonborn* XPHB, *Dhampir* VRGR with subraces *Elf (High)*, *Elf (Wood)*, the nameless *Human* subrace, *Variant*, *Amonkhet* | subrace merging, `(Base)` race entry, `getSubraceName`, race `_copy`, `_versions` with `_abstract`/`_implementations`, legacy `lineage` defaults, height and weight table |
| `backgrounds.json`, `feats.json` (+ fluff) | backgrounds *Acolyte* PHB/XPHB, *Sailor* copies, *Gate Warden*; feats *Alert*, *Actor*, *Magic Initiate* (`_versions`), *Initiate of High Sorcery*, *Strike of the Giants*, … | background `feats`/`skills`/`ability` facets, feat subtitle and prerequisite wording (shared prerequisites, categories), ability increase text |
| `class-deathknight.json`, `fluff-class-deathknight.json` | *Death Knight\|WoW* (`_copy` of *Paladin\|XPHB*) with *Paladin* PHB/XPHB | class `_copy`; 2014 `preparedSpells` template text is not rendered upstream |
| `variantrules.json`, `gendata-variantrules.json` | *Alien Technology\|DMG* (table), *Adamantine Weapons\|XGE* (`type: section`), *Diagonals\|DMG*, *Bright Light\|XPHB*; generated *Alien Technology\|XDMG*, *Diagonal Movement\|XDMG* | both files, `ruleType` subtitles, reprints to generated rules |
| `actions.json`, `skills.json`, `senses.json` | *Attack\|PHB*, *Cast a Spell\|PHB* (`Varies`), *Overrun\|DMG* (two times), *Mark\|DMG* (no time); *Acrobatics* PHB/XPHB; *Blindsight\|PHB* | time field/facet, ability field |
| `languages.json`, `fluff-languages.json` | *Common\|PHB*, *Gith\|MM* (dialects), *Abyssal\|XPHB* (origin), *Alzhedo\|SCAG* (fluff images), a `languageScript` | type/script, body extras, fluff |
| `deities.json` | *Myrkul* in two pantheons, *Amaunator\|FRHoF* (extra attributes), *Bahgtru\|VGM* (`_copy`, skipped) | pantheon in the id |
| `tables.json`, `gendata-tables.json` | *Damage Types\|PHB*; a generated table with `reprintedAs`, a `tableGroup` | table, group and reprints |
| `class-rules.json` | classes *Fighter* PHB/XPHB, *Wizard\|PHB*, *Warlock* PHB/XPHB, *Monk\|XPHB*; subclass *Eldritch Knight\|PHB* (Fighter PHB); class feature *Martial Versatility\|TCE* | rules data of classes and subclasses (§11.4): proficiency lists, equipment groups, progressions, spell slots, pact slots, optional class features |
| `class-choices.json` | classes *Artificer\|EFA*, *Druid* PHB/XPHB, *Wizard\|XPHB*; subclasses *Circle of the Moon\|PHB*, *Illusionist\|XPHB*; class features *Replicate Magic Item\|EFA*, *Wild Shape* PHB/XPHB; the level 2 features of *Circle of the Moon\|PHB* | magic item plan tables, "Beast Shapes" tables (one in a nested feature), free spellbook spells (§11.4) |
| `rules-races.json`, `rules-backgrounds.json`, `rules-feats.json` | races *Dwarf\|PHB*, *Half-Elf\|PHB*, *Elf*, *Human*, *Tiefling* (XPHB); backgrounds *Sage\|XPHB*, *Acolyte\|PHB*, *Custom Background\|PHB*, *Azorius Functionary\|GGR*, *City Watch\|SCAG*, *Haunted One\|VRGR*, *Lorehold Student\|SCC*, *Vizier\|PSA*, *Volstrucker Agent\|EGW*; feats *Tough*, *Ability Score Improvement*, *Resilient*, *Magic Initiate* (XPHB), *Eldritch Adept\|TCE*, *Spell Sniper\|PHB* | rules data (§11.5 to §11.8): grants, weighted ability choices, lineages as spell alternatives, prerequisites, an unsupported spell filter |
| `rules-items-base.json`, `rules-items.json` | base items *Chain Mail* PHB/XPHB, *Breastplate\|PHB*, *Shield\|XPHB*, *Longsword\|XPHB*, *Longbow\|XPHB* with their types, properties and masteries; item *Belt of Hill Giant Strength\|DMG* | item rules data (§11.9) |
| `trapshazards.json`, `fluff-trapshazards.json` | traps *Bear Trap*, *Sphere of Annihilation*, *Faceless Malice* (haunt bonus, fluff), *Collapsing Roof*, *Sphere of Crushing Doom* (initiative); hazards *Arcane Effluence* (no type), *Brown Mold* (two ratings), *Improvised Damage* (`GEN`), *Slippery Ice\|DMG* | classic and other trap layouts, threat |

Expected results worth asserting: `spell:fireball|phb` → `spell:fireball|xphb` reprint row;
generated `+1 Longsword|DMG` (from PHB longsword) and `+1 Longsword|XDMG` (from XPHB longsword)
with the edge between them; no `+1 Longsword|DMG` from the XPHB longsword; `Ankheg|WttHC` hidden
in favour of `Ankheg|XMM` in both modes.
The rules data tests (`test_ruledata_*.py`) assert, among others: *Fighter\|XPHB* subclass levels
3, 7, 10, 15, 18 and ASI levels 4, 6, 8, 12, 14, 16; *Wizard\|PHB* slots and spellbook; pact slots
of both *Warlock*s; *Sage\|XPHB* resolving its feat to the version entry
`feat:magic initiate; wizard|xphb`; the three *Elf\|XPHB* lineages; *Tough\|XPHB* reduced to its
category; *Chain Mail* and *Longsword* stats.

---

## 11. Rules data (`header.rules`)

Mechanics a character builder computes with, normalised so the app needs no 5etools knowledge.
Present only on entries of kind `class`, `subclass`, `race`, `background`, `feat`, `optfeature`
and `item`, and only when the entry has at least one of the fields below. It lives in the
header JSON (§5) because the header is small and already decoded on its own: the builder loads
the rules of every feat, invocation or weapon of a list without inflating their bodies (a class
body embeds all its features). Added in schema 2 as an optional key (§8.2): apps that do not
know it ignore it.

Universal rules (ability modifiers, proficiency bonus, point buy, the multiclass slot table,
carrying capacity, AC formulas, …) are not data: they live in the app (`:core:rules`). Effects
written only as prose upstream are not guessed: they are absent here and listed in §11.10.

Every object below omits absent fields: a key is either present with a non-empty value or
missing. Unknown keys must be ignored (adding keys is additive). Spell data needs no rules
object: the spell facets (§6.2: `level`, `school`, `classes`, `subclasses`, `ritual`,
`concentration`, …) are what spell selection filters on.

### 11.1 Values and references

- **Entry ids** (§2.3) always have the form `<kind>:…`; every other string value is a
  **keyword** and never contains `:`. Some lists mix the two (`weapons`, `tools`): test for `:`.
- **References** are written by the pipeline as entry ids of existing entries. Upstream often
  names an entry without its source (`"elvish"`, `"thieves' tools"`); the pipeline tries, in
  order, the record's own source, the core book of the record's edition (PHB for 2014, XPHB for
  2024) and the other core book, and writes the first id that exists. When none exists (e.g.
  *Auran*, which is not a language entry), it writes `<kind>:<name>|<core book>` and reports
  `unresolved_rule_ref` (§7): the app shows such an id as unavailable, as for favorites.
- **Keyword vocabularies** (lowercase):
  - abilities `str` `dex` `con` `int` `wis` `cha`;
  - skills `acrobatics`, `animal handling`, `arcana`, `athletics`, `deception`, `history`,
    `insight`, `intimidation`, `investigation`, `medicine`, `nature`, `perception`,
    `performance`, `persuasion`, `religion`, `sleight of hand`, `stealth`, `survival`;
  - armour training `light` `medium` `heavy` `shield`;
  - weapon categories `simple` `martial`, plus `firearms` and `improvised`;
  - tools that are not items: `vehicles (land)`, `vehicles (water)`, `vehicles (air)`,
    `vehicles (space)`;
  - sizes `tiny` `small` `medium` `large` `huge` `gargantuan`;
  - damage types and conditions as upstream writes them, lowercased (`poison`, `fire`,
    `frightened`);
  - creature types lowercased (`humanoid`).
- Per-level arrays (`known`, `cantrips`, `slots`, …) have exactly 20 elements: index `i` is
  class level `i + 1`, and each element is the total at that level (not the gain).

### 11.2 Shared shapes

**Pool**: the entries or keywords that match a filter.

```json
{"pool": "item", "type": ["AT"], "origin": ["base", "item"], "magic": [false]}
```

- `pool` = `skill` (the 18 skill keywords), `language`, `item`, `feat`, `spell`, `optfeature` or
  `monster` (entries of that kind, after the app's display rule of §2.6 for the current settings).
- Every other key is a facet key of that kind (§6.2) with the accepted values: an entry matches
  when, for every key, its facet has one of the values (values OR'd, keys AND'd). A boolean
  facet uses `[true]` or `[false]` (`false` = no `entry_facet` row, §6.1). The key `source`
  filters on `entry.source` instead of a facet.
- `not` (object, rare): facet keys with the values an entry must have **none** of:
  `{"pool": "monster", "type": ["beast"], "not": {"speeds": ["fly"], "typeTags": ["swarm"]}}` =
  beasts that neither fly nor are swarms. An entry without that facet matches. Only the pools of
  `magicItemPlans` and `wildShape` (§11.4) use `not` and the `monster` kind.
- Only the `skill` pool has its own key: `proficient: [true]` keeps the skills the character is
  already proficient in (expertise).
- Pools in use: `{"pool": "skill"}`; tools `{"pool": "item", "type": [<codes>], "origin":
  ["base", "item"], "magic": [false]}` with `AT` (artisan's tools), `INS` (musical instrument),
  `GS` (gaming set), all four codes plus `T` for "any tool"; weapons `{"pool": "item", "weapon":
  [true], "weaponCategory": ["martial"], "properties": ["L"], …}`; spellcasting focuses `{"pool":
  "item", "type": ["SCF"], "focus": ["arcane"]}` (`holy`, `druid`); languages `{"pool":
  "language", "type": ["standard"]}`; feats `{"pool": "feat", "category": ["O"]}`; spells
  `{"pool": "spell", "level": [0], "classes": ["wizard"], "school": ["abjuration"], "ritual":
  [true]}`; optional features `{"pool": "optfeature", "featureType": ["EI"]}`.

**Choice**: pick `count` distinct options among `from` and the members of `pools` (at least one
of the two is present).

```json
{"count": 2, "from": ["arcana", "history"], "pools": [{"pool": "skill"}]}
```

**Grant set**: what one alternative gives.

```json
{"fixed": ["insight", "religion"], "all": [Pool], "choices": [Choice]}
```

`fixed` = values given outright; `all` = every member of each pool is given (e.g. "martial
weapons that have the Light property"); `choices` = the player's picks.

**Grants**: a list of alternative grant sets. The character gets exactly one; with more than one
element the player picks which (e.g. *Monk\|XPHB* tools: one artisan's tool **or** one musical
instrument). Grant keys and their values:

| key | values |
|---|---|
| `skills` | skill keywords |
| `expertise` | skill keywords |
| `tools` | item ids or vehicle keywords |
| `languages` | language ids |
| `weapons` | weapon category keywords or item ids |
| `armor` | armour keywords |
| `saves` | ability keywords |
| `skillsToolsLanguages` | only `choices`, whose pools mix skills, tools and languages |
| `feats` | feat ids |
| `resist`, `immune`, `vulnerable` | damage type keywords |
| `conditionImmune` | condition keywords |

**Ability grants** (`abilities`): a list of alternatives, each

```json
{"fixed": {"con": 2}, "choices": [{"from": ["str", "dex"], "amounts": [2, 1]}], "max": 30}
```

`fixed` adds to the named scores. Each choice assigns its `amounts` to that many **distinct**
abilities of `from`, in any order the player likes: `[2, 1]` is the 2024 "+2 and +1",
`[1, 1, 1]` "+1 to three", `[1, 1]` "+1 to two", `[2]` "+2 to one". `max` is the cap the increase
may reach (absent = 20).

**Spell grants** (`spells`): a list of alternatives (the player gets one; `name` labels it, e.g.
an elven lineage or a Magic Initiate class), each

```json
{"name": "Drow", "ability": {"choose": ["int", "wis", "cha"]}, "resource": "Rage",
 "grants": [SpellGrant]}
```

- `ability`: `{"fixed": "cha"}`, `{"choose": [abilities]}` (picked once, with the alternative) or
  `{"inherit": true}` (the ability of the feature or class that grants it).
- `resource`: name of the class resource that `uses.per = "resource"` spends.
- SpellGrant:
  - `type`: `known` (learned), `prepared` (always prepared), `innate` (cast through this grant,
    without a slot unless the text says otherwise) or `expanded` (added to the class's spell
    list; not known nor prepared);
  - `level`: the class level (in a class or subclass) or character level (elsewhere) from which
    the grant applies; absent = as soon as the entry is gained;
  - `spellLevel`: instead of `level`, the grant applies once the character can cast spells of
    that level (expanded lists);
  - `uses`: `{"per": <frequency>, "count": n, "each": true}` or `countFrom` instead of `count`
    (`pb` = proficiency bonus, or an ability keyword = that modifier, minimum as the text says).
    `per` = `daily` (per long rest), `rest` (per short or long rest), `will` (at will), `ritual`
    (only as a ritual), `resource`, `limited`, `charges`. `each`: the count applies to each spell
    separately. Absent `uses` = upstream gives no frequency;
  - exactly one of `spell` (a spell id), `choose` (a Choice whose `from` lists spell ids or whose
    `pools` are spell pools) or `all` (a spell pool: every spell in it);
  - `castLevel`: the spell is cast at this slot level.

**Option slots** (`optionalFeatures` and `featSlots`): optional features (pool `optfeature`) or
feats (pool `feat`) the player picks:

```json
{"name": "Eldritch Invocations", "pool": {"pool": "optfeature", "featureType": ["EI"]},
 "known": [1, 3, 3, …], "required": [{"level": 3, "id": "optfeature:elemental attunement|phb"}]}
```

Classes and subclasses have `known` (total per class level); feats and optional features have a
flat `count` instead. `required` (rare) lists options that must be among the picks.

**Prerequisites** (`prerequisites`): a list of alternatives, any one of which suffices; inside
one, every key must hold. The lists of `features`, `feats`, `optionalFeatures`, `races`,
`backgrounds` and `featCategories` are alternatives in turn: having **one** of the listed values
satisfies the key (upstream joins them with "or"). *Spellfire Adept\|FRHoF* is
`[{"level": 4, "feats": ["feat:spellfire spark|frhof"]}, {"level": 4, "features": ["spellcasting",
"pact magic"]}]`: level 4 and either the feat or one of the two features.

| key | meaning |
|---|---|
| `level` | character level ≥ n; with `class` (lowercase class name), that class's level; `subclass` likewise |
| `abilities` | list of score minimums, any one object must hold entirely: `[{"str": 13}, {"dex": 13}]` |
| `spellcasting` | list of keywords: `spell` (can cast a spell), `spellcastingOrPactMagic` (has the Spellcasting or Pact Magic feature), `spellcastingFeature`, `preparedCaster` |
| `pact`, `patron` | lowercase name of the warlock pact boon (`tome`) / patron |
| `races` | `[{"name": "elf", "subrace": "drow"}]`, lowercase names |
| `backgrounds` | lowercase names |
| `feats`, `optionalFeatures` | ids; any one of them |
| `features` | lowercase class feature names (`fighting style`); any one of them |
| `spells` | spell ids the character must know |
| `spellPools` | spell pools: must know a spell from each |
| `proficiencies` | list, any one must hold: `{"armor": "medium"}`, `{"weapon": "martial"}`, `{"tool": [ids]}`, `{"skill": [keywords]}` |
| `campaigns` | campaign names as upstream (`Eberron`) |
| `featCategories`, `exclusiveFeatCategories` | feat category codes (`D`): needs a feat of that category / none of them |
| `text` | requirements the app cannot check (shown for the user to confirm); a spell filter that only approximates its wording keeps that wording here too |

**Equipment groups** (classes `equipment.groups`, backgrounds `equipment`): in order; each group

```json
{"fixed": [Item], "options": [{"label": "A", "items": [Item]}, {"label": "B", "items": [Item]}]}
```

Everybody gets `fixed`; the player takes one option (`label` is upstream's `a`/`b` or `A`/`B`/
`C`, for display). Item:

- `{"item": id, "quantity": n, "name": "prayer book", "containsCp": 1500}`: an item; `name` is a
  display name for it, `containsCp` money inside it (a pouch);
- `{"pools": [Pool], "quantity": n}`: one item of the pools ("a martial weapon"), `quantity`
  times;
- `{"valueCp": 400}`: money, in copper pieces;
- `{"special": "prayer wheel", "quantity": n, "worthCp": n}`: something that is no entry.

`quantity` is absent when 1.

### 11.3 Field index

| key | kinds |
|---|---|
| grant keys (§11.2) and `abilities` | race, background, feat, optfeature, item (`resist`… and `abilities` only) |
| `spells` | class, subclass, race, background, feat, optfeature |
| `prerequisites` | feat, optfeature |
| `optionalFeatures`, `featSlots` | class, subclass, feat, optfeature |

### 11.4 `class` and `subclass`

Class:

| key | type | meaning |
|---|---|---|
| `hitDie` | int | faces of the hit die (`10` = d10) |
| `saves` | ability[] | saving throw proficiencies (first class only) |
| `primaryAbility` | ability[][] | 2024 primary ability: any one group, all of it (`[["str"], ["dex"]]`; Monk `[["dex", "wis"]]`) |
| `proficiencies` | object | starting proficiencies: grant keys `skills`, `armor`, `weapons`, `tools` |
| `equipment` | object | `groups` (§11.2), `goldAlternative` `{"dice": "5d4", "multiplier": 10}` (gold pieces instead of the groups, 2014), `fromBackground` `true` (the background adds its own equipment) |
| `multiclass` | object | `requirements`: score minimums, any one object must hold entirely (2014 from upstream; 2024 written by the pipeline from `primaryAbility` with 13, the rule the class body states); `requirementsText`: extra prose requirement; `proficiencies`: grant keys gained when taking this class as a later class |
| `features` | object[] | class features in order: `{"level": n, "id": classfeature id, "optional": true}`; `optional` marks optional class features (TCE variants) the player may take or not |
| `subclassLevels` | int[] | class levels that give subclass features (the first is when the subclass is chosen) |
| `asiLevels` | int[] | class levels of the *Ability Score Improvement* feature (2024: take that feat or another feat) |
| `spellcasting` | object | see below |
| `columns` | object[] | other class table columns: `{"label": "Rages", "kind": "number", "values": [20]}`; `kind` = `number`, `dice` (values like `1d6`, §4.7), `bonus` (`+n` damage), `speed` (`+n` ft.); a value may be a string where the table has text (`Unlimited`); `0` where the table shows `—` |
| `optionalFeatures`, `featSlots` | object[] | option slots with `known` (§11.2); 2024 Fighting Style and Epic Boon are feat slots |
| `weaponMasteries` | int[20] | number of weapon masteries known |
| `magicItemPlans` | object | the magic item plans a 2024 artificer picks from, see below |
| `wildShape` | object[] | the creatures a druid can turn into, see below |
| `spells` | object[] | spell grants (§11.2), e.g. *Divine Smite* always prepared |

`spellcasting` (class or subclass; absent for non-casters):

| key | type | meaning |
|---|---|---|
| `progression` | string | `full`, `1/2`, `1/3`, `pact`, `artificer` (multiclass slot rule) |
| `ability` | ability | spellcasting ability |
| `cantrips` | int[20] | cantrips known |
| `known` | int[20] | spells known (known casters) |
| `prepared` | int[20] | spells prepared (2024 and other table-driven casters) |
| `preparedFormula` | object | 2014 prepared casters: `{"ability": "wis", "levelDivisor": 2}` = `floor(level / levelDivisor) + modifier` (the PHB minimum of one applies) |
| `preparedChange` | string | when the prepared list may change: `longRest`, `levelUp` |
| `spellbook` | int[20] | spells added to the spellbook at each class level (gain, not total); `spellbookAnyLevel` `true`: of any level the character can cast |
| `fixedSpells` | object[] | spells of a set level learned at a class level: `{"level": 11, "spellLevel": 6, "count": 1}` (Mystic Arcanum) |
| `slots` | int[20][9] | spell slots per spell level 1 to 9 at each class level (this class alone) |
| `pactSlots` | object[20] | `{"count": n, "level": n}` pact magic slots and their level |

Subclass: `features` (subclass features, `{"level", "id"}`), `spellcasting` (third casters such
as *Eldritch Knight*), `columns`, `optionalFeatures`, `featSlots`, `wildShape`, `spells` (domain,
oath and circle spells, expanded lists). The parent class is the subclass's `class` facet.

Example (*Warlock\|XPHB*, lists shortened):

```json
{"hitDie": 8, "saves": ["wis", "cha"], "primaryAbility": [["cha"]],
 "proficiencies": {"skills": [{"choices": [{"count": 2, "from": ["arcana", "deception", "history",
   "intimidation", "investigation", "nature", "religion"]}]}],
  "armor": [{"fixed": ["light"]}], "weapons": [{"fixed": ["simple"]}]},
 "equipment": {"groups": [{"options": [{"label": "A", "items": [{"item": "item:leather armor|xphb"},
   …, {"valueCp": 1500}]}, {"label": "B", "items": [{"valueCp": 10000}]}]}], "fromBackground": true},
 "multiclass": {"requirements": [{"cha": 13}], "proficiencies": {"armor": [{"fixed": ["light"]}]}},
 "features": [{"level": 1, "id": "classfeature:eldritch invocations|warlock|xphb|1|xphb"}, …],
 "subclassLevels": [3, 6, 10, 14], "asiLevels": [4, 8, 12, 16],
 "spellcasting": {"progression": "pact", "ability": "cha", "cantrips": [2, 2, 2, 3, …],
  "prepared": [2, 3, 4, 5, …], "preparedChange": "levelUp",
  "fixedSpells": [{"level": 11, "spellLevel": 6, "count": 1}, …],
  "pactSlots": [{"count": 1, "level": 1}, {"count": 2, "level": 1}, {"count": 2, "level": 2}, …]},
 "columns": [{"label": "Invocations", "kind": "number", "values": [1, 3, 3, 3, 5, …]}],
 "optionalFeatures": [{"name": "Eldritch Invocations",
  "pool": {"pool": "optfeature", "featureType": ["EI"]}, "known": [1, 3, 3, 3, 5, …]}],
 "featSlots": [{"name": "Epic Boon", "pool": {"pool": "feat", "category": ["EB"]},
  "known": [0, …, 0, 1, 1]}],
 "spells": [{"grants": [{"type": "prepared", "level": 9, "spell": "spell:contact other plane|xphb"}]}]}
```

Subclass example (*Eldritch Knight\|PHB*, shortened):

```json
{"features": [{"level": 3, "id": "subclassfeature:eldritch knight|fighter|phb|eldritch knight|phb|3|phb"}, …],
 "spellcasting": {"progression": "1/3", "ability": "int", "cantrips": [0, 0, 2, …],
  "known": [0, 0, 3, 4, …], "slots": [[0, 0, 0, 0, 0, 0, 0, 0, 0], [0, …], [2, 0, …], …]},
 "spells": [{"grants": [{"type": "expanded", "level": 3,
   "all": {"pool": "spell", "level": [0], "classes": ["wizard"]}}, …]}]}
```

**Free spells of the wizard schools** (2024 *Abjurer*, *Conjurer*, *Diviner*, *Enchanter*,
*Evoker*, *Illusionist*, *Necromancer*, *Transmuter*, and *Evoker* of the WoW *Mage*) are ordinary
`known` grants with a `choose` in `spells`: two spells at level 3, then one each time a new spell
level opens. They are written in the spellbook, so their pools have no level 0, although upstream's
filter ("no higher than level 2") lists it. The first grants of *Illusionist\|XPHB*, whose fixed
cantrip is a separate grant:

```json
[{"type": "known", "level": 3, "spell": "spell:minor illusion|xphb"},
 {"type": "known", "level": 3, "choose": {"count": 1, "pools": [
   {"pool": "spell", "level": [1, 2], "classes": ["wizard"], "school": ["illusion"]}]}},
 {"type": "known", "level": 3, "choose": {…}},
 {"type": "known", "level": 5, "choose": {"count": 1, "pools": [
   {"pool": "spell", "level": [1, 2, 3], "classes": ["wizard"], "school": ["illusion"]}]}}, …]
```

**`magicItemPlans`** (only *Artificer\|EFA*), from the "Magic Item Plans" tables of *Replicate Magic
Item*:

| key | type | meaning |
|---|---|---|
| `id` | id | the class feature that grants the plans |
| `known` | int[20] | plans known at each class level (total) |
| `tables` | object[] | the plan tables: `level` (artificer level from which the table is open), `from` (item ids) and `pools` (item pools, absent in a table without category rows) |

A plan is one item. At class level `n` the character knows `known[n - 1]` **distinct** items among
the `from` and the pools of every table with `level` ≤ `n`: like one Choice (§11.2) over the open
tables. A pool stands for a row that names a category ("Common magic item that isn't a Potion, a
Scroll, or cursed"); any number of plans may come from it, each a different item. The pools keep
`origin` `item` and `generic`: an item as its book prints it, neither the variants generated from a
generic item nor item groups.

A plan can be an item of any `origin`. With `generic` (*+1 Weapon*, *Repeating Shot*, *Flame
Tongue*) the plan is the generic item, and the item made from it is one of the entries whose
`parent_id` is the plan's id (*+1 Longsword*). With `group` (only *Armor of Resistance\|XDMG*) the
members are listed in the group's body. The other plans are the item itself. How many items can
exist at once is the class table column `Magic Items` (`columns`).

```json
{"id": "classfeature:replicate magic item|artificer|efa|2|efa",
 "known": [0, 4, 4, 4, 4, 5, 5, 5, 5, 6, 6, 6, 6, 7, 7, 7, 7, 8, 8, 8],
 "tables": [
  {"level": 2, "from": ["item:alchemy jug|xdmg", "item:bag of holding|xdmg", …, "item:+1 weapon|xdmg", …],
   "pools": [{"pool": "item", "origin": ["item", "generic"], "rarity": ["common"], "curse": [false],
     "not": {"type": ["P", "SC"]}}]},
  {"level": 6, "from": ["item:+1 armor|xdmg", "item:boots of elvenkind|xdmg", …]},
  {"level": 10, "from": ["item:armor of resistance|xdmg", …],
   "pools": [{"pool": "item", "origin": ["item", "generic"], "wondrous": [true], "rarity": ["uncommon"],
     "curse": [false]}]},
  {"level": 14, "from": ["item:+2 armor|xdmg", …], "pools": [{…, "rarity": ["rare"], …}]}]}
```

**`wildShape`** (classes *Druid* PHB, XPHB and WoW; both versions of the subclass *Moon\|PHB*), from
the "Beast Shapes" tables: steps in level order, each

| key | type | meaning |
|---|---|---|
| `level` | int | class level from which the step applies; the step in force is the last one reached |
| `known` | int | number of forms the druid knows (total); absent in 2014, where every beast the druid has seen will do |
| `pool` | object | pool of kind `monster`: the forms allowed, with the maximum challenge rating (`cr` lists every rating up to it) and the speeds not allowed yet (`not.speeds`) |

The steps of a subclass replace the pools of the class (the *Moon* druid's higher challenge
ratings); `known` still comes from the class. The uses of Wild Shape are the 2024 class table column
`Wild Shape`. Examples (*Druid\|XPHB*; the first two steps of *Moon\|PHB*):

```json
[{"level": 2, "known": 4, "pool": {"pool": "monster", "cr": ["0", "1/8", "1/4"], "type": ["beast"],
   "not": {"speeds": ["fly"], "typeTags": ["swarm"]}}},
 {"level": 4, "known": 6, "pool": {"pool": "monster", "cr": ["0", "1/8", "1/4", "1/2"],
   "type": ["beast"], "not": {"speeds": ["fly"], "typeTags": ["swarm"]}}},
 {"level": 8, "known": 8, "pool": {"pool": "monster", "cr": ["0", "1/8", "1/4", "1/2", "1"],
   "type": ["beast"], "not": {"typeTags": ["swarm"]}}}]
[{"level": 2, "pool": {"pool": "monster", "cr": ["0", "1/8", "1/4", "1/2", "1"], "type": ["beast"],
   "not": {"speeds": ["fly", "swim"], "typeTags": ["swarm"]}}},
 {"level": 4, "pool": {"pool": "monster", "cr": ["0", "1/8", "1/4", "1/2", "1"], "type": ["beast"],
   "not": {"speeds": ["fly"], "typeTags": ["swarm"]}}}, …]
```

### 11.5 `race`

| key | type | meaning |
|---|---|---|
| `size` | size[] | allowed sizes; more than one = the player chooses |
| `speed` | object | feet by mode: `walk`, `burrow`, `climb`, `fly`, `swim` |
| `senses` | object | feet: `darkvision`, `blindsight`, `tremorsense`, `truesight` |
| `creatureTypes` | string[] | creature types |
| grant keys, `abilities`, `spells` | | §11.2; 2014 races carry their ability increases (legacy lineages get upstream's generated +2/+1 or +1/+1/+1 choice); 2024 species have none |

2024 lineages and legacies (*Elf*, *Gnome*, *Tiefling*) are the named alternatives of `spells`;
upstream also has one entry per lineage (`race:elf; drow lineage|xphb`, parent the species) whose
rules hold that lineage only. Example (*Elf\|XPHB*, shortened):

```json
{"size": ["medium"], "speed": {"walk": 30}, "senses": {"darkvision": 60},
 "creatureTypes": ["humanoid"],
 "skills": [{"choices": [{"count": 1, "from": ["insight", "perception", "survival"]}]}],
 "spells": [
  {"name": "Drow", "ability": {"choose": ["int", "wis", "cha"]}, "grants": [
   {"type": "innate", "level": 3, "uses": {"per": "daily", "count": 1}, "spell": "spell:faerie fire|xphb"},
   {"type": "innate", "level": 5, "uses": {"per": "daily", "count": 1}, "spell": "spell:darkness|xphb"},
   {"type": "known", "level": 1, "spell": "spell:dancing lights|xphb"}]},
  {"name": "High Elf", "ability": {"choose": ["int", "wis", "cha"]}, "grants": [
   …, {"type": "known", "level": 1, "choose": {"count": 1,
        "pools": [{"pool": "spell", "level": [0], "classes": ["wizard"]}]}}]},
  {"name": "Wood Elf", …}]}
```

2014 example (*Dwarf\|PHB*):

```json
{"size": ["medium"], "speed": {"walk": 25}, "senses": {"darkvision": 60},
 "tools": [{"choices": [{"count": 1, "from": ["item:smith's tools|phb",
   "item:brewer's supplies|phb", "item:mason's tools|phb"]}]}],
 "languages": [{"fixed": ["language:common|phb", "language:dwarvish|phb"]}],
 "weapons": [{"fixed": ["item:battleaxe|phb", "item:handaxe|phb", "item:light hammer|phb",
   "item:warhammer|phb"]}],
 "resist": [{"fixed": ["poison"]}], "abilities": [{"fixed": {"con": 2}}]}
```

### 11.6 `background`

Grant keys, `abilities` (2024: two alternatives, `[2, 1]` and `[1, 1, 1]` over three abilities),
`spells`, `equipment` (a list of equipment groups, §11.2) and `characteristics` (below). Example
(*Sage\|XPHB*):

```json
{"skills": [{"fixed": ["arcana", "history"]}],
 "tools": [{"fixed": ["item:calligrapher's supplies|xphb"]}],
 "feats": [{"fixed": ["feat:magic initiate; wizard|xphb"]}],
 "abilities": [{"choices": [{"from": ["con", "int", "wis"], "amounts": [2, 1]}]},
               {"choices": [{"from": ["con", "int", "wis"], "amounts": [1, 1, 1]}]}],
 "equipment": [{"options": [
   {"label": "A", "items": [{"item": "item:quarterstaff|xphb"}, {"item": "item:calligrapher's supplies|xphb"},
     {"item": "item:book|xphb"}, {"item": "item:parchment|xphb", "quantity": 8},
     {"item": "item:robe|xphb"}, {"valueCp": 800}]},
   {"label": "B", "items": [{"valueCp": 5000}]}]}]}
```

`characteristics` (object): suggestions for the roleplay details, from the background's own
"Suggested Characteristics" tables. Nothing in it is a rule or is ever required; the player may
pick, roll or write something else. It has one of two forms.

- Own tables: any of `personalityTraits`, `bonds`, `flaws` (string[]) and `ideals` (object[]:
  `text`, and `alignment` when the book gives one). Each list is a table in die order: element `i`
  is the result of rolling `i + 1` on a die with as many faces as the list has elements (d4, d6,
  d8, d10 or d12). Texts are plain. `alignment` is one of `lawful`, `chaotic`, `good`, `evil`,
  `neutral`, `any`: which characters the ideal suits (`any` = all; `lawful` = any lawful
  alignment); it is upstream's final "(Lawful)", which `text` no longer contains. Other words in
  final parentheses (the gods of *Vizier\|PSA*) stay in `text`.
- `tablesOf` (background id), alone: the book says to use the tables of that background as a
  basis. The background it names always has its own tables (never another `tablesOf`).

At v2.42.0, 83 of the 175 backgrounds have their own tables (72 have all four, 11 only
`personalityTraits`: *Strixhaven* students, *Gate Warden*, *Planar Philosopher*, *Rewarded*,
*Ruined*, *Giant Foundling*, *Rune Carver*) and 12 (*SCAG*) have `tablesOf`. The other 80,
among them every 2024 background, have none. Examples (*Acolyte\|PHB*, shortened; *City
Watch\|SCAG*):

```json
{"characteristics": {
  "personalityTraits": ["I idolize a particular hero of my faith, and constantly refer to that person's deeds and example.", …],
  "ideals": [{"text": "Tradition. The ancient traditions of worship and sacrifice must be preserved and upheld.",
              "alignment": "lawful"}, …],
  "bonds": ["I would die to recover an ancient relic of my faith that was lost long ago.", …],
  "flaws": ["I judge others harshly, and myself even more severely.", …]}}
{"characteristics": {"tablesOf": "background:soldier|phb"}}
```

### 11.7 `feat`

`category` (upstream code as the facet, absent for 2014 feats without one), `repeatable`
(`true`), `prerequisites`, grant keys, `abilities`, `spells`, `optionalFeatures`, `featSlots`
(with `count`). Example (*Ability Score Improvement\|XPHB*):

```json
{"category": "G", "repeatable": true, "prerequisites": [{"level": 4}],
 "abilities": [{"choices": [{"from": ["str", "dex", "con", "int", "wis", "cha"], "amounts": [2]}]},
               {"choices": [{"from": ["str", "dex", "con", "int", "wis", "cha"], "amounts": [1, 1]}]}]}
```

*Tough\|XPHB* is `{"category": "O"}`: its hit point bonus is prose (§11.10).

### 11.8 `optfeature`

`featureType` (upstream codes, as the facet), `prerequisites`, grant keys, `spells`,
`optionalFeatures`, `featSlots`. Example (*Agonizing Blast\|XPHB*):

```json
{"featureType": ["EI"],
 "prerequisites": [{"level": 2, "class": "warlock",
   "spellPools": [{"pool": "spell", "level": [0], "classes": ["warlock"]}],
   "text": ["Warlock Cantrip That Deals Damage"]}]}
```

### 11.9 `item`

Weight and value are the facets `weightLb` and `valueCp` (§6.2), not repeated here. An item
without any of these keys has no rules object.

| key | type | meaning |
|---|---|---|
| `baseItem` | id | the mundane item a magic item or variant is made from (proficiency, base stats) |
| `armor` | object | `category` (`light`/`medium`/`heavy`), `ac` (base AC), `dexCap` (maximum Dexterity bonus added to AC: 2 for medium and 0 for heavy armour unless the item overrides it; absent = no cap, as for light armour), `strength` (score needed), `stealthDisadvantage` (`true`) |
| `shield` | object | `ac`: the bonus |
| `weapon` | object | `category` (`simple`/`martial`), `ranged` (`true`), `damage` and `versatileDamage` (dice, §4.7), `damageType`, `properties` (property codes as the facet: `V`, `F`, `L`, `2H`, `H`, `R`, `T`, `A`, `LD`, …), `masteries` (itemmastery ids), `range` `{"normal": 150, "long": 600}` feet, `ammunition` (item id), `reload` (shots) |
| `bonuses` | object | integers added to `weaponAttack`, `weaponDamage`, `ac`, `spellAttack`, `spellSaveDc`, `spellDamage`, `savingThrow`, `abilityCheck`, `proficiencyBonus` |
| `critThreshold` | int | attack rolls of this or more are critical hits |
| `abilityScores` | object | scores set to this value unless already higher (`{"str": 21}`) |
| `abilities` | object[] | ability increases (§11.2) |
| `resist`, `immune`, `vulnerable`, `conditionImmune` | grants | §11.2 |
| `speed` | object | `static` (mode → feet: you have that speed), `equal` (mode → mode: a speed equal to another), `bonus` (mode or `*` → feet added), `multiply` (mode or `*` → factor) |

Examples:

```json
{"armor": {"category": "heavy", "ac": 16, "dexCap": 0, "strength": 13, "stealthDisadvantage": true}}
{"weapon": {"category": "martial", "damage": "1d8", "damageType": "slashing", "versatileDamage": "1d10",
  "properties": ["V"], "masteries": ["itemmastery:sap|xphb"]}}
{"baseItem": "item:longsword|xphb", "weapon": {…}, "bonuses": {"weaponAttack": 1, "weaponDamage": 1}}
```

### 11.10 What is not in the rules data

Upstream has these only as prose (or in shapes the pipeline does not model), so the rules data
leaves them out; the builder relies on its curated effects registry and manual overrides:

- the effects of class, subclass and species features, feats and optional features beyond the
  fields above: hit point bonuses (*Tough*, *Dwarven Toughness*), AC formulas (*Unarmored
  Defense*), extra attacks, resources and their uses (rages, ki, sorcery points appear only as
  table `columns`), expertise granted by class features (*Rogue*, *Bard*), class feature choices
  (*Divine Order*, *Primal Order*) and features that grant other features;
- the school limits of the 2014 *Eldritch Knight* (abjuration and evocation) and *Arcane
  Trickster* (enchantment and illusion), their free picks at levels 3, 8, 14 and 20 and what may
  replace a spell: only sentences of their *Spellcasting* features, without a table or a filter tag;
  `spells` lists the whole wizard list;
- when plans and forms may be replaced (a plan on gaining an artificer level, a known form after a
  long rest), the recommended plans and forms, and the extra Armor plan of the 2024 *Armorer* at
  level 9 (*Improved Armorer*);
- the maximum challenge rating of the 2024 *Circle of the Moon* (druid level divided by 3, rounded
  down): its `wildShape` is absent and the class's pools apply until the app raises it; the
  elementals of the 2014 *Elemental Wild Shape*;
- the advice on choosing characteristics around the suggestion tables, and the other background
  tables (specialties, contacts, trinkets, …), which are only in the body;
- 2024 lineage effects other than spells (*Wood Elf* speed 35, *Drow* darkvision 120): only the
  lineage version entries (`race:elf; wood elf lineage|xphb`) carry them;
- equipment written only as text (2014 class `default` lines are replaced by `defaultData`;
  backgrounds without `startingEquipment` have none);
- item-attached spells (wands, staffs) and the details behind `grantsProficiency` /
  `grantsLanguage`;
- upstream structures the pipeline reports as `rules_unparsed` (§7) and drops. At v2.42.0 there
  are 13: spell filters on spell attack type (*Spell Sniper\|PHB*, *Repelling Blast\|XPHB*) and
  negated sources (*Chronurgy* and *Graviturgy* expanded lists), the item filter of *Weapon
  Master\|PHB* (`mundane weapon`), and the *Verdan\|AI* size `V` (grows from Small to Medium).

`unresolved_rule_ref` lines at v2.42.0 (9) are all Primordial dialects (*Aquan*, *Auran*,
*Terran*) that 2014 races name but that have no language entry.
