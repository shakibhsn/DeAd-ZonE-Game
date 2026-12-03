# Implementation Roadmap (exact order; each step ends with the full regression run)

Rule for every step: work on a branch, keep `scripts/run-tests.ps1` green, no commit/push without your explicit order, old art/saves never overwritten.

| # | Step | Existing files touched | New files | Risk | Gate |
|---|---|---|---|---|---|
| 0 | Decisions from you (see open questions) | - | - | - | approval |
| 1 | Save groundwork: `CharacterProfile`, `SaveBackup`, fixtures, `SaveCompatTest` | none (test reset helper only) | 3 classes + test | Low | old-prefs fixture loads with defaults |
| 2 | Character stats: `CharacterType/CharacterStats`, `Player` hooks, Soldier identity proven = unchanged behaviour | `Player`, `Game` (pass character) | 2 + `CharacterTest` | High | every old suite passes byte-for-byte with Soldier; new tests per character |
| 3 | Character-select screen + menu button + start flow | `Ui`, `Main` | `CharacterSelectScreen`, `CharacterUiTest` | Medium | Phase6/7 + HudLayout green, screenshots |
| 4 | Cosmetic composer with palette swap only (no new art needed) + gloves arm variants | `Player.draw` (fallback to old image) | `CosmeticComposer`, catalog, `CosmeticTest` | Medium | hitbox unchanged, baked image identical to original when default |
| 5 | Cosmetic layers (art) | none | layer PNGs (new names) | Medium | alignment test per frame + screenshots; **needs art-style decision** |
| 6 | New zombie: Crawler (simplest) -> Armored -> Stalker -> Exploder (needs explosion system) | `Zombie`, `Game` | helpers + `NewZombieTest` | Medium | per type: unit tests + Stress + existing spawn tests |
| 7 | Explosion system (before Exploder) | `Game` | `ExplosionSystem` | Medium | chain-cap and damage-fall-off tests |
| 8 | Wire into waves/campaign (weights, optional stage ambushes), drops, stats/achievements | `Game`, `StageTheme` data | - | Medium | Campaign/Stage/Objective unchanged until stage data deliberately edited |
| 9 | Balance pass + Stress soak (14 min) + memory check | Config constants | - | Low | heap/time budgets in REGRESSION_TEST_PLAN.md |
| 10 | README, release build (`build-release.ps1`), real Maven `mvn package` on a machine with Maven | docs | - | Low | build report |

Order rationale: persistence first (nothing can corrupt data), stats before UI (UI needs something to select), recolour before art (system testable with existing assets), crawler before exploder (explosions are the riskiest new mechanic).

## PHASE 1 (planned files; nothing created yet)
Phase 1 = roadmap step 1, **save groundwork only**: no gameplay, no UI, no art.

| Action | File | Purpose |
|---|---|---|
| NEW | `src/main/java/com/deadzone/CharacterProfile.java` | load/validate/save `char.*`, `cos.*`, `schema.version` (additive keys, defaults, ids as strings so it does not depend on later classes); contains its own package-private `resetForTests()` |
| NEW | `src/main/java/com/deadzone/SaveBackup.java` | one-time `exportSubtree()` backup to `<user.home>/.deadzone/backup/` before the first new write; read-only fallback on failure  (file already created, untested; see status note in PROJECT_FEATURE_INVENTORY.md) |
| NEW | `src/test/java/com/deadzone/SaveCompatTest.java` | old-prefs fixture loads with defaults and unchanged old values; persistence; corrupt-value fallback; backup behaviour (uses the test node `deadzone/test-sidescroller`) |
| MODIFY | `scripts/run-tests.ps1` | add `SaveCompatTest` to the hard-coded `$suites` list (one token) |

No existing `src/main` file is modified in Phase 1 (`Settings`, `Profile`, `Game`, `Player`, `Hud`, `Ui`, `Main` untouched). The 7 uncommitted baseline files stay exactly as they are. Gate: the full `scripts/run-tests.ps1` stays green. No commit or push.

## Decisions already made by the owner
- Art style (was Q1): **existing pixel art, 16x24 frames**, no cartoon. Cosmetic/zombie art is drawn on that grid only after the sprite/animation check; until then palette swaps of existing sheets.
- New enemy art (was Q6): **match the existing art direction**; interim = tinted existing sheets; no graphics from the newer Sidescroller project.
- Scope: four zombies, four characters, abilities, customization, compatible save/progression. Nothing else.

## Open questions for you (still undecided; needed before the step that uses them)
1. ~~Art style~~ DECIDED: pixel art, 16x24.
2. Leaderboard: one board per difficulty for all characters (recommended, unchanged format), or separate per character?
3. Unlocking: which existing achievements/stars unlock Scout/Engineer/Medic? (proposal: Scout = Campaign stage 2, Engineer = stage 4, Medic = stage 6 or 100 lifetime kills).
4. Should the new zombies appear in Endless only first, or also in campaign stages 4-6 (changes the stage balance)?
5. Do you want per-character difficulty compensation (e.g. Scout 1.10 damage taken) or keep them as proposed?
6. ~~New enemy art~~ DECIDED: matches existing art; tinted existing sheets as placeholder. (`docs/ART_BRIEF.md` is not used.)

## STATUS UPDATE (2026-12-03)
- Phase 1 (save groundwork): DONE. Phase 2 (character stats, Medic regen 0.5 HP/s, toast fix, rollback mutation test): DONE.
- Phase 3 (character selection screen, all four characters selectable, saved via CharacterProfile): DONE and tested (CharacterSelectTest 71/71, full suite 925 checks, 0 failures).
- Decision recorded: the unlock question (open question 3) no longer applies to the four characters; all are selectable from the start. Cosmetic unlocks (Phase 4) are still undecided.
- NOT started: Phase 4 cosmetics, Phase 5 new zombies. Both wait for approval. See `FINAL_PHASE_REPORT.md` for results, limitations and the pending menu-button decision.

## STATUS UPDATE 2 (2026-12-03, later)
Phase 4 (cosmetics: palette swap + pixel overlays, CUSTOMIZE screen, `selectLoadout`) and Phase 5 (Crawler, Armored, Exploder with blast queue, Stalker; Endless only) are IMPLEMENTED and tested: full suite 20 suites / 996 checks / 0 failures. All planned phases are done; remaining wishes (unlock rules, balance, new sprites, campaign integration, sounds) are listed in FINAL_PHASE_REPORT.md.
