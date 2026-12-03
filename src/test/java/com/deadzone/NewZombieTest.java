package com.deadzone;

import javafx.application.Platform;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/** Phase 5: Crawler, Armored, Exploder, Stalker. Own harness like the other suites. */
public class NewZombieTest {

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

    static Game fresh(SoundManager sound) throws Exception {
        Game g = new Game(sound);
        g.reset(Settings.Difficulty.NORMAL, 0);
        set(g, "spawnTimer", 1e9);
        zombies(g).clear();
        Input in = new Input();
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        return g;
    }

    static Zombie add(Game g, Zombie.Type t, double dxFromPlayer) throws Exception {
        Zombie z = new Zombie(t, g.getPlayer().getCenterX() + dxFromPlayer, Level.GROUND_Y, 1.0, 1.0);
        zombies(g).add(z);
        return z;
    }

    public static void main(String[] a) throws Exception {
        if (System.getProperty("deadzone.test") == null) { System.out.println("FAIL  run with -Ddeadzone.test=1"); System.exit(2); }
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
        Input in = new Input();

        // ===== 1. enum compatibility (Ambush stores ordinals) =====
        Zombie.Type[] t = Zombie.Type.values();
        check("original five types keep their order, new four are appended after BOSS",
                t.length == 9 && t[0] == Zombie.Type.WALKER && t[1] == Zombie.Type.RUNNER && t[2] == Zombie.Type.BRUTE
                        && t[3] == Zombie.Type.SPITTER && t[4] == Zombie.Type.BOSS && t[5] == Zombie.Type.CRAWLER
                        && t[6] == Zombie.Type.ARMORED && t[7] == Zombie.Type.EXPLODER && t[8] == Zombie.Type.STALKER);
        check("original type stats unchanged (walker 3hp/75, runner 2/165, brute 9/55, spitter 4/60, boss 36/70)",
                Zombie.Type.WALKER.health == 3 && Zombie.Type.WALKER.speed == 75 && Zombie.Type.RUNNER.health == 2
                        && Zombie.Type.RUNNER.speed == 165 && Zombie.Type.BRUTE.health == 9 && Zombie.Type.BRUTE.speed == 55
                        && Zombie.Type.SPITTER.health == 4 && Zombie.Type.BOSS.health == 36 && Zombie.Type.BOSS.speed == 70);

        // ===== 2. Crawler =====
        Game g = fresh(sound);
        Zombie cr = add(g, Zombie.Type.CRAWLER, 300);
        check("Crawler: 2 hp, low hitbox (26 high, shorter than a walker), cannot jump",
                cr.getHealth() == 2 && cr.getHeight() == 26 && cr.getHeight() < Zombie.Type.WALKER.h && Zombie.Type.CRAWLER.jump == 0);
        double cx0 = cr.getCenterX();
        for (int i = 0; i < 60; i++) g.update(DT, in);
        check("Crawler creeps toward the player", cr.getCenterX() < cx0 - 40);
        check("Crawler dies to 2 damage", cr.hit(2, 1, 0));

        // ===== 3. Armored =====
        Zombie ar = new Zombie(Zombie.Type.ARMORED, 100, Level.GROUND_Y, 1.0, 1.0);
        Player p = g.getPlayer();
        p.setStats(CharacterStats.IDENTITY);
        // make it face right (player to its right) via one update
        Level lvl = (Level) get(g, "level");
        Zombie facingRight = new Zombie(Zombie.Type.ARMORED, p.getCenterX() - 300, Level.GROUND_Y, 1.0, 1.0);
        facingRight.update(DT, p, lvl);
        check("Armored faces the player after an update", facingRight.isFacingRight());
        int hp0 = facingRight.getHealth();
        facingRight.hit(5, -1, 0);            // bullet travelling left hits the front (zombie faces right)
        check("Armored: front hit of 5 does only 2 (40%)", hp0 - facingRight.getHealth() == 2);
        Zombie rear = new Zombie(Zombie.Type.ARMORED, p.getCenterX() - 300, Level.GROUND_Y, 1.0, 1.0);
        rear.update(DT, p, lvl);
        int r0 = rear.getHealth();
        rear.hit(5, 1, 0);                    // bullet travelling right = from behind
        check("Armored: rear hit of 5 does the full 5", r0 - rear.getHealth() == 5);
        Zombie one = new Zombie(Zombie.Type.ARMORED, p.getCenterX() - 300, Level.GROUND_Y, 1.0, 1.0);
        one.update(DT, p, lvl);
        one.hit(1, -1, 0);
        check("Armored: a 1-damage hit still does at least 1", one.getHealth() == Zombie.Type.ARMORED.health - 1);
        Zombie wk = new Zombie(Zombie.Type.WALKER, p.getCenterX() - 300, Level.GROUND_Y, 1.0, 1.0);
        wk.update(DT, p, lvl);
        wk.hit(2, -1, 0);
        check("Walker takes full damage from the front (no armor for old types)", wk.getHealth() == 1);

        // ===== 4. Stalker =====
        g = fresh(sound);
        Zombie st = add(g, Zombie.Type.STALKER, 700);
        g.update(DT, in);
        check("Stalker far away is nearly invisible (alpha 0.3)", Math.abs(st.cloakAlpha() - 0.3) < 1e-9);
        zombies(g).clear();
        Zombie near = add(g, Zombie.Type.STALKER, 60);
        near.update(DT, g.getPlayer(), (Level) get(g, "level"));
        check("Stalker close to the player is fully visible", near.cloakAlpha() == 1.0);
        Zombie hitSt = new Zombie(Zombie.Type.STALKER, 0, Level.GROUND_Y, 1.0, 1.0);
        hitSt.update(DT, g.getPlayer(), (Level) get(g, "level"));
        hitSt.hit(1, 1, 0);
        check("Stalker is revealed when hit", hitSt.cloakAlpha() == 1.0);
        check("other types are never cloaked", new Zombie(Zombie.Type.WALKER, 0, Level.GROUND_Y, 1, 1).cloakAlpha() == 1.0);

        // ===== 5. Exploder =====
        g = fresh(sound);
        int hpBefore = g.getPlayer().getHealth();
        Zombie ex = add(g, Zombie.Type.EXPLODER, 50);
        int k0 = g.getKills();
        for (int i = 0; i < 40; i++) g.update(DT, in);            // fuse = 0.9 s = 54 frames
        check("Exploder does not blow up before the fuse ends", zombies(g).contains(ex) && hpBefore - g.getPlayer().getHealth() < 25);   // only small contact hits so far
        check("Exploder is fusing once close to the player", ex.isFusing());
        for (int i = 0; i < 40; i++) g.update(DT, in);
        check("Exploder blows up after the fuse: removed, counted once as a kill", !zombies(g).contains(ex) && g.getKills() == k0 + 1);

g = fresh(sound);        hpBefore = g.getPlayer().getHealth();        Zombie mid = add(g, Zombie.Type.EXPLODER, 100);               // outside contact range, inside the 110 px blast radius        Method dz0 = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);        dz0.setAccessible(true);        dz0.invoke(g, mid, 3, 1.0, 0.0, mid.getCenterX(), mid.getCenterY());        g.update(DT, in);        check("Blast hurts the player for exactly 25 inside the radius (Normal)", hpBefore - g.getPlayer().getHealth() == 25);
        g = fresh(sound);
        hpBefore = g.getPlayer().getHealth();
        Zombie far = add(g, Zombie.Type.EXPLODER, 400);
        Method dz = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);
        dz.setAccessible(true);
        dz.invoke(g, far, 3, 1.0, 0.0, far.getCenterX(), far.getCenterY());
        g.update(DT, in);
        check("Shot Exploder explodes on death, but far from the player nobody is hurt", g.getPlayer().getHealth() == hpBefore && !zombies(g).contains(far));

