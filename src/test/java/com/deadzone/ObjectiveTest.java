package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.prefs.Preferences;

/** Phases 6-9: stage objectives (supplies, key, generators, kills, survive, boss, escape), loot variations, weapon upgrades,
 *  stars / stats persistence, victory + stage-complete + game-over screens, new audio. */
public class ObjectiveTest {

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
    @SuppressWarnings("unchecked") static List<Pickup> pickups(Game g) throws Exception { return (List<Pickup>) get(g, "pickups"); }

    public static void main(String[] a) throws Exception {
        String mode = a.length > 1 ? a[1] : "all";
        if (mode.equals("write")) {
            Campaign.resetForTests();
            Campaign.complete(0, 500, 2, 140);
            Campaign.complete(0, 900, 3, 120);
            Campaign.complete(0, 300, 1, 200);
            System.out.println("WRITE done");
            return;
        }
        if (mode.equals("read")) {
            boolean ok = Campaign.stars(0) == 3 && Campaign.bestTime(0) == 120 && Campaign.bestScore(0) == 900 && Campaign.totalStars() == 3
                    && Campaign.unlockedCount() == 2;
            System.out.println((ok ? "PASS" : "FAIL") + "  after restart: stars=" + Campaign.stars(0) + " bestTime=" + Campaign.bestTime(0) + " total=" + Campaign.totalStars());
            Campaign.resetForTests();
            try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
            System.exit(ok ? 0 : 1);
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

    static Game stage(SoundManager s, int index) throws Exception {
        Game g = new Game(s);
        g.startStage(Campaign.STAGES.get(index), Settings.Difficulty.NORMAL, 0);
        for (int i = 0; i < 40; i++) g.update(DT, new Input());
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        for (double[] am : (List<double[]>) get(g, "ambushes")) am[3] = 1;      // no ambushes in these tests
        return g;
    }

    static void place(Player p, double x) throws Exception {
        set(p, "x", x - Player.WIDTH / 2);
        set(p, "y", Level.GROUND_Y - Player.HEIGHT);
        set(p, "vx", 0.0);
        set(p, "vy", 0.0);
    }

    static void touch(Player p, StageItem it) throws Exception {
        set(p, "x", it.getCenterX() - Player.WIDTH / 2);
        set(p, "y", it.getY() - 10);
        set(p, "vx", 0.0);
        set(p, "vy", 0.0);
    }

    static StageItem first(Game g, StageItem.Kind k) {
        for (StageItem i : g.getStageItems()) if (i.getKind() == k && !i.isDone()) return i;
        return null;
    }

    static void kill(Game g, Zombie z) throws Exception {
        zombies(g).add(z);
        Method dmg = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);
        dmg.setAccessible(true);
        dmg.invoke(g, z, 999, 1.0, 0.0, z.getCenterX(), z.getCenterY());
    }

    static void buttons(Node n, List<Button> out) {
        if (n instanceof Button b) out.add(b);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) buttons(c, out);
    }
    static Button find(Node pane, String text) {
        List<Button> l = new ArrayList<>();
        buttons(pane, l);
        for (Button b : l) if (b.getText().equals(text)) return b;
        return null;
    }
    static boolean hasLabel(Node pane, String text) {
        List<Label> l = new ArrayList<>();
        labels(pane, l);
        return l.stream().anyMatch(x -> x.getText().contains(text));
    }
    static void labels(Node n, List<Label> out) {
        if (n instanceof Label l) out.add(l);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) labels(c, out);
    }
    static void snap(Canvas c, String file) throws Exception {
        WritableImage img = c.snapshot(new SnapshotParameters(), null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
    }
    static void saveScene(Scene scene, String file) throws Exception {
        WritableImage img = scene.snapshot(null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
    }

    static String last = "";

    static void run(String out) throws Exception {
        Ui.animations = false;
        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Input in = new Input();
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);

        // ================= StageGoals unit tests =================
        StageGoals sg = new StageGoals(List.of(
                StageGoals.Goal.of(StageGoals.Type.COLLECT, 2, "supplies"),
                StageGoals.Goal.of(StageGoals.Type.KEY, 1, "key"),
                StageGoals.Goal.kill(Zombie.Type.SPITTER, 2, "spitters"),
                StageGoals.Goal.of(StageGoals.Type.SURVIVE, 30, "survive")));
        check("fresh goals: nothing done, 0%", !sg.allDone() && sg.doneCount() == 0 && sg.fraction() == 0 && sg.firstRemaining().equals("supplies"));
        sg.add(StageGoals.Type.COLLECT, 1);
        check("one of two supplies: not done, progress 1", !sg.isDone(0) && sg.progress(0) == 1 && sg.pollCompleted() == -1);
        sg.add(StageGoals.Type.COLLECT, 5);
        check("progress capped at the target; completion event once", sg.progress(0) == 2 && sg.pollCompleted() == 0 && sg.pollCompleted() == -1);
        sg.onKill(Zombie.Type.WALKER);
        sg.onKill(Zombie.Type.BRUTE);
        check("only the named enemy type counts for KILL goals", sg.progress(2) == 0);
        sg.onKill(Zombie.Type.SPITTER);
        sg.onKill(Zombie.Type.SPITTER);
        sg.onKill(Zombie.Type.SPITTER);
        check("2 spitters complete the kill goal (not more)", sg.isDone(2) && sg.progress(2) == 2);
        sg.updateTime(12.7);
        check("survive goal follows time (12 of 30 s)", sg.progress(3) == 12 && !sg.isDone(3));
        sg.updateTime(500);
        check("survive goal completes and caps", sg.isDone(3) && sg.progress(3) == 30);
        check("firstRemaining names the unfinished key goal", sg.firstRemaining().equals("key") && !sg.allDone());
        sg.add(StageGoals.Type.KEY, 1);
        check("all done -> allDone, 100%", sg.allDone() && sg.fraction() == 1 && sg.firstRemaining().isEmpty());

        // ================= stage content: goals, items =================
        for (int i = 0; i < 6; i++) {
            Campaign.Stage s = Campaign.STAGES.get(i);
            Game g = stage(sound, i);
            String tag = "stage " + (i + 1) + ": ";
            int collect = 0, gens = 0, keys = 0;
            for (StageGoals.Goal goal : s.goals()) {
                if (goal.type() == StageGoals.Type.COLLECT) collect = goal.target();
                if (goal.type() == StageGoals.Type.GENERATOR) gens = goal.target();
                if (goal.type() == StageGoals.Type.KEY) keys = goal.target();
            }
            int caches = 0, genItems = 0, keyItems = 0;
            boolean inside = true;
            for (StageItem it : g.getStageItems()) {
                if (it.getKind() == StageItem.Kind.CACHE) caches++;
                if (it.getKind() == StageItem.Kind.GENERATOR) genItems++;
                if (it.getKind() == StageItem.Kind.KEY) keyItems++;
                if (it.getCenterX() < 700 || it.getCenterX() > s.levelWidth() - 700) inside = false;
            }
            check(tag + "has goals (" + s.goals().size() + "); items match: caches=" + caches + " (need " + collect + "+1 spare), generators=" + genItems + ", key=" + keyItems,
                    !s.goals().isEmpty() && caches == (collect > 0 ? collect + 1 : 0) && genItems == gens && keyItems == keys);
            check(tag + "all objective items are inside the playable area, away from the start and the exit", inside);
            Game g2 = stage(sound, i);
            boolean same = g.getStageItems().size() == g2.getStageItems().size();
            for (int k = 0; same && k < g.getStageItems().size(); k++) same = g.getStageItems().get(k).getCenterX() == g2.getStageItems().get(k).getCenterX();
            check(tag + "item placement is the same every time (replayable)", same);
            check(tag + "exit starts locked", !g.isExitOpen() && g.getGoals() != null && !g.getGoals().allDone());
        }
        Game endless = new Game(sound);
        for (int i = 0; i < 40; i++) endless.update(DT, in);
        check("Endless has no goals, items or exit", endless.getGoals() == null && endless.getStageItems().isEmpty() && endless.getExitX() < 0);

        // ================= stage 1: supplies =================
        Game g = stage(sound, 0);
        Player p = g.getPlayer();
        p.takeDamage(30);
        for (int i = 0; i < 80; i++) g.update(DT, in);         // let invulnerability end
        int hp0 = p.getHealth();
        int ammo0 = p.getAmmo(AmmoType.PISTOL);
        StageItem c1 = first(g, StageItem.Kind.CACHE);
        touch(p, c1);
        g.update(DT, in);
        check("touching a supply cache collects it (+1 progress, +8 health, +8 ammo)",
                c1.isDone() && g.getGoals().progress(0) == 1 && p.getHealth() == hp0 + 8 && p.getAmmo(AmmoType.PISTOL) == ammo0 + 8);
        touch(p, c1);
        g.update(DT, in);
        check("a collected cache can't be collected twice", g.getGoals().progress(0) == 1);
        // reach the exit while locked
        place(p, g.getExitX() + 40);
        g.update(DT, in);
        check("exit is locked until objectives are done: reaching it does nothing", !g.isStageComplete());
        check("...and the game says why (toast)", g.getToast().contains("Exit locked") && g.getToast().contains("supplies"));
        StageItem c2 = first(g, StageItem.Kind.CACHE);
        touch(p, c2);
        g.update(DT, in);
        StageItem c3 = first(g, StageItem.Kind.CACHE);
        touch(p, c3);
        g.update(DT, in);
        g.update(DT, in);
        check("3 supplies collected: objective complete", g.getGoals().allDone());
        check("...the exit door opens (with a message)", g.isExitOpen() && g.getToast().contains("EXIT"));
        set(g, "time", 100.0);
        p.heal(100);
        place(p, g.getExitX() + 40);
        g.update(DT, in);
        check("then reaching the exit completes the stage", g.isStageComplete());
        check("stars: full health + under par time = 3", g.getStageStars() == 3);
        Game gs = stage(sound, 0);
        StageTest.finishGoals(gs);
        set(gs, "time", Campaign.STAGES.get(0).parSeconds() + 50.0);
        place(gs.getPlayer(), gs.getExitX() + 40);
        gs.update(DT, in);
        check("slow finish with good health = 2 stars", gs.isStageComplete() && gs.getStageStars() == 2);
        Game gl = stage(sound, 0);
        StageTest.finishGoals(gl);
        set(gl, "time", 20.0);
        set(gl.getPlayer(), "health", 30);
        place(gl.getPlayer(), gl.getExitX() + 40);
        gl.update(DT, in);
        check("fast finish with low health = 2 stars", gl.isStageComplete() && gl.getStageStars() == 2);
        Game gb = stage(sound, 0);
        StageTest.finishGoals(gb);
        set(gb, "time", Campaign.STAGES.get(0).parSeconds() + 50.0);
        set(gb.getPlayer(), "health", 30);
        place(gb.getPlayer(), gb.getExitX() + 40);
        gb.update(DT, in);
        check("slow + low health = 1 star (completion only)", gb.getStageStars() == 1);

        // ================= stage 2: hidden key =================
        g = stage(sound, 1);
        p = g.getPlayer();
        StageItem key = first(g, StageItem.Kind.KEY);
        double keyHeight = Level.GROUND_Y - key.getY();
        check("the key is hidden up high (on a platform, " + (int) keyHeight + " px above the ground)", keyHeight > 60);
        set(p, "x", key.getCenterX() - Player.WIDTH / 2);
        set(p, "y", key.getY());
        set(p, "vy", 0.0);
        g.update(DT, in);
        check("touching the key collects it", key.isDone() && g.getGoals().progress(0) == 1 && g.getToast().contains("key"));

        // ================= stage 3: kill the right enemies =================
        g = stage(sound, 2);
        p = g.getPlayer();
        for (int i = 0; i < 3; i++) kill(g, new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 1));
        check("killing walkers doesn't advance 'defeat the Spitters'", g.getGoals().progress(1) == 0);
        kill(g, new Zombie(Zombie.Type.SPITTER, p.getX() + 300, Level.GROUND_Y, 0, 1));
        kill(g, new Zombie(Zombie.Type.SPITTER, p.getX() + 300, Level.GROUND_Y, 0, 1));
        check("two Spitter kills complete it", g.getGoals().isDone(1) && g.getGoals().progress(1) == 2);

        // ================= stage 4: generators + survive =================
        g = stage(sound, 3);
        p = g.getPlayer();
        StageItem gen = first(g, StageItem.Kind.GENERATOR);
        place(p, gen.getCenterX() + 400);
        g.update(DT, in);
        check("far from a generator: no prompt, E does nothing", g.getPromptItem() == null);
        in.press(KeyCode.E); g.update(DT, in); in.release(KeyCode.E);
        check("...pressing E far away doesn't activate it", !gen.isDone() && g.getGoals().progress(0) == 0);
        place(p, gen.getCenterX() + 40);
        g.update(DT, in);
        check("near a generator: 'E Activate' prompt appears", g.getPromptItem() == gen);
        in.press(KeyCode.E); g.update(DT, in); in.release(KeyCode.E);
        check("E activates the generator (+1, toast, lamp on)", gen.isDone() && g.getGoals().progress(0) == 1 && g.getToast().contains("Generator"));
        place(p, gen.getCenterX() + 40);
        g.update(DT, in);
        check("an active generator has no prompt any more", g.getPromptItem() == null);
        StageItem gen2 = first(g, StageItem.Kind.GENERATOR);
        place(p, gen2.getCenterX());
        in.press(KeyCode.E); g.update(DT, in); in.release(KeyCode.E);   // prompt needs one update first
        g.update(DT, in);
        in.press(KeyCode.E); g.update(DT, in); in.release(KeyCode.E);
        check("both generators activated -> power objective done", g.getGoals().isDone(0));
        check("the survive objective (60 s) is still needed", !g.getGoals().allDone() && !g.isExitOpen());
        set(g, "time", 61.0);
        g.update(DT, in);
        check("after 60 s the exit opens", g.getGoals().allDone() && g.isExitOpen());
        // E near both a generator and a crate: generator wins
        Game ge = stage(sound, 3);
        StageItem gg = first(ge, StageItem.Kind.GENERATOR);
        ((List<LootBox>) get(ge, "boxes")).add(new LootBox(LootBox.Kind.AMMO_CRATE, gg.getCenterX() + 30, Level.GROUND_Y));
        place(ge.getPlayer(), gg.getCenterX() + 20);
        ge.update(DT, in);
        in.press(KeyCode.E); ge.update(DT, in); in.release(KeyCode.E);
        check("E near a generator AND a crate activates the generator first", gg.isDone());

        // ================= stage 5: tanks =================
        g = stage(sound, 4);
        p = g.getPlayer();
        kill(g, new Zombie(Zombie.Type.BRUTE, p.getX() + 300, Level.GROUND_Y, 0, 1));
        check("one Tank is not enough", !g.getGoals().isDone(1) && g.getGoals().progress(1) == 1);
        kill(g, new Zombie(Zombie.Type.BRUTE, p.getX() + 300, Level.GROUND_Y, 0, 1));
        check("two Tanks complete the objective", g.getGoals().isDone(1));

        // ================= loot variations =================
        g = stage(sound, 0);
        p = g.getPlayer();
        Method collect = Game.class.getDeclaredMethod("collect", Pickup.class);
        collect.setAccessible(true);
        int h = p.getHealth();
        collect.invoke(g, new Pickup(Pickup.Kind.ARMOR, 1, p.getCenterX(), p.getCenterY(), 0, 0));
        check("armor pickup adds 25 armor", p.getArmor() == 25);
        p.takeDamage(20);
        check("armor absorbs 60% of a hit (20 dmg -> 8 health, armor 25 -> 13)", p.getHealth() == h - 8 && p.getArmor() == 13);
        collect.invoke(g, new Pickup(Pickup.Kind.ARMOR, 1, p.getCenterX(), p.getCenterY(), 0, 0));
        collect.invoke(g, new Pickup(Pickup.Kind.ARMOR, 1, p.getCenterX(), p.getCenterY(), 0, 0));
        check("armor is capped at 50", p.getArmor() == Player.MAX_ARMOR);
        check("a full-armor pickup is refused (stays on the ground)", !(boolean) collect.invoke(g, new Pickup(Pickup.Kind.ARMOR, 1, p.getCenterX(), p.getCenterY(), 0, 0)));
        Game ga = stage(sound, 0);
        Player pa = ga.getPlayer();
        pa.addArmor(3);
        int hpA = pa.getHealth();
        pa.takeDamage(10);
        check("armor smaller than 60% of the hit only absorbs what it has (3)", pa.getHealth() == hpA - 7 && pa.getArmor() == 0);

        Game gr = stage(sound, 0);
        Player pr = gr.getPlayer();
        in.press(KeyCode.D);
        double x0 = pr.getX();
        for (int i = 0; i < 60; i++) gr.update(DT, in);
        double normalRun = pr.getX() - x0;
        in.release(KeyCode.D);
        Game gq = stage(sound, 0);
        Player pq = gq.getPlayer();
        collect.invoke(gq, new Pickup(Pickup.Kind.ADRENALINE, 1, pq.getCenterX(), pq.getCenterY(), 0, 0));
        check("adrenaline pickup starts a 10 s boost", Math.abs(pq.getAdrenaline() - 10) < 0.01);
        in.press(KeyCode.D);
        x0 = pq.getX();
        for (int i = 0; i < 60; i++) gq.update(DT, in);
        double boosted = pq.getX() - x0;
        in.release(KeyCode.D);
        System.out.printf("  1 s of walking: normal %.0f px, adrenaline %.0f px%n", normalRun, boosted);
        check("adrenaline makes the player faster (~25%)", boosted > normalRun * 1.1);
        for (int i = 0; i < 11 * 60; i++) gq.update(DT, new Input());
        check("the boost expires after ~10 s", pq.getAdrenaline() == 0);

        // upgrades
        Game gu = stage(sound, 5);                               // stage 6 has all weapons
        Player pu = gu.getPlayer();
        WeaponState pistol = pu.getWeaponSlot(0);
        check("no upgrade kits at the start; U says so", gu.getUpgradeKits() == 0);
        in.press(KeyCode.U); gu.update(DT, in); in.release(KeyCode.U);
        check("pressing U without a kit upgrades nothing", pistol.getLevel() == 0 && gu.getToast().contains("No Upgrade Kit"));
        for (int i = 0; i < 4; i++) collect.invoke(gu, new Pickup(Pickup.Kind.UPGRADE_KIT, 1, pu.getCenterX(), pu.getCenterY(), 0, 0));
        check("4 upgrade kits collected", gu.getUpgradeKits() == 4);
        pu.switchTo(0);
        int mag0 = pistol.magazine();
        double reload0 = pistol.reloadTime(), cd0 = pistol.cooldown();
        int dmg0 = pistol.damage();
        in.press(KeyCode.U); gu.update(DT, in); in.release(KeyCode.U);
        check("level 1: magazine +30%, reload 15% faster", pistol.getLevel() == 1 && pistol.magazine() == (int) Math.ceil(mag0 * 1.3) && pistol.reloadTime() < reload0 * 0.9);
        check("a kit was spent", gu.getUpgradeKits() == 3);
        in.press(KeyCode.U); gu.update(DT, in); in.release(KeyCode.U);
        check("level 2: fire interval 15% shorter", pistol.getLevel() == 2 && pistol.cooldown() < cd0 * 0.9);
        in.press(KeyCode.U); gu.update(DT, in); in.release(KeyCode.U);
        check("level 3: +1 damage per bullet", pistol.getLevel() == 3 && pistol.damage() == dmg0 + 1);
        int kits = gu.getUpgradeKits();
        in.press(KeyCode.U); gu.update(DT, in); in.release(KeyCode.U);
        check("max level: no more upgrades, kit not wasted", pistol.getLevel() == 3 && gu.getUpgradeKits() == kits);
        pu.getWeaponSlot(0).consumeOne();
        int totalBefore = pistol.total();
        pu.startReload();
        for (int i = 0; i < 90; i++) pu.tickReload(DT);
        check("upgraded magazine refills from reserve only (no free ammo)", pistol.total() == totalBefore && pistol.getMag() <= pistol.magazine());
        Game gnew = stage(sound, 5);
        check("upgrades are per-run: a new stage starts at level 0", gnew.getPlayer().getWeaponSlot(0).getLevel() == 0 && gnew.getUpgradeKits() == 0);
        // upgraded bullets hit harder
        Game gd = stage(sound, 5);
        Player pd = gd.getPlayer();
        collect.invoke(gd, new Pickup(Pickup.Kind.UPGRADE_KIT, 1, pd.getCenterX(), pd.getCenterY(), 0, 0));
        collect.invoke(gd, new Pickup(Pickup.Kind.UPGRADE_KIT, 1, pd.getCenterX(), pd.getCenterY(), 0, 0));
        collect.invoke(gd, new Pickup(Pickup.Kind.UPGRADE_KIT, 1, pd.getCenterX(), pd.getCenterY(), 0, 0));
        for (int i = 0; i < 3; i++) { in.press(KeyCode.U); gd.update(DT, in); in.release(KeyCode.U); }
        Zombie target = new Zombie(Zombie.Type.WALKER, pd.getX() + 250, Level.GROUND_Y, 0, 3);
        zombies(gd).add(target);
        in.moveMouse(pd.getCenterX() + 250 - gd.getCameraX(), pd.getShoulderY());
        gd.update(DT, in);
        int th = (int) get(target, "health");
        field(in, "shotPress").setBoolean(in, true);
        for (int i = 0; i < 30; i++) gd.update(DT, in);
        check("a level-3 pistol shot deals 2 damage", th - (int) get(target, "health") == 2 || !zombies(gd).contains(target));

        // ammo scaling by difficulty
        Method crateAmount = Game.class.getDeclaredMethod("crateAmount", AmmoType.class);
        crateAmount.setAccessible(true);
        double[] avg = new double[3];
        for (Settings.Difficulty d : Settings.Difficulty.values()) {
            Game gdif = new Game(sound);
            gdif.reset(d, 0);
            double sum = 0;
            for (int i = 0; i < 400; i++) sum += (int) crateAmount.invoke(gdif, AmmoType.PISTOL);
            avg[d.ordinal()] = sum / 400;
        }
        System.out.printf("  average 9mm per ammo crate: Easy %.1f, Normal %.1f, Hard %.1f%n", avg[0], avg[1], avg[2]);
        check("ammo crates give more on Easy and less on Hard (limited, never unlimited)", avg[0] > avg[1] && avg[1] > avg[2] && avg[2] >= 10);

        // boss + upgrade kit reward
        Game gbx = stage(sound, 5);
        set(gbx, "time", 29.99);
        gbx.update(DT, in);
        Zombie warden = gbx.getBoss();
        pickups(gbx).clear();
        kill(gbx, warden);
        gbx.update(DT, in);
        boolean kit = false, armorDrop = false;
        for (Pickup pk : pickups(gbx)) { if (pk.getKind() == Pickup.Kind.UPGRADE_KIT) kit = true; if (pk.getKind() == Pickup.Kind.ARMOR) armorDrop = true; }
        check("the boss always drops an Upgrade Kit and Armor", kit && armorDrop);
        check("killing the Warden completes its objective and opens the exit", gbx.getGoals().allDone() && gbx.isExitOpen());

        // ================= persistence: stars / best time =================
        Campaign.resetForTests();
        check("fresh: no stars, no best times", Campaign.totalStars() == 0 && Campaign.bestTime(0) == 0);
        Campaign.complete(0, 500, 2, 140);
        check("completion saves stars and time", Campaign.stars(0) == 2 && Campaign.bestTime(0) == 140);
        Campaign.complete(0, 300, 1, 200);
        check("a worse replay never lowers stars or the best time", Campaign.stars(0) == 2 && Campaign.bestTime(0) == 140 && Campaign.bestScore(0) == 500);
        Campaign.complete(0, 900, 3, 120);
        check("a better replay improves all three", Campaign.stars(0) == 3 && Campaign.bestTime(0) == 120 && Campaign.bestScore(0) == 900);
        Campaign.complete(1, 100, 2, 0);
        check("total stars add up (3 + 2 = 5); seconds 0 is ignored", Campaign.totalStars() == 5 && Campaign.bestTime(1) == 0);
        Campaign.complete(2, 100);
        check("old API (no stars/time) still works: 1 star", Campaign.stars(2) == 1);
        Campaign.complete(3, 1, 9, 5);
        check("stars are capped at 3", Campaign.stars(3) == 3);
        Campaign.resetForTests();
        Settings.PREFS.putInt("campaign.done", 1);
        Settings.PREFS.putInt("campaign.unlocked", 2);
        Settings.PREFS.putInt("campaign.best.1", 700);          // a save made before stars/time existed
        check("old campaign save (no stars/time keys) loads: completed, best score kept, 0 stars", Campaign.isCompleted(0) && Campaign.bestScore(0) == 700 && Campaign.stars(0) == 0 && Campaign.isUnlocked(1));
        Campaign.resetForTests();

        // ================= UI: stage complete, victory, game over, profile =================
        Ui ui = new Ui(new Ui.Actions() {
            public void start() { last = "start"; }
            public void resume() { }
            public void toMenu() { last = "toMenu"; }
            public void quit() { }
            public void saveScore(String n) { }
            public void startCampaign(int i) { last = "campaign:" + i; }
        }, sound);
        StackPane root = new StackPane(canvas);
        root.getChildren().addAll(ui.panes());
        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);

        Game gu1 = stage(sound, 0);
        StageTest.finishGoals(gu1);
        ui.showStageComplete(gu1, 0, true, 3);
        Node sc = ui.panes().get(10);
        check("stage complete screen: stars, objectives summary, unlock note", sc.isVisible() && hasLabel(sc, "★★★") && hasLabel(sc, "Objectives 1 / 1") && hasLabel(sc, "Next stage unlocked"));
        saveScene(scene, out + "/obj_stage_complete.png");
        ui.showStageComplete(gu1, 0, false, 1);
        check("1-star replay shows the star tip", hasLabel(sc, "★☆☆") && hasLabel(sc, "Tip"));
        ui.showVictory(gu1, 2);
        Node vic = ui.panes().get(11);
        check("victory screen: title, stars, totals", vic.isVisible() && hasLabel(vic, "VICTORY!") && hasLabel(vic, "★★☆") && hasLabel(vic, "Stages"));
        saveScene(scene, out + "/obj_victory.png");
        find(vic, "STAGE SELECT").fire();
        check("victory -> STAGE SELECT works", ui.panes().get(9).isVisible());
        ui.showVictory(gu1, 2);
        find(vic, "MAIN MENU").fire();
        check("victory -> MAIN MENU works", last.equals("toMenu"));

        Game gover = stage(sound, 2);
        gover.getPlayer().takeDamage(100);
        gover.update(DT, in);
        ui.showGameOver(gover, false);
        Node over = ui.panes().get(6);
        check("campaign game over: shows the stage and objective count + STAGE SELECT", hasLabel(over, "Stage 3: The Silent Hospital") && hasLabel(over, "Objectives 0 / 2")
                && find(over, "STAGE SELECT") != null && find(over, "STAGE SELECT").isVisible());
        saveScene(scene, out + "/obj_gameover_campaign.png");
        find(over, "STAGE SELECT").fire();
        check("game over -> STAGE SELECT opens it", ui.panes().get(9).isVisible());
        Game gover2 = new Game(sound);
        for (int i = 0; i < 40; i++) gover2.update(DT, in);
        set(gover2, "time", 30.0);
        gover2.getPlayer().takeDamage(100);
        gover2.update(DT, in);
        ui.showGameOver(gover2, false);
        check("Endless game over: no STAGE SELECT button", !find(over, "STAGE SELECT").isVisible() && !find(over, "STAGE SELECT").isManaged());

        Campaign.complete(0, 800, 3, 100);
        Campaign.complete(1, 600, 2, 150);
        Method open = Ui.class.getDeclaredMethod("openProfile");
        open.setAccessible(true);
        open.invoke(ui);
        check("profile shows campaign progress (2 / 6 stages, 5 / 18 stars)", hasLabel(ui.panes().get(7), "CAMPAIGN  2 / 6 stages") && hasLabel(ui.panes().get(7), "5 / 18"));
        ui.showMenu();
        find(ui.panes().get(0), "CAMPAIGN").fire();
        List<Button> cards = new ArrayList<>();
        buttons(ui.panes().get(9), cards);
        cards.removeIf(b -> b.getText().equals("BACK"));
        check("stage cards show stars and the objective count", cards.get(0).getText().contains("★★★") && cards.get(1).getText().contains("★★☆")
                && cards.get(0).getText().contains("1 objective") && cards.get(1).getText().contains("2 objectives"));
        saveScene(scene, out + "/obj_stage_select.png");
        Campaign.resetForTests();

        // ================= HUD: objectives panel, prompts, buffs (draw every stage) =================
        boolean drew = true;
        for (int i = 0; i < 6; i++) {
            Game gh = stage(sound, i);
            Player ph = gh.getPlayer();
            ph.addArmor(30);
            ph.addAdrenaline(8);
            StageItem anyItem = gh.getStageItems().isEmpty() ? null : gh.getStageItems().get(0);
            if (anyItem != null) place(ph, anyItem.getCenterX() + (anyItem.getKind() == StageItem.Kind.GENERATOR ? 40 : -200));
            for (int k = 0; k < 20; k++) gh.update(DT, in);
            try { gh.draw(gc); Hud.draw(gc, gh, in, true, true); } catch (Throwable t) { drew = false; t.printStackTrace(); }
            if (i == 0 || i == 3) snap(canvas, out + "/obj_hud_stage" + (i + 1) + ".png");
        }
        check("HUD + objects draw on all six stages", drew);
        Game gdoor = stage(sound, 0);
        StageTest.finishGoals(gdoor);
        gdoor.update(DT, in);
        place(gdoor.getPlayer(), gdoor.getExitX() - 350);
        for (int k = 0; k < 10; k++) gdoor.update(DT, in);
        gdoor.draw(gc);
        Hud.draw(gc, gdoor, in, true, true);
        snap(canvas, out + "/obj_exit_open.png");

        // ================= audio =================
        for (String n : new String[]{"key", "generator_on", "door_open", "upgrade", "music_dark"}) {
            check("audio file exists: " + n, ObjectiveTest.class.getResource("/sounds/" + n + ".wav") != null);
        }
        for (String n : new String[]{"obj_cache", "obj_key", "obj_generator_off", "obj_generator_on", "item_armor", "item_adrenaline", "item_upgrade"}) {
            check("image exists: " + n, ObjectiveTest.class.getResource("/images/" + n + ".png") != null);
        }
        Main m = new Main();
        Method track = Main.class.getDeclaredMethod("stageTrack");
        track.setAccessible(true);
        StringBuilder tracks = new StringBuilder();
        boolean mapping = true;
        for (int i = -1; i < 6; i++) {
            set(m, "currentStage", i);
            SoundManager.Track t = (SoundManager.Track) track.invoke(m);
            boolean dark = i == 3 || i == 4;
            if ((t == SoundManager.Track.DARK) != dark) mapping = false;
            tracks.append(i).append("=").append(t).append(" ");
        }
        System.out.println("  stage music: " + tracks);
        check("music per stage: dark track for Underground/Factory, normal elsewhere (and Endless)", mapping);

        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
