# Coding standards

Everything here is either enforced by `scripts/check.sh` (CI runs the same script) or is a review rule. Run `scripts/check.sh` before declaring work done; never bypass a check, never add a blanket suppression. A targeted suppression (`# noqa: CODE`, `@Suppress("X")`) needs a one-line reason next to it.

## General

- English everywhere: code, identifiers, comments, docs, commit messages, CI step names.
- Latest stable versions of tools and dependencies, verified online (PyPI, Google Maven, Maven Central, `gh api repos/<x>/releases/latest`), never from memory.
- The pipeline and the app share a data contract (`docs/data-format.md`). Change both sides in the same change.
- `.editorconfig` defines whitespace and charset; formatters own the rest.

## Python pipeline (`pipeline/`)

Tooling: uv, ruff (lint + format), ty (type check), pytest.

- Target Python 3.15, line length 100.
- Full type annotations on every function, including tests' helpers. `ty` runs with all rules as errors. No bare `Any` unless it models untrusted JSON at the boundary; narrow it immediately.
- Transforms are pure functions: input data in, new data out, no I/O, no globals, no mutation of arguments. I/O (HTTP, filesystem, SQLite) lives in thin edge modules (`upstream.py`, `fetch.py`, `build_db.py`, `cli.py`).
- Parse and validate at the boundary: reject malformed upstream data with a clear exception (`ValueError`) instead of propagating `None`.
- Use `pathlib`, not `os.path`. No `print` outside `cli.py`. No commented-out code.
- Public modules, classes and functions have a one-line Google-style docstring.
- Tests (`pipeline/tests/`):
  - Transform tests use real-data fixtures: small excerpts of actual 5etools JSON stored under `tests/fixtures/`, not invented shapes.
  - Unit tests never touch the network. Anything that needs the network is a separate, explicitly marked test that is not part of `scripts/check.sh`.
  - Test one behaviour per test, use `pytest.mark.parametrize` for variants, and give `pytest.raises` a `match`.
  - Bug fixes start with a failing test.

## Kotlin / Android (`android/`)

Tooling: Spotless + ktlint (`ktlint_official` style), Android Lint (`warningsAsErrors`, no baseline), JUnit 4 unit tests, Compose UI tests.