        g = fresh(sound);
        Zombie a1 = add(g, Zombie.Type.EXPLODER, 300);
        Zombie walker = add(g, Zombie.Type.WALKER, 340);
        a1.hit(3, 1, 0);
        dz.invoke(g, a1, 0, 1.0, 0.0, a1.getCenterX(), a1.getCenterY());
        g.update(DT, in);
        check("Blast damages nearby zombies (walker 3 hp -> 6 damage kills it)", !zombies(g).contains(walker));

        // chain: 8 exploders packed together, one dies -> chain stops at depth 3, game does not hang or throw
        g = fresh(sound);
        Zombie first = null;
        for (int i = 0; i < 8; i++) { Zombie e = add(g, Zombie.Type.EXPLODER, 500 + i * 20); if (first == null) first = e; }
        long t0 = System.nanoTime();
        dz.invoke(g, first, 3, 1.0, 0.0, first.getCenterX(), first.getCenterY());
        for (int i = 0; i < 5; i++) g.update(DT, in);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        long left = zombies(g).stream().filter(z -> z.getType() == Zombie.Type.EXPLODER).count();
        check("Chain reaction terminates quickly (" + ms + " ms) and every exploder in range of the chain died or is still valid", ms < 2000 && left <= 8);
        check("blast queue is empty afterwards", ((List<?>) get(g, "blasts")).isEmpty());

