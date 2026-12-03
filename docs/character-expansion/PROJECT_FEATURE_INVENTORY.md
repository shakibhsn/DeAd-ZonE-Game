# Project Feature Inventory (verified in source, 2026-12-03)

Method: every row below was checked in the actual source (class/line referenced), not taken from README.
Legend: **V** = verified in code, **P** = partial, **M** = missing. Risk = risk of modifying that area.

## Structure
- Single package `com.deadzone`, 36 classes in `src/main/java/com/deadzone/` (no sub-packages). JavaFX 21, Java 21.
- Build: Maven (`pom.xml`, shade + javafx plugins; **Maven is not installed on this machine, never run here**).
  Local build/test without Maven: `scripts/build-release.ps1`, `scripts/run-tests.ps1`.
- Rendering: one JavaFX `Canvas` (immediate mode), `Game.draw()` + static `Hud.draw()`. UI screens are JavaFX `VBox` panes in `Ui.java` styled by `style.css`.
- Assets: `src/main/resources/images` (110 PNG), `sounds`. Loaded lazily and cached in a `HashMap` by `Assets.image(name)`.

## Inventory
| Area | Status | Where (verified) | Notes | Mod. risk |
|---|---|---|---|---|
| Player | V | `Player.java` (594 lines, extends `Entity`) | One class. Hitbox 30x66. Stats are `static final` constants (WALK 260, RUN 400, JUMP 760...). **No concept of "character"**. | High |
| Player health/armor | V | `Player.takeDamage/heal/addArmor`, `Config.PLAYER_MAX_HEALTH=100`, armor cap 50, absorbs 60% | `heal()` clamps to `Config.PLAYER_MAX_HEALTH` (global constant, also used by HUD and pickup check in `Game.collect`) | High |
| Zombie system | V | `Zombie.java` (822 lines, extends `Entity`) | **There are no zombie subclasses.** One class with `enum Type {WALKER,RUNNER,BRUTE,SPITTER,BOSS}`; AI is `switch(type)` inside `update()`; stats come from the enum constructor (health, speed, w, h, points, damage, sprite, scale, jump, attackAnim, attackCooldown) | High |
| Spawning/waves | V | `Game.spawnZombie()` (~l.1017), weighted roll walker/runner/spitter/brute, boss every 5 waves, campaign `Ambush` list in `StageTheme` | Ambush stores `Type.ordinal()` and re-reads `Type.values()[i]` (Game l.567) -> **new enum constants must be appended at the END** | Medium |
| Weapons | V | `WeaponType` (PISTOL, SHOTGUN, SMG, RIFLE), `WeaponState` (upgrade levels 0-3), `AmmoPool`, `AmmoType` | Reload time = `WeaponState.reloadTime()` (0.85x at upgrade level 1) | High |
| Combat damage flow | V | `Game.damageZombie()` -> `Zombie.hit(dmg,dir,knock)`; zombie->player via `Game.hurtPlayer()` (difficulty multiplier) | Single choke points: good hooks | Medium |
| Pickups/loot | V | `Pickup`, `LootBox`, `Game.collect()` (health 20/40, armor, adrenaline, upgrade kit) | | Medium |
| Campaign | V | `Campaign`, `StageTheme`, `StageGoals`, `StageItem`, 6 stages, stars, boss "The Warden" | Endless coexists (`stage == null`) | High |
| Endless Survival | V | `Game` with `stage==null` | | High |
| Missions/achievements | V | `MissionTracker`, `Achievements`, `Stat` | `MissionTracker.onKill(Zombie.Type,..)` special-cases BRUTE/BOSS only | Low |
| Difficulty | V | `Settings.Difficulty` (damage/spawn/drop multipliers) | | Medium |
| Profile/history | V | `Profile` (name, bests, totals, last games) | | Medium |
| Leaderboards | V | `Leaderboard`, per-difficulty keys `leaderboard.easy/normal/hard` (+legacy migration) | Entries have no character field | Medium |
| HUD | V | `Hud.java` (static, rebuilt layout, zones) | `HudLayoutTest` guards overlaps | Medium |
| Menu/UI | V | `Ui.java` (962 lines): menu, instructions, settings, leaderboard, achievements, profile, history, campaign select, stage-complete, victory, pause, game-over | Navigation by `show(VBox)` + `Ui.Actions` callbacks implemented in `Main` | Medium |
| Persistence | V | `java.util.prefs.Preferences` node `deadzone/sidescroller` (Windows registry), tests use `deadzone/test-sidescroller` | See SAVE_COMPATIBILITY_REPORT.md | High |
| Sprite handling | V | `player.png` 96x24 = 6 frames of 16x24; zombie sheets 64x24 = 4 frames; weapon arms separate (14x5..28x5) | Drawn at 3x (`Level.SCALE`) | High |
| Audio | V | `SoundManager` | | Low |
| Tests | V | 15 headless harness suites in `src/test/java` (~5000 lines, own `main()` + `check()`, **no JUnit**), run by `scripts/run-tests.ps1`, separate prefs node | | - |
| Character selection / characters | **M** | - | nothing exists | - |
| Cosmetics / customization | **M** | - | nothing exists | - |
| Crawler/Armored/Exploder/Stalker | **M** | - | nothing exists | - |
| Explosion / area damage system | **P** | `Game.bossStomp`, spit splash, `shockwaves` list | pattern exists for boss; no generic explosion that also hurts zombies | - |
| Stealth/invisibility for enemies | **M** | - | `Zombie.draw` has no alpha mode | - |
| Armor-break / weak-point damage | **M** | - | `hit()` has no hit-location input; `Game.damageZombie` does receive impact point (hx, hy) | - |

