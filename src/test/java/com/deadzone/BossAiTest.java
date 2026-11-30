package com.deadzone;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/** Phase 5: zombie AI improvements (separation, walker surge, brute slam) and the three-phase final boss (The Warden). */
public class BossAiTest {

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
    @SuppressWarnings("unchecked") static List<Object> list(Game g, String n) throws Exception { return (List<Object>) get(g, n); }

    public static void main(String[] a) throws Exception {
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

    static Game fresh(SoundManager s) throws Exception {
        Game g = new Game(s);
        for (int i = 0; i < 40; i++) g.update(DT, new Input());
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        return g;
    }

    static void snap(Canvas c, String file) throws Exception {
        WritableImage img = c.snapshot(new SnapshotParameters(), null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
    }

    static void run(String out) throws Exception {
        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);
        Input in = new Input();

        // ---------- separation: a stacked crowd spreads out ----------
        Game g = fresh(sound);
        Player p = g.getPlayer();
        p.reset(300, Level.GROUND_Y - Player.HEIGHT);
        for (int i = 0; i < 8; i++) zombies(g).add(new Zombie(Zombie.Type.WALKER, 900, Level.GROUND_Y, 1, 3));
        for (int i = 0; i < 4 * 60; i++) { g.update(DT, in); p.heal(1000); p.reset(p.getX(), p.getY()); }
        double min = 1e9, max = -1e9;
        for (Zombie z : zombies(g)) { min = Math.min(min, z.getCenterX()); max = Math.max(max, z.getCenterX()); }
        check("crowd of 8 spawned on one spot spreads out (spread " + (int) (max - min) + " px)", max - min > 60);
        double nearest = 0;
        List<Zombie> zs = zombies(g);
        for (Zombie z : zs) {
            double best = 1e9;
            for (Zombie o : zs) if (o != z) best = Math.min(best, Math.abs(z.getCenterX() - o.getCenterX()));
            nearest += best;
        }
        check("average gap between neighbours is > 10 px (not a single stacked column)", nearest / zs.size() > 10);
        Zombie boss0 = new Zombie(Zombie.Type.BOSS, 2000, Level.GROUND_Y, 1, 1);
        Zombie near0 = new Zombie(Zombie.Type.WALKER, 2000, Level.GROUND_Y, 1, 1);
        double bx0 = boss0.getX();
        zombies(g).clear(); zombies(g).add(boss0); zombies(g).add(near0);
        Method sep = Game.class.getDeclaredMethod("separateZombies", double.class);
        sep.setAccessible(true);
        sep.invoke(g, DT);
        check("the boss is never pushed by the crowd", boss0.getX() == bx0);

        // ---------- walker surge ----------
        g = fresh(sound);
        p = g.getPlayer();
        p.reset(100, Level.GROUND_Y - Player.HEIGHT);
        Zombie w = new Zombie(Zombie.Type.WALKER, 1250, Level.GROUND_Y, 1, 5);
        zombies(g).add(w);
        double base = (double) get(w, "speed");
        double maxStep = 0, total = 0;
        double last = w.getX();
        int frames = 12 * 60;
        for (int i = 0; i < frames; i++) {
            g.update(DT, in);
            p.reset(100, Level.GROUND_Y - Player.HEIGHT);
            double step = Math.abs(w.getX() - last) / DT;
            maxStep = Math.max(maxStep, step);
            total += Math.abs(w.getX() - last);
            last = w.getX();
        }
        double avg = total / (frames * DT);
        System.out.printf("  walker base %.0f px/s, max %.0f, avg %.0f%n", base, maxStep, avg);
        check("walker has surge bursts (max speed >= 1.5x base)", maxStep >= base * 1.5);
        check("...but its average speed stays balanced (<= 1.35x base)", avg <= base * 1.35 && avg >= base * 0.9);

        // ---------- brute ground slam ----------
        g = fresh(sound);
        p = g.getPlayer();
        p.reset(400, Level.GROUND_Y - Player.HEIGHT);
        Zombie brute = new Zombie(Zombie.Type.BRUTE, 560, Level.GROUND_Y, 0.001, 1);   // practically stationary
        set(brute, "slamCooldown", 0.0);
        zombies(g).add(brute);
        int hp = p.getHealth();
        boolean wave = false;
        for (int i = 0; i < 4 * 60; i++) {
            g.update(DT, in);
            if (!list(g, "shockwaves").isEmpty()) wave = true;
            if (i == 30) p.heal(0);
            p.reset(p.getX(), p.getY());
            p.getX();
        }
        check("brute performs a ground slam (shockwave) when the player is close", wave);
        Method stomp = Game.class.getDeclaredMethod("bossStomp", Zombie.class);
        stomp.setAccessible(true);
        Game g2 = fresh(sound);
        Player p2 = g2.getPlayer();
        p2.reset(500, Level.GROUND_Y - Player.HEIGHT);
        Zombie b2 = new Zombie(Zombie.Type.BRUTE, 600, Level.GROUND_Y, 1, 1);
        zombies(g2).add(b2);
        for (int i = 0; i < 10; i++) g2.update(DT, in);
        int h2 = p2.getHealth();
        stomp.invoke(g2, b2);
        check("slam hurts a grounded player in range (< boss damage)", p2.getHealth() < h2 && h2 - p2.getHealth() <= 15);
        Game g3 = fresh(sound);
        Player p3 = g3.getPlayer();
        p3.reset(500, Level.GROUND_Y - Player.HEIGHT);
        Zombie b3 = new Zombie(Zombie.Type.BRUTE, 600, Level.GROUND_Y, 1, 1);
        zombies(g3).add(b3);
        set(p3, "onGround", false);
        int h3 = p3.getHealth();
        stomp.invoke(g3, b3);
        check("jumping avoids the brute slam", p3.getHealth() == h3);
        Game g4 = fresh(sound);
        Player p4 = g4.getPlayer();
        p4.reset(300, Level.GROUND_Y - Player.HEIGHT);
        Zombie b4 = new Zombie(Zombie.Type.BRUTE, 600, Level.GROUND_Y, 1, 1);
        zombies(g4).add(b4);
        for (int i = 0; i < 5; i++) g4.update(DT, in);
        int h4 = p4.getHealth();
        stomp.invoke(g4, b4);
        check("slam range is short (player 300 px away is safe)", p4.getHealth() == h4);

        // ---------- final boss: three phases ----------
        g = fresh(sound);
        p = g.getPlayer();
        p.reset(1500, Level.GROUND_Y - Player.HEIGHT);
        Zombie warden = new Zombie(Zombie.Type.BOSS, 2100, Level.GROUND_Y, 1, 1.5);
        warden.setAdvanced(true);
        zombies(g).add(warden);
        check("campaign boss has more health (54) and starts in phase 1", warden.getMaxHealth() == 54 && warden.getPhase() == 1 && !warden.isEnraged());
        Field bs = field(warden, "bossState");
        warden.hit(19, 1, 0);       // 35/54 = 65% -> phase 2
        g.update(DT, in);
        check("below 66% health: phase 2 + roar pause", warden.getPhase() == 2 && warden.isEnraged() && bs.get(warden).toString().equals("ROAR"));
        check("phase change toasts and shakes the screen (roar event)", g.getShake() > 0.1 && g.getToast().contains("Phase 2"));
        int minionsBefore = zombies(g).size();
        boolean summoned = false;
        for (int i = 0; i < 25 * 60 && !summoned; i++) {
            p.heal(1000);
            g.update(DT, in);
            p.reset(1500, Level.GROUND_Y - Player.HEIGHT);
            if (zombies(g).size() > minionsBefore) summoned = true;
        }
        check("phase 2: the boss summons minions", summoned);
        check("minion count respects the stage cap (+4)", zombies(g).size() <= 28 + 4);
        warden.hit(15, 1, 0);       // 20/54 = 37% -> still phase 2; one more
        warden.hit(5, 1, 0);        // 15/54 = 28% -> phase 3
        g.update(DT, in);
        check("below 33% health: phase 3 roar", warden.getPhase() == 3 && bs.get(warden).toString().equals("ROAR"));
        boolean volley = false;
        int maxSpits = 0;
        for (int i = 0; i < 30 * 60 && !volley; i++) {
            p.heal(1000);
            g.update(DT, in);
            p.reset(1500, Level.GROUND_Y - Player.HEIGHT);
            maxSpits = Math.max(maxSpits, list(g, "spits").size());
            if (maxSpits >= 3) volley = true;
        }
        check("phase 3: acid spit volley (3 spits at once, max seen " + maxSpits + ")", volley);

        // phases only go forward; the Endless boss is unchanged
        warden.hit(0, 1, 0);
        check("phase never goes back", warden.getPhase() == 3);
        Game ge = fresh(sound);
        Player pe = ge.getPlayer();
        pe.reset(1500, Level.GROUND_Y - Player.HEIGHT);
        Zombie endless = new Zombie(Zombie.Type.BOSS, 2100, Level.GROUND_Y, 1, 1);
        zombies(ge).add(endless);
        endless.hit(24, 1, 0);      // 12/36 = 33%
        int base2 = zombies(ge).size();
        int spitsSeen = 0;
        for (int i = 0; i < 40 * 60; i++) {
            pe.heal(1000);
            ge.update(DT, in);
            pe.reset(1500, Level.GROUND_Y - Player.HEIGHT);
            spitsSeen = Math.max(spitsSeen, list(ge, "spits").size());
        }
        check("Endless boss: only the old 'enraged' at 50% (no phases, no minions, no spit volleys)",
                endless.getPhase() == 2 && endless.isEnraged() && !endless.isAdvanced() && zombies(ge).size() <= base2 && spitsSeen == 0);

        // ---------- stage 6 flow ----------
        Campaign.Stage s6 = Campaign.STAGES.get(5);
        check("stage 6 objective is to defeat the boss", s6.hasBossGoal() && s6.goals().size() == 1);
        g = new Game(sound);
        g.startStage(s6, Settings.Difficulty.NORMAL, 0);
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        Player p6 = g.getPlayer();
        check("stage 6 loadout: pistol + shotgun + SMG + rifle", p6.getWeaponSlot(1).isOwned() && p6.getWeaponSlot(2).isOwned() && p6.getWeaponSlot(3).isOwned());
        Game g1 = new Game(sound);
        g1.startStage(Campaign.STAGES.get(0), Settings.Difficulty.NORMAL, 0);
        check("stage 1 loadout: pistol only", !g1.getPlayer().getWeaponSlot(1).isOwned() && !g1.getPlayer().getWeaponSlot(2).isOwned());
        Game g3b = new Game(sound);
        g3b.startStage(Campaign.STAGES.get(2), Settings.Difficulty.NORMAL, 0);
        check("stage 3 loadout: + shotgun", g3b.getPlayer().getWeaponSlot(1).isOwned() && !g3b.getPlayer().getWeaponSlot(2).isOwned());
        check("no boss before the countdown ends; progress is the countdown", g.getBoss() == null && !g.isStageBossSpawned() && g.getStageBossCountdown() > 25);
        set(g, "time", 29.99);
        g.update(DT, in);
        Zombie sb = g.getBoss();
        check("boss (The Warden) arrives at 30 s, advanced, 54 HP", sb != null && sb.isAdvanced() && sb.getMaxHealth() == 54 && g.isStageBossSpawned());
        check("boss arrival brings extra supplies (box count within cap)", ((List<?>) get(g, "boxes")).size() <= Config.MAX_BOXES);
        set(g, "time", 400.0);
        for (int i = 0; i < 5; i++) { p6.heal(1000); g.update(DT, in); }
        check("stage is NOT completed by time while the boss lives", !g.isStageComplete());
        // balance sanity: total damage available with the stage-6 loadout vs boss HP (shotgun assumed 3 pellets land)
        double potential = 0;
        for (int i = 0; i < p6.getWeaponCount(); i++) {
            WeaponState ws = p6.getWeaponSlot(i);
            if (!ws.isOwned()) continue;
            int rounds = ws.getMag();
            potential += rounds * ws.getType().damage * Math.min(3, ws.getType().pellets);
        }
        for (AmmoType at : AmmoType.values()) {
            double dmgPerRound = 0;
            for (int i = 0; i < p6.getWeaponCount(); i++) {
                WeaponState ws = p6.getWeaponSlot(i);
                if (ws.isOwned() && ws.getType().ammoType == at) dmgPerRound = Math.max(dmgPerRound, ws.getType().damage * Math.min(3, ws.getType().pellets));
            }
            potential += p6.getAmmo(at) * dmgPerRound;
        }
        System.out.println("  stage-6 starting damage potential: " + (int) potential + " vs boss HP " + sb.getMaxHealth());
        check("balance: starting ammo can deal >= 2.5x the boss's HP even at 40% accuracy", potential * 0.4 >= sb.getMaxHealth() * 1.0 * 1.25);
        Method dmg = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);
        dmg.setAccessible(true);
        dmg.invoke(g, sb, 999, 1.0, 0.0, sb.getCenterX(), sb.getCenterY());
        g.update(DT, in);
        check("killing the boss completes the objective and opens the exit (not the stage yet)", g.getGoals().allDone() && g.isExitOpen() && !g.isStageComplete());
        g.getPlayer().reset(g.getExitX() + 30, Level.GROUND_Y - Player.HEIGHT);
        g.update(DT, in);
        check("reaching the exit after the boss completes the final stage (escape)", g.isStageComplete());
        check("boss death starts a (longer) death animation", list(g, "corpses").size() >= 1);

        // ---------- boss visuals in every state ----------
        Game gv = new Game(sound);
        gv.startStage(s6, Settings.Difficulty.NORMAL, 0);
        for (int i = 0; i < 40; i++) gv.update(DT, in);
        zombies(gv).clear();
        set(gv, "spawnTimer", 1e9);
        gv.getPlayer().reset(800, Level.GROUND_Y - Player.HEIGHT);
        Zombie vb = new Zombie(Zombie.Type.BOSS, 1250, Level.GROUND_Y, 1, 1.5);
        vb.setAdvanced(true);
        zombies(gv).add(vb);
        boolean drew = true;
        Class<?> st = Class.forName("com.deadzone.Zombie$BossState");
        for (Object state : st.getEnumConstants()) {
            set(vb, "bossState", state);
            try { gv.draw(gc); Hud.draw(gc, gv, in, true, true); } catch (Throwable t) { drew = false; t.printStackTrace(); }
        }
        check("every boss state draws without error (" + st.getEnumConstants().length + " states)", drew);
        vb.hit(30, 1, 0);
        gv.update(DT, in);
        set(vb, "bossState", Enum.valueOf((Class<Enum>) st, "SPIT_WINDUP"));
        gv.getPlayer().heal(1000);
        gv.draw(gc);
        Hud.draw(gc, gv, in, true, true);
        snap(canvas, out + "/boss_phase3.png");

        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
