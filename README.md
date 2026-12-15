# 5e.app

Android app for phones and tablets that brings [5e.tools](https://5e.tools/) content offline, with a mobile-first interface: fast search, readable cards and nothing a phone doesn't need.

**[Download the latest version](https://github.com/EdoCap2710/5e.app/releases/latest)** (signed APK, Android 8.0 or newer). [CHANGELOG.md](CHANGELOG.md) lists what changed in each release.

## Screenshots

The same screens in a plain theme and in three of the decorated ones; every theme has a light and a dark version.

| Classic | Wyrm | Underdark | Tavern Board |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/classic-home.webp" width="200" alt="Home screen in the Classic theme"> | <img src="docs/images/wyrm-home.webp" width="200" alt="Home screen in the Wyrm theme"> | <img src="docs/images/underdark-home.webp" width="200" alt="Home screen in the Underdark theme"> | <img src="docs/images/tavern-home.webp" width="200" alt="Home screen in the Tavern Board theme"> |
| <img src="docs/images/classic-sheet.webp" width="200" alt="Character sheet in the Classic theme"> | <img src="docs/images/wyrm-sheet.webp" width="200" alt="Character sheet in the Wyrm theme"> | <img src="docs/images/underdark-sheet.webp" width="200" alt="Character sheet in the Underdark theme"> | <img src="docs/images/tavern-sheet.webp" width="200" alt="Character sheet in the Tavern Board theme"> |

## Features

- **Fully offline:** about 20,000 entries ship with the app, and the data updates itself when a new 5e.tools version is released.
- **Global search** across spells, monsters, items, classes, species, backgrounds, feats and rules, with filters for each category.
- **Phones and tablets:** list → detail on phones, side-by-side panes on tablets.
- **2024 or 2014 rules:** pick an edition and your books; entries with the same name are a single page where you can switch version.
- **Subclasses in the class page:** choose one and its features appear at their levels.
- **Quick links:** tap a condition or spell mentioned in the text to open a preview without leaving the page.
- **Tappable dice:** tap `2d6+3` and get the roll.
- **Character builder:** create a 2014 or 2024 character step by step and level it up to 20, with multiclassing, spells and class options. The sheet is worked out for you, every number can be corrected, and it can be exported to the official character sheet PDF.
- **Favorites and collections** for your sessions.
- **Images and monster tokens,** loaded when you are online.
- **Six themes** in light and dark, some with drawn decorations, such as a dragon coiled around the cards.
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

## Legal and credits

Hobby project for personal use, not affiliated with 5e.tools or Wizards of the Coast. D&D content belongs to its respective owners; this repo contains only code, data is downloaded from the public source.

Built with Claude.
