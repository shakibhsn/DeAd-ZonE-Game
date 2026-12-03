package com.deadzone;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.TreeMap;
import java.util.prefs.Preferences;
import java.util.stream.Stream;

/**
 * Phase 1: save groundwork (CharacterProfile + SaveBackup).
 * Runs ONLY against the isolated test node (deadzone/test-sidescroller). Aborts before touching anything if -Ddeadzone.test is missing,
 * and proves at the end that the real node (deadzone/sidescroller) is byte-for-byte unchanged.
 * Modes (like the other suites): all | write | read (restart persistence).
 */
public class SaveCompatTest {

    static int pass = 0, fail = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    // ---------- helpers ----------
    static Preferences test() { return Settings.PREFS; }

    static Map<String, String> snapshot(Preferences n) throws Exception { return snapshot(n, ""); }

    static Map<String, String> snapshot(Preferences n, String prefix) throws Exception {
        Map<String, String> m = new TreeMap<>();
        for (String k : n.keys()) m.put(prefix + k, n.get(k, ""));
        for (String c : n.childrenNames()) m.putAll(snapshot(n.node(c), prefix + c + "/"));
        return m;
    }

    /** the old (pre-character) keys, with awkward values on purpose (newline, unicode, quotes) */
    static void populateOldSave() throws Exception {
        Preferences p = test();
        p.clear();
        for (String c : p.childrenNames()) p.node(c).removeNode();
        p.putDouble("music", 0.35);
        p.putDouble("sfx", 0.8);
        p.putBoolean("screenShake", false);
        p.putInt("difficulty", 2);
        p.put("lastName", "Röby \"Z\" <&> 'x'");
        p.putInt("profile.bestScore", 4321);
        p.putInt("profile.bestWave", 9);
        p.putInt("profile.totalKills", 777);
        p.put("history", "100;5;3;60\n200;7;4;90\n");
        p.put("leaderboard.normal", "AAA;500;3;10\nBBB;400;2;9");
        p.put("leaderboard.hard", "HARD;900;6;70");
        p.put("ach.unlocked", "FIRST_BLOOD,SURVIVOR");
        p.putInt("life.KILLS", 777);
        p.putInt("campaign.unlocked", 3);
        p.putInt("campaign.done", 3);
        p.putInt("campaign.stars.1", 3);
        p.node("legacyChild").put("note", "child node data must be backed up too");
        p.flush();
    }

