> **NOT USED / REJECTED DIRECTION.** The owner decided to preserve the existing pixel-art style (16x24 frames). This brief describes a cartoon style at 96x144 and must not be followed or imported. Kept only for reference; deleting it is the owner's decision.

# Dead Zone — Art Brief (sprites, sizes, AI prompts)

Side-scrolling 2D zombie survival game (JavaFX). Style target: polished 2D cartoon / vector-illustration look
(thick dark outline, soft gradient shading, expressive faces, warm candle/lamp light against cool teal fog).
Take the *style direction* only. Do not copy any existing commercial game's characters or scenes.
Every character must be an original design.

## Universal rules
- Format: PNG, transparent background, no anti-aliased halo against a colour (clean alpha), no baked drop shadow
  (the game draws its own ground shadow).
- Side view, facing RIGHT (game flips for left). Feet touch the bottom edge of the frame, body centred horizontally.
- Same light direction everywhere: key light from upper-left, warm; cool rim light from the right.
- One outline thickness and one colour palette per character. Frames must keep identical proportions.
- Frames are packed left→right in a single horizontal strip per animation (one PNG per animation, or one atlas
  PNG plus a small JSON listing x, y, w, h per frame). Do not skip or reorder frames.
- Weapon is a SEPARATE sprite (arm + gun) so the game can rotate it to the aim angle. Body frames have no gun.

## Sprite sizes (draw at 2x, game scales down for sharpness)
On-screen size in the current game and the gameplay hitbox, which must NOT change:

| Character | On-screen | Frame size to deliver | Hitbox (w x h) |
|---|---|---|---|
| Player | 48 x 72 | **96 x 144** | 30 x 66 |
| Walker / Spitter | 48 x 72 | **96 x 144** | 28 x 64 |
| Runner (thinner, leaning) | 48 x 72 | **96 x 144** | 26 x 62 |
| Brute (large, heavy) | 64 x 96 | **128 x 192** | 40 x 88 |
| Boss "The Warden" | 80 x 120 | **160 x 240** | 56 x 112 |

Weapon arm sprites (separate, pivot at the shoulder, pointing right): pistol 28x10, SMG 36x10,
shotgun 48x10, rifle 56x10 (2x of the current 14/18/24/28 x 5). Add a muzzle point marker in the JSON.

## Animation list (frame counts are requirements; mapping to code is done after delivery)
**Player:** idle 4, walk 6, run 6, jump 3 (rise, peak, fall), shoot recoil 2, reload 4, melee 4, hurt 2, death 6.
**Walker / Spitter:** idle 4, walk 6, attack 4, hurt 2, death 6 (Spitter: add spit-windup 3).
**Runner:** run 6, attack 3, hurt 2, death 5.
**Brute:** walk 6, slam attack 5, hurt 2, death 7.
**Boss:** walk 6, charge-windup 4, charge 4, slam 5, phase-change roar 4, hurt 2, death 8.

## Environment (per campaign stage; same art direction, unique setting)
Deliver separate layers so the game can scroll them at different speeds. Size: 1920 x 1080 for backgrounds
(game draws at 960 x 540), tileable horizontally.
1. Sky/far layer (soft, low contrast)  2. Mid layer (silhouette buildings/trees)  3. Near layer (dark, partly transparent)
4. Ground tiles 32 x 32 (tileable): top edge tile + body tile  5. Platform tiles 32 x 32
6. Decorations (individual PNGs, 2x size): see per-stage lists below.
7. Cutaway building set (optional): wall, floor, doorway, window (intact + broken), shelf, picture frame,
   cobweb, candle (animated 3 frames), hanging lamp.

Stage decoration lists: 1 Fallen City: ruined houses, streetlights, wrecked cars, fences, signs, rubble.
2 Dark Forest: dead trees, mushrooms, torn tent, lanterns, logs, bushes.
3 Silent Hospital: gurney, wheelchair, medicine cabinet, IV stand, wall lamps, signs, beds.
4 Underground: pipes, support beams, mine cart, water puddles, subway signs, barrels, hanging cables.
5 Dead Factory: machines, conveyor, gears, toxic vats, fire barrels, pipes.
6 Last Stand: tank traps, burned car, tattered flag, pallet barricade, sandbags, barbed wire, fire barrels.

## AI prompt templates (Midjourney / Leonardo / Stable Diffusion)
Use the same style paragraph in every prompt so all assets match.

STYLE (paste into every prompt):
"2D cartoon vector illustration, thick dark outline, soft gradient cel shading, expressive faces, slightly
oversized head, clean shapes, warm key light from upper left, cool rim light, mobile game art, high detail,
flat plain background"

Player:
"Side view, facing right, full body, young survivor with red cap-style headband, green jacket, dark pants, boots,
holding no weapon, neutral idle pose, [STYLE]. Character sheet with idle, walk cycle 6 frames, run cycle 6 frames,
jump 3 frames, same proportions in every frame, white background"

Walker zombie:
"Side view, facing right, full body, shambling zombie, grey-green skin, torn brown shirt, blood stains, red glowing
eyes, arms stretched forward, hunched posture, [STYLE]. Walk cycle 6 frames, attack 4 frames, death 6 frames"

Runner / Brute / Boss: same prompt with "thin athletic, leaning forward", "huge muscular, tiny head, torn pants",
"armoured prison warden with chains, glowing purple eyes, scarred" respectively.

Environment (city):
"Side-scrolling game background, abandoned two-storey building cutaway showing interior rooms with broken
furniture, cobwebs, candles, broken windows, destroyed road, abandoned car, evening fog, [STYLE], no characters,
horizontally tileable, 16:9"

Environment (other stages): replace the setting with the stage description above (forest cabin at night,
hospital corridor, subway tunnel, rusty factory, burning ruined fortress).

Tips: generate a character first, then use that image as the style/character reference for every later frame
(Midjourney `--cref` / `--sref`, Leonardo image guidance) to keep the design consistent. Clean up and cut frames in
an editor (Aseprite, Photoshop, Krita). Check each tool's licence terms before releasing the game commercially.

## Delivery checklist
- [ ] Frame sizes exactly as the table
- [ ] Transparent PNG, feet at the bottom edge, same baseline in every frame
- [ ] Frame order matches the animation list
- [ ] Weapon arms separate, muzzle point marked
- [ ] Licence/source noted for every asset
