package com.deadzone;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;

import java.io.File;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/** Phase 4: the six stage environments: assets exist, maps are walkable to the exit, ambushes, loot, lighting; screenshots of every stage. */
public class StageTest {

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
    @SuppressWarnings("unchecked") static List<LootBox> boxes(Game g) throws Exception { return (List<LootBox>) get(g, "boxes"); }
    @SuppressWarnings("unchecked") static List<double[]> ambushes(Game g) throws Exception { return (List<double[]>) get(g, "ambushes"); }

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

    static boolean exists(String image) {
        return StageTest.class.getResource("/images/" + image) != null;
    }

    /** mark every objective of the running stage as completed (test shortcut) */
    static void finishGoals(Game g) {
        StageGoals sg = g.getGoals();
        for (StageGoals.Goal goal : sg.goals()) {
            switch (goal.type()) {
                case KILL -> { for (int i = 0; i < goal.target(); i++) sg.onKill(goal.enemy()); }
                case SURVIVE -> sg.updateTime(goal.target());
                default -> sg.add(goal.type(), goal.target());
            }
        }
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

        // ---------- every referenced image exists ----------
        for (int i = 0; i < 6; i++) {
            StageTheme t = StageTheme.ALL.get(i);
            List<String> names = new java.util.ArrayList<>(List.of(t.sky(), t.far(), t.mid(), t.groundTop(), t.groundBody(), t.brickTop(), t.brickBody(), t.crate(), t.metal()));
            for (StageTheme.Deco d : t.decor()) names.add(d.image());
            boolean ok = true;
            String missing = "";
            for (String n : names) if (!exists(n)) { ok = false; missing += n + " "; }
            check("stage " + (i + 1) + " " + Campaign.STAGES.get(i).name() + ": all " + names.size() + " images exist" + (ok ? "" : " (missing " + missing + ")"), ok);
        }
        check("exit door + bed sprites exist", exists("exit_door.png") && exists("decor_bed.png"));

        // ---------- environments really differ ----------
        java.util.Set<String> skies = new java.util.HashSet<>();
        java.util.Set<String> grounds = new java.util.HashSet<>();
        java.util.Set<StageTheme.Layout> layouts = new java.util.HashSet<>();
        for (StageTheme t : StageTheme.ALL) { skies.add(t.sky()); grounds.add(t.groundTop()); layouts.add(t.layout()); }
        check("six distinct backgrounds, ground tiles and layouts", skies.size() == 6 && grounds.size() == 6 && layouts.size() == 6);
        boolean differentBlocks = true;
        for (int i = 1; i < 6; i++) {
            Level a1 = new Level(Campaign.STAGES.get(i).levelWidth(), StageTheme.ALL.get(i));
            Level a0 = new Level(Campaign.STAGES.get(0).levelWidth(), StageTheme.ALL.get(0));
            if (a1.getBlocks().size() == a0.getBlocks().size() && a1.getBlocks().get(1).x == a0.getBlocks().get(1).x) differentBlocks = false;
        }
        check("platform/obstacle layouts differ between stages", differentBlocks);
        check("Endless level untouched: no exit, default width", new Level(Config.LEVEL_WIDTH).getExitX() < 0);

        // ---------- per-stage play-through checks ----------
        for (int i = 0; i < 6; i++) {
            Campaign.Stage s = Campaign.STAGES.get(i);
            Game g = new Game(sound);
            g.startStage(s, Settings.Difficulty.NORMAL, 0);
            Input in = new Input();
            for (int k = 0; k < 40; k++) g.update(DT, in);
            zombies(g).clear();
            set(g, "spawnTimer", 1e9);
            Player p = g.getPlayer();
            String tag = "stage " + (i + 1) + " (" + s.name() + "): ";

            check(tag + "level width " + (int) s.levelWidth() + ", exit door present but locked until the objectives are done", g.getExitX() == s.levelWidth() - 260 && !g.isExitOpen());

            // loot plan
            List<LootBox> bx = boxes(g);
            long ammo = bx.stream().filter(b -> b.getKind() == LootBox.Kind.AMMO_CRATE).count();
            long hidden = bx.stream().filter(b -> b.getKind() == LootBox.Kind.SUPPLY_BOX).count();
            check(tag + "loot planned: " + ammo + " ammo crates + " + hidden + " hidden supply boxes (<= " + Config.MAX_BOXES + ")", ammo >= 3 && hidden >= 1 && bx.size() <= Config.MAX_BOXES);
            boolean spread = true;
            for (LootBox b : bx) if (b.getCenterX() < 300 || b.getCenterX() > s.levelWidth() - 300) spread = false;
            check(tag + "loot spread inside the map", spread);
            check(tag + "ambush groups placed (" + ambushes(g).size() + ")", ambushes(g).size() >= 2);

            // walk to the end (EXIT) or survive (SURVIVE)
            if (true) {
                finishGoals(g);                                  // objectives are covered by ObjectiveTest; here only the map is tested
                in.press(KeyCode.D);
                in.press(KeyCode.SHIFT);
                double stuckX = p.getX();
                int stuck = 0, frames = 0;
                int ambushSpawned = 0;
                while (!g.isStageComplete() && frames < 60 * 150) {
                    int before = zombies(g).size();
                    g.update(DT, in);
                    if (zombies(g).size() > before + 1) ambushSpawned++;
                    zombies(g).removeIf(z -> true);               // bot ignores zombies, only tests the map
                    p.heal(1000);
                    if (Math.abs(p.getX() - stuckX) < 0.5) stuck++; else { stuck = 0; stuckX = p.getX(); }
                    if (stuck > 8) in.press(KeyCode.SPACE); else if (stuck == 0) in.release(KeyCode.SPACE);
                    frames++;
                }
                in.release(KeyCode.D);
                check(tag + "walkable: bot reaches the exit in " + frames / 60 + "s and the stage completes", g.isStageComplete() && p.getCenterX() >= g.getExitX());
                boolean allFired = true;
                for (double[] am : ambushes(g)) if (am[3] == 0) allFired = false;
                check(tag + "every ambush group was triggered on the way", allFired);
            } else {
                set(g, "time", 29.99);
                g.update(DT, in);
                Zombie boss = g.getBoss();
                check(tag + "the final boss arrives at 30 s and the stage is not finished yet", boss != null && !g.isStageComplete());
                java.lang.reflect.Method dmg = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);
                dmg.setAccessible(true);
                dmg.invoke(g, boss, 999, 1.0, 0.0, boss.getCenterX(), boss.getCenterY());
                g.update(DT, in);
                check(tag + "defeating the boss completes the stage", g.isStageComplete());
            }

            // visuals
            Game v = new Game(sound);
            v.startStage(s, Settings.Difficulty.NORMAL, 0);
            for (int k = 0; k < 60; k++) v.update(DT, new Input());
            zombies(v).clear();
            set(v, "spawnTimer", 1e9);
            double sx = Math.min(s.levelWidth() - 900, 1500);
            v.getPlayer().reset(sx, Level.GROUND_Y - Player.HEIGHT);
            for (int k = 0; k < 40; k++) v.update(DT, new Input());
            zombies(v).clear();
            v.getPlayer().heal(1000);
            zombies(v).add(new Zombie(i % 2 == 0 ? Zombie.Type.WALKER : Zombie.Type.RUNNER, sx + 330, Level.GROUND_Y, 0, 1));
            v.draw(gc);
            Hud.draw(gc, v, new Input(), true, true);
            snap(canvas, out + "/stage" + (i + 1) + ".png");
            if (true) {
                v.getPlayer().reset(s.levelWidth() - 520, Level.GROUND_Y - Player.HEIGHT);
                for (int k = 0; k < 60; k++) { v.update(DT, new Input()); zombies(v).clear(); }
                v.draw(gc);
                snap(canvas, out + "/stage" + (i + 1) + "_exit.png");
            }
        }

        // ---------- Endless after stages ----------
        Game e = new Game(sound);
        e.startStage(Campaign.STAGES.get(3), Settings.Difficulty.NORMAL, 0);
        e.reset(Settings.Difficulty.NORMAL, 0);
        check("Endless after a stage: stage cleared, default level (no exit), default background", e.getStage() == null && e.getExitX() < 0 && e.isMissionPanelVisible());
        for (int k = 0; k < 40; k++) e.update(DT, new Input());
        check("Endless after a stage: player stands on ground and game runs", e.getPlayer().isOnGround());
        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
