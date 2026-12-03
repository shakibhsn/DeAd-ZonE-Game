package com.deadzone;

import javafx.application.Platform;
import javafx.scene.input.KeyCode;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;
import java.util.prefs.Preferences;

/**
 * Phase 2: character stats foundation. Soldier == the original Player, and each character's modifiers come from ONE table (CharacterType).
 * Uses only the isolated test preferences node.
 */
public class CharacterStatsTest {

    static int pass = 0, fail = 0;
    static final double DT = 1 / 60.0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static boolean near(double a, double b) { return Math.abs(a - b) < 1e-9; }

    static Field field(Object o, String f) throws Exception {
        Class<?> k = o.getClass();
        while (true) {
            try { Field x = k.getDeclaredField(f); x.setAccessible(true); return x; }
            catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
    }
    static Object get(Object o, String f) throws Exception { return field(o, f).get(o); }
    static void set(Object o, String f, Object v) throws Exception { field(o, f).set(o, v); }

    public static void main(String[] a) throws Exception {
        if (System.getProperty("deadzone.test") == null) {
            System.out.println("ABORT: run with -Ddeadzone.test=1");
            System.exit(2);
        }
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { run(a.length > 0 ? a[0] : "."); } catch (Throwable t) { t.printStackTrace(); fail++; }
            done.countDown();
        });
        done.await();
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }

    // ---------- helpers ----------
    static Player player(CharacterType t) {
        Player p = new Player(200, Level.GROUND_Y - Player.HEIGHT);
        p.setStats(t.stats());
        return p;
    }

    /** speed reached after holding right (optionally with Shift = run) for a quarter second */
    static double topSpeed(Player p, boolean run) throws Exception {
        Level level = new Level(Config.LEVEL_WIDTH);
        Input in = new Input();
        in.press(KeyCode.RIGHT);
        if (run) in.press(KeyCode.SHIFT);
        for (int i = 0; i < 30; i++) p.update(DT, in, level);
        return (double) get(p, "vx");
    }

    /** seconds until a reload of the (emptied-by-one) current weapon completes */
    static double reloadSeconds(Player p) {
        p.getWeapon().consumeOne();
        if (!p.startReload()) return -1;
        int ticks = 0;
        while (!p.tickReload(DT) && ticks < 1000) ticks++;
        return (ticks + 1) * DT;
    }

    static void setHealth(Player p, int hp) throws Exception { set(p, "health", hp); }

    static int idle(Player p, double seconds) {
        Level level = new Level(Config.LEVEL_WIDTH);
        Input in = new Input();
        int frames = (int) Math.round(seconds / DT);
        for (int i = 0; i < frames; i++) p.update(DT, in, level);
        return p.getHealth();
    }

    static void run(String out) throws Exception {
        Preferences test = Settings.PREFS;
        check("isolation: running on the test node", test.absolutePath().equals("/deadzone/test-sidescroller"));
        Path backups = Paths.get(out, "character-stats-backup");
        SaveBackup.setDirectoryForTests(backups);
        CharacterProfile.resetForTests();

        // ================= central table =================
        check("four characters, ids identical to CharacterProfile.CHARACTERS",
                CharacterType.values().length == 4 && java.util.Arrays.stream(CharacterType.values()).map(Enum::name).toList().equals(CharacterProfile.CHARACTERS));
        CharacterStats s = CharacterType.SOLDIER.stats();
        check("Soldier: every multiplier 1.0 and no regeneration (identity)", s.equals(CharacterStats.IDENTITY) && s.speedMult() == 1 && s.knockbackMult() == 1
                && s.reloadTimeMult() == 1 && s.ammoPickupMult() == 1 && s.healMult() == 1 && !s.hasRegen());
        CharacterStats sc = CharacterType.SCOUT.stats();
        check("Scout table: speed 1.08, knockback 0.75, rest identity", sc.speedMult() == 1.08 && sc.knockbackMult() == 0.75 && sc.reloadTimeMult() == 1
                && sc.ammoPickupMult() == 1 && sc.healMult() == 1 && !sc.hasRegen());
        CharacterStats en = CharacterType.ENGINEER.stats();
        check("Engineer table: reload 0.80, ammo 1.15, rest identity", en.reloadTimeMult() == 0.80 && en.ammoPickupMult() == 1.15 && en.speedMult() == 1
                && en.knockbackMult() == 1 && en.healMult() == 1 && !en.hasRegen());
        CharacterStats me = CharacterType.MEDIC.stats();
        check("Medic table: heal 1.5, regen after 4 s up to 60 HP, rest identity", me.healMult() == 1.5 && me.regenDelaySeconds() == 4.0 && me.regenCapHp() == 60
                && me.regenPerSecond() > 0 && me.speedMult() == 1 && me.knockbackMult() == 1 && me.reloadTimeMult() == 1 && me.ammoPickupMult() == 1);
        boolean bad1 = false, bad2 = false;
        try { new CharacterStats(0, 1, 1, 1, 1, 4, 0, 0); } catch (IllegalArgumentException e) { bad1 = true; }
        try { new CharacterStats(1, 1, 1, 1, 1, 4, -1, 0); } catch (IllegalArgumentException e) { bad2 = true; }
        check("invalid balance numbers (zero multiplier, negative regen) are rejected", bad1 && bad2);
        check("unknown / null id -> Soldier", CharacterType.fromId("DRAGON") == CharacterType.SOLDIER && CharacterType.fromId(null) == CharacterType.SOLDIER);
        String playerSrc = new String(Files.readAllBytes(new File("src/main/java/com/deadzone/Player.java").toPath()), java.nio.charset.StandardCharsets.UTF_8);
        check("no character-specific conditions in Player.java (it only reads CharacterStats numbers)",
                !playerSrc.contains("SCOUT") && !playerSrc.contains("ENGINEER") && !playerSrc.contains("MEDIC") && !playerSrc.contains("SOLDIER") && !playerSrc.contains("CharacterType.SCOUT"));

        // ================= Soldier == the original Player =================
        Player base = new Player(200, Level.GROUND_Y - Player.HEIGHT);        // default: nothing selected -> Soldier
        check("default Player (nothing saved) uses Soldier identity stats", base.getStats().equals(CharacterStats.IDENTITY));
        check("Soldier walk speed is exactly the original 260", topSpeed(player(CharacterType.SOLDIER), false) == 260.0);
        check("Soldier run speed is exactly the original 400", topSpeed(player(CharacterType.SOLDIER), true) == 400.0);
        Player sk = player(CharacterType.SOLDIER);
        sk.knockback(1);
        check("Soldier knockback is exactly the original (vx 320, vy -280)", (double) get(sk, "vx") == 320.0 && (double) get(sk, "vy") == -280.0);
        check("Soldier reload = original pistol 1.1 s", Math.abs(reloadSeconds(player(CharacterType.SOLDIER)) - 1.1) <= DT);
        Player sa = player(CharacterType.SOLDIER);
        check("Soldier ammo pickup is exactly the nominal amount (8 -> 8, 14 -> 14)", sa.addAmmo(AmmoType.PISTOL, 8) == 8 && sa.addAmmo(AmmoType.PISTOL, 14) == 14);
        Player sh = player(CharacterType.SOLDIER);
        setHealth(sh, 50);
        sh.heal(20);
        check("Soldier heal is exactly the nominal amount (50 + 20 = 70)", sh.getHealth() == 70);
        Player sr = player(CharacterType.SOLDIER);
        setHealth(sr, 30);
        check("Soldier never regenerates (30 HP stays 30 after 60 s)", idle(sr, 60) == 30);
        check("max health unchanged for every character", Config.PLAYER_MAX_HEALTH == 100 && player(CharacterType.MEDIC).getHealth() == 100 && player(CharacterType.SCOUT).getHealth() == 100);
        check("hitbox unchanged for every character", Player.WIDTH == 30 && Player.HEIGHT == 66 && player(CharacterType.ENGINEER).getWidth() == 30 && player(CharacterType.ENGINEER).getHeight() == 66);

        // ================= Scout =================
        check("Scout walk = 260 x 1.08", near(topSpeed(player(CharacterType.SCOUT), false), 260 * 1.08));
        check("Scout run = 400 x 1.08", near(topSpeed(player(CharacterType.SCOUT), true), 400 * 1.08));
        Player sck = player(CharacterType.SCOUT);
        sck.knockback(-1);
        check("Scout knockback received x0.75 horizontally (vx -240), the vertical hop is unchanged (-280)",
                near((double) get(sck, "vx"), -240.0) && (double) get(sck, "vy") == -280.0);
        check("Scout reload, ammo and healing are unchanged",
                Math.abs(reloadSeconds(player(CharacterType.SCOUT)) - 1.1) <= DT && player(CharacterType.SCOUT).addAmmo(AmmoType.PISTOL, 8) == 8);
        Player sch = player(CharacterType.SCOUT);
        setHealth(sch, 50);
        sch.heal(20);
        check("Scout healing unchanged (+20), Scout does not regenerate", sch.getHealth() == 70 && idle(sch, 30) == 70);

        // ================= Engineer =================
        double er = reloadSeconds(player(CharacterType.ENGINEER));
        check("Engineer reload duration x0.80 (pistol 1.1 s -> 0.88 s)", Math.abs(er - 0.88) <= DT);
        Player eu = player(CharacterType.ENGINEER);
        eu.getWeapon().upgrade();                                              // upgrade level 1 already gives x0.85
        double base85 = eu.getWeapon().reloadTime();
        check("Engineer reload stacks with the weapon upgrade (1.1 x 0.85 x 0.80 = 0.748 s)", near(base85, 1.1 * 0.85) && Math.abs(reloadSeconds(eu) - 1.1 * 0.85 * 0.80) <= DT);
        Player ep = player(CharacterType.ENGINEER);
        ep.getWeapon().consumeOne();
        ep.startReload();
        for (int i = 0; i < 26; i++) ep.tickReload(DT);                        // 26/60 = 0.433 s of 0.88 s
        check("Engineer reload progress (HUD bar) uses the same shortened duration (about 49% after 0.433 s)", Math.abs(ep.getReloadProgress() - 0.433 / 0.88) < 0.02);
        Player ea = player(CharacterType.ENGINEER);
        check("Engineer ammo pickup x1.15: 8 -> 9, 14 -> 16, 30 -> 35", ea.addAmmo(AmmoType.PISTOL, 8) == 9 && ea.addAmmo(AmmoType.PISTOL, 14) == 16 && ea.addAmmo(AmmoType.PISTOL, 30) == 35);
        Player ec = player(CharacterType.ENGINEER);
        ec.addAmmo(AmmoType.PISTOL, 1000);
        check("Engineer ammo cap still respected (reserve never exceeds the maximum)", ec.getAmmo(AmmoType.PISTOL) <= Config.MAX_RESERVE_PISTOL && ec.addAmmo(AmmoType.PISTOL, 8) == 0);
        check("Engineer starting ammo is not boosted (new player: pistol reserve 24)", player(CharacterType.ENGINEER).getAmmo(AmmoType.PISTOL) == 24);
        Player enb = player(CharacterType.ENGINEER);
        check("Engineer speed / knockback / healing unchanged", topSpeed(enb, false) == 260.0);
        Player enk = player(CharacterType.ENGINEER);
        enk.knockback(1);
        check("Engineer knockback unchanged (320)", (double) get(enk, "vx") == 320.0);

        // ================= Medic =================
        Player mh = player(CharacterType.MEDIC);
        setHealth(mh, 40);
        mh.heal(20);
        check("Medic healing x1.5: +20 -> +30", mh.getHealth() == 70);
        setHealth(mh, 40);
        mh.heal(8);
        check("Medic healing x1.5: +8 -> +12", mh.getHealth() == 52);
        setHealth(mh, 90);
        mh.heal(40);
        check("Medic healing never exceeds max health (100)", mh.getHealth() == 100);

        Player mr = player(CharacterType.MEDIC);
        setHealth(mr, 40);
        check("Medic: no regeneration during the first 3.9 s without damage", idle(mr, 3.9) == 40);
        int afterOne = idle(mr, 1.6);                                          // 3.9 + 1.6 = 5.5 s total: 4 s delay + 1.5 s regen at 0.2/s
        check("Medic: regeneration has started after the 4 s delay (gradual, not instant)", afterOne == 40 || afterOne == 41);
        int t60 = idle(mr, 300);
        check("Medic: regeneration is gradual and stops at the 60 HP cap (never above)", t60 == 60);
        check("Medic: stays at 60 afterwards (cap holds)", idle(mr, 60) == 60);

        Player md = player(CharacterType.MEDIC);
        setHealth(md, 30);
        idle(md, 10);
        int beforeHit = md.getHealth();
        md.takeDamage(5);
        int afterHit = md.getHealth();
        check("Medic: damage interrupts regeneration for the full 4 s delay again", afterHit == beforeHit - 5 && idle(md, 3.9) == afterHit);
        check("Medic: regeneration resumes after the delay", idle(md, 7) > afterHit);

        Player mhigh = player(CharacterType.MEDIC);
        check("Medic at full health 100: regeneration changes nothing", idle(mhigh, 30) == 100);
        setHealth(mhigh, 80);
        check("Medic above the cap (80 HP): no regeneration (cap is a ceiling, nothing is removed)", idle(mhigh, 60) == 80);
        check("Medic regeneration rate is centralized in the table: 0.5 HP/s, delay 4 s, cap 60", me.regenPerSecond() == 0.5 && me.regenDelaySeconds() == 4.0 && me.regenCapHp() == 60);
        Player m5 = player(CharacterType.MEDIC);
        setHealth(m5, 20);
        check("Medic regeneration: nothing in the first 3.9 s", idle(m5, 3.9) == 20);
        int plus10s = idle(m5, 10.1);                                          // 4 s delay + 10 s of regeneration at 0.5 HP/s = +5 HP
        check("Medic regeneration: 0.5 HP/s after the delay (10 s -> +5 HP, not the old +2)", plus10s >= 24 && plus10s <= 25);
        Player m30 = player(CharacterType.MEDIC);
        setHealth(m30, 10);
        check("Medic regeneration reaches the 60 HP cap in about 104 s and stops there", idle(m30, 110) == 60 && idle(m30, 30) == 60);
        Player mdead = player(CharacterType.MEDIC);
        setHealth(mdead, 0);
        check("Medic: a dead player (0 HP) is not regenerated", idle(mdead, 60) == 0 && mdead.isDead());
        Player mrf = player(CharacterType.MEDIC);
        setHealth(mrf, 55);
        check("Medic: regeneration fills up to exactly 60 and stops there (55 -> 60)", idle(mrf, 60) == 60);
        Player mother = player(CharacterType.MEDIC);
        check("Medic: speed, knockback, reload and ammo are unchanged",
                topSpeed(mother, false) == 260.0 && Math.abs(reloadSeconds(player(CharacterType.MEDIC)) - 1.1) <= DT && player(CharacterType.MEDIC).addAmmo(AmmoType.PISTOL, 8) == 8);

        // ================= selection comes from CharacterProfile (reuses Phase 1) =================
        check("selected() is Soldier for an empty save", CharacterType.selected() == CharacterType.SOLDIER);
        check("save a Medic loadout through CharacterProfile", CharacterProfile.unlockCharacter("MEDIC")
                && CharacterProfile.save(new CharacterProfile.Loadout("MEDIC", "default", "none", "none", false, false, -1, -1, -1)));
        check("a new Player picks up the saved character's stats", new Player(0, 0).getStats().equals(CharacterType.MEDIC.stats()));
        Player rs = new Player(0, 0);
        rs.setStats(CharacterType.SCOUT.stats());
        rs.reset(100, 100);
        check("Player.reset() re-reads the selection (restart of a run applies the saved character)", rs.getStats().equals(CharacterType.MEDIC.stats()));
        rs.setStats(null);
        check("setStats(null) means no bonuses", rs.getStats().equals(CharacterStats.IDENTITY));

        // ================= inside the real Game (pickups run through Game.collect) =================
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        CharacterProfile.save(new CharacterProfile.Loadout("SOLDIER", "default", "none", "none", false, false, -1, -1, -1));
        Game soldierGame = new Game(sound);
        Game medicGame = new Game(sound);
        medicGame.getPlayer().setStats(CharacterType.MEDIC.stats());
        Game engGame = new Game(sound);
        engGame.getPlayer().setStats(CharacterType.ENGINEER.stats());
        Method collect = Game.class.getDeclaredMethod("collect", Pickup.class);
        collect.setAccessible(true);
        setHealth(soldierGame.getPlayer(), 40);
        setHealth(medicGame.getPlayer(), 40);
        collect.invoke(soldierGame, new Pickup(Pickup.Kind.HEALTH, 20, 0, 0, 0, 0));
        collect.invoke(medicGame, new Pickup(Pickup.Kind.HEALTH, 20, 0, 0, 0, 0));
        check("Game health pickup: Soldier +20 (original), Medic +30", soldierGame.getPlayer().getHealth() == 60 && medicGame.getPlayer().getHealth() == 70);
        int soldierBefore = soldierGame.getPlayer().getAmmo(AmmoType.PISTOL), engBefore = engGame.getPlayer().getAmmo(AmmoType.PISTOL);
        collect.invoke(soldierGame, new Pickup(Pickup.Kind.AMMO_PISTOL, 14, 0, 0, 0, 0));
        collect.invoke(engGame, new Pickup(Pickup.Kind.AMMO_PISTOL, 14, 0, 0, 0, 0));
        check("Game ammo pickup: Soldier +14 (original), Engineer +16",
                soldierGame.getPlayer().getAmmo(AmmoType.PISTOL) == soldierBefore + 14 && engGame.getPlayer().getAmmo(AmmoType.PISTOL) == engBefore + 16);
        // ---- the message must show what the character really receives ----
        for (CharacterType type : new CharacterType[]{CharacterType.SOLDIER, CharacterType.SCOUT, CharacterType.ENGINEER, CharacterType.MEDIC}) {
            Game tg = new Game(sound);
            tg.getPlayer().setStats(type.stats());
            setHealth(tg.getPlayer(), 40);
            collect.invoke(tg, new Pickup(Pickup.Kind.HEALTH, 20, 0, 0, 0, 0));
            int received = tg.getPlayer().getHealth() - 40;
            String shown = tg.getToast();
            check("health toast matches the HP really received: " + type.label() + " shows \"" + shown + "\" and gets +" + received,
                    shown.equals("+" + received + " Health") && received == (type == CharacterType.MEDIC ? 30 : 20));
        }
        Player supply = player(CharacterType.MEDIC);
        setHealth(supply, 20);
        int hBefore = supply.getHealth();
        supply.heal(8);
        check("supply-crate heal: Medic +8 -> +12, and the message number equals the real gain", supply.getHealth() - hBefore == supply.scaledHeal(8) && supply.scaledHeal(8) == 12);
        check("supply-crate numbers for the other characters: Soldier 8/8, Engineer ammo 9, Scout 8/8",
                player(CharacterType.SOLDIER).scaledHeal(8) == 8 && player(CharacterType.SOLDIER).scaledAmmo(8) == 8
                        && player(CharacterType.ENGINEER).scaledAmmo(8) == 9 && player(CharacterType.ENGINEER).scaledHeal(8) == 8 && player(CharacterType.SCOUT).scaledAmmo(8) == 8);
        for (int i = 0; i < 120; i++) soldierGame.update(DT, new Input());
        check("Game with Soldier still runs normally for 2 s (no exceptions, player alive, wave 1)", !soldierGame.getPlayer().isDead() && soldierGame.getWave() == 1);

        // ================= cleanup (test node only) =================
        CharacterProfile.resetForTests();
        SaveBackup.setDirectoryForTests(null);
        try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