## Facts that constrain the design
1. Zombie and Player are monolithic: new behaviour must be added as additive branches / helper classes, not by rewriting.
2. Player stat constants are `static final`, so character multipliers need a thin indirection (see IMPLEMENTATION_ARCHITECTURE.md).
3. No save-versioning exists; Preferences returns defaults for missing keys, which is what makes additive keys safe.
4. ~~Graphics style decision~~ RESOLVED by the owner: the existing pixel art (16x24 frames) is preserved; `artwork/player-idle-prototype`, `docs/prototype`, `docs/ART_BRIEF.md` and `tools/CartoonPrototype.java` are a rejected direction and are not used. (Original note: cosmetic art depended on that decision.

## Review of the 7 uncommitted baseline files (read-only `git diff`, 2026-12-03)
All seven belong to one change: a **5-second wave intermission**. None of them is touched by this work; SHA-256 of all seven was recorded before Phase 1 started and re-checked afterwards (identical).
| File | Change | Interaction with the character/zombie work |
|---|---|---|
| `Config.java` | `WAVE_SECONDS` comment reworded ("active wave time"); new `WAVE_GAP_SECONDS = 5` | wave cycle = 45 s; new zombie "first wave" thresholds are wave numbers, unaffected |
| `Game.java` | new `getWaveCountdown()`; `newWave = baseWave() + (int)(time / (WAVE_SECONDS+WAVE_GAP_SECONDS))`; `updateSpawning` pauses spawn timer and spawning while the countdown is > 0 | new zombies must spawn only through `updateSpawning` so they obey the pause |
| `Hud.java` | wave progress bar uses the 45 s cycle; "NEXT WAVE IN n" appended to the wave line; large "WAVE n IN s" text at y=205 during the gap | HUD stays as is (no change planned) |
| `CampaignTest`, `HudLayoutTest`, `Phase2Test`, `Phase6Test` | test times changed from `n * WAVE_SECONDS` to `n * (WAVE_SECONDS + WAVE_GAP_SECONDS)`; Phase2 gets two new intermission checks | baseline for the regression runs |
Verdict: consistent, self-contained, no conflict with the plan. Preserve as is.

## Status note: SaveBackup.java
`src/main/java/com/deadzone/SaveBackup.java` already exists on disk (untracked, created when Phase 1 started, before you asked to stop). It is **not compiled, not tested and not referenced** by anything yet. It is kept untouched until you approve Phase 1; if you prefer to start from nothing, deleting that one file is your decision.
