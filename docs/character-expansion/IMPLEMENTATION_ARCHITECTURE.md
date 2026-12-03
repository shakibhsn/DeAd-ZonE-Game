# Implementation Architecture (proposal, nothing implemented)

## APPROVED SCOPE AND VISUAL PRESERVATION (owner clarification, supersedes anything below that says otherwise)

This repository IS the existing Dead Zone game (JavaFX, https://github.com/shakibhsn/Zombie-sidescroller). It is being **extended**, not redesigned.

**In scope (only):** (1) four new zombie types, (2) four selectable characters, (3) character abilities, (4) character customization, (5) compatible save data and progression.
**Out of scope:** any redesign of the main menu, HUD, gameplay screen, stage art or other existing screens; any change to existing gameplay numbers or the five existing zombie types; importing art or UI from any other project.

Visual preservation rules (binding for every phase):
1. Keep the existing **pixel-art** style. No cartoon / vector / high-resolution art.
2. Keep the existing player and zombie sprite appearance. Verified formats (read from the files): `player.png` 96x24 = 6 frames of 16x24; `zombie_walker|runner|brute.png` 64x24 = 4 frames of 16x24; weapon arms `arm_pistol|shotgun|smg|rifle.png` 14|24|18|28 x 5 px. Drawn at scale 3 (boss 5), i.e. 48x72 on screen. **New characters and zombies use the same 16x24 frame grid and scale** (frame size is still read from a descriptor, but no other size is planned).
3. Keep the dark-purple post-apocalyptic environment and the existing HUD layout, colours, borders and typography (Health, Wave, Score, Missions, Weapon, Ammo, Inventory). `Hud` is touched only if a new element is explicitly approved, and must keep `HudLayoutTest` green.
4. New art (characters, cosmetics, zombies) must match the existing art direction: same 16x24 grid, thick dark outline colours already in the sheets (#221E1E / #1E1A16 / #0F0C0C), muted palette, same light direction. Interim art = palette-swapped / tinted copies of the existing sheets.
5. Do **not** import graphics or UI from the separate newer Zombie Sidescroller project. The files `docs/ART_BRIEF.md`, `docs/prototype/`, `artwork/player-idle-prototype/` and `tools/CartoonPrototype.java` belong to a rejected cartoon direction: they are **not used, not referenced by any plan and must not be copied into `src/main/resources`**. (They are untracked; deleting them is the owner's decision.)
6. Before any sprite work, re-verify dimensions and the animation system in `Player.draw()` / `Zombie.draw()` / `Assets` (this audit did so on 2026-12-03); never assume a new sprite size.

Baseline: the working tree contains 7 uncommitted modified files (a 5-second wave intermission: `Config.WAVE_GAP_SECONDS`, `Game.getWaveCountdown()`, HUD "NEXT WAVE IN n" text, and the matching test updates). They are the baseline for this work and must be preserved: no reset, restore, checkout, stash or overwrite. New zombie spawn weights must respect the intermission (`updateSpawning` does not spawn while `getWaveCountdown() > 0`).


Principle: additive and backward-compatible. Every new behaviour lives in a **new class**; existing classes get the smallest hook. With defaults (Soldier, default cosmetics, new zombies at weight 0 where not yet reached) the game behaves exactly as today.

## New classes (package `com.deadzone`, same package, no renames)
| New class | Purpose | Risk |
|---|---|---|
| `CharacterType` (enum) + `CharacterStats` (record) | The four characters and their multipliers (single configurable table); `IDENTITY` for Soldier | Low |
| `CharacterProfile` | Load/validate/save selected character, unlocks, cosmetics (Preferences, additive keys, defaults) | Medium (persistence) |
| `SaveBackup` | One-time export of the prefs node before first new write | Low |
| `CosmeticItem` (enum/record) + `CosmeticCatalog` | Item ids, slot, unlock rule, sprite path | Low |
| `CosmeticComposer` | Bakes base sheet + layer sheets + palette swap into one cached `WritableImage` per loadout; also glove-tinted arm sprites | Medium (art alignment) |
| `ExplosionSystem` or `Game.explode(...)` | Radius damage to player and zombies, ring FX, chain cap | Medium |
| `CrawlerAi`, `StalkerAi`, `ArmorLogic`, `ExploderLogic` (package-private helpers) | Behaviour of the four new zombies, called from `Zombie.update/hit/draw` | Medium |
| `CharacterSelectScreen` (builder used by `Ui`) | New VBox pane: preview canvas, stat bars, tabs for outfit/headwear/face/equipment, colours, unlock text, Confirm/Cancel | Medium |
| New tests: `CharacterTest`, `CosmeticTest`, `SaveCompatTest`, `NewZombieTest`, `CharacterUiTest` | see REGRESSION_TEST_PLAN.md | - |

## Existing classes: minimum necessary modification
| Class | Change (exact reason) | Risk | Regression tests |
|---|---|---|---|
| `Zombie.Type` | Append `CRAWLER, ARMORED, EXPLODER, STALKER` at the end (ordinals persist in ambush arrays). Reason: stats are enum-driven | Low | Phase2, BossAi, Stage, Campaign |
| `Zombie.update()` | 4 `case` lines delegating to helpers | Medium | Phase2, BossAi, Stress |
| `Zombie.hit()` | Overload with impact point; armored reduction before applying damage. Old signature kept and delegating | Medium | Phase1-3, CombatFx |
| `Zombie.draw()` | Explicit cases for new types (low pose, alpha for stalker, plate-break tint) | Low | CombatFx, HudLayout screenshots |
| `Game.spawnZombie()` | Extra weights, zero before their first wave | Medium | Phase2, Stage, Stress |
| `Game` (explode, loot, kill stats) | `explode(...)`, drops for new types, stat hooks | Medium | Phase3, Fixes, Objective |
| `Player` | `CharacterStats stats` field (default `IDENTITY`); multiplier hooks listed in CHARACTER_SYSTEM_AUDIT.md section 4; draw uses `CosmeticComposer` image if available, else `Assets.image("player.png")` (fallback = old art) | High | Phase1, Phase3, Fixes, CombatFx, Stress |
| `Game`/`Main` | Pass selected character to `Player` on `begin()/restart()` | Medium | Campaign, Objective, Phase7 |
| `Ui` + `Main` | New "CHARACTER" menu button -> `CharacterSelectScreen`; `Ui.Actions` gets **default** methods only (like `startCampaign`) so existing implementers/tests compile | Medium | Phase6, Phase7, HudLayout |
| `Profile`/`Settings` | none required; new keys live in `CharacterProfile`; test reset helper extended | Low | Phase7 |
| `MissionTracker`, `Achievements`, `Stat` | optional later (kills per new type); not needed initially | Low | Phase5 |
| `Hud` | **none** (HUD stays exactly as is; a new element only if you explicitly approve it, and it must keep `HudLayoutTest` green) | - | HudLayout |
| `Assets` | none (reuse `image(name)`); optional `imageOrFallback` | Low | - |

## Zombie integration
See ZOMBIE_SYSTEM_AUDIT.md. No rewrite of the five existing types, no changed numbers.

## Rendering of customization
Bake-once strategy, `SpriteSpec{frameW, frameH, frames}` so the same code serves the existing 16x24 pixel sheets (the only size planned; the descriptor exists to avoid hard-coded numbers, not to enable other art styles); palette swap table keyed by the 10 known colours; render order backpack -> body -> face -> headwear -> arm(+gloves); hurt tint unchanged because the body is still one `drawImage`.

## Character selection flow (original proposal; see "IMPLEMENTED: Phase 3" at the end)
Menu -> CHARACTER -> pane (preview animates the idle frame with the baked image; stat bars from `CharacterStats`; locked items greyed with requirement text) -> CONFIRM saves via `CharacterProfile` and returns to menu; CANCEL discards. Selection applies at the next game start (never mid-run). Uses existing `styleButton/backButton` and `style.css` classes; JavaFX nodes are created once (not per frame); preview drawn on one small `Canvas`.

## Performance risks and mitigations
| Risk | Mitigation |
|---|---|
| Per-frame allocation | No new objects per frame; baked images cached; explosion/stalker use pooled `Particle`s and existing lists |
| Overlay layers drawn per frame | Rejected; one baked `drawImage` |
| `Blend`/`ColorInput` effect cost with many hurt zombies | Existing; new types use `setGlobalAlpha`/tint rects, no new effect objects |
| Chain explosions | Depth cap 3, max 6 exploders alive, pooled FX |
| Spawn pressure | New types share existing caps (`BOSS_MINION_LIMIT`, per-type caps), none during boss like existing specials |
| Registry I/O | Write only on confirm; `flush()` once; load once at startup |
| Heap (machine is low-memory; tests run at -Xmx160m) | Baked images ~9 KB each; limit cached loadouts (LRU of 8) |

## HUD clarification (2026-12-03, after the owner's screenshot)
The owner's screenshot shows the HUD with separate bordered panels (health, wave, score, a "STAGE 1 THE FALLEN CITY" plate, missions with "H = hide", weapon/ammo block, four inventory slots). The HUD currently committed in this repository (commit `4b9018e`, made at the owner's request as the "HUD cleanup" task) is a slimmer variant of the same elements (thin top strip, compact missions panel, single weapon block + slots). **Both show the same elements; this extension changes neither.** No phase touches `Hud.java`, `style.css` or the HUD layout. If the owner wants the panel-style HUD back, that is a separate task and not part of this work. Character/cosmetic screens (Phase 3 onward) reuse the existing `Ui` styles (`style.css`, `styleButton`, `backButton`, card look) so they look like the current menus.

## IMPLEMENTED: Phase 3 character selection (2026-12-03) — supersedes "Character selection flow" above
- Entry: PLAYER PROFILE -> CHARACTER (the main menu is unchanged; 3 existing tests pin it to 8 buttons). Screen: four cards (existing 16x24 player frame, 3x, unsmoothed), name/role/description/ability lines, SELECT, BACK (-> profile).
- Click on a card = preview only; SELECT = `CharacterProfile.selectCharacter(id)` (one guarded write: char.selected, plus char.unlocked if missing; no unlock requirement; no-op if already selected).
- No animation or stat bars in this phase (static sprite frame, text lines generated from `CharacterType.abilityLines()`).
- Applied at the next game start via `Player` constructor/`reset()` -> `CharacterType.selected()`. No mid-run change.
- New code: `CharacterProfile.selectCharacter`, `CharacterType.description()/abilityLines()`, Ui `buildCharacter/openCharacter/previewCharacter/confirmCharacter/refreshCharacter`, 5 CSS classes. Phase 4 can add to the same screen or a sibling screen and reuse `CharacterProfile.save(Loadout)`.

## IMPLEMENTED: Phases 4-5 (2026-12-03)
- `Cosmetics` (static, FX Image bake + cache) <- `Player.look` <- `CharacterProfile.load()`; saving via `CharacterProfile.selectLoadout`. UI: `Ui.buildCustomize/openCustomize/applyCustomize`.
- New zombies: `Zombie.Type` CRAWLER/ARMORED/EXPLODER/STALKER appended; behaviour inside `Zombie` (fuse, armor factor, cloak alpha); explosions as a queue in `Game` (`blasts`, `processBlasts`, depth cap 3). Spawn rules in `Game.spawnZombie` (Endless, wave gated, alive caps).
- Deviation from the original proposal: no separate helper classes (CrawlerAi etc.) because each behaviour is a few lines; no separate ExplosionSystem class.
