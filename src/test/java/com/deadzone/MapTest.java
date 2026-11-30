package com.deadzone;

import javafx.application.Platform;
import javafx.scene.input.KeyCode;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;

/** Map (level) tests: the whole level can be walked end to end, loot spawns are valid, the map-exploration mission can be completed. */
public class MapTest {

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
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { run(); } catch (Throwable t) { t.printStackTrace(); fail++; }
            done.countDown();
        });
        done.await();
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }

    static void run() throws Exception {
        SoundManager sound = new SoundManager();
        sound.toggleMute();

        // ---------- level geometry ----------
        Level level = new Level(Config.LEVEL_WIDTH);
        List<Block> blocks = level.getBlocks();
        check("level has blocks and the declared width", !blocks.isEmpty() && level.getWidth() == Config.LEVEL_WIDTH);
        boolean sane = true;
        for (Block b : blocks) {
            if (!(b.width > 0 && b.height > 0) || b.x < -1 || b.x + b.width > level.getWidth() + 1) sane = false;
        }
        check("every block has a positive size and lies inside the level", sane);

        // ground continuous: every 40px column along the map has solid ground at GROUND_Y
        boolean groundOk = true;
        double firstGap = -1;
        for (double x = 0; x < level.getWidth(); x += 40) {
            boolean solid = false;
            for (Block b : blocks) {
                if (!b.isOneWay() && x >= b.x && x <= b.x + b.width && b.y <= Level.GROUND_Y + 1 && b.y + b.height >= Level.GROUND_Y + 1) { solid = true; break; }
            }
            if (!solid) { groundOk = false; firstGap = x; break; }
        }
        check("ground is continuous across the whole map" + (groundOk ? "" : " (gap at x=" + firstGap + ")"), groundOk);

        // ---------- walk the whole map east then west with a simple bot ----------
        Game g = new Game(sound);
        Input in = new Input();
        for (int i = 0; i < 30; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        Player p = g.getPlayer();
        p.heal(1000);
        in.press(KeyCode.D);
        in.press(KeyCode.SHIFT);
        double stuckX = p.getX();
        int stuckFrames = 0;
        int frames = 0;
        double maxReached = 0;
        while (p.getX() < Config.LEVEL_WIDTH - Player.WIDTH - 5 && frames < 60 * 120) {
            zombies(g).clear();
            p.heal(1000);
            // jump when blocked
            if (Math.abs(p.getX() - stuckX) < 0.5) stuckFrames++; else { stuckFrames = 0; stuckX = p.getX(); }
            if (stuckFrames > 8) { in.press(KeyCode.SPACE); } else if (stuckFrames == 0) { in.release(KeyCode.SPACE); }
            g.update(DT, in);
            maxReached = Math.max(maxReached, p.getX());
            frames++;
        }
        in.release(KeyCode.D);
        check("bot reaches the east end of the map (x=" + (int) p.getX() + " of " + (int) Config.LEVEL_WIDTH + ")", p.getX() >= Config.LEVEL_WIDTH - Player.WIDTH - 6);
        System.out.println("  east end reached after " + frames / 60 + "s of simulated running");
        check("player is on the ground at the east end (not stuck inside a wall/under map)", p.getY() <= Level.GROUND_Y && p.getY() > 0);

        in.press(KeyCode.A);
        frames = 0;
        stuckFrames = 0;
        stuckX = p.getX();
        while (p.getX() > 5 && frames < 60 * 120) {
            zombies(g).clear();
            p.heal(1000);
            if (Math.abs(p.getX() - stuckX) < 0.5) stuckFrames++; else { stuckFrames = 0; stuckX = p.getX(); }
            if (stuckFrames > 8) { in.press(KeyCode.SPACE); } else if (stuckFrames == 0) { in.release(KeyCode.SPACE); }
            g.update(DT, in);
            frames++;
        }
        in.release(KeyCode.A);
        check("bot returns to the west end (x=" + (int) p.getX() + ")", p.getX() <= 6);

        // ---------- exploration mission: after walking everything it should be 100% ----------
        double map = g.getMissions().value(Stat.MAP);
        System.out.println("  map explored after the round trip: " + map + "%");
        check("map exploration reaches 100% after walking end to end", map == 100);
        check("all map missions completed + Cartographer badge",
                g.getMissions().activeMissions().get(4).finished() && Achievements.isUnlocked("cartographer"));

        // ---------- loot placement ----------
        Random rnd = new Random(42);
        int bad = 0, floating = 0, total = 0;
        for (int i = 0; i < 3000; i++) {
            boolean supply = i % 2 == 0;
            double[] spot = level.randomSurfacePoint(rnd, LootBox.WIDTH, supply);
            total++;
            double cx = spot[0], sy = spot[1];
            if (cx < 0 || cx + LootBox.WIDTH > level.getWidth() + 1) { bad++; continue; }
            boolean supported = false;
            boolean embedded = false;
            for (Block b : blocks) {
                if (b.isOneWay() && !supply) { /* one-way platforms are valid surfaces too */ }
                boolean overX = cx + LootBox.WIDTH > b.x && cx < b.x + b.width;
                if (overX && Math.abs(b.y - sy) < 1.5) supported = true;
                // box body (above the surface) must not overlap a solid block
                if (!b.isOneWay() && overX && b.y < sy - 2 && b.y + b.height > sy - LootBox.WIDTH + 2) embedded = true;
            }
            if (!supported) floating++;
            if (embedded) bad++;
        }
        check("3000 random loot spots: none off-map or inside a wall (bad=" + bad + ")", bad == 0);
        check("3000 random loot spots: all rest on a surface (floating=" + floating + ")", floating == 0);

        // ---------- starting area is safe and spawns happen outside the screen ----------
        Game g2 = new Game(sound);
        for (int i = 0; i < 40; i++) g2.update(DT, new Input());
        check("player starts on solid ground", g2.getPlayer().isOnGround());
        zombies(g2).clear();
        set(g2, "spawnTimer", 0.0);
        g2.update(DT, new Input());
        boolean offscreen = true;
        for (Zombie z : zombies(g2)) {
            double sx = z.getX() - g2.getCameraX();
            if (sx > -20 && sx + z.getWidth() < Config.WIDTH + 20 - 40) offscreen = false;
        }
        check("new zombies spawn off-screen", offscreen);

        Achievements.resetForTests();
        Profile.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
