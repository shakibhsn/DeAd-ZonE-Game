# Regression Test Plan

Framework (verified): headless harness classes with their own `main()` and `check(name, boolean)`, one JVM per suite via `scripts/run-tests.ps1` (JavaFX loaded without Maven), separate prefs node (`-Ddeadzone.test=1`), restart-persistence runs for Phase5/Phase7/Campaign/Objective, Stress soak, screenshots in `build/test-output`. No JUnit. New suites follow the same pattern and are added to the suite list.

## Baseline that must stay green (current, last verified)
Phase1 30, Phase2 63, Phase3 74, Phase5 59, Phase6 64, Phase7 56, Map 12, Fixes 45, CombatFx 27, Campaign 51, Stage 48, BossAi 31, Objective 114, HudLayout 34, Stress 10 = all pass. Record this before step 1 and compare after every step. Maven `mvn package` has **never been run on this machine**; run it once where Maven exists.

## New suites and cases
**SaveCompatTest**: old-key fixture loads; defaults for each missing new key; invalid/garbage/unknown ids -> safe defaults; old keys unchanged after writing new ones; backup file created exactly once; backup failure does not lose data; restart persistence of character + cosmetics.
**CharacterTest**: Soldier == identity (same speed, damage, reload, heal as before: compare numbers against pre-change constants); Scout speed x1.08 and damage x1.10 and knockback x0.75; Engineer reload x0.80 with clamp when combined with upgrade level 1/2/3, ammo pickup x1.15 (not starting ammo, not capped past `MAX_RESERVE_*`); Medic heal x1.5 clamped at 100, regen only when out of combat 4 s and <= 60 HP, regen never counts as damage-free achievement; hitbox/health unchanged for all; switching character resets stats; characters work in Endless and every campaign stage.
**CosmeticTest**: default loadout image pixel-identical to `player.png`; every combination of outfit x head x face x backpack x gloves composes without exception, same size as base (16x24 grid), no pixel outside frame; transparency preserved; per-frame alignment (head layer follows head y shift); palette swap changes only the known source colours; cache returns same instance for same loadout; hurt tint still applies; hitbox constants untouched.
**NewZombieTest**: per type: stats, hitbox, spawn only from configured wave, caps, drops, score, kill stats; Crawler low hitbox hit/miss by aim height; Armored front/rear/head damage, plate-break threshold; Exploder fuse, radius fall-off, difficulty scaling, chain reaction depth cap, no self-kill of player beyond damage rules, killing it at range; Stalker stealth alpha rules, always visible during windup, audio cue flag, attack cooldown; none spawn during boss; ambush ordinals stay valid.
**CharacterUiTest**: pane builds, buttons enabled, selecting locked item blocked with requirement text, Confirm persists, Cancel does not, Back returns to menu, screenshot at 960x540; `HudLayoutTest` untouched.
**Existing suites**: Phase2 spawn tests must show identical spawn weights for the 5 old types in waves 1-3; Stage/Campaign unchanged; leaderboard format unchanged.

## Manual checklist (needs a person, not automated)
New game each mode, each character, each weapon; hurt/heal/armor; reload feel; explosion readability; stalker fairness; cosmetics visible during walk/jump/aim/reload/melee; menu navigation incl. pause/game-over; settings persistence after restart; low-memory machine play for 10 minutes.

## Performance/memory budgets (from current Stress results)
update <= 0.05 ms/frame, draw+HUD <= 0.2 ms/frame, heap growth in 4 min soak stays < 20 MB at -Xmx160m (currently update 0.015, draw 0.076, heap 4->12 MB). Extra: 40 zombies including 6 exploders and 3 stalkers, 300 particles, character change 100 times -> no leak (cache LRU).
