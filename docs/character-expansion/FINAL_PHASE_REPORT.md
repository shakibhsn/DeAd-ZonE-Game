# FINAL PHASE REPORT — Phase 2 finalization + Phase 3 character selection

Date: 2026-12-03. Nothing is committed or pushed. Maven is not installed on this machine, so `mvn package` was NOT run; all results below come from `scripts/run-tests.ps1` (javac + the project's own test mains).

## 1. Executive summary
- Phase 2 (character stats, save groundwork) is finalized: Medic regeneration is 0.5 HP/s, the health-pickup toast now shows what is really restored, and the save rollback was mutation-tested.
- Phase 3 is implemented: a **CHARACTER** screen where all four characters (Soldier, Scout, Engineer, Medic) are selectable from the start. The choice is saved through `CharacterProfile`, survives a restart, and is applied to every new game by the existing `Player` stats code.
- Full suite: 18 suites, **925 checks, 0 failures**, plus 6 restart-persistence checks, all passing in the final run.
- Not implemented (out of scope, as instructed): cosmetics, new zombies, new art, HUD or main-menu redesign.

## 2. Phase 2 corrections completed
| Item | Result |
|---|---|
| A. Medic regeneration | 0.5 HP/s, starts after 4 s without damage, cap 60 HP, none while dead, damage resets the delay. Values live only in `CharacterType` (one table). Tested in `CharacterStatsTest` (64 checks). |
| B. Health pickup toast | Toast now shows the real amount: Soldier/Scout/Engineer "+20 Health", Medic "+30 Health" (two lines in `Game.java` use `Player.scaledHeal/scaledAmmo`). If health is already near max the toast still shows the full scaled amount (same as the original Soldier behavior). |
| C. Rollback mutation test | See section 9: all six mutants detected, production file verified unchanged. |
| D. Flush failure | Rollback restores the memory view and retries the flush. If that second flush also fails, the disk state is **not confirmed**; this is reported in `lastError()` and documented. We do NOT claim guaranteed disk recovery. Tested with a fake buffered store (`SaveCompatTest`, 70 checks). |

## 3. Phase 3 features implemented
- Character screen with four pixel-art cards (the existing 16x24 player frame at 3x, unsmoothed, 48x72), name, role, short description and ability lines.
- Clicking a card only **previews**; **SELECT** saves; **BACK** returns without saving. The active character is shown green and tagged "(SELECTED)", the previewed card has a gold frame. The SELECT button reads "SELECTED" (disabled) when the previewed character is already the active one.
- Ability lines are generated from the stats table, not typed twice, so balance changes show up automatically.
- Selection is stored by `CharacterProfile.selectCharacter(id)`: no unlock requirement, one guarded write (backup before the first write, rollback on failure). Re-confirming the current character (e.g. Soldier on an untouched save) writes nothing.
- Invalid, unknown, hand-edited or "selected but not unlocked" saved values fall back to Soldier.
- The choice applies at the next game start (`Player` constructor and `reset()` read it). It is never changed mid-run because the screen is only reachable from the profile screen in the menu.

## 4. Exact files
Created (untracked): `CharacterProfile.java`, `CharacterStats.java`, `CharacterType.java`, `SaveBackup.java` (Phase 1/2, listed for completeness); `src/test/.../SaveCompatTest.java`, `CharacterStatsTest.java`, `CharacterSelectTest.java` (new in Phase 3); `docs/character-expansion/*` (this report included).

Modified by this work: `Player.java` (stats, regeneration, scaled heal/ammo), `Ui.java` (+99/-1 lines: character screen, one button on the profile screen), `style.css` (+16 lines: `.char-card`, `.char-active`, `.char-preview`, `.char-name`, `.char-role`), `scripts/run-tests.ps1` (registers `SaveCompatTest`, `CharacterStatsTest`, `CharacterSelectTest` and their restart checks), `Game.java` (exactly two toast lines, see section 10).

Phase 3 touched in `CharacterProfile.java`: added `selectCharacter`. In `CharacterType.java`: added `description()` and `abilityLines()`.

## 5. Architecture and integration
```
CHARACTER screen (Ui)  --selectCharacter(id)-->  CharacterProfile  (Preferences, guarded write)
                                                       |
New game: Player ctor/reset() --> CharacterType.selected() --> CharacterType.stats() (CharacterStats)
                                                       |
Player reads only numbers (speedMult, knockbackMult, reloadTimeMult, ammoPickupMult, healMult, regen*)
```
- `Player` has no `if (character == ...)`; a source-scan test enforces it. `Ui` has no ability numbers either (test).
- Navigation: MAIN MENU -> PLAYER PROFILE -> CHARACTER -> BACK -> PLAYER PROFILE -> BACK -> MAIN MENU.
- Future phases: Phase 4 cosmetics already have their keys (`cos.*`) and `CharacterProfile.save(Loadout)`; the screen can gain a second tab/row without changing `selectCharacter`. Phase 5 zombies do not touch this system.

## 6. Character ability values (single table: `CharacterType`)
| Character | Move speed | Knockback taken | Reload time | Ammo from pickups | Healing from items | Regeneration |
|---|---|---|---|---|---|---|
| Soldier | 1.00 | 1.00 | 1.00 | 1.00 | 1.00 | none (identical to the original player) |
| Scout | 1.08 | 0.75 | 1.00 | 1.00 | 1.00 | none |
| Engineer | 1.00 | 1.00 | 0.80 | 1.15 | 1.00 | none |
| Medic | 1.00 | 1.00 | 1.00 | 1.00 | 1.50 | 0.5 HP/s after 4 s, cap 60 HP |

## 7. Save compatibility results
- No old Preferences key is written or changed (checked by comparing full before/after snapshots; also against the real `deadzone/sidescroller` node in `SaveCompatTest`, which stays identical).
- Re-confirming Soldier on an untouched save writes nothing and creates no backup.
- The first real write makes one verified backup (`~/.deadzone/backup`, tests use a temp folder); later writes make none.
- If the backup cannot be made, `selectCharacter` returns false, writes nothing and the screen reports "Could not save the choice - keeping X".
- Unknown future ids in `char.unlocked` are preserved. Restart in a fresh JVM keeps the selection (Engineer test) and also the full Loadout (SaveCompatTest).

## 8. Test results (final run of `scripts/run-tests.ps1`)
Phase1 30, Phase2 65, Phase3 74, Phase5 59, Phase6 64, Phase7 56, Map 12, Fixes 45, CombatFx 27, Campaign 51, Stage 48, BossAi 31, Objective 114, HudLayout 34, SaveCompat 70, CharacterStats 64, **CharacterSelect 71**, Stress 10 — all `fail=0`; total 925 checks. Restart checks (Phase5, Phase7, Campaign, Objective, SaveCompat, CharacterSelect): all PASS. Script ends with "ALL TEST SUITES PASSED".
Note: in an earlier full run (before Phase 3) `Phase1Test` "screen shake triggered by damage" failed once; it passed 8/8 alone and in every later full run, and it does not involve any code changed here. It looks timing-dependent but its cause was not traced.

CharacterSelectTest covers: data (4 characters, lines from stats), selection of each id without unlock, no old key touched, invalid/corrupt/unlocked-missing fallbacks, future-id preservation, backup-failure refusal, Game/Player pick up each character after `reset()`, Soldier baseline numbers, the screen (navigation, only one pane visible, 4 cards, sprite frame 16x24/unsmoothed, preview vs save, highlight states, SELECTED disabled, no duplicated nodes after reopening, BACK paths, START GAME unaffected, main menu still exactly 8 buttons), screen height within 540 px, and a restart in a new JVM.

## 9. Mutation test results (isolated copies of `CharacterProfile.java`, production file never edited; its SHA-256 was identical afterwards)
| Mutant | Failing checks | Detected |
|---|---|---|
| M0 control (no change) | 0 (70/70) | - |
| M1 rollback call removed | 2 | yes |
| M2 reports success after a failed flush | 4 | yes |
| M3 new keys not removed on rollback | 4 | yes |
| M4 old values not restored | 3 | yes |
| M5 flush skipped | 4 | yes |
| M6 backup failure ignored | 8 | yes |
`selectCharacter` itself was not separately mutation-tested; it uses the same `guardedWrite` path.

## 10. Git status and baseline preservation
Modified: `scripts/run-tests.ps1`, `Config.java`, `Game.java`, `Hud.java`, `Player.java`, `Ui.java`, `style.css`, `CampaignTest.java`, `HudLayoutTest.java`, `Phase2Test.java`, `Phase6Test.java`.
The seven baseline files (wave-intermission work) are preserved: SHA-256 of `Config.java`, `Hud.java`, `CampaignTest.java`, `HudLayoutTest.java`, `Phase2Test.java`, `Phase6Test.java` equals the recorded baseline. `Game.java` differs from the recorded baseline by exactly the two toast lines from Phase 2 (everything else, incl. the wave-intermission change, is untouched).
Untracked new files: the four `Character*/SaveBackup` classes, three test classes, plus all pre-existing untracked items.

## 11. Unrelated untracked files
`artwork/`, `docs/prototype/`, `docs/ART_BRIEF.md`, `tools/CartoonPrototype.java` were not touched (no reset/clean/restore/checkout was run).

## 12. Unresolved issues and limitations
- **Menu entry location (decision for you):** the entry is a CHARACTER button on the PLAYER PROFILE screen, not on the main menu. Reason: three existing tests (`Phase6Test`, `CampaignTest`, `Phase7Test`) assert the main menu has exactly 8 buttons, and two of them are baseline-modified files. A main-menu button needs those three counts changed 8->9 (one-line edits) and a check that 9 buttons fit 540 px; I did not do that without your approval.
- Disk state is not confirmed if both the flush and the recovery flush fail (documented limitation of `java.util.prefs`).
- The toast shows the scaled pickup value even when health is capped.
- The preview uses the same sprite for all four characters (by design until Phase 4); only text and stats differ.
- Keyboard navigation was not added (all menu screens are mouse-only).

## 13. Partially implemented
None. Everything in scope is implemented and tested; nothing else was started.

## 14. Performance / compatibility risks
- The screen is built once (12 + 1 panes, created at start-up); refresh only changes a few labels. No per-frame cost; `StressTest` unchanged (10/10).
- Preferences is the same store as before; new keys are additive and backward compatible. Old builds ignore them.
- Maven `mvn package` was not run here; please run it elsewhere.

## 15. Recommended next phase (Phase 4: cosmetics) and dependencies
Needs: your decision on unlock conditions for cosmetic items; the sprite/palette approach (palette swaps on the existing 96x24 sheet); then a second section on the CHARACTER screen or a new CUSTOMIZE screen using `CharacterProfile.save(Loadout)` (already validated and backed up). Decide the menu-button question from section 12 first.

## 16. Manual test instructions
1. Run the game. Main menu -> PLAYER PROFILE -> CHARACTER. Four cards appear; Soldier is green ("SELECTED") on a fresh save.
2. Click MEDIC: description and ability lines change, nothing is saved yet. Click BACK, reopen: Soldier is still active.
3. Click MEDIC, then SELECT: the card turns green, the text says "MEDIC will be used in your next game", the button reads SELECTED.
4. BACK -> BACK -> START GAME. Take damage, wait 4 s: health slowly regenerates up to 60 HP. A health pickup shows "+30 Health" and restores 30.
5. Close and restart the game; the CHARACTER screen still shows Medic. Try Scout (faster, less knockback) and Engineer (faster reload, +15% ammo from pickups).
6. Check that score, achievements, campaign progress and the leaderboard are unchanged.

---
# ADDENDUM (same day): Phase 4 cosmetics + Phase 5 new zombies — implemented
Owner instruction: "complete all the phases, then report". No commit/push. Decisions I took (defaults, to avoid stopping): all cosmetics selectable from the start (same as characters), new zombies only in Endless (campaign stages unchanged), art = existing sprites with palette swaps/tints (no new image files).

## Final test status (scripts/run-tests.ps1, real run)
20 suites, **996 checks, 0 failures**; 7 restart-persistence checks PASS; "ALL TEST SUITES PASSED".
New/changed counts: Phase2Test 65 (one assertion edited, see below), CharacterSelectTest 71, **CosmeticsTest 43**, **NewZombieTest 28**; all others unchanged (Phase1 30, Phase3 74, Phase5 59, Phase6 64, Phase7 56, Map 12, Fixes 45, CombatFx 27, Campaign 51, Stage 48, BossAi 31, Objective 114, HudLayout 34, SaveCompat 70, CharacterStats 64, Stress 10).

## Phase 4 — cosmetics (looks only, zero gameplay effect)
- New `Cosmetics.java`: bakes (once, cached per look) a new image from the existing `player.png` (96x24, 6 frames of 16x24) and the weapon-arm sprites. Default look returns the original image object, so default drawing is pixel-identical to before (tested).
- Options: outfit (default/military/tactical/survivor presets), head (cap/helmet/beanie), face (mask/bandana/glasses), backpack, gloves (weapon-arm hand), jacket/pants/accent colour (8-colour palette each, or default). Overlays are placed with the per-frame head-bob offset (tested on all 6 frames); the backpack only fills empty pixels; silhouette/hitbox unchanged.
- Save: `CharacterProfile.selectLoadout(Loadout)` (validated, guarded write with backup/rollback, adds needed ids to the unlock lists, keeps unknown future ids, no-op if unchanged). Invalid look -> refused, nothing written.
- UI: CHARACTER screen -> **CUSTOMIZE** button -> screen with 8 cycle buttons, a 5x live preview, APPLY / RESET LOOK / BACK (same style classes). Character cards show the saved look. Player reads the saved look in its constructor/`reset()` (`Player.getLook/setLook`).
- Tests (CosmeticsTest): default = original objects; palette swaps exact; all 256 outfit/head/face/backpack/gloves combos bake to valid 96x24; selectLoadout safety (old keys untouched, backup made once, 8 invalid loadouts refused, future ids kept, corrupt values -> defaults, backup failure refuses); Player gets the look, stats/hitbox unchanged; the customize screen flow; restart in a new JVM.

## Phase 5 — new zombies (Endless only)
Appended to `Zombie.Type` after BOSS (Ambush ordinals stay valid; checked): 
| Type | HP | Speed | Hitbox | Behaviour |
|---|---|---|---|---|
| CRAWLER | 2 | 95 | 34x26 | low and wide (sprite squashed), cannot jump |
| ARMORED | 12 | 45 | 34x70 | takes 40% (min 1) from front hits, full from behind; grey plate drawn on chest |
| EXPLODER | 3 | 110 | 30x62 | fuse 0.9 s when within 90 px, or explodes when shot; blast radius 110: player 25 dmg, nearby zombies 6 dmg; chain depth capped at 3 via a queue (no recursion) |
| STALKER | 4 | 120 (x1.35 while cloaked) | 26x62 | nearly invisible (alpha 0.3) when far, visible when close/attacking/hit |
- Spawning (`Game.spawnZombie`): only Endless, only when no boss; crawlers from wave 6, armored 7 (max 2 alive), exploders 8 (max 3), stalkers 9 (max 2). With wave < 6 the random draw is exactly the old one. Campaign stages never spawn them (tested).
- Hooks: 4 enum constants + small branches in `Zombie` (update/hit/draw/tint/decorate); `Game`: blast queue + `processBlasts()`, fuse handling in `updateZombies`, death handler queues a blast. Drops, missions and stage goals untouched.
- NewZombieTest (28): enum order/old stats intact, each behaviour, fuse timing, blast damage 25 exactly, far-away blast hurts nobody, blast kills nearby weaker zombies, 8-exploder chain terminates (<2 s) with an empty queue, spawn rules and caps, no spawns in waves 1-5 or campaign, all types draw/hit/death-draw, 25 s of mixed new zombies at ~0.1-0.3 ms/frame.

## Files changed by Phases 4-5
New: `Cosmetics.java`, `CosmeticsTest.java`, `NewZombieTest.java`. Modified: `Zombie.java`, `Game.java` (spawn + blast, in addition to the earlier two toast lines), `Player.java` (look), `CharacterProfile.java` (`selectLoadout`), `Ui.java` (customize screen), `scripts/run-tests.ps1` (2 suites + 1 restart check), `CharacterSelectTest.java` (pane index), `Phase2Test.java`.

## Honest notes / baseline impact
- **Two baseline files now differ from the recorded hashes:** `Game.java` (toast lines + Phase 5 spawn/blast code on top of the wave-intermission work) and `Phase2Test.java` — one line edited: `check("5 zombie types exist", ... == 5)` could not stay true once types were added; it now asserts the original five are intact (first five unchanged, BOSS at index 4, WALKER first). Config, Hud, CampaignTest, HudLayoutTest, Phase6Test are byte-identical to the baseline. All wave-intermission changes remain.
- Main menu still unchanged (8 buttons); path: PLAYER PROFILE -> CHARACTER -> CUSTOMIZE.
- Not verified visually in a live game session (no interactive run here): new zombie art/tints and explosions were checked by tests and draw-calls only; the customize and character screens were checked by screenshots. Please play a few Endless waves past wave 8 to judge balance/looks.
- Art is placeholder-grade by design: palette swaps and tints of the existing sheets, no new sprites; armored/exploder look is a tinted walker/runner with a small drawn plate/bomb. Gloves tint only the weapon arm hand, not the body-sheet arm. Balance numbers (HP, speed, spawn weights, blast damage) are first guesses and untested for fun, only for correctness.
- Not mutation-tested: `selectLoadout`, `selectCharacter` (they share the mutation-tested `guardedWrite`).
- `mvn package` still not run on this machine.
- Mission/achievement text for the new zombies, new sounds, per-character leaderboards, and unlock conditions were not added (out of the agreed scope).

## Manual test (additional)
1. PLAYER PROFILE -> CHARACTER -> CUSTOMIZE: click the option buttons, watch the preview, APPLY, BACK; the four cards now wear the look. Start a game: your look appears in play, weapon sleeves/gloves match.
2. Restart the game: look and character are still there. RESET LOOK + APPLY returns to the original look.
3. Play Endless to wave 6+ (crawlers), 7+ (armored: shoot from behind or use heavy weapons), 8+ (exploders: run away from the fuse or shoot them from range), 9+ (stalkers: faint shapes, they show when close). Campaign stages should feel exactly as before.
