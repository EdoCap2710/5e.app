# 5e.app

Android app for phones and tablets that brings [5e.tools](https://5e.tools/) content offline, with a mobile-first interface: fast search, readable cards and nothing a phone doesn't need.

> **Status:** version 1.1 — every planned category is in the app (about 20,000 entries), with global search, per-category filters, 2024/2014 edition and book selection, link previews, tappable dice, favorites and collections, images and monster tokens, and six themes in light and dark, on phones and tablets. A daily GitHub Action publishes a new data release when 5etools-src changes, and the app downloads, verifies and installs it by itself. The signed APK is attached to each version release; [CHANGELOG.md](CHANGELOG.md) lists what changed in each one.

## Planned features

- **Fully offline:** data ships with the app and updates itself when a new 5e.tools version is released.
- **Global search** across spells, monsters, items, classes, species, backgrounds, feats and rules.
- **Phones and tablets:** list → detail on phones, side-by-side panes on tablets.
- **2024 or 2014 rules:** pick an edition and reprinted entries show up only once.
- **Quick links:** tap a condition or spell mentioned in the text to open a preview without leaving the page.
- **Tappable dice:** tap `2d6+3` and get the roll.
- **Favorites and collections** for characters and sessions.
- **Five languages:** the app's interface in English, Italian, French, German or Spanish, picked in Settings; the rules content stays in English, as on 5e.tools.

Compared to the website there are no Roll20/Foundry integrations, homebrew and conversion tools, or full adventure and book text.

## How it works

```
5etools-src (GitHub) ──▶ Python pipeline ──▶ SQLite database ──▶ Android app
                         (daily GitHub         (this repo's        (bundled in the APK
                          Action)               Releases)           + updates)
```

Data comes from the public mirror [5etools-mirror-3/5etools-src](https://github.com/5etools-mirror-3/5etools-src). A GitHub Action checks daily for a new version, converts it into a compact database and publishes it in the Releases; the app downloads it and uses it without network.

| Part | Technology |
|---|---|
| Data pipeline | Python, uv, SQLite (FTS) |
| App | Kotlin, Jetpack Compose, Material 3, Room |
| Automation | GitHub Actions |

## Roadmap

- [x] **Phase 0 — Setup:** repo layout, Android project, CI builds
- [x] **Phase 1 — Pipeline basics:** database with spells and conditions
- [x] **Phase 2 — App basics:** search, list and detail, phone/tablet layout
- [x] **Phase 3 — Content:** monsters, items, classes, species, backgrounds, feats, rules
- [x] **Phase 4 — Experience:** filters, edition choice, link previews, dice, favorites
- [x] **Phase 5 — Automatic data updates:** daily data releases, in-app download and install
- [x] **Phase 6 — Polish:** images, six themes, icon, performance, signed release APK

## Development

```
android/    Android app (Kotlin, Compose): app, core/*, feature/* modules
pipeline/   data conversion (Python, uv)
docs/       data format contract and coding standards
scripts/    check.sh: every lint, type check and test in one command
```

Run `scripts/check.sh` before committing; CI runs the same checks.

**App** — requires Android Studio (or the Android SDK with JDK 21):

```bash
cd pipeline && uv run fivee build        # generate the bundled database first
cd ../android && ./gradlew assembleDebug # APK in app/build/outputs/apk/debug/
```

**Pipeline:**

```bash
cd pipeline && uv run pytest
uv run fivee upstream-version             # latest 5etools-src version
uv run fivee build                        # build the database and release files into pipeline/build/ (+ the app asset)
uv run fivee verify                       # publish gates on the last build
```

Every push to `main` builds the APK and runs the pipeline tests with GitHub Actions; the debug APK can be downloaded from the artifacts of the **App** workflow.
The **Data** workflow builds the database daily and publishes it as a GitHub Release (`data-s<schema>-<upstream tag>-<build id>`), the source of the in-app data updates.

## Legal

Hobby project for personal use, not affiliated with 5e.tools or Wizards of the Coast. D&D content belongs to its respective owners; this repo contains only code, data is downloaded from the public source.
