# Save Compatibility Report

## Current storage (verified)
- No save *files*. Everything is stored with `java.util.prefs.Preferences` node `deadzone/sidescroller` (Windows registry `HKCU\Software\JavaSoft\Prefs\deadzone\sidescroller`). Tests use `deadzone/test-sidescroller` via `-Ddeadzone.test=1`, so real data is never touched by tests.
- Keys in use: `music`, `sfx`, `screenShake`, `difficulty`; `lastName`, `profile.bestScore|bestTime|bestWave|totalKills|games|playSeconds`, `history`; `leaderboard.easy|normal|hard` (legacy `leaderboard` migrated into Normal); `ach.unlocked`, `life.<STAT>`; `campaign.unlocked|done|best.N|stars.N|time.N` (`MissionTracker` keeps mission progress in memory per game; verified it has no Preferences access).
- Reads are all of the form `PREFS.getX(key, default)`: a missing key returns the default. This is why additive keys are backward compatible: an old profile simply has no new keys.
- `Profile.resetForTests()` removes a fixed key list; new keys must be added to the equivalent reset for tests only.
- Limits: Preferences values are <= 8192 chars, keys <= 80 chars. Our values are short strings/ints.

## Proposed new keys (additive only, never rename/remove existing)
| Key | Type | Default | Meaning |
|---|---|---|---|
| `schema.version` | int | 1 (absent = 1) | 2 after first successful write of new keys |
| `char.selected` | string | `SOLDIER` | enum name |
| `char.unlocked` | csv string | `SOLDIER` | e.g. `SOLDIER,SCOUT` |
| `cos.outfit` / `cos.head` / `cos.face` | string | `default` / `none` / `none` | item ids |
| `cos.backpack` / `cos.gloves` | boolean | false | |
| `cos.color.jacket` / `.pants` / `.accent` | int | -1 (= original sprite colour) | palette index |
| `cos.unlocked` | csv string | `default,none` | item ids |
Unknown/invalid values (e.g. an id from a future version, or an item no longer valid) fall back to the default at load time (`CharacterProfile.load()` validates every value). Nothing is ever deleted when a value is invalid.

## Backward and forward behaviour
- Old save, new game: no new keys -> Soldier + default cosmetics, everything else untouched.
- New save, old game version: old code ignores unknown keys; progress, leaderboard, campaign unaffected.
- Leaderboard entries: **do not change the entry format** in the first release (the string format is parsed by existing code and tests). Character is shown only in the profile. Optional later change needs its own migration.

## Backup and migration procedure
1. Before the first write of any new key: `SaveBackup.backupOnce()` exports the subtree with `Preferences.exportSubtree()` to `<user.home>/.deadzone/backup/prefs-<yyyyMMdd-HHmmss>.xml` (only if `schema.version` is absent). If the backup fails the new keys are still not written (read-only mode with defaults), and the failure is logged.
2. Write new keys, then `schema.version = 2`, then `flush()`.
3. Migration is "do nothing" for old keys (they remain the source of truth); there is no transformation, so there is nothing to corrupt.
4. Restore: documented manual `importPreferences` from the XML (script `scripts/restore-prefs.ps1`, optional).
5. Never use `removeNode()` outside tests.

## Test requirements
Start from a prefs node populated with the exact old key set (fixture) -> load -> assert defaults, assert old values unchanged -> change character/cosmetic -> reload -> assert persisted -> corrupt each new key (empty, garbage, unknown id) -> assert safe defaults and old keys still intact. Restart-persistence runs (as in `run-tests.ps1`) must be extended.

## Flush-failure behaviour (added after the Phase 1 safety check)
`Preferences.put` changes the in-memory/pending state immediately; only `flush()` makes it durable, and Java does not say whether a failed flush wrote part of the data.
`CharacterProfile.guardedWrite` therefore: remembers the current value of its own 12 keys, writes, flushes, and on ANY error (flush or write) puts the remembered values back (removing keys that did not exist) and flushes again. It returns `true` only after a successful flush; `lastError()` says what happened.
Guaranteed: a failed save never reports success; the in-memory view returns to the previous values; only the module's own new keys are ever touched (old keys never are); the backup taken before the first write stays on disk.
Not guaranteed (documented limitation): if the recovery flush also fails, the on-disk state of the new keys is not confirmed (the old keys were never written, so the original player save is not at risk). `lastError()` then contains "not confirmed".
Tested with a fake buffered store (`SaveCompatTest`): single flush failure + recovery, permanent flush failure, failure in the middle of a multi-key write, and retry after the store recovers.

## Phase 3 addition: selectCharacter (2026-12-03)
- `CharacterProfile.selectCharacter(id)` writes only `char.selected` and (if missing) appends the id to `char.unlocked` (unknown future tokens kept). It goes through `guardedWrite` (backup before first write, rollback on failure).
- Selecting the already-active character writes nothing. Invalid ids are refused without writing. Corrupt/unlocked-missing saved values still load as Soldier.
- Verified in `CharacterSelectTest`: old keys identical before/after, backup failure refuses the change, restart keeps the selection.