    static Map<String, String> parseBackup(Path file) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        DocumentBuilder b = f.newDocumentBuilder();
        b.setEntityResolver((a, c) -> new InputSource(new StringReader("")));
        Document d = b.parse(new ByteArrayInputStream(Files.readAllBytes(file)));
        NodeList list = d.getElementsByTagName("entry");
        Map<String, String> m = new TreeMap<>();
        for (int i = 0; i < list.getLength(); i++) {
            Element e = (Element) list.item(i);
            Element map = (Element) e.getParentNode();
            Element node = (Element) map.getParentNode();
            String path = "";
            if (!node.getAttribute("name").equals(Settings.PREFS.name())) path = node.getAttribute("name") + "/";
            m.put(path + e.getAttribute("key"), e.getAttribute("value"));
        }
        return m;
    }

    static long countFiles(Path dir, String suffix) throws Exception {
        if (!Files.isDirectory(dir)) return 0;
        try (Stream<Path> s = Files.list(dir)) { return s.filter(p -> p.getFileName().toString().endsWith(suffix)).count(); }
    }

    static boolean oldKeysUnchanged(Map<String, String> old) throws Exception {
        Map<String, String> now = snapshot(test());
        for (Map.Entry<String, String> e : old.entrySet()) if (!e.getValue().equals(now.get(e.getKey()))) return false;
        return true;
    }

    static boolean noNewKeys(Map<String, String> before) throws Exception {
        return before.equals(snapshot(test()));
    }

    static Map<String, String> realNode() throws Exception {
        return Preferences.userRoot().nodeExists("deadzone/sidescroller")
                ? snapshot(Preferences.userRoot().node("deadzone/sidescroller")) : null;
    }

    // ---------- main ----------
    public static void main(String[] a) throws Exception {
        if (System.getProperty("deadzone.test") == null || !test().absolutePath().equals("/deadzone/test-sidescroller")) {
            System.out.println("ABORT: run with -Ddeadzone.test=1 (this suite must never touch real player data)");
            System.exit(2);
        }
        String out = a.length > 0 ? a[0] : ".";
        String mode = a.length > 1 ? a[1] : "all";
        Path base = Paths.get(out, "save-backup-test");

        if (mode.equals("write")) {
            deleteTree(base.resolve("restart"));                 // frische ফোল্ডার: আগের রানের ব্যাকআপ গোনায় না আসে
            SaveBackup.setDirectoryForTests(base.resolve("restart"));
            populateOldSave();
            boolean ok = CharacterProfile.unlockCharacter("ENGINEER") && CharacterProfile.unlockItem("military")
                    && CharacterProfile.unlockItem("cap") && CharacterProfile.save(new CharacterProfile.Loadout(
                    "ENGINEER", "military", "cap", "none", false, false, 3, -1, 5));
            System.out.println("WRITE done ok=" + ok);
            System.exit(ok ? 0 : 1);
        }
        if (mode.equals("read")) {
            CharacterProfile.Loadout l = CharacterProfile.load();
            boolean ok = l.equals(new CharacterProfile.Loadout("ENGINEER", "military", "cap", "none", false, false, 3, -1, 5))
                    && test().getInt("profile.bestScore", 0) == 4321 && test().get("lastName", "").startsWith("R")
                    && test().node("legacyChild").get("note", "").startsWith("child")
                    && CharacterProfile.isMigrated() && countFiles(base.resolve("restart"), ".xml") == 1;
            System.out.println((ok ? "PASS" : "FAIL") + "  after restart: loadout=" + l + " best=" + test().getInt("profile.bestScore", 0)
                    + " backups=" + countFiles(base.resolve("restart"), ".xml"));
            try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
            System.exit(ok ? 0 : 1);
        }

        Map<String, String> realBefore = realNode();
        Path dirOk = base.resolve("ok");
        Path dirBlocked = base.resolve("blocked");
        Files.createDirectories(base);
        Files.deleteIfExists(dirBlocked);
        Files.writeString(dirBlocked, "I am a regular file, so nothing can be created under me");
        Path unusable = dirBlocked.resolve("backups");
        deleteTree(dirOk);

        // ================= 1. old save: defaults, nothing written by reading =================
        populateOldSave();
        Map<String, String> old = snapshot(test());
        int oldCount = old.size();
        SaveBackup.setDirectoryForTests(dirOk);

        check("isolation: tests use the separate node /deadzone/test-sidescroller", test().absolutePath().equals("/deadzone/test-sidescroller"));
        check("old save has no new keys yet (fixture is a pure old-style save)", CharacterProfile.OWN_KEYS.stream().noneMatch(old::containsKey));
        check("old save: load() returns the safe defaults (Soldier, default outfit, no accessories, original colours)",
                CharacterProfile.load().equals(CharacterProfile.Loadout.defaults()));
        check("old save: reading wrote nothing and removed nothing", noNewKeys(old));
        check("old save: not migrated yet", !CharacterProfile.isMigrated());
        check("old save: Soldier is the only unlocked character, default/none the only items",
                CharacterProfile.unlockedCharacters().equals(java.util.Set.of("SOLDIER")) && CharacterProfile.unlockedItems().equals(java.util.Set.of("default", "none")));

        // ================= 2. corrupt / unknown values (before any migration) =================
        test().put("char.selected", "DRAGON");
        test().put("char.unlocked", ",,x,  SCOUT , ,FUTURE_CHAR,");
        test().put("cos.outfit", "laser");
        test().put("cos.head", "");
        test().put("cos.face", "bandana");                 // valid id but not unlocked
        test().put("cos.backpack", "maybe");
        test().putInt("cos.color.jacket", 99);
        test().putInt("cos.color.pants", -7);
        test().put("cos.color.accent", "red");
        test().put("cos.unlocked", "helmet,???,nonsense");
        Map<String, String> corrupt = snapshot(test());
        CharacterProfile.Loadout c = CharacterProfile.load();
        check("corrupt: unknown selected character falls back to Soldier", c.character().equals("SOLDIER"));
        check("corrupt: unknown outfit / empty head fall back to defaults", c.outfit().equals("default") && c.head().equals("none"));
        check("corrupt: a real face item that is not unlocked is not applied", c.face().equals("none"));
        check("corrupt: non-boolean backpack = false; out-of-range or garbage colours = original colour (-1)",
                !c.backpack() && c.jacket() == -1 && c.pants() == -1 && c.accent() == -1);
        check("corrupt: junk in the unlocked lists is ignored, real entries are kept",
                CharacterProfile.unlockedCharacters().equals(java.util.Set.of("SOLDIER", "SCOUT")) && CharacterProfile.unlockedItems().contains("helmet")
                        && !CharacterProfile.unlockedItems().contains("nonsense"));
        check("corrupt: loading never rewrote or deleted the corrupt values", noNewKeys(corrupt));
        CharacterProfile.resetForTests();                                      // removes only the new keys
        check("resetForTests removed only the new keys; every old key is intact", noNewKeys(old));

        boolean refused = false;
        String saved = System.getProperty("deadzone.test");
        System.clearProperty("deadzone.test");
        try { CharacterProfile.resetForTests(); } catch (IllegalStateException e) { refused = true; }
        System.setProperty("deadzone.test", saved);
        check("resetForTests refuses to run without the test property (cannot wipe real data)", refused && noNewKeys(old));

        // ================= 3. backup failure: nothing may be written =================
        SaveBackup.setDirectoryForTests(unusable);
        boolean r1 = CharacterProfile.unlockCharacter("SCOUT");
        check("backup failure: unlockCharacter returns false", !r1);
        check("backup failure: SaveBackup reports the reason", !SaveBackup.lastError().isEmpty());
        check("backup failure: no key was added, none changed (save is exactly as before)", noNewKeys(old));
        check("backup failure: still not migrated (schema.version absent)", !CharacterProfile.isMigrated());
        check("backup failure: save(defaults) also aborts without writing", !CharacterProfile.save(CharacterProfile.Loadout.defaults()) && noNewKeys(old));
        check("backup failure: unlockItem aborts without writing", !CharacterProfile.unlockItem("cap") && noNewKeys(old));
        check("backup failure: load() still returns safe defaults (game keeps working)", CharacterProfile.load().equals(CharacterProfile.Loadout.defaults()));

        // ================= 4. first write with a working backup =================
        SaveBackup.setDirectoryForTests(dirOk);
        boolean r2 = CharacterProfile.unlockCharacter("SCOUT");
        check("backup ok: first new write succeeds", r2);
        check("backup ok: exactly one backup file, no leftover .tmp", countFiles(dirOk, ".xml") == 1 && countFiles(dirOk, ".tmp") == 0);
        Path bak = SaveBackup.lastBackup();
        check("backup ok: lastBackup() points to that file", bak != null && Files.isRegularFile(bak) && Files.size(bak) > 0);
        Map<String, String> inBackup = parseBackup(bak);
        check("backup ok: the backup holds EVERY old key with its exact value (incl. newline, unicode, quotes, child node)", inBackup.equals(old));
        check("backup ok: the backup was taken BEFORE the write (no new keys inside it)", CharacterProfile.OWN_KEYS.stream().noneMatch(inBackup::containsKey));
        check("after first write: schema.version = 2, migrated", CharacterProfile.isMigrated() && test().getInt("schema.version", 0) == 2);
        check("after first write: every old key and value is unchanged", oldKeysUnchanged(old));
        check("after first write: Scout unlocked, Soldier kept", CharacterProfile.unlockedCharacters().equals(java.util.Set.of("SOLDIER", "SCOUT")));

        // ================= 5. later writes: no new backup, persistence, validation =================
        check("later write: save(Scout) succeeds", CharacterProfile.unlockItem("cap") && CharacterProfile.unlockItem("backpack")
                && CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "cap", "none", true, false, 2, 4, -1)));
        check("later writes did not create another backup (only the first write is backed up)", countFiles(dirOk, ".xml") == 1);
        check("persistence: load() returns what was saved",
                CharacterProfile.load().equals(new CharacterProfile.Loadout("SCOUT", "default", "cap", "none", true, false, 2, 4, -1)));
        check("old keys still unchanged after all writes", oldKeysUnchanged(old));

        Map<String, String> good = snapshot(test());
        check("invalid save: unknown outfit rejected", !CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "laser", "cap", "none", false, false, -1, -1, -1)));
        check("invalid save: locked character (Medic) rejected", !CharacterProfile.save(new CharacterProfile.Loadout("MEDIC", "default", "none", "none", false, false, -1, -1, -1)));
        check("invalid save: locked cosmetic (helmet) rejected", !CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "helmet", "none", false, false, -1, -1, -1)));
        check("invalid save: gloves without unlock rejected", !CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "none", "none", false, true, -1, -1, -1)));
        check("invalid save: colour index out of range rejected", !CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "none", "none", false, false, 8, -1, -1)));
        check("invalid save: null rejected; nothing changed by any rejected save", !CharacterProfile.save(null) && noNewKeys(good));
        check("unknown ids can not be unlocked", !CharacterProfile.unlockCharacter("DRAGON") && !CharacterProfile.unlockItem("laser") && noNewKeys(good));
        check("unlocking something already unlocked writes nothing", CharacterProfile.unlockCharacter("SCOUT") && CharacterProfile.unlockCharacter("SOLDIER") && noNewKeys(good));

        // ================= 6. corrupt values after migration + forward compatibility =================
        test().put("char.unlocked", "SOLDIER,SCOUT,FUTURE_CHAR");
        check("forward compat: unlocking a new character keeps an unknown (future) id in the list",
                CharacterProfile.unlockCharacter("MEDIC") && test().get("char.unlocked", "").equals("SOLDIER,SCOUT,FUTURE_CHAR,MEDIC"));
        test().put("char.selected", "ENGINEER");                           // valid id, not unlocked
        test().put("cos.head", "helmet");                                  // valid, not unlocked
        test().putBoolean("cos.gloves", true);                             // not unlocked
        CharacterProfile.Loadout d = CharacterProfile.load();
        check("migrated save: selected-but-locked character/items/gloves are not applied", d.character().equals("SOLDIER") && d.head().equals("none") && !d.gloves());
        test().put("cos.color.jacket", "not a number");
        check("migrated save: garbage colour = original colour", CharacterProfile.load().jacket() == -1);
        check("old keys unchanged after corruption tests", oldKeysUnchanged(old));

        // already migrated: a later write needs no new backup, even if the backup folder were broken
        SaveBackup.setDirectoryForTests(unusable);
        check("already migrated: later writes still work (backup is only for the first write)", CharacterProfile.unlockItem("gloves") && CharacterProfile.isMigrated());
        SaveBackup.setDirectoryForTests(dirOk);

        // ================= 7. SaveBackup on its own =================
        long before = countFiles(dirOk, ".xml");
        boolean b1 = SaveBackup.backup(test()), b2 = SaveBackup.backup(test()), b3 = SaveBackup.backup(test());
        check("SaveBackup: repeated backups never overwrite an earlier file (3 new distinct files)", b1 && b2 && b3 && countFiles(dirOk, ".xml") == before + 3);
        check("SaveBackup: a backup of the current state matches it exactly (verified read-back)", parseBackup(SaveBackup.lastBackup()).equals(snapshot(test())));
        check("SaveBackup: unwritable folder -> false with a message, no exception", !backupTo(unusable) && !SaveBackup.lastError().isEmpty());
        SaveBackup.setDirectoryForTests(dirOk);

        // ================= 7b. Preferences.flush() failure: rollback, no false success, recovery =================
        Path dirFlush = base.resolve("flush");
        deleteTree(dirFlush);
        SaveBackup.setDirectoryForTests(dirFlush);
        try {
            // F1: first write, the flush fails ONCE (the recovery flush then works)
            FakePrefs f1 = FakePrefs.withOldSave();
            Map<String, String> oldF = new TreeMap<>(f1.committed);
            CharacterProfile.setStoreForTests(f1);
            f1.failFlushes = 1;
            boolean ok1 = CharacterProfile.unlockCharacter("SCOUT");
            check("flush failure: the save does NOT report success (returns false)", !ok1);
            check("flush failure: lastError() explains it", CharacterProfile.lastError().startsWith("write failed"));
            check("flush failure: memory view rolled back - no new key left behind", snapshot(f1).equals(oldF));
            check("flush failure: committed (on-disk) data is exactly the original", f1.committed.equals(oldF));
            check("flush failure: not marked as migrated, load() still returns the safe defaults",
                    !CharacterProfile.isMigrated() && CharacterProfile.load().equals(CharacterProfile.Loadout.defaults()));
            check("flush failure: the backup taken before the attempt exists", countFiles(dirFlush, ".xml") == 1);
            check("flush failure recovery: the same save works on retry", CharacterProfile.unlockCharacter("SCOUT")
                    && f1.committed.get("char.unlocked").equals("SOLDIER,SCOUT") && f1.committed.get("schema.version").equals("2"));
            boolean oldIntact = true;
            for (Map.Entry<String, String> e : oldF.entrySet()) oldIntact &= e.getValue().equals(f1.committed.get(e.getKey()));
            check("flush failure recovery: every original key and value is still intact", oldIntact);

            // F2: already migrated; a later save fails on flush -> the PREVIOUS loadout stays
            check("setup: store a good loadout", CharacterProfile.unlockItem("cap")
                    && CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "cap", "none", false, false, 1, -1, -1)));
            CharacterProfile.Loadout goodLoadout = CharacterProfile.load();
            Map<String, String> goodCommitted = new TreeMap<>(f1.committed);
            f1.failFlushes = 100;                                         // every flush fails, also the recovery flush
            boolean ok2 = CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "none", "none", false, false, 5, 6, 7));
            check("persistent flush failure: save returns false", !ok2);
            check("persistent flush failure: memory still holds the previous loadout (not the failed one)", CharacterProfile.load().equals(goodLoadout));
            check("persistent flush failure: committed data untouched (the failed values never reached it)", f1.committed.equals(goodCommitted));
            check("persistent flush failure: the limitation is reported (disk state not confirmed)", CharacterProfile.lastError().contains("not confirmed"));
            f1.failFlushes = 0;
            check("after the store recovers, the same save works",
                    CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "none", "none", false, false, 5, 6, 7))
                            && CharacterProfile.load().jacket() == 5 && f1.committed.get("cos.color.pants").equals("6"));

            // F3: first write while EVERY flush fails: original data safe
            FakePrefs f3 = FakePrefs.withOldSave();
            Map<String, String> old3 = new TreeMap<>(f3.committed);
            CharacterProfile.setStoreForTests(f3);
            f3.failFlushes = 100;
            check("first write, all flushes fail: returns false, memory + disk equal the original save",
                    !CharacterProfile.unlockCharacter("MEDIC") && snapshot(f3).equals(old3) && f3.committed.equals(old3) && !CharacterProfile.isMigrated());
            f3.failFlushes = 0;
            check("first write recovery after the store works again", CharacterProfile.unlockCharacter("MEDIC") && CharacterProfile.isMigrated());

            // F4: an error in the middle of a multi-key write (third key throws) -> everything restored
            FakePrefs f4 = FakePrefs.withOldSave();
            CharacterProfile.setStoreForTests(f4);
            check("setup F4", CharacterProfile.unlockCharacter("SCOUT") && CharacterProfile.unlockItem("military")
                    && CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "military", "none", "none", false, false, 2, 2, 2)));
            Map<String, String> before4 = snapshot(f4);
            Map<String, String> committed4 = new TreeMap<>(f4.committed);
            f4.throwOnKey = "cos.head";
            boolean ok4 = CharacterProfile.save(new CharacterProfile.Loadout("SCOUT", "default", "none", "none", false, false, 7, 7, 7));
            f4.throwOnKey = null;
            check("mid-write error: returns false, the partly written keys are rolled back (memory == before)", !ok4 && snapshot(f4).equals(before4));
            check("mid-write error: committed data unchanged and load() returns the previous loadout",
                    f4.committed.equals(committed4) && CharacterProfile.load().outfit().equals("military") && CharacterProfile.load().jacket() == 2);
        } finally {
            CharacterProfile.setStoreForTests(null);
            SaveBackup.setDirectoryForTests(dirOk);
        }
        check("after the fake-store tests the real test node is still exactly the old save + our writes (nothing leaked)", oldKeysUnchanged(old));

        // ================= 8. real player data was never touched =================
        Map<String, String> realAfter = realNode();
        check("REAL player data (deadzone/sidescroller) is identical before and after this suite",
                realBefore == null ? realAfter == null : realBefore.equals(realAfter));

        SaveBackup.setDirectoryForTests(null);
        try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        System.exit(fail == 0 ? 0 : 1);
    }


    /** In-memory Preferences whose writes are buffered until flush(), like a real backing store; flush/put can be made to fail. */
    static class FakePrefs extends java.util.prefs.AbstractPreferences {
        final Map<String, String> committed = new TreeMap<>();      // what "the disk" holds
        final Map<String, String> pending = new java.util.HashMap<>();   // unflushed changes (null value = deleted)
        int failFlushes = 0;
        String throwOnKey = null;

        FakePrefs() { super(null, ""); }

        static FakePrefs withOldSave() throws Exception {
            FakePrefs f = new FakePrefs();
            f.put("music", "0.35");
            f.put("lastName", "Rafi \"Z\" <&>");
            f.put("profile.bestScore", "4321");
            f.put("history", "100;5;3;60\n200;7;4;90\n");
            f.put("leaderboard.hard", "HARD;900;6;70");
            f.put("campaign.unlocked", "3");
            f.flush();
            return f;
        }

        @Override protected void putSpi(String key, String value) {
            if (key.equals(throwOnKey)) throw new IllegalStateException("simulated write error on " + key);
            pending.put(key, value);
        }
        @Override protected String getSpi(String key) { return pending.containsKey(key) ? pending.get(key) : committed.get(key); }
        @Override protected void removeSpi(String key) { pending.put(key, null); }
        @Override protected void removeNodeSpi() { }
        @Override protected String[] keysSpi() {
            java.util.Set<String> keys = new java.util.TreeSet<>(committed.keySet());
            for (Map.Entry<String, String> e : pending.entrySet()) { if (e.getValue() == null) keys.remove(e.getKey()); else keys.add(e.getKey()); }
            return keys.toArray(new String[0]);
        }
        @Override protected String[] childrenNamesSpi() { return new String[0]; }
        @Override protected java.util.prefs.AbstractPreferences childSpi(String name) { throw new UnsupportedOperationException(); }
        @Override protected void syncSpi() { }
        @Override protected void flushSpi() throws java.util.prefs.BackingStoreException {
            if (failFlushes > 0) { failFlushes--; throw new java.util.prefs.BackingStoreException("simulated flush failure"); }
            for (Map.Entry<String, String> e : pending.entrySet()) { if (e.getValue() == null) committed.remove(e.getKey()); else committed.put(e.getKey(), e.getValue()); }
            pending.clear();
        }
    }

    static boolean backupTo(Path dir) {
        SaveBackup.setDirectoryForTests(dir);
        return SaveBackup.backup(test());
    }

    static void deleteTree(Path p) throws Exception {
        if (!Files.exists(p)) return;
        try (Stream<Path> s = Files.walk(p)) { s.sorted(java.util.Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); }
    }
}
