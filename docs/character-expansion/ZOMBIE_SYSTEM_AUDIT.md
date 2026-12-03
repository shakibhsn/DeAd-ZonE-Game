# Zombie System Audit and New-Enemy Design

## What exists (verified)
- `Zombie extends Entity`. `enum Type` constants: `WALKER(3 hp,75),RUNNER(2,165),BRUTE(9,55),SPITTER(4,60),BOSS(36,70)`; fields: health, speed, w, h, points, damage, sprite, scale, jump, attackAnim, attackCooldown.
- Sprites: `zombie_walker.png/runner/brute` 64x24 = 4 frames of 16x24, drawn at `scale` (3 or 4, boss 5). Spitter reuses walker sheet; boss reuses brute sheet.
- AI: `update()` -> `switch(type)` (Spitter, Brute slam, Boss state machine, Runner pounce, default `chase`). Contact damage: `Game` loop `z.overlapsEntity(player) && z.tryAttack()` -> `hurtPlayer(z.getDamage(), z.getCenterX())`.
- Damage in: `Game.damageZombie(z, damage, dir, knock, hx, hy)` -> `Zombie.hit()`. Bullets use hitbox + `HIT_PAD=4`.
- Spawn: `Game.spawnZombie()` weights: walker 100; runner min(60,12(w-1)) from wave 2; spitter from wave 3 (cap<=3); brute from wave 4 (cap<=3); none of the special types while a boss lives. Campaign: `StageTheme.Ambush(fraction,type,count)`.
- Drops per type: `Game.rollDrops` (`Config.DROP_*`), score `type.points`.
- Switches over `Zombie.Type` in `Zombie.java` (l.216, 559, 617, 781) and `Game.java` (l.1141) are **statement switches** (verified `default` branches exist or are non-exhaustive) -> adding constants will not break compilation. `Type.values()[ordinal]` in `Game` l.567 -> append only.

## Constraints
- `width/height` are per-Type, so a low crawler hitbox is natural.
- Existing balance (counts, caps, weights) must not change for existing types. New types enter the roll as **extra weights that are 0 before their first wave**, so waves 1-3 of Endless stay bit-for-bit comparable.
- Campaign stage ambush lists are data in `StageTheme`; do not touch existing stages. New types may be added to Stage 4-6 only after approval.

## Proposed design (numbers are starting points, to be playtested)
Appended constants: `CRAWLER, ARMORED, EXPLODER, STALKER`. New logic goes into **new helper classes** called from the existing `switch` (one `case` line each), so `Zombie.java` grows minimally.

| Type | Stats (hp / speed / w x h / dmg) | Behaviour | Telegraph | Counter |
|---|---|---|---|---|
| Crawler | 2 / 95 / 34 x 26 / 8 | Low, wide hitbox on the ground, creeps; attack lunges at ankle height; jumps are disabled; can pass under nothing (no new collision rules) | Low growl sound, dust puff | Aim down; melee works |
| Armored | 12 / 45 / 34 x 70 / 14 | `damageReduction` 60% from front body hits, 100% on head/rear (rear = hit while zombie faces away from the shooter; head = impact y in top 25% of hitbox). Plates break at 50% hp: reduction drops to 25% + particle + sound | Sparks and metal ping on reduced hits, "CLANG" tint | Shotgun at close range, rifle pierce, headshot |
| Exploder | 3 / 110 / 30 x 62 / 0 contact | Runs at player; at distance < 90 px or on death starts a 0.9 s fuse (red pulse, beep rising), then explosion radius 110 px: player 25 dmg (via `hurtPlayer`, difficulty-scaled, falls off with distance), other zombies 10 dmg (chain reaction allowed, depth capped at 3) | Pulse + beeps + ground ring showing radius | Kill at range; kill it near other zombies |
| Stalker | 4 / 190 burst, 70 stalk / 26 x 62 / 16 | Spawns from behind the player, "stalks" at 0.25 alpha, visible only within 160 px or when hit; 1.0 s windup crouch + soft hiss, then pounce (like Runner pounce); becomes fully visible after attacking; cooldown 4 s then hides again | Audio cue + eyes glow before pounce, never invisible during windup | Listen, turn, melee/shotgun |

Integration points:
1. `Zombie.Type` -> append 4 constants (stats).
2. `Zombie.update()` -> 4 new `case` lines delegating to `CrawlerAi/ArmoredLogic/ExploderLogic/StalkerAi` (new package-private classes).
3. `Zombie.hit()` -> before applying damage: `damage = ArmorLogic.apply(this, damage, hitX, hitY)` (armored only; signature gets an extra overload so existing callers/tests remain valid).
4. `Zombie.draw()` -> per-type tint/alpha/low-pose branch; interim art = existing sheets with tint (see CHARACTER_SYSTEM_AUDIT.md section Art).
5. `Game.spawnZombie()` -> add weights (0 until wave 3/4/5/6).
6. `Game` -> one `explode(x,y,radius,playerDmg,zombieDmg)` method (reusing `spawnBurst`, `addShake`, `shockwaves`, `hurtPlayer`, `damageZombie`).
7. `MissionTracker/Achievements/Stat` -> optional new stats; **not** required for the first release of the zombies.
8. Drops: `Config.DROP_*` new constants for the four types.

Risks: exploder chain reactions allocating/looping (cap depth, reuse lists), stalker alpha + `Blend` effects cost (use plain `setGlobalAlpha`), crawler hitbox vs bullets fired from standing height (document it; mouse aim already allows downward shots), armored making the rifle/pistol feel useless (tune reduction), `Type.ordinal` ambushes.

Note (verified): the `default` branches in `Zombie.draw` (l.617, attack pose) and `Game.rollDrops` (l.1141) currently mean "BRUTE/BOSS-like" or "walker-like". New types would silently fall into them, so each new type needs an explicit `case` in those two places.

## Implementation status (2026-12-03)
All four proposed zombies implemented inside `Zombie`/`Game` (no helper classes). Differences from the proposal: armor has no head/rear-by-hitbox rule, only front vs rear (direction); exploder chain depth 3; stalker is cloak-only (no teleport/dash). See FINAL_PHASE_REPORT.md addendum.
