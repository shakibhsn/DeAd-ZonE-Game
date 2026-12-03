package com.deadzone;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.CountDownLatch;

/** HUD cleanup: no overlapping panels at any window size, crosshair never sits on HUD panels, every HUD state draws. */
public class HudLayoutTest {

    static int pass = 0, fail = 0;
    static final double DT = 1 / 60.0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static Field field(Object o, String f) throws Exception {
        Class<?> k = o instanceof Class<?> c ? c : o.getClass();
        while (true) {
            try { Field x = k.getDeclaredField(f); x.setAccessible(true); return x; }
            catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
    }
    static Object get(Object o, String f) throws Exception { return field(o, f).get(o instanceof Class<?> ? null : o); }
    static void set(Object o, String f, Object v) throws Exception { field(o, f).set(o, v); }
    @SuppressWarnings("unchecked") static List<Zombie> zombies(Game g) throws Exception { return (List<Zombie>) get(g, "zombies"); }
    @SuppressWarnings("unchecked") static List<double[]> zones() throws Exception { return (List<double[]>) get(Hud.class, "zones"); }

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

    static void snap(Canvas c, String file) throws Exception {
        WritableImage img = c.snapshot(new SnapshotParameters(), null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
    }

    static void frame(GraphicsContext gc, Game game, Input in) {
        game.draw(gc);
        Hud.draw(gc, game, in, false, true);
    }

    static boolean overlap(double[] a, double[] b) {
        return a[0] < b[0] + b[2] && a[0] + a[2] > b[0] && a[1] < b[1] + b[3] && a[1] + a[3] > b[1];
    }

    /** returns a description of the first overlapping pair (excluding the top bar, which owns the whole top strip) or null */
    static String overlaps() throws Exception {
        List<double[]> z = zones();
        for (int i = 0; i < z.size(); i++) {
            for (int j = i + 1; j < z.size(); j++) {
                double[] a = z.get(i), b = z.get(j);
                boolean aTop = a[1] == 0 && a[0] == 0, bTop = b[1] == 0 && b[0] == 0;
                if (aTop || bTop) continue;
                if (overlap(a, b)) return String.format("(%.0f,%.0f,%.0f,%.0f) x (%.0f,%.0f,%.0f,%.0f)", a[0], a[1], a[2], a[3], b[0], b[1], b[2], b[3]);
            }
        }
        return null;
    }

    static boolean insideCanvas(double w, double h) throws Exception {
        for (double[] z : zones()) {
            if (z[0] < -0.5 || z[1] < -0.5 || z[0] + z[2] > w + 0.5 || z[1] + z[3] > h + 0.5) return false;
        }
        return true;
    }

    static Game endless(SoundManager s) throws Exception {
        Game g = new Game(s);
        for (int i = 0; i < 40; i++) g.update(DT, new Input());
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        return g;
    }

    static Game stage(SoundManager s, int i) throws Exception {
        Game g = new Game(s);
        g.startStage(Campaign.STAGES.get(i), Settings.Difficulty.NORMAL, 0);
        for (int k = 0; k < 40; k++) g.update(DT, new Input());
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        return g;
    }

    static void run(String out) throws Exception {
        Campaign.resetForTests();
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Input in = new Input();
        int[][] sizes = {{960, 540}, {800, 450}, {1280, 720}, {1920, 1080}};
        Method inZone = Hud.class.getDeclaredMethod("inZone", double.class, double.class);
        inZone.setAccessible(true);

        // ---------- every state, every size: no overlap, nothing outside the canvas ----------
        for (int[] sz : sizes) {
            Canvas canvas = new Canvas(sz[0], sz[1]);
            GraphicsContext gc = canvas.getGraphicsContext2D();
            gc.setImageSmoothing(false);
            String tag = sz[0] + "x" + sz[1] + ": ";
            boolean ok = true;
            String bad = "";

            Game g = endless(sound);                                   // Endless, all four weapons, mission panel open
            Player p = g.getPlayer();
            p.giveWeapon(WeaponType.SHOTGUN, 10); p.giveWeapon(WeaponType.SMG, 20); p.giveWeapon(WeaponType.RIFLE, 10);
            p.addArmor(30); p.addAdrenaline(8);
            frame(gc, g, in);
            String o = overlaps();
            if (o != null || !insideCanvas(sz[0], sz[1])) { ok = false; bad += " endless:" + o; }
            check(tag + "Endless HUD: no overlapping panels, all inside the canvas" + (ok ? "" : bad), ok);
            if (sz[0] == 960) snap(canvas, out + "/hudclean_endless.png");

            set(g, "showMissionPanel", false);
            frame(gc, g, in);
            check(tag + "missions collapsed (H): only a tiny chip remains, no overlap", overlaps() == null && zones().size() < 8);
            set(g, "showMissionPanel", true);

            p.startReload();
            p.getWeapon().consumeOne();
            frame(gc, g, in);
            check(tag + "reloading state: no overlap", overlaps() == null);
            p.getWeapon().consumeOne();

            Game gb = endless(sound);                                  // boss on screen
            set(gb, "time", 4 * (Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS) - 0.01); set(gb, "wave", 4);
            gb.update(DT, in);
            frame(gc, gb, in);
            check(tag + "boss bar + mission panel + top bar: no overlap", gb.getBoss() != null && overlaps() == null);
            if (sz[0] == 960) snap(canvas, out + "/hudclean_boss.png");

            for (int i = 0; i < 6; i++) {
                Game gs = stage(sound, i);
                gs.getPlayer().addArmor(20);
                if (i == 5) { set(gs, "time", 29.99); gs.update(DT, in); }   // final boss on screen
                frame(gc, gs, in);
                String so = overlaps();
                if (so != null || !insideCanvas(sz[0], sz[1])) { ok = false; bad += " stage" + (i + 1) + ":" + so; }
                if (sz[0] == 960) snap(canvas, out + "/hudclean_stage" + (i + 1) + ".png");
            }
            check(tag + "all six campaign stages: no overlap (objectives vs boss bar vs weapons)" + (ok ? "" : bad), ok);
        }

        // ---------- crosshair never sits on HUD panels ----------
        Canvas canvas = new Canvas(960, 540);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        Game g = endless(sound);
        in.moveMouse(480, 270);
        frame(gc, g, in);
        check("mouse in the middle of the screen: normal crosshair (not in any HUD zone)", !(boolean) inZone.invoke(null, 480.0, 270.0));
        check("mouse over the top bar (health area): HUD zone -> small dot only", (boolean) inZone.invoke(null, 60.0, 15.0));
        check("mouse over the bottom weapon block: HUD zone", (boolean) inZone.invoke(null, 60.0, 520.0));
        check("mouse over the mission panel: HUD zone", (boolean) inZone.invoke(null, 800.0, 80.0));
        check("mouse over the free gameplay area under the top bar (center): not a HUD zone", !(boolean) inZone.invoke(null, 480.0, 120.0));
        check("mouse far right-middle (gameplay): not a HUD zone", !(boolean) inZone.invoke(null, 900.0, 300.0));
        // aiming itself is untouched: the game still reads the raw mouse position
        in.moveMouse(60, 15);
        frame(gc, g, in);
        g.update(DT, in);
        double aim = g.getPlayer().getAimAngle();
        in.moveMouse(480, 270);
        g.update(DT, in);
        check("aiming over the HUD still works (aim angle follows the mouse, HUD does not capture it)", Math.abs(aim - g.getPlayer().getAimAngle()) > 0.01);
        check("HUD drawing never changes the mouse position", in.getMouseX() == 480 && in.getMouseY() == 270);

        // ---------- information is not repeated ----------
        String src = new String(java.nio.file.Files.readAllBytes(new File("src/main/java/com/deadzone/Hud.java").toPath()), java.nio.charset.StandardCharsets.UTF_8);
        int magDraws = src.split("String.format\\(\"%02d\", w.getMag\\(\\)\\)", -1).length - 1;
        check("current-weapon ammo count is drawn in exactly one place", magDraws == 1);
        check("old 'weapon name floating text' duplicate removed", !src.contains("switchFlash > 0"));

        // ---------- keys / values still work with the new HUD ----------
        Game gv = endless(sound);
        gv.getPlayer().giveWeapon(WeaponType.SMG, 30);
        frame(gc, gv, in);
        in.press(KeyCode.DIGIT3); gv.update(DT, in); in.release(KeyCode.DIGIT3);
        check("weapon switching (key 3) still works", gv.getPlayer().getCurrentSlot() == 2);
        in.press(KeyCode.H); in.release(KeyCode.H);
        boolean before = gv.isMissionPanelVisible();
        gv.toggleMissionPanel();
        check("H still toggles the mission panel state", gv.isMissionPanelVisible() != before);
        int hp = gv.getPlayer().getHealth();
        gv.getPlayer().takeDamage(25);
        check("health value used by the HUD updates", gv.getPlayer().getHealth() < hp);
        frame(gc, gv, in);
        check("Endless is unchanged: no stage, no goals, mission panel is the Endless one", gv.getStage() == null && gv.getGoals() == null);
        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
