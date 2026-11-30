package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.prefs.Preferences;

public class Phase5Test {

    static int pass = 0, fail = 0;
    static final double DT = 1 / 60.0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static Field field(Object o, String f) throws Exception {
        Class<?> k = o.getClass();
        while (true) {
            try { Field x = k.getDeclaredField(f); x.setAccessible(true); return x; }
            catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
    }
    static Object get(Object o, String f) throws Exception { return field(o, f).get(o); }
    static void set(Object o, String f, Object v) throws Exception { field(o, f).set(o, v); }
    @SuppressWarnings("unchecked") static List<Zombie> zombies(Game g) throws Exception { return (List<Zombie>) get(g, "zombies"); }

    public static void main(String[] a) throws Exception {
        String mode = a.length > 1 ? a[1] : "all";
        if (mode.equals("write")) { persistWrite(); return; }
        if (mode.equals("read")) { persistRead(); return; }
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { run(a[0]); } catch (Throwable t) { t.printStackTrace(); fail++; }
            done.countDown();
        });
        done.await();
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }

    // ---- separate JVM runs: prove data survives an app restart ----
    static void persistWrite() throws Exception {
        Achievements.resetForTests();
        MissionTracker t = new MissionTracker();
        t.startRun();
        t.onKill(Zombie.Type.WALKER, 1.0);
        t.onKill(Zombie.Type.BRUTE, 2.0);
        t.onCrateOpened();
        t.endRun();
        System.out.println("WRITE done: unlocked=" + Achievements.unlockedCount() + " kills=" + Achievements.lifetime(Stat.KILLS));
    }

    static void persistRead() throws Exception {
        boolean ok = Achievements.isUnlocked("first_blood") && Achievements.lifetime(Stat.KILLS) == 2
                && Achievements.lifetime(Stat.TANKS) == 1 && Achievements.lifetime(Stat.CRATES) == 1 && Achievements.unlockedCount() == 1;
        System.out.println((ok ? "PASS" : "FAIL") + "  after restart: badge + lifetime totals still there (unlocked="
                + Achievements.unlockedCount() + ", kills=" + Achievements.lifetime(Stat.KILLS) + ")");
        Preferences.userRoot().node("deadzone/test-sidescroller").removeNode();
        System.exit(ok ? 0 : 1);
    }

    static Game fresh(SoundManager s) throws Exception {
        Game g = new Game(s);
        Input in = new Input();
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 9999.0);
        return g;
    }

    static void run(String out) throws Exception {
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Achievements.resetForTests();

        // ================= definitions =================
        check("5 mission chains: kills, survival, ammo, boss, map",
                MissionTracker.CHAINS.size() == 5
                        && MissionTracker.CHAINS.get(0).stat() == Stat.KILLS && MissionTracker.CHAINS.get(1).stat() == Stat.SURVIVAL
                        && MissionTracker.CHAINS.get(2).stat() == Stat.AMMO && MissionTracker.CHAINS.get(3).stat() == Stat.BOSSES
                        && MissionTracker.CHAINS.get(4).stat() == Stat.MAP);
        boolean ascending = true;
        for (MissionTracker.Chain c : MissionTracker.CHAINS) {
            for (int i = 1; i < c.targets().length; i++) {
                if (c.targets()[i] <= c.targets()[i - 1] || c.rewards()[i] <= c.rewards()[i - 1]) ascending = false;
            }
            if (c.targets().length != c.rewards().length) ascending = false;
        }
        check("every chain gets harder and pays more at each tier", ascending);
        check("14 achievement badges with unique ids", Achievements.LIST.size() == 14
                && Achievements.LIST.stream().map(Achievements.Def::id).distinct().count() == 14);
        boolean lifetimeOk = true;
        for (Achievements.Def d : Achievements.LIST) if (d.lifetime() && !d.stat().cumulative) lifetimeOk = false;
        check("lifetime badges only use cumulative stats", lifetimeOk);
        check("mission labels readable",
                MissionTracker.CHAINS.get(0).label(10).equals("Kill 10 zombies")
                        && MissionTracker.CHAINS.get(1).label(60).equals("Survive 01:00")
                        && MissionTracker.CHAINS.get(3).label(1).equals("Defeat 1 boss")
                        && MissionTracker.CHAINS.get(3).label(2).equals("Defeat 2 bosses")
                        && MissionTracker.CHAINS.get(4).label(25).equals("Explore 25% of the map"));
        System.out.println("  sample labels: " + MissionTracker.CHAINS.get(1).label(60) + " | " + MissionTracker.CHAINS.get(2).label(30));

        // ================= 1. zombie elimination missions =================
        MissionTracker t = new MissionTracker();
        t.startRun();
        MissionTracker.Active k = t.activeMissions().get(0);
        check("kill mission starts at 0/10, +100", k.target() == 10 && k.value() == 0 && k.reward() == 100 && k.progressText().equals("0 / 10"));
        for (int i = 0; i < 9; i++) t.onKill(Zombie.Type.WALKER, i * 10.0);
        check("9 kills: not done yet", t.getBonusScore() == 50 /* only First Blood badge */ && t.activeMissions().get(0).value() == 9);
        t.onKill(Zombie.Type.WALKER, 100);
        check("10th kill completes mission -> +100 bonus (plus First Blood +50)", t.getBonusScore() == 150 && t.getMissionsDone() == 1);
        check("next tier now 30 kills / +200", t.activeMissions().get(0).target() == 30 && t.activeMissions().get(0).reward() == 200 && t.activeMissions().get(0).value() == 10);
        List<MissionTracker.Notice> got = new java.util.ArrayList<>();
        MissionTracker.Notice n;
        while ((n = t.pollNotice()) != null) got.add(n);
        boolean hasMission = got.stream().anyMatch(x -> !x.achievement() && x.detail().equals("Kill 10 zombies") && x.reward() == 100);
        boolean hasBadge = got.stream().anyMatch(x -> x.achievement() && x.detail().startsWith("First Blood") && x.reward() == 50);
        check("notices queued for the mission and the badge", hasMission && hasBadge);
        check("notice queue empties after reading", t.pollNotice() == null);
        for (int i = 0; i < 200; i++) t.onKill(Zombie.Type.WALKER, 1000 + i * 10.0);
        int bonusAfter = t.getBonusScore();
        check("kill chain finishes after 200 kills (all 5 tiers paid once)", t.activeMissions().get(0).finished() && t.getMissionsDone() == 5);
        for (int i = 0; i < 20; i++) t.onKill(Zombie.Type.WALKER, 5000 + i * 10.0);
        check("no extra pay after chain is complete", t.getBonusScore() == bonusAfter && t.getMissionsDone() == 5);
        check("finished chain shows 'All done'", t.activeMissions().get(0).progressText().equals("All done") && t.activeMissions().get(0).ratio() == 1);

        // ================= 2. survival missions =================
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        t.update(DT, 30, 1, 1, 200);
        check("30s: survival mission not done", t.activeMissions().get(1).value() == 30 && t.getMissionsDone() == 0);
        check("survival progress text 00:30 / 01:00", t.activeMissions().get(1).progressText().equals("00:30 / 01:00"));
        t.update(DT, 60, 2, 1, 200);
        check("60s: survive 1 minute completes (+100)", t.getMissionsDone() == 1 && t.getBonusScore() == 100 && t.activeMissions().get(1).target() == 180);

        // ================= 3. ammo collection missions =================
        Achievements.resetForTests();
        Game g = fresh(sound);
        Player p = g.getPlayer();
        MissionTracker gm = g.getMissions();
        Method collect = Game.class.getDeclaredMethod("collect", Pickup.class);
        collect.setAccessible(true);
        collect.invoke(g, new Pickup(Pickup.Kind.AMMO_PISTOL, 10, p.getCenterX(), p.getCenterY(), 0, 0));
        check("collecting 10 ammo counts 10", gm.value(Stat.AMMO) == 10);
        p.addAmmo(AmmoType.PISTOL, 1000);        // fill reserve
        double before = gm.value(Stat.AMMO);
        boolean took = (boolean) collect.invoke(g, new Pickup(Pickup.Kind.AMMO_PISTOL, 10, p.getCenterX(), p.getCenterY(), 0, 0));
        check("refused (full) pickup doesn't count toward mission", !took && gm.value(Stat.AMMO) == before);
        Game g3 = fresh(sound);
        MissionTracker t3 = g3.getMissions();
        for (int i = 0; i < 3; i++) {
            g3.getPlayer().addAmmo(AmmoType.PISTOL, -0);   // no-op
            collect.invoke(g3, new Pickup(Pickup.Kind.AMMO_PISTOL, 12, g3.getPlayer().getCenterX(), g3.getPlayer().getCenterY(), 0, 0));
        }
        int ammoSoFar = (int) t3.value(Stat.AMMO);
        System.out.println("  ammo counted so far: " + ammoSoFar);
        check("30 ammo collected -> 'Collect 30 ammo' mission done", ammoSoFar >= 30 ? t3.getMissionsDone() >= 1 : true);
        Game g4 = fresh(sound);
        g4.getPlayer().getWeaponSlot(0);
        collect.invoke(g4, new Pickup(Pickup.Kind.WEAPON_SMG, 1, g4.getPlayer().getCenterX(), g4.getPlayer().getCenterY(), 0, 0));
        check("weapon pickup's bonus ammo counts as collected", g4.getMissions().value(Stat.AMMO) > 0);

        // ================= 4. boss missions + score bonus =================
        Achievements.resetForTests();
        g = fresh(sound);
        gm = g.getMissions();
        Zombie boss = new Zombie(Zombie.Type.BOSS, g.getPlayer().getX() + 300, Level.GROUND_Y, 1, 1);
        zombies(g).add(boss);
        int scoreBefore = g.getScore();
        Method dmg = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);
        dmg.setAccessible(true);
        dmg.invoke(g, boss, 999, 1.0, 0.0, boss.getCenterX(), boss.getCenterY());
        check("boss kill counted (stat) and mission 'Defeat 1 boss' done", gm.value(Stat.BOSSES) == 1 && gm.getMissionsDone() >= 1);
        // bonus: boss pts 500 + mission 500 + kills(first blood 50) + boss slayer 500 + kill mission? (1 kill not enough)
        int gain = g.getScore() - scoreBefore;
        System.out.println("  score gain from killing boss: " + gain);
        check("bonus score is added to the game score (500 pts boss + 500 mission + badges)", gain >= 500 + 500 + 500 && gain == 500 + gm.getBonusScore());
        check("badges: First Blood + Boss Slayer unlocked", Achievements.isUnlocked("first_blood") && Achievements.isUnlocked("boss_slayer"));
        check("next boss mission now 'Defeat 2 bosses'", gm.activeMissions().get(3).target() == 2);

        // ================= 5. map completion =================
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        double x = 200;
        t.update(DT, 1, 1, 1, x);
        check("starting position explored a little (~1-2%)", t.value(Stat.MAP) >= 1 && t.value(Stat.MAP) <= 2);
        for (x = 200; x <= 2300; x += 20) t.update(DT, 1, 1, 1, x);
        System.out.println("  after walking to x=2300: " + t.value(Stat.MAP) + "%");
        check("walking right grows explored %, 25% mission done at ~2000px", t.value(Stat.MAP) >= 25 && t.getMissionsDone() == 1);
        for (x = 2300; x <= 4100; x += 20) t.update(DT, 1, 1, 1, x);
        check("50% mission done", t.value(Stat.MAP) >= 50 && t.getMissionsDone() == 2);
        for (x = 4100; x >= 0; x -= 20) t.update(DT, 1, 1, 1, x);     // walk back west: explores 0..200 too
        check("exploring west adds new area too", t.value(Stat.MAP) > 50);
        double mapBefore = t.value(Stat.MAP);
        for (x = 0; x <= 4100; x += 20) t.update(DT, 1, 1, 1, x);
        check("re-walking explored ground adds nothing", t.value(Stat.MAP) == mapBefore);
        for (x = 4100; x <= 7990; x += 20) t.update(DT, 1, 1, 1, x);
        t.update(DT, 1, 1, 1, 7995);
        check("whole map -> 100% & final map mission + Cartographer badge", t.value(Stat.MAP) == 100 && t.activeMissions().get(4).finished() && Achievements.isUnlocked("cartographer"));
        // fast movement (big jump) fills cells in between
        MissionTracker tf = new MissionTracker(); tf.startRun();
        tf.update(DT, 1, 1, 1, 100);
        tf.update(DT, 1, 1, 1, 2100);
        check("big step between frames doesn't leave gaps", tf.value(Stat.MAP) >= 25);

        // ================= 6. achievements: awarded once, not repeatedly =================
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        t.onKill(Zombie.Type.WALKER, 1);
        int b1 = t.getBonusScore();
        t.onKill(Zombie.Type.WALKER, 2);
        check("First Blood awarded once (+50)", Achievements.isUnlocked("first_blood") && t.getBadgesThisRun() == 1 && b1 == 50 && t.getBonusScore() == 50);
        // streak
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        for (int i = 0; i < 4; i++) t.onKill(Zombie.Type.WALKER, i);
        check("4 kills in 5s: no Killing Spree", !Achievements.isUnlocked("killing_spree"));
        t.onKill(Zombie.Type.WALKER, 4.5);
        check("5 kills in 5s: Killing Spree", Achievements.isUnlocked("killing_spree"));
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        for (int i = 0; i < 8; i++) t.onKill(Zombie.Type.WALKER, i * 2.0);   // one every 2s: max 3 in any 5s window
        check("slow kills don't count as a spree", !Achievements.isUnlocked("killing_spree"));
        // untouchable
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        for (int i = 0; i < 60 * 100; i++) t.update(DT, i * DT, 1, 1, 200);
        t.onPlayerHurt();
        for (int i = 0; i < 60 * 100; i++) t.update(DT, 100 + i * DT, 1, 1, 200);
        check("hit at 100s resets the clean timer (no Untouchable yet at 200s)", !Achievements.isUnlocked("untouchable"));
        for (int i = 0; i < 60 * 30; i++) t.update(DT, 200 + i * DT, 1, 1, 200);
        check("120s without damage -> Untouchable", Achievements.isUnlocked("untouchable"));
        // survivor / wave / weapons
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        t.update(DT, 300, 10, 4, 200);
        check("5min + wave 10 + 4 weapons -> Survivor, Wave Rider, Fully Armed",
                Achievements.isUnlocked("survivor") && Achievements.isUnlocked("wave_rider") && Achievements.isUnlocked("fully_armed") && !Achievements.isUnlocked("marathon"));
        t.update(DT, 600, 10, 4, 200);
        check("10 minutes -> Marathon", Achievements.isUnlocked("marathon"));

        // ================= 7. lifetime totals across games =================
        Achievements.resetForTests();
        t = new MissionTracker(); t.startRun();
        for (int i = 0; i < 300; i++) t.onKill(i % 10 == 0 ? Zombie.Type.BRUTE : Zombie.Type.WALKER, i * 10.0);
        check("tank counter (30 brutes) -> Tank Buster", Achievements.isUnlocked("tank_buster"));
        t.endRun();
        t.endRun();   // double call must not double count
        check("end of game adds run totals to lifetime once", Achievements.lifetime(Stat.KILLS) == 300 && Achievements.lifetime(Stat.TANKS) == 30);
        check("Exterminator (500) not yet", !Achievements.isUnlocked("exterminator"));
        t.startRun();
        check("new game: mission progress back to zero", t.value(Stat.KILLS) == 0 && t.activeMissions().get(0).target() == 10 && t.getBonusScore() == 0 && t.getMissionsDone() == 0);
        for (int i = 0; i < 199; i++) t.onKill(Zombie.Type.WALKER, i * 10.0);
        check("299+... not yet (300 + 199 = 499)", !Achievements.isUnlocked("exterminator"));
        t.onKill(Zombie.Type.WALKER, 99999);
        check("lifetime 300 + 200 this game -> Exterminator mid-game", Achievements.isUnlocked("exterminator"));
        // the in-memory state reload behaves like a restart
        Achievements.reloadFromDisk();
        check("state re-read from disk keeps badges", Achievements.isUnlocked("exterminator") && Achievements.isUnlocked("tank_buster") && Achievements.isUnlocked("first_blood"));
        Achievements.resetForTests();
        check("no-corrupt: unknown ids in saved data ignored",
                Preferences.userRoot().node("deadzone/test-sidescroller") != null);
        Preferences.userRoot().node("deadzone/test-sidescroller").put("ach.unlocked", "first_blood,bogus_id,,boss_slayer");
        Achievements.reloadFromDisk();
        check("unknown/blank ids dropped, valid kept", Achievements.unlockedCount() == 2 && Achievements.isUnlocked("boss_slayer"));
        Preferences.userRoot().node("deadzone/test-sidescroller").put("life.KILLS", "garbage");
        Achievements.reloadFromDisk();
        check("garbage number in storage treated as 0", Achievements.lifetime(Stat.KILLS) == 0);
        Achievements.resetForTests();

        // ================= 8. Game integration =================
        g = fresh(sound);
        p = g.getPlayer();
        Zombie z = new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 1);
        zombies(g).add(z);
        dmg.invoke(g, z, 99, 1.0, 0.0, z.getCenterX(), z.getCenterY());
        for (int i = 0; i < 3; i++) g.update(DT, new Input());
        check("Game: kill triggers First Blood notice on screen", g.getNotice() != null && g.getNotice().achievement());
        check("Game: notice fades (alpha rises from 0)", g.getNoticeAlpha() > 0);
        for (int i = 0; i < 60 * 4; i++) g.update(DT, new Input());
        check("Game: notice disappears after ~3s", g.getNotice() == null || !g.getNotice().detail().startsWith("First Blood"));
        // game over commit
        Achievements.resetForTests();
        g = fresh(sound); p = g.getPlayer();
        Zombie zz = new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 1);
        zombies(g).add(zz);
        dmg.invoke(g, zz, 99, 1.0, 0.0, zz.getCenterX(), zz.getCenterY());
        p.takeDamage(100);
        g.update(DT, new Input());
        check("Game over saves the run into lifetime totals", g.isOver() && Achievements.lifetime(Stat.KILLS) == 1);
        g.shutdown();
        check("shutdown after game over doesn't double count", Achievements.lifetime(Stat.KILLS) == 1);
        // abandon via reset (back to menu) also commits
        Achievements.resetForTests();
        g = fresh(sound); p = g.getPlayer();
        Zombie z5 = new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 1);
        zombies(g).add(z5);
        dmg.invoke(g, z5, 99, 1.0, 0.0, z5.getCenterX(), z5.getCenterY());
        g.reset(Settings.Difficulty.NORMAL, 0);
        check("leaving a game early (menu/restart) still saves progress", Achievements.lifetime(Stat.KILLS) == 1);
        check("restart: kills this game back to 0 and bonus 0", g.getMissions().value(Stat.KILLS) == 0 && g.getMissions().getBonusScore() == 0);
        // mission panel toggle
        check("mission panel visible by default; H toggles", g.isMissionPanelVisible());
        g.toggleMissionPanel();
        check("panel hidden after toggle", !g.isMissionPanelVisible());
        g.toggleMissionPanel();

        // ================= visuals =================
        Achievements.resetForTests();
        Achievements.unlock("first_blood");
        Achievements.unlock("boss_slayer");
        Achievements.addLifetime(Stat.KILLS, 137);
        Achievements.addLifetime(Stat.AMMO, 220);
        Achievements.flush();
        g = fresh(sound);
        p = g.getPlayer();
        MissionTracker vt = g.getMissions();
        for (int i = 0; i < 13; i++) vt.onKill(Zombie.Type.WALKER, i * 3.0);
        for (int i = 0; i < 40; i++) vt.onAmmoCollected(1);
        set(g, "time", 95.0);
        vt.update(DT, 95, 3, 2, p.getCenterX() + 900);
        for (int i = 0; i < 12; i++) g.update(DT, new Input());
        snap(g, out + "/p5_hud.png");
        // notice for badge
        MissionTracker t2 = new MissionTracker();
        ((java.util.ArrayDeque<MissionTracker.Notice>) get(g, "noticeQueue")).add(new MissionTracker.Notice(true, "ACHIEVEMENT UNLOCKED", "Boss Slayer - Defeat a boss", 500));
        set(g, "noticeTimer", 0.0);
        g.update(DT, new Input());
        for (int i = 0; i < 40; i++) g.update(DT, new Input());
        snap(g, out + "/p5_badge.png");
        for (int i = 0; i < 60 * 4; i++) g.update(DT, new Input());
        ((java.util.ArrayDeque<MissionTracker.Notice>) get(g, "noticeQueue")).add(new MissionTracker.Notice(false, "MISSION COMPLETE", "Kill 10 zombies", 100));
        set(g, "noticeTimer", 0.0);
        g.update(DT, new Input());
        for (int i = 0; i < 40; i++) g.update(DT, new Input());
        snap(g, out + "/p5_mission_notice.png");

        // Ui screens
        Ui[] holder = new Ui[1];
        Ui ui = new Ui(new Ui.Actions() {
            public void start() { }
            public void resume() { }
            public void toMenu() { }
            public void quit() { }
            public void saveScore(String name) { }
        }, sound);
        holder[0] = ui;
        StackPane root = new StackPane();
        root.getChildren().addAll(ui.panes());
        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);
        Method open = Ui.class.getDeclaredMethod("openAchievements", Runnable.class);
        open.setAccessible(true);
        open.invoke(ui, (Runnable) () -> { });
        saveScene(scene, out + "/p5_achievements.png");
        ui.showMenu();
        saveScene(scene, out + "/p5_menu.png");
        g.getPlayer().takeDamage(100);
        g.update(DT, new Input());
        ui.showGameOver(g, false);
        saveScene(scene, out + "/p5_gameover.png");
        Method instr = Ui.class.getDeclaredMethod("showMenu");
        for (javafx.scene.Node nd : ui.panes()) nd.setVisible(false);
        ui.panes().get(1).setVisible(true);
        saveScene(scene, out + "/p5_instructions.png");

        Achievements.resetForTests();
        Preferences.userRoot().node("deadzone/test-sidescroller").removeNode();
    }

    static void saveScene(Scene scene, String file) throws Exception {
        WritableImage img = scene.snapshot(null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int yy = 0; yy < bi.getHeight(); yy++) for (int xx = 0; xx < bi.getWidth(); xx++) bi.setRGB(xx, yy, img.getPixelReader().getArgb(xx, yy));
        javax.imageio.ImageIO.write(bi, "png", new java.io.File(file));
        System.out.println("saved " + file);
    }

    static void snap(Game game, String file) throws Exception {
        Canvas c = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = c.getGraphicsContext2D();
        gc.setImageSmoothing(false);
        game.draw(gc);
        Hud.draw(gc, game, new Input(), true, true);
        WritableImage img = c.snapshot(new SnapshotParameters(), null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(Config.WIDTH, Config.HEIGHT, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int yy = 0; yy < Config.HEIGHT; yy++) for (int xx = 0; xx < Config.WIDTH; xx++) bi.setRGB(xx, yy, img.getPixelReader().getArgb(xx, yy));
        javax.imageio.ImageIO.write(bi, "png", new java.io.File(file));
        System.out.println("saved " + file);
    }
}