        // ===== 6. spawning =====
        g = fresh(sound);
        Method spawn = Game.class.getDeclaredMethod("spawnZombie");
        spawn.setAccessible(true);
        Map<Zombie.Type, Integer> seen = new EnumMap<>(Zombie.Type.class);
        for (int wave = 1; wave <= 5; wave++) {
            set(g, "wave", wave);
            for (int i = 0; i < 400; i++) { spawn.invoke(g); }
            zombies(g).forEach(z -> seen.merge(z.getType(), 1, Integer::sum));
            zombies(g).clear();
        }
        check("waves 1-5 spawn none of the new types", !seen.containsKey(Zombie.Type.CRAWLER) && !seen.containsKey(Zombie.Type.ARMORED)
                && !seen.containsKey(Zombie.Type.EXPLODER) && !seen.containsKey(Zombie.Type.STALKER));
        seen.clear();
        int maxArm = 0, maxExp = 0, maxStk = 0;
        for (int wave = 6; wave <= 14; wave++) {
            set(g, "wave", wave);
            for (int i = 0; i < 300; i++) {
                spawn.invoke(g);
                if (i % 25 == 24) {
                    maxArm = Math.max(maxArm, (int) zombies(g).stream().filter(z -> z.getType() == Zombie.Type.ARMORED).count());
                    maxExp = Math.max(maxExp, (int) zombies(g).stream().filter(z -> z.getType() == Zombie.Type.EXPLODER).count());
                    maxStk = Math.max(maxStk, (int) zombies(g).stream().filter(z -> z.getType() == Zombie.Type.STALKER).count());
                }
            }
            zombies(g).forEach(z -> seen.merge(z.getType(), 1, Integer::sum));
            zombies(g).clear();
        }
        check("by wave 14 every new type does appear in Endless", seen.containsKey(Zombie.Type.CRAWLER) && seen.containsKey(Zombie.Type.ARMORED)
                && seen.containsKey(Zombie.Type.EXPLODER) && seen.containsKey(Zombie.Type.STALKER));
        check("alive caps respected (armored<=2, exploder<=3, stalker<=2)", maxArm <= 2 && maxExp <= 3 && maxStk <= 2);
        check("old types still spawn too", seen.containsKey(Zombie.Type.WALKER) && seen.containsKey(Zombie.Type.RUNNER));

        g = new Game(sound);
        g.reset(Settings.Difficulty.NORMAL, 0);
        g.startStage(Campaign.STAGES.get(3), Settings.Difficulty.NORMAL, 0);
        set(g, "spawnTimer", 1e9);
        zombies(g).clear();
        set(g, "wave", 12);
        Map<Zombie.Type, Integer> stageSeen = new EnumMap<>(Zombie.Type.class);
        for (int i = 0; i < 500; i++) { spawn.invoke(g); }
        zombies(g).forEach(z -> stageSeen.merge(z.getType(), 1, Integer::sum));
        check("campaign stages never spawn the new types (balance unchanged)", stageSeen.keySet().stream().noneMatch(x -> x.ordinal() >= 5));

        // ===== 7. drawing and robustness =====
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        boolean drew = true;
        try {
            for (Zombie.Type ty : Zombie.Type.values()) {
                Zombie z = new Zombie(ty, 300, Level.GROUND_Y, 1, 1);
                z.draw(gc);
                z.hit(1, 1, 100);
                z.draw(gc);
                z.drawDeath(gc, 0.3, 0.7, 1);
            }
        } catch (Throwable ex2) { ex2.printStackTrace(); drew = false; }
        check("every type draws, draws when hit and draws its death animation without error", drew);

        g = fresh(sound);
        for (int i = 0; i < 6; i++) {
            Zombie.Type ty = new Zombie.Type[]{Zombie.Type.CRAWLER, Zombie.Type.ARMORED, Zombie.Type.EXPLODER, Zombie.Type.STALKER}[i % 4];
            add(g, ty, 200 + i * 60);
        }
        long s0 = System.nanoTime();
        boolean ok = true;
        try { for (int i = 0; i < 1500; i++) { g.update(DT, in); if (i % 100 == 0) g.draw(gc); } } catch (Throwable ex3) { ex3.printStackTrace(); ok = false; }
        double perFrame = (System.nanoTime() - s0) / 1e6 / 1500;
        check("25 s of mixed new zombies runs without error, " + String.format("%.3f", perFrame) + " ms/frame (< 5)", ok && perFrame < 5);
    }
}
