# Character System Audit, Playable Characters, Customization Rendering

## 1. Current player rendering (verified)
- `Player.draw()` (l.442): ground shadow -> optional hurt tint (`Blend(SRC_ATOP)` + `ColorInput`, whole body) -> `gc.drawImage(player.png, frame*16, 0, 16, 24, -drawW/2, -drawH, drawW, drawH)` with transforms: translate to feet, rotate (lean/hurt/melee), scale (flip + squash/stretch) -> then `drawWeaponArm()` as a **separate** sprite (`arm_pistol/shotgun/smg/rifle.png`, 14/24/18/28 x 5 px) rotated about the shoulder to the aim angle, with recoil/pump/bolt/reload/melee poses computed in code.
- Sheet: `player.png` 96x24, 6 frames x 16x24: frame 0 idle, 1..4 walk (`1+walkFrame`), 5 airborne. On screen 48x72, hitbox 30x66 (feet at `y+HEIGHT+3`).
- Measured sprite facts: only **10 distinct colours** (jacket #4A6A4A, jacket shade #344E37, skin #E0AC80, hair #3A2A1D, pants #3B4A6B / #28324E, headband #BE2828, outline #221E1E / #1E1A16 / #0F0C0C). Opaque bbox per frame x3-12, y0-22; head occupies y0-~7.
- Pivot = foot centre; every frame shares the same 16x24 grid, so layers on the same grid align by construction.

## 2. Can customization be rendered as overlay layers?
| Item | Layer approach | Finding |
|---|---|---|
| Jacket/pants/accessory colour | **Palette swap** of the known colours | Very feasible: 10 colours, exact RGB known. Done once into a cached image. |
| Outfit (Default/Military/Tactical/Survivor) | Replacement torso+legs layer, same 96x24 grid | Feasible; must re-draw each of 6 frames (walk poses). |
| Headwear (cap/helmet/beanie) | Overlay sheet 96x24 | Feasible but **head moves 1 px between frames** (y0 vs y1) -> overlay must be drawn per frame, not as one static sprite. The existing red headband (#BE2828) is part of the base art: caps/helmets must cover it or the base must provide a "no headband" variant. |
| Face (mask/bandana/glasses) | Overlay 96x24 | Face is ~4x4 px at 16x24 resolution: glasses/mask are barely readable. Works only as chunky pixel shapes. |
| Backpack | Overlay drawn **behind** body | Needs a back layer (render order before body). Flip handled by the existing scale transform. |
| Gloves | **Cannot** be an overlay on the body | Hands are on the separate weapon-arm sprite (14..28 x 5 px). Needs glove-tinted copies of the 4 arm sprites (palette swap of skin colour on the arm). |
| Hurt flash | Existing `Blend(SRC_ATOP)` over a single `drawImage` | Works unchanged **if** the composed layers are baked into one image first. If layers are drawn separately each would need the effect (cost). |

Rendering order proposed: shadow -> backpack (back layer) -> body (+outfit) -> face -> headwear -> weapon arm (+glove variant). Collision/hitbox: untouched (cosmetics are visual only).

**Recommendation: bake, do not stack.** When the loadout changes (and once at startup), compose base + layers + palette swap into **one cached 96x24 `WritableImage` per loadout** (in `CosmeticComposer`, using `PixelReader/PixelWriter` - no per-frame work, no JavaFX nodes). `Player.draw` then asks `Assets/CosmeticComposer` for that image instead of `Assets.image("player.png")`. Offline alternative: ship pre-composed sheets for the 4 characters x outfits (many files; no runtime code) - rejected as the default, because colour customization would multiply file count.
Per-frame stacking is **not** recommended: 5-6 `drawImage` calls per frame plus `Blend` effect per layer, and alignment bugs.

## 3. Art dependency (RESOLVED: pixel art, existing 16x24 grid)

> Owner decision: the existing pixel-art identity is preserved (see APPROVED SCOPE AND VISUAL PRESERVATION in IMPLEMENTATION_ARCHITECTURE.md). The cartoon prototype mentioned below is rejected and unused; the 96x144 option is withdrawn. The original notes are kept for the record.

- The art direction is currently undecided between the existing pixel look and a cartoon look (prototype in `docs/prototype`, `artwork/player-idle-prototype`, whose idle frames were found **front-facing, without a separate weapon arm, so not integration-ready**).
- Cosmetic layers at 16x24 are 3-4 px features. If the project moves to 96x144 cartoon sprites, the same system works with a different grid (frame size read from a descriptor), but all layers must be re-drawn. Therefore: **decide art style before drawing cosmetic art**. Code architecture below is grid-size agnostic (`SpriteSpec{frameW, frameH, frames}`).
- Interim (no new art): characters differ by palette swap + one stat card each, so the whole system is testable with existing art. New cosmetic items would initially be palette/recolour-only items (placeholder), real layer art later.

## 4. Four playable characters (design; numbers to be tuned)
Existing stats used as baseline: health 100, armor absorbs 60% (cap 50), walk 260 / run 400, jump 760, knockback 320, reload pistol 1.1 / shotgun 2.0 / SMG 1.7 / rifle 2.4 s (upgrade level 1: x0.85), health pickup 20 (crate 40, supply 8), `PLAYER_DAMAGE_COOLDOWN` 0.7 s, difficulty multipliers via `Settings.Difficulty`.

| Character | Role | Modifiers (all multipliers on the existing value) |
|---|---|---|
| Soldier | Balanced | all 1.0 (the reference; Endless/Campaign unchanged for existing players) |
| Scout | Mobility | walk/run x1.08, knockback x0.75 (faster recovery), damage taken x1.10 (defensive cost) |
| Engineer | Weapon specialist | reload time x0.80 (clamped so total with upgrade >= x0.65), ammo from pickups/crates x1.15 (not starting ammo) |
| Medic | Support | health pickups x1.5, passive regen 1 HP / 5 s up to 60 HP only after 4 s without damage |

Rules: modifiers live in **one enum `CharacterType` with a `Stats` record**, read through a single `CharacterStats` object held by `Game/Player`. No `if (character == ...)` inside gameplay classes. Defaults = Soldier = identity, so the existing test suites pass unchanged. Hooks (minimal): `Player.update` (speed multiplier + regen), `Player.takeDamage` (damage taken multiplier), `Player.knockback`, `Player.startReload/getReloadProgress` (reload multiplier), `Player.heal` call sites in `Game.collect` (heal multiplier), `Player.addAmmo` callers for pickups (ammo multiplier).
Balance guards: no character changes max health or hitbox; Medic regen cannot trigger the "CLEAN"/no-damage achievements incorrectly (regen is not damage); leaderboard fairness is an **open question** (see roadmap: store the character id with the score, keep one board per difficulty).

## 5. Customization catalogue (proposed ids)
Outfits: default, military, tactical, survivor. Headwear: none, cap, helmet, beanie. Face: none, mask, bandana, glasses. Equipment: backpack(on/off), gloves(on/off). Colours: jacket, pants, accessory = index into a fixed palette (8 colours each). Unlock rules: default items free; others by existing achievements/stars (e.g. Campaign stage stars, `Stat.KILLS` lifetime) via `Achievements`/`Campaign` getters - no new progress tracking system needed.

## 6. Asset-loading performance
`Assets.image` caches by name in a `HashMap`; composed player images should be cached the same way by loadout key. Composition cost is ~2.3k pixels per sheet: negligible, done off the game loop (on menu confirm).

## Implementation status (2026-12-03)
Characters (Phase 2-3) and cosmetics (Phase 4) are implemented; cosmetics are palette swaps and small pixel overlays on the existing 16x24 sheets. See FINAL_PHASE_REPORT.md.
