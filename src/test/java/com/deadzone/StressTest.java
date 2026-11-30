package com.deadzone;

import javafx.application.Platform;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;

/** Fuzz / soak / performance test: random play for many simulated minutes, checking invariants, memory and allocation. */
public class StressTest {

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
    @SuppressWarnings("unchecked") static <T> List<T> list(Game g, String name) throws Exception { return (List<T>) get(g, name); }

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

    static long allocated() {
        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        return mx.getThreadAllocatedBytes(Thread.currentThread().getId());
    }

    static long usedHeapMb() {
        System.gc();
        System.gc();
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) / (1024 * 1024);
    }

    static boolean finite(double v) { return !Double.isNaN(v) && !Double.isInfinite(v); }

    static void run(String out) throws Exception {
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);

        int maxZ = 0, maxB = 0, maxP = 0, maxS = 0, maxBoxes = 0;
        boolean sane = true;
        String problem = "";
        long frames = 0;
        long heapStart = 0, heapMid = 0, heapEnd = 0;
        double updateNsTotal = 0, drawNsTotal = 0;
        long updateAlloc = 0, drawAlloc = 0;
        long drawFrames = 0;
        int bossesSeen = 0;

        Settings.Difficulty[] diffs = Settings.Difficulty.values();
        for (int d = 0; d < diffs.length; d++) {
            Game g = new Game(sound);
            g.reset(diffs[d], 0);
            Random rnd = new Random(1000 + d);
            Input in = new Input();
            Player p = g.getPlayer();
            // grant everything so every weapon & ammo type gets exercised
            p.giveWeapon(WeaponType.SHOTGUN, 30);
            p.giveWeapon(WeaponType.SMG, 60);
            p.giveWeapon(WeaponType.RIFLE, 30);

            int minutes = Integer.getInteger("minutes", 14);
            int total = (int) (minutes * 60 / DT);
            if (d == 0) heapStart = usedHeapMb();
            boolean left = false, right = false;
            int slot = 0;
            for (int f = 0; f < total; f++) {
                // random "player": change behaviour every ~0.3-1s
                if (f % 30 == 0) {
                    int r = rnd.nextInt(10);
                    if (left) in.release(KeyCode.A);
                    if (right) in.release(KeyCode.D);
                    left = r < 3;
                    right = r >= 3 && r < 7;
                    if (left) in.press(KeyCode.A);
                    if (right) in.press(KeyCode.D);
                    if (rnd.nextInt(3) == 0) in.press(KeyCode.SHIFT); else in.release(KeyCode.SHIFT);
                    in.moveMouse(rnd.nextInt(Config.WIDTH), rnd.nextInt(Config.HEIGHT));
                }
                if (f % 7 == 0 && rnd.nextInt(3) == 0) { in.press(KeyCode.SPACE); }
                if (f % 7 == 3) { in.release(KeyCode.SPACE); }
                if (rnd.nextInt(8) == 0) field(in, "shotPress").setBoolean(in, true);
                if (rnd.nextInt(90) == 0) field(in, "shotHeld").setBoolean(in, rnd.nextBoolean());
                if (rnd.nextInt(200) == 0) { in.press(KeyCode.R); in.release(KeyCode.R); }
                if (rnd.nextInt(150) == 0) { in.press(KeyCode.F); in.release(KeyCode.F); }
                if (rnd.nextInt(120) == 0) { in.press(KeyCode.E); in.release(KeyCode.E); }
                if (rnd.nextInt(100) == 0) {
                    slot = rnd.nextInt(5);
                    KeyCode[] keys = {KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3, KeyCode.DIGIT4, KeyCode.Q};
                    in.press(keys[slot]); in.release(keys[slot]);
                }
                // keep the bot alive & stocked so waves progress (up to wave ~20)
                if (p.getHealth() < 40) p.heal(100);
                if (f % 600 == 0) {
                    p.addAmmo(AmmoType.PISTOL, 40); p.addAmmo(AmmoType.SHELL, 20); p.addAmmo(AmmoType.RIFLE, 15);
                }
                if (g.isOver()) { g.reset(diffs[d], 0); p = g.getPlayer(); p.giveWeapon(WeaponType.SHOTGUN, 30); p.giveWeapon(WeaponType.SMG, 60); p.giveWeapon(WeaponType.RIFLE, 30); }

                long a0 = allocated();
                long t0 = System.nanoTime();
                g.update(DT, in);
                updateNsTotal += System.nanoTime() - t0;
                updateAlloc += allocated() - a0;

                if (f % 2 == 0) {                         // draw every other frame (as fast as the soak allows)
                    long a1 = allocated();
                    long t1 = System.nanoTime();
                    g.draw(gc);
                    Hud.draw(gc, g, in, false, true);
                    drawNsTotal += System.nanoTime() - t1;
                    drawAlloc += allocated() - a1;
                    drawFrames++;
                    if (drawFrames % 100 == 0) canvas.snapshot(null, null);   // an off-screen canvas buffers commands until rendered; flush so the buffer does not grow
                }
                frames++;

                // ---- invariants ----
                List<Zombie> zs = list(g, "zombies");
                maxZ = Math.max(maxZ, zs.size());
                maxB = Math.max(maxB, ((List<?>) get(g, "bullets")).size());
                maxP = Math.max(maxP, ((List<?>) get(g, "pickups")).size());
                maxS = Math.max(maxS, ((List<?>) get(g, "spits")).size());
                maxBoxes = Math.max(maxBoxes, ((List<?>) get(g, "boxes")).size());
                if (g.getBoss() != null) bossesSeen++;
                if (!finite(p.getX()) || !finite(p.getY()) || !finite((double) get(p, "vx")) || !finite((double) get(p, "vy"))) { sane = false; problem = "player NaN at frame " + f; }
                if (p.getX() < -1 || p.getX() > Config.LEVEL_WIDTH) { sane = false; problem = "player out of level x=" + p.getX(); }
                if (p.getY() > Config.HEIGHT + 50) { sane = false; problem = "player fell out of the world y=" + p.getY(); }
                for (Zombie z : zs) {
                    if (!finite(z.getX()) || !finite(z.getY())) { sane = false; problem = "zombie NaN " + z.getType(); }
                    if (z.getY() > Config.HEIGHT + 50 || z.getX() < -200 || z.getX() > Config.LEVEL_WIDTH + 200) { sane = false; problem = "zombie out of world " + z.getType() + " " + z.getX() + "," + z.getY(); }
                }
                if (p.getHealth() < 0 || p.getHealth() > Config.PLAYER_MAX_HEALTH) { sane = false; problem = "health out of range " + p.getHealth(); }
                for (int i = 0; i < p.getWeaponCount(); i++) {
                    WeaponState w = p.getWeaponSlot(i);
                    if (w.getMag() < 0 || w.getMag() > w.getType().magazine || w.getReserve() < 0 || w.getReserve() > w.getType().ammoType.maxReserve()) {
                        sane = false; problem = "ammo out of range " + w.getType() + " " + w.getMag() + "/" + w.getReserve();
                    }
                }
                if (!sane) break;
                if (d == 1 && f == total / 2) heapMid = usedHeapMb();
            }
            System.out.println("  " + diffs[d] + ": wave reached " + g.getWave() + ", kills " + g.getKills() + ", score " + g.getScore());
            if (!sane) break;
            if (d == diffs.length - 1) heapEnd = usedHeapMb();
        }

        System.out.printf("  simulated %.0f minutes (%d frames)%n", frames * DT / 60, frames);
        System.out.println("  max alive: zombies=" + maxZ + " bullets=" + maxB + " pickups=" + maxP + " spits=" + maxS + " boxes=" + maxBoxes + "; boss frames=" + bossesSeen);
        double upMs = updateNsTotal / frames / 1e6;
        double drMs = drawNsTotal / Math.max(1, drawFrames) / 1e6;
        System.out.printf("  update: %.3f ms/frame, %.1f KB allocated/frame%n", upMs, updateAlloc / (double) frames / 1024);
        System.out.printf("  draw+HUD (command building): %.3f ms/frame, %.1f KB allocated/frame%n", drMs, drawAlloc / (double) Math.max(1, drawFrames) / 1024);
        System.out.println("  heap after GC: start " + heapStart + " MB, mid " + heapMid + " MB, end " + heapEnd + " MB");

        check("invariants held for the whole fuzz run" + (sane ? "" : " -> " + problem), sane);
        check("zombie count stays bounded (<= 40)", maxZ <= 40);
        check("bullets bounded (<= 400)", maxB <= 400);
        check("pickups bounded (<= 150)", maxP <= 150);
        check("spits bounded (<= 40)", maxS <= 40);
        check("loot boxes bounded (<= 14)", maxBoxes <= 14);
        check("a boss fight actually happened during the soak", bossesSeen > 0);
        check("update is cheap (< 2 ms/frame avg)", upMs < 2.0);
        check("draw command building is cheap (< 4 ms/frame avg)", drMs < 4.0);
        check("no memory growth over the soak (end heap <= start + 60 MB)", heapEnd <= heapStart + 60);
        Profile.resetForTests();
        Achievements.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