- Architecture: unidirectional data flow. A `ViewModel` exposes one immutable `UiState` (data class / sealed interface, `val` only, immutable collections semantics) as `StateFlow`; the UI sends events up (lambdas or a sealed `UiEvent`), never mutates state directly.
- No business logic in composables. Composables render state and forward events. Logic lives in the ViewModel or in plain Kotlin classes that are unit-testable without Android.
- State hoisting: stateless composables take state and callbacks as parameters; they get a `modifier: Modifier = Modifier` as the first optional parameter.
- Strings: no hardcoded user-visible text. Every string is in `values/strings.xml` (English) and `values-it/strings.xml` (Italian) in the same change. Use `stringResource` / `pluralStringResource`, with format arguments instead of concatenation.
- Accessibility: every non-decorative image or icon has a `contentDescription` from a string resource (decorative ones use `null` explicitly); interactive targets are at least 48dp; do not convey information by colour alone.
- Adaptive layouts: decide layout from window size classes (`currentWindowAdaptiveInfo().windowSizeClass`), never from device type or fixed pixel checks. Phone is list-then-detail; tablets show panes side by side.
- Every screen-level composable has `@Preview` functions (light, dark, and a large-width variant where the layout differs), fed with sample state.
- Composable function names are PascalCase (ktlint is configured for this). Keep composables small; extract when a function exceeds roughly 60 lines.
- Themes (`:core:ui` `theme/`): a `ThemeStyle` entry has a light and a dark `ColorScheme`, typography, shapes and a `FiveeDecor` built from the active scheme (so "Use device colors" keeps working); its stored id is an `AppTheme` entry in `:core:data` and must never change. Card ornaments are the only way to decorate cards beyond colour, type and shape:
  - A theme lists `CardOrnament`s and an optional `CardTexture` per card kind in `FiveeDecor.cards` (`header`, `inset`, `floating`, `group`); hosts wrap the card's `Surface` in `OrnamentedCard` and put `Modifier.cardTexture` on its inner container. Never draw theme decorations ad hoc in a screen.
  - Geometry is built in `OrnamentBuilder` (runs in `drawWithCache`, only when size or layout direction change); `OrnamentPainter` must not allocate. Vector paths only (a texture may cache a tiny tile bitmap drawn from paths); no image assets.
  - `Behind` ornaments may break out of the card; the space they need is declared in `OrnamentOutset` and reserved by the host. `Front` ornaments reach at most `CardOrnament.MaxInwardReach` (12dp) inside the card, and every host pads its content at least that much, so text is never covered; ornaments take no input, so touch targets are untouched. A figure that wraps an edge (passing over the frame in places and behind the card in others) is split into a `Behind` and a `Front` ornament built from the same geometry, with the same `pivot` and `popStep` so they pop in as one.
  - The entrance pop and ambient motion are off when the system disables animations, and phase 0 is a good static frame. Ambient motion redraws only its own ornament layer.
  - A card may lean (`CardDecoration.tilt`, applied by `OrnamentedCard` as a layer rotation, capped by `CardTilt.maxCornerShift` so long cards barely move) and take the theme's outline (`CardDecoration.shape`); hosts pass `decoration.shape ?: <their default>` to their `Surface`. Ornaments fixed to the card turn with it; those it hangs on set `tilted = false`.
  - `ThemeContrastTest` (WCAG AA, including text over each texture's `ink`) and `CardOrnamentRulesTest` cover every theme and variant automatically.
- Dependencies come only from `gradle/libs.versions.toml`. No version literals in build scripts.
- Tests:
  - Unit tests live in the module they test (`<module>/src/test`, JUnit 4) and cover ViewModels and pure logic.
  - Compose UI tests in `<module>/src/androidTest` use `createComposeRule()`; they must at least compile in `scripts/check.sh`. Instrumented tests that need a device (e.g. `:core:data` opening a database built from the contract DDL) run with `./gradlew :core:data:connectedDebugAndroidTest`.
  - Lint must stay at zero issues without a baseline. Fix the cause; do not add `lint.xml` ignores to get green.

### Module layout and build

```
:app                 application, Koin start-up, navigation shell (NavigationSuiteScaffold + Navigation 3)
:core:model          pure Kotlin/JVM: kotlinx.serialization models of the data contract (body, header, facets, Kind, EntryId)
:core:rules          pure Kotlin/JVM: the 5e rules engine of the character builder (2014 and 2024), on its own domain model
:core:data           Room 3 database (prepackaged asset), DAOs, repositories, DataStore preferences, Koin `dataModule`
:core:render         Compose renderer of body blocks (public entry point `BodyContent`)
:core:ui             theme and shared components, localised labels of kinds
:core:sheet          official character sheet PDFs: semantic fields, per-edition mapping, detection, filling
:feature:{search,browse,detail,favorites,characters,settings}   one screen + ViewModel + route key + Koin module each
```

- Module build files are one-liners: `alias(libs.plugins.fivee.<kind>)`. SDK levels, Kotlin/Java targets (warnings are errors), Compose, Room/KSP, lint (`warningsAsErrors`) and Spotless are configured once in the convention plugins of `android/build-logic/` (`fivee.android.application`, `.library`, `.library.compose`, `.room`, `.feature`, `fivee.jvm.library`, `fivee.root`). Change a setting there, never per module. Namespaces are derived from the Gradle path (`:core:data` -> `io.github.edocap2710.fiveeapp.core.data`).
- Dependency direction: `:app` -> features -> `:core:*`; features never depend on each other (cross-feature navigation goes through callbacks wired in `:app`); `:core:model` and `:core:rules` depend on nothing. `:core:data` hides Room behind repository interfaces; no Room type leaves the module.
- Dependency injection: **Koin** (plain DSL, no code generation). Each module exposes one `val xxxModule = module { ... }`; `:app` lists them in `FiveeApplication`. Chosen over Hilt because it adds no KSP/kapt pass to the feature modules (so parallel work on separate modules rebuilds less and avoids another processor on AGP 9 built-in Kotlin), needs no `@HiltAndroidApp`/`@AndroidEntryPoint` coupling to the app module, and is enough for a constructor-injection-only graph. The price is that a missing binding fails at run time, not compile time; keep graphs shallow and exercise each ViewModel from its screen. Manual DI was rejected because every new feature would edit one shared container.
- Navigation: Navigation 3. Each feature exposes a `@Serializable ... : NavKey` and `fun EntryProviderScope<NavKey>.xxxEntry(...)`; `:app` owns one back stack per top-level destination. Window-size-dependent chrome (bar/rail) lives in `:app`; list-detail panes belong to the feature that shows them (`material3-adaptive`, `adaptive-navigation3`).
- Room 3 (`androidx.room3`): schemas are exported to `core/data/schemas/` and committed; a schema change bumps `SCHEMA_VERSION` and the pipeline in the same change. The content database is read-only and opened with `BundledSQLiteDriver`; before Room opens it, `PrepackagedDatabaseInstaller` puts the newest of the installed file, a staged download (`5e.sqlite.staged`) and the bundled asset `databases/5e.sqlite.zst` (decompressed while copying) into place (highest `build_id` wins, contract §8.2), and Room validates the file on first open. The asset is generated by the pipeline and gitignored; without it the app compiles, starts and shows an empty state.
- Rules engine (`:core:rules`): the universal rules (modifiers, proficiency bonus, score generation, slot tables, AC, HP, carrying capacity) are code, for both editions; per-book content (classes, species, backgrounds, feats, items) reaches it as `RulesCatalog` definitions mapped from the database, never as JSON or Room types. A character is a `CharacterLog` of decisions, and `RulesEngine.evaluate` recomputes the sheet with typed `RulesProblem`s and `PendingDecision`s; an illegal log never throws. A feature changes computed numbers only through `CuratedEffects.registry`, keyed by a stable `FeatureId`; any other feature is text, and the player can `Override` any computed value.
- Data updates (`:core:data`, package `update`): `DataUpdater` holds every §8.2 rule as plain Kotlin with injected HTTP, codec and SQLite checks, so the rules are unit-tested on the JVM; WorkManager only schedules it. A verified download is only staged: it is applied at the next start (Settings offers a restart), never swapped under an open Room instance. zstd is decoded with zstd-jni (`@aar`, the reference C library over JNI): pure-Java decoders need `sun.misc.Unsafe` or Java 22 FFM, which Android does not offer reliably. Debug builds read an API base URL override from `files/update-api-base-url.txt` (see `ApiBaseUrl.kt` in `src/debug`) to test against a local fake release server.
- User data (favorites, collections, characters) lives in a second, normal Room database `user.sqlite` (`UserDatabase`, its own exported schema under `core/data/schemas/`), never in the content database, so content updates cannot touch it. It stores entry ids (contract §2.3), never `pk`, and has no foreign key into the content database; ids missing after an update are shown as unavailable. A schema change bumps `USER_SCHEMA_VERSION` and adds a `Migration` to `USER_MIGRATIONS`: no destructive fallback, the data cannot be rebuilt.
- Backup: Auto Backup and device transfer copy only what the user created, listed as `<include>` rules in `app/src/main/res/xml/backup_rules.xml` (API 26-30) and `data_extraction_rules.xml` (API 31+): `user.sqlite` with its `-wal` file, and the DataStore files in `files/datastore/`. The content database and anything the updater writes stay out (they are rebuilt from the APK or downloaded again). A new user-data file must be added to both files; temporary or re-downloadable files go to `noBackupFilesDir` or `cacheDir`.
- Character rules from content (`:core:data`, package `rules`): `CharacterRulesLoader` turns a `CharacterLog` into `CharacterRules`: the engine's catalog of what the log refers to, the curated effects of those entries, and the `ChoiceSpec`s the character is offered. It reads only the headers of the entries involved, and lists pools with the same merged queries as the browse lists. Choice ids are `<entry id>#<path>` and are stored in characters: never change how a path is built. What upstream gives only as prose is curated by entry id: `CuratedFeatures` (features with a computed effect) `CuratedGrants` (proficiencies and picks of features at any level) and `CuratedSwaps` (what a level up may replace). Classes are mapped level by level: every `ChoiceSpec` has the character `level` that brings it, class spells are limited to what that class casts alone, and prerequisites are checked against the character at that level. A replacement is a pair of choices, `#swap:<what>:<level>:out` and `:in`; the original pick stays in the log and is listed in `ChoiceSpec.replaced`, so read what a character still has from `CharacterRules.heldPicks` or `knownSpells`, not from the raw picks. A feat taken at an Ability Score Improvement keeps its picks in that decision, under `<class id>#feat:<class level>:<path>`. Tests run on real pipeline output in `src/test/resources/rules/`; `LevelTwentyTest` plays every class from 1 to 20.
- Characters (`:core:data`, package `character`): a character is stored as a versioned JSON `CharacterDocument` of its decision log plus the names of its entries. Computed values are never stored. New fields are optional; a change of meaning bumps `CURRENT_VERSION` and converts older versions in `decode`. A document of a newer version is listed but not opened, never rewritten.
- Character sheet: `CharacterSheetLoader` (`:core:data`, package `sheet`) lays an evaluated character out as a `CharacterSheetModel`: names, formatted numbers, rows of attacks, spells and features, without any UI. The in-app sheet (`:feature:characters`, package `sheet`) only renders it, and the official PDF is to be filled from it: compute or format a value there, never in a composable. A `SheetNumber` carries its `StatKey`, the shown value and the computed one; a correction by hand is saved as at most one `Decision.Override` per key. Entry names stay in English; abilities, skills and the like stay typed in the model and are named by whoever shows them.
- Builder (`:feature:characters`): the draft is a `CharacterLog`; every pick edits it and everything shown is recomputed from it. Picks whose choice is no longer offered are dropped; a picked option that is no longer offered stays visible with its problem until the player takes it back. The same view model edits the whole character or one level (`BuilderUiState.level`): gaining a level appends it to the log and opens its steps, and taking the last one back goes through `LogResolver.withoutLastLevel`. A saved character opens at a given decision with `BuilderStart`.
- Official sheets (`:core:sheet`): the user imports the blank WotC PDF (never bundled, never committed); the app fills it. Everything but the PDF I/O is plain Kotlin tested on the JVM: `SheetField` names a box by meaning, each `SheetTemplate` (`Sheet2014`, `Sheet2024`) maps every AcroForm field of its sheet to a target or lists it as ignored (checked against the committed field inventories in `src/test/resources/sheets/`), `SheetDetector` recognises a sheet from its field names and `SheetComposer` lays text out. `pdf/PdfSheetFiller` (PdfBox-Android, without BouncyCastle) writes our own appearance streams so every viewer shows the same result. `OfficialSheetFillTest` fills the real sheets on a device when they are pushed to the test app's `files/sheets/`.

## Git

- Commit subject: English, imperative mood, at most 72 characters, no trailing period ("Add spell list screen", not "Added..."). Add a body for the why when it is not obvious.
- Small, focused commits; formatting-only changes are separate from behaviour changes.
- Author is the existing git config. No AI attribution of any kind (`Co-Authored-By`, "Generated with ...") in commits or PR descriptions.
- Do not commit local-only files (`CLAUDE.md`, `docs/PROJECT.md`), downloaded data, caches, screenshots or build output.
- `scripts/check.sh` must pass before every push and in CI.
- A change a user would notice adds a line to the next version's section of `CHANGELOG.md` (create `## <next version>` at the top if missing), in plain user-facing words: what they can now do or see, not how it was built. The Release workflow publishes that section as the release notes and refuses a version without one. Do not mention what is expected anyway, such as an update installing over the previous version; say so only when it does not hold.
