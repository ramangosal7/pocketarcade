# 🎮 Pocket Arcade

A tiny **offline, ad-free Android arcade** with two classic board games —
**Ludo** and **Snake & Ladder** — built for local hot-seat play on a single
phone. Pure Java + Android SDK build-tools: **no Gradle, no frameworks, no
external game libraries, no internet permission.**

> Everything runs on-device. No accounts, no ads, no tracking. Perfect for
> passing one phone around at home.

## ⬇️ Download & install

[![Latest release](https://img.shields.io/github/v/release/ramangosal7/pocketarcade?style=for-the-badge&label=download&color=26A69A)](https://github.com/ramangosal7/pocketarcade/releases/latest)

**[📦 Get the latest version](https://github.com/ramangosal7/pocketarcade/releases/latest)** —
this link always points at the newest tagged release, so it never goes stale.
Download `PocketArcade.apk`, copy it to your phone, tap it, and allow
"install from unknown sources" when asked.

- All releases: [releases page](https://github.com/ramangosal7/pocketarcade/releases)
- Bleeding-edge build from `main`: [latest pre-release](https://github.com/ramangosal7/pocketarcade/releases/tag/latest)
- Found a bug or have an idea? [Open an issue](https://github.com/ramangosal7/pocketarcade/issues)

> Every release is built automatically by GitHub Actions and signed with the
> project keystore, so update installs cleanly over the previous version.
> Builds are gated by the [engine test suite](tests/) — 31 rule checks plus
> hundreds of simulated games must pass before any APK is built or released.

## Screenshots

| Main menu | Ludo |
|---|---|
| ![Menu](docs/menu.png) | ![Ludo](docs/ludo.png) |

| Board styles | Snake & Ladder |
|---|---|
| ![Board styles](docs/board-style.png) | ![Snake & Ladder](docs/snake-ladder.png) |

| Win screen |
|---|
| ![Win](docs/win-screen.png) |

## Games

Pick a game from the main menu, then the number of players (2/3/4) and — for
Snake & Ladder — the board layout.

### 🎲 Ludo
- Standard Ludo rules: roll a **6** to leave the yard, **extra turn** on a 6,
  **three 6s in a row forfeits** the turn
- **Capture** opponents on normal cells; **safe cells** (start + stars) protect
- Tokens must reach the **exact center** to finish
- Chess-pawn tokens, one style per player color
- **Auto-move** when only one token can move (Ludo King convenience)

### 🐍 Snake & Ladder
- 10×10 serpentine board (1–100), exact landing on 100 to win,
  overshoot stays put, a 6 gives an extra turn
- **4 board layouts**:
  - **Classic** — traditional 9 ladders / 9 snakes
  - **Fast Track** — 12 ladders, 5 gentle snakes (quick games)
  - **Snake Nest** — 13 snakes, 5 ladders (brutal!)
  - **Random** — fresh randomly generated layout every game

## Features

- **Animations**: step-by-step token movement, dice tumble, capture pop,
  ladder climb / snake slide effects, entrance fades
- **Sounds** (synthesized WAVs, SoundPool): UI click, dice rattle, token
  taps, capture whoosh, win fanfare, ladder & snake cues
- **Win screen**: trophy + falling confetti, "Play Again" with the same
  settings, or straight back to the menu
- **Back navigation everywhere**: on-screen arrows, in-game "← Menu" bar,
  and hardware-back stepping through screens
- **Modern UI**: gradient screens, rounded buttons, player chips with live
  scores, active-player glow

## Build (no Gradle needed)

Requires: JDK 17+, Android SDK build-tools 36.0.0, platform `android-34`.

```bash
./build.sh          # icon + sounds + aapt2 + javac + d8 + sign
# → build/PocketArcade.apk
```

Install:

```bash
adb install build/PocketArcade.apk
```

Or copy `PocketArcade.apk` to the phone and open it (allow "install from
unknown sources"). The build signs itself with a local debug keystore
(`tools/debug.keystore`, auto-generated, git-ignored) — fine for sideloading,
not for a store listing.

## Project layout

```
app/src/main/
  AndroidManifest.xml
  java/io/github/ramangosal7/pocketarcade/
    MainActivity.java   # menu, screens, dice flow, turn management, win screen
    LudoView.java       # custom Canvas Ludo board + touch + animation
    SnakeView.java      # custom Canvas Snake & Ladder board + animation
    Game.java           # Ludo rules (captures, safe cells, win)
    SnakeGame.java      # Snake & Ladder rules (layouts, ladders/snakes, win)
    DiceView.java       # animated dice face with pips
    SoundManager.java   # SoundPool-backed sound effects
  res/raw/              # generated .wav sound effects
  res/                  # strings, launcher icon
tools/make_icon.py      # generates the launcher icon (stdlib only)
tools/make_sounds.py    # synthesizes the .wav sound effects (stdlib only)
build.sh                # aapt2 + javac + d8 + apksigner pipeline
```

## Roadmap ideas

- More board layouts / themes
- More classic games (Carrom board, memory match…)
- Online play is deliberately **out of scope** — this stays offline.

## Dependencies

**Runtime: none.** This app uses only the bare Android framework
(`Activity`, `Canvas`, `SoundPool`) — no AndroidX, no game engines, no
third-party libraries. That's why the APK is ~217 KB.

Build-time toolchain (all standard, nothing vendored):

| Tool | Used for | Version |
|---|---|---|
| JDK 17+ | `javac` compilation | any 17+ |
| Android SDK build-tools | `aapt2`, `d8`, `zipalign`, `apksigner` | 36.0.0 (auto-detected) |
| Android SDK platform | compile classpath | android-34+ (auto-detected) |
| Python 3 (stdlib only) | icon + sound synthesis in `tools/` | any recent |

No `package.json`, no `build.gradle`, no lockfiles — `build.sh` is the
entire build system.

## License

MIT — see [LICENSE](LICENSE). Free to use, modify, and distribute.