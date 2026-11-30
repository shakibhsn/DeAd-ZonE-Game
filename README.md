# Dead Zone

**A side-scrolling zombie survival game for the desktop, written in Java and JavaFX.**
Scavenge limited ammo, fight five kinds of zombies, take down bosses, complete missions, unlock badges and climb your own local leaderboard, all in a dark pixel-art apocalypse.

![Main menu](docs/screenshots/menu.png)

| | |
|---|---|
| ![Dark Forest](docs/screenshots/stage2_forest.png) | ![Underground](docs/screenshots/stage4_underground.png) |
| ![Last Stand](docs/screenshots/stage6_last_stand.png) | ![Campaign HUD](docs/screenshots/campaign_hud.png) |
| ![Stage select](docs/screenshots/campaign_select.png) | ![Victory](docs/screenshots/victory.png) |

| | |
|---|---|
| ![Gameplay HUD](docs/screenshots/hud.png) | ![Boss fight](docs/screenshots/boss.png) |
| ![Player profile](docs/screenshots/profile.png) | ![Game over](docs/screenshots/gameover.png) |

## Contents

- [Features](#features)
- [Download and play](#download-and-play)
- [Controls](#controls)
- [How the game works](#how-the-game-works)
- [Build from source](#build-from-source)
- [Create a release to share](#create-a-release-to-share)
- [Where your data is saved](#where-your-data-is-saved)
- [Project structure](#project-structure)
- [Testing](#testing)
- [Troubleshooting](#troubleshooting)
- [Credits and licensing](#credits-and-licensing)

## Features

- **Five zombie types with their own AI and attack animations:** Walker, Runner (pounces), Tank (slams), Spitter (keeps its distance and spits acid) and a **Boss** with charge and stomp attacks that enrages at half health.
- **Four weapons with real trade-offs:** Pistol, Shotgun, SMG (automatic, spread grows as you keep firing) and Rifle (slow, hard-hitting, pierces two zombies). Ammo is **limited**: shared per ammo type, with a hard cap, and no free reloads.
- **Loot:** zombie drops, ammo crates, hidden supply boxes, health packs and weapon pickups.
- **Two modes:** Endless Survival (waves and bosses every fifth wave) and a six-stage **Campaign** with objectives, keys, generators, stars and a three-phase final boss.
- **Missions and achievements:** five mission chains (kills, survival time, ammo collected, boss kills, map exploration) that pay bonus score, plus 14 permanent badges.
- **Player profile:** name, personal bests (score, survival time, wave), total zombies killed, games played, play time, and your last 20 games.
- **Local top-10 leaderboard**, sorted by score and saved between sessions.
- **Polished presentation:** animated main menu, pixel-art HUD with a weapon inventory bar, pause and game-over screens, settings (music and sound volume, screen shake, difficulty), three music tracks (menu, game, boss) and 34 sound effects.
- **Responsive controls:** coyote time, jump buffering, variable jump height, recoil, muzzle flash and screen shake.

## Download and play

**Players (no Java needed):**

1. Download `DeadZone-<version>-windows.zip` from the [Releases](../../releases) page, or from whoever shared it with you.
2. Extract the zip anywhere.
3. Double-click `DeadZone\DeadZone.exe`.

The game ships with its own Java runtime. Windows may show a "SmartScreen" warning for an unsigned app: choose **More info > Run anyway**.

**Developers:** see [Build from source](#build-from-source).

## Controls

| Key | Action |
|---|---|
| `A` / `D` or arrow keys | Move (hold `Shift` to run) |
| `Space` / `W` | Jump (hold for a higher jump) |
| Mouse | Aim |
| Left click | Shoot (hold to fire the SMG automatically) |
| `R` | Reload (needs reserve ammo) |
| `F` or right click | Melee (needs no ammo) |
| `1`-`4`, `Q`, mouse wheel | Switch weapon |
| `E` | Open ammo crates and supply boxes |
| `U` | Upgrade the current weapon (needs an Upgrade Kit) |
| `H` | Show or hide the mission list |
| `Esc` / `P` | Pause |
| `M` | Mute |

## How the game works

### Campaign mode

Pick **CAMPAIGN** in the main menu for six hand-built stages. Endless Survival (`START GAME`) is unchanged.

| # | Stage | Environment | Objectives (then reach the exit) |
|---|---|---|---|
| 1 | The Fallen City | Ruined streets | Collect 3 survival supplies |
| 2 | The Dark Forest | Pine forest, fog | Find the hidden key, collect 2 supplies |
| 3 | The Silent Hospital | Corridors, flickering lights | Find the keycard, defeat 2 Spitters |
| 4 | The Underground | Pitch dark tunnel, torch light | Activate 2 generators, survive 60 s |
| 5 | The Dead Factory | Girders, gears, fire barrels | Activate 3 generators, defeat 2 Tanks |
| 6 | The Last Stand | Burning city arena | Defeat THE WARDEN, then escape |

- Every stage has its own background, tiles, obstacles, lighting, zombie ambush points, ammo crates and hidden supply boxes.
- The exit door is **locked (red)** until every objective is done, then turns **green**. The objectives checklist, the exit arrow and the stage progress bar are shown in the HUD.
- Walk into supply caches and keys to collect them; press `E` next to a generator to start it.
- Finish a stage to unlock the next. Completed stages can be replayed. You earn up to 3 stars per stage: 1 for finishing, +1 for finishing with 50+ health, +1 for beating the par time.
- Starting weapons grow with the campaign: pistol (stages 1-2), + shotgun (3), + SMG (5), + rifle (6). Ammo is always limited.
- **THE WARDEN** (final boss) has three phases: charge and stomp; then it calls minions and moves faster; then acid spit volleys and double shockwaves.
- Progress (unlocked stages, stars, best score and time per stage) is saved locally. Campaign games do not touch your Endless leaderboard or personal bests.

### Loot and upgrades

- **Armor** absorbs 60% of incoming damage until it runs out (max 50). **Adrenaline** gives +25% run speed for 10 s.
- **Upgrade Kit** (rare, from supply boxes and bosses): press `U` to upgrade the current weapon: level 1 bigger magazine and faster reload, level 2 faster fire rate, level 3 +1 damage per bullet.
- Ammo crates give more on Easy and less on Hard. Reserves stay capped, and reloading never creates ammo.

### Zombies

| Zombie | Health | Speed | Damage | Behaviour |
|---|---|---|---|---|
| Walker | 3 | 75 | 12 | Walks straight at you and swipes |
| Runner | 2 | 165 | 9 | Crouches, then pounces from a distance |
| Tank | 9 | 55 | 26 | Slow and tough, slams the ground, resists knockback |
| Spitter | 4 | 60 | 8 (spit 10) | Keeps 210-400 px away and spits acid in an arc; jump to dodge |
| Boss | 36 | 70 | 30 | Charges, then recovers; stomps with a shockwave you can jump over; enrages below 50% health |

Spawning is balanced by wave: Runners from wave 2, Spitters from wave 3, Tanks from wave 4 (each type is capped), and a Boss on waves 5, 10, 15 and so on, each with more health than the last. Zombies spawn off-screen on either side.

### Weapons and ammo

| Slot | Weapon | Magazine | Damage | Fire interval | Reload | Notes |
|---|---|---|---|---|---|---|
| 1 | Pistol | 12 | 1 | 0.26 s | 1.1 s | Starting weapon |
| 2 | Shotgun | 6 | 1 x 7 pellets | 0.80 s | 2.0 s | Short range, heavy recoil |
| 3 | SMG | 30 | 1 | 0.085 s | 1.7 s | Automatic; spread grows while firing |
| 4 | Rifle | 5 | 3 | 0.70 s | 2.4 s | Accurate; bullets pierce 2 zombies |

You start with only the pistol. Find the others in supply boxes, or as rare drops from Tanks, Spitters and bosses. Reserve ammo is shared by weapon type (the pistol and SMG both use 9mm) and is capped (9mm 90, shells 36, 7.62mm 30). Pickups are left on the ground if your reserve is full.

### Missions and achievements

Each mission chain has several tiers; finishing one pays bonus score and unlocks the next. Progress resets every game, while the 14 achievement badges are permanent and appear in the Achievements screen.

### Score

`score = zombie points + survival seconds x 2 + mission and badge bonuses`

## Build from source

**Requirements:** JDK 21 or newer. Maven 3.9+ is optional (the release script below does not need it).

```bash
# run the game
mvn javafx:run

# build a single runnable jar for your OS (target/DeadZone.jar)
mvn package
java -jar target/DeadZone.jar
```

Without Maven, compile with `javac` and the JavaFX jars from Maven Central (see `scripts/build-release.ps1` for the exact commands).

> The jar contains the JavaFX native libraries for the operating system it was built on. Build on each OS you want to support.

## Create a release to share

### Windows (recommended): self-contained app, no Java needed by the player

```powershell
powershell -ExecutionPolicy Bypass -File scripts\build-release.ps1
```

This compiles the game, runs `jpackage`, and creates:

- `dist\DeadZone\DeadZone.exe`: the runnable app with a bundled Java runtime
- `dist\DeadZone-<version>-windows.zip`: **the file to send to other people**

Add `-Version 1.2.0` to set the version and `-Installer` to also build a Windows installer (needs the [WiX Toolset](https://wixtoolset.org/) installed).

### macOS / Linux

Build the jar with `mvn package`, then run `jpackage` on that OS:

```bash
jpackage --type app-image --name DeadZone --input target --main-jar DeadZone.jar \
         --main-class com.deadzone.Launcher --dest dist \
         --add-modules java.base,java.desktop,java.logging,java.prefs,java.xml,java.management,jdk.unsupported
```

### Publishing on GitHub

1. Test the zip on a clean machine (or a different user account).
2. On GitHub open **Releases > Draft a new release**, create a tag such as `v1.0.0`, and drag `DeadZone-1.0.0-windows.zip` into the release.
3. Do **not** commit `dist/` or `build/`; they are in `.gitignore`.

## Where your data is saved

Settings, profile, leaderboard, history and achievements use **Java Preferences**, written to disk immediately after every change.

| OS | Location |
|---|---|
| Windows | Registry: `HKEY_CURRENT_USER\Software\JavaSoft\Prefs\deadzone\sidescroller` |
| macOS | `~/Library/Preferences/com.apple.java.util.prefs.plist` |
| Linux | `~/.java/.userPrefs/deadzone/sidescroller/` |

To reset everything, delete that key or folder while the game is closed.

## Project structure

```
src/main/java/com/deadzone/
  Launcher, Main         entry point, window, game loop, state changes
  Game, Level, Camera    rules, map and scrolling
  Campaign, StageTheme, StageGoals, StageItem   campaign stages, environments, objectives and world items
  Player, Zombie, Spit   entities and AI
  WeaponType, WeaponState, AmmoType, AmmoPool, Bullet, Pickup, LootBox   weapons, ammo and loot
  Stat, MissionTracker, Achievements     missions and badges
  Profile, Leaderboard, Settings         saved data
  Hud, Ui, MenuBackdrop                  all presentation
  SoundManager                           sound effects and music
src/main/resources/      images, sounds, style.css
src/test/java/           automated tests (see below)
tools/AudioGenerator.java   generates all new sound and music
scripts/                 build and test scripts
```

Weapons are data-driven: to add one, add a line to `WeaponType` (see the instructions at the top of that file).

## Testing

The tests run the real game logic headlessly, with no window and no mouse needed, and use a separate preferences node so they never touch your save data.

```powershell
powershell -ExecutionPolicy Bypass -File scripts\run-tests.ps1
```

| Suite | What it covers |
|---|---|
| `Phase1Test` | Movement, jumping, direction changes, recoil, bullet collision, damage and screen shake |
| `Phase2Test` | All five zombie types, AI behaviours, spawn balance, boss encounters |
| `Phase3Test` | Every weapon, ammo limits, reloading, loot drops, crates |
| `Phase5Test` | Missions, achievements, persistence across restarts |
| `Phase6Test` | Every UI button, settings, music, and the sound hooks |
| `Phase7Test` | Profile, personal bests, leaderboard sorting, history, persistence across restarts |
| `FixesTest`, `CombatFxTest` | Emergency crates, pause/mute audio, per-difficulty leaderboards; combat animations and effects |
| `CampaignTest`, `StageTest`, `ObjectiveTest`, `BossAiTest`, `MapTest` | Campaign flow and saves, the six environments (walk-through to the exit), objectives, loot, upgrades, stars, boss phases |
| `StressTest` | Random play for many simulated minutes: invariants, memory and speed |

## Troubleshooting

- **No sound:** check the volume sliders and the mute state (`M`); JavaFX media needs a working audio device.
- **The window does not open on Linux:** install GTK 3 and the libraries JavaFX needs (`libgtk-3-0`, `libgl1`).
- **"JavaFX runtime components are missing":** start the game through `com.deadzone.Launcher`, or use `mvn javafx:run` / the packaged app.
- **Smoothness:** the game targets 60 fps. If it stutters, close other heavy programs.

## Credits and licensing

- **Code and art:** created for this project.
- **Audio:** every sound effect and music track is original and synthesized by code in [`tools/AudioGenerator.java`](tools/AudioGenerator.java) (plus a few earlier generated effects); there are no third-party recordings. The generator and its output are released as CC0 / public domain.
- **Built with** [OpenJFX](https://openjfx.io/) (GPL v2 with Classpath Exception).
- **License:** no license has been chosen for this repository yet. Until one is added, all rights are reserved by the author.

