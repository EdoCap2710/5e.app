# 5e.app

An Android app for reading [5e.tools](https://5e.tools/) content offline, on phones and tablets. It also builds D&D characters and fills in their official sheet.

**[Download the latest version](https://github.com/EdoCap2710/5e.app/releases/latest)** (APK, Android 8.0 or newer)

## Screenshots

The home screen and a character sheet in the plain theme and in three decorated ones. Every theme has a light and a dark version.

| Classic | Wyrm | Underdark | Tavern Board |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/classic-home.webp" width="200" alt="Home screen in the Classic theme"> | <img src="docs/images/wyrm-home.webp" width="200" alt="Home screen in the Wyrm theme"> | <img src="docs/images/underdark-home.webp" width="200" alt="Home screen in the Underdark theme"> | <img src="docs/images/tavern-home.webp" width="200" alt="Home screen in the Tavern Board theme"> |
| <img src="docs/images/classic-sheet.webp" width="200" alt="Character sheet in the Classic theme"> | <img src="docs/images/wyrm-sheet.webp" width="200" alt="Character sheet in the Wyrm theme"> | <img src="docs/images/underdark-sheet.webp" width="200" alt="Character sheet in the Underdark theme"> | <img src="docs/images/tavern-sheet.webp" width="200" alt="Character sheet in the Tavern Board theme"> |

## Features

- About 20,000 entries ship with the app and work offline. When 5e.tools releases new data, the app downloads it by itself.
- One search covers spells, monsters, items, classes, species, backgrounds, feats and rules. Each category also has its own filters and can be sorted, for example monsters by challenge rating.
- You choose between the 2014 and 2024 rules and which books to show, one by one or with a preset, from the top of any list. Entries with the same name share one page, where you can switch version.
- Pick a subclass on a class page and its features appear at their levels.
- Tap a condition or a spell in the text for a preview, or dice like `2d6+3` to roll them.
- Favorites can be grouped into collections, for example one per session.
- On tablets, the list and the entry sit side by side.
- Images and monster tokens load when you are online.
- There are six themes. Some are drawn, like the one with a dragon coiled around the cards.
- The interface is in English, Italian, French, German and Spanish. The rules stay in English, as on 5e.tools.

### Character builder

Create a 2014 or 2024 character step by step and level it up to 20, multiclassing included. At each level the app asks only for what that level brings, such as spells, a subclass or a feat, and every option says what it does before you pick it.

The app calculates the sheet from your choices and from the items you wear, wield and are attuned to, and you can correct its numbers by hand. It rolls your attacks and keeps count of what you spend, from spell slots to Superiority Dice, until you rest. There is room for a portrait, personality and backstory, with suggestions from the backgrounds that have them, and names to pick from for every species.

You can also export the character to the official sheet: download the blank PDF from Wizards of the Coast once, and the app fills it in.

### What is left out

Compared to the website there are no Roll20/Foundry integrations, homebrew and conversion tools, or full adventure and book text.

## Coming soon…

- Play mode for characters: track hit points and conditions.
- Encounters and initiative for the DM: pick the monsters, check the difficulty and run the fight.
- Rollable tables: tap the die and the app highlights the result.

## How it works

```
5etools-src (GitHub) ──▶ Python pipeline ──▶ SQLite database ──▶ Android app
                         (daily GitHub         (this repo's        (bundled in the APK
                          Action)               Releases)           + updates)
```

The data comes from the public mirror [5etools-mirror-3/5etools-src](https://github.com/5etools-mirror-3/5etools-src). Once a day a GitHub Action looks for a new version, converts it into a database and publishes it in this repo's Releases, where the app finds it.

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

**App** (requires Android Studio, or the Android SDK with JDK 21):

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

GitHub Actions builds the APK and runs the tests on pushes to `main`. The debug APK is in the artifacts of the **App** workflow. The **Data** workflow publishes the database as a release named `data-s<schema>-<upstream tag>-<build id>`.

## Legal and credits

This is a hobby project for personal use, not affiliated with 5e.tools or Wizards of the Coast. D&D content belongs to its respective owners. The repo does not contain the data, which is downloaded from the public source.

Built with Claude.
