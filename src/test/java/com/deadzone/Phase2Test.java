package com.deadzone;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.CountDownLatch;

public class Phase2Test {

    static int pass = 0, fail = 0;
    static final double DT = 1 / 60.0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static Object get(Object o, String f) throws Exception {
        Class<?> k = o.getClass();
        Field fld = null;
        while (fld == null) {
            try { fld = k.getDeclaredField(f); } catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
        fld.setAccessible(true);
        return fld.get(o);
    }

    static void set(Object o, String f, Object v) throws Exception {
        Class<?> k = o.getClass();
        Field fld = null;
        while (fld == null) {
            try { fld = k.getDeclaredField(f); } catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
        fld.setAccessible(true);
        fld.set(o, v);
    }

    @SuppressWarnings("unchecked")
    static List<Zombie> zombies(Game g) throws Exception { return (List<Zombie>) get(g, "zombies"); }

    @SuppressWarnings("unchecked")
    static List<Spit> spits(Game g) throws Exception { return (List<Spit>) get(g, "spits"); }

    @SuppressWarnings("unchecked")
    static List<double[]> waves(Game g) throws Exception { return (List<double[]>) get(g, "shockwaves"); }

    static Level levelOf(Game g) throws Exception { return (Level) get(g, "level"); }

    public static void main(String[] a) throws Exception {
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

    static Game fresh(SoundManager s) throws Exception {
        Game g = new Game(s);
        Input in = new Input();
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        // stop natural spawns from disturbing tests
        set(g, "spawnTimer", 9999.0);
        return g;
    }

    static void run(String out) throws Exception {
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Input in = new Input();

        // ---------- 1/2/3/6: stats distinct ----------
        check("5 original zombie types exist (Phase 5 appends new ones after BOSS)", Zombie.Type.values().length >= 5 && Zombie.Type.values()[4] == Zombie.Type.BOSS && Zombie.Type.valueOf("WALKER").ordinal() == 0);
        check("Tank much tougher+slower than Normal",
                Zombie.Type.BRUTE.health >= 3 * Zombie.Type.WALKER.health && Zombie.Type.BRUTE.speed < Zombie.Type.WALKER.speed);
        check("Runner faster than Normal, weaker", Zombie.Type.RUNNER.speed > 2 * Zombie.Type.WALKER.speed && Zombie.Type.RUNNER.health < Zombie.Type.WALKER.health);
        check("Boss strongest in hp/damage/points", Zombie.Type.BOSS.health > 3 * Zombie.Type.BRUTE.health && Zombie.Type.BOSS.damage > Zombie.Type.BRUTE.damage);
        check("Original WALKER/RUNNER/BRUTE stats unchanged",
                Zombie.Type.WALKER.health == 3 && Zombie.Type.WALKER.speed == 75 && Zombie.Type.WALKER.damage == 12
                        && Zombie.Type.RUNNER.health == 2 && Zombie.Type.RUNNER.speed == 165 && Zombie.Type.RUNNER.damage == 9
                        && Zombie.Type.BRUTE.health == 9 && Zombie.Type.BRUTE.speed == 55 && Zombie.Type.BRUTE.damage == 26);

        // ---------- normal walker still walks toward player & bites ----------
        Game g = fresh(sound);
        Player p = g.getPlayer();
        Zombie walker = new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 1, 1);
        zombies(g).add(walker);
        double d0 = Math.abs(walker.getCenterX() - p.getCenterX());
        for (int i = 0; i < 60; i++) g.update(DT, in);
        check("walker approaches player", Math.abs(walker.getCenterX() - p.getCenterX()) < d0 - 30);
        int hp0 = p.getHealth();
        for (int i = 0; i < 400 && p.getHealth() == hp0; i++) g.update(DT, in);
        check("walker contact damages player", p.getHealth() < hp0);

        // ---------- spitter ----------
        g = fresh(sound); p = g.getPlayer();
        Zombie sp = new Zombie(Zombie.Type.SPITTER, p.getX() + 90, Level.GROUND_Y, 1, 1);
        zombies(g).add(sp);
        for (int i = 0; i < 180; i++) g.update(DT, in);
        double dist = Math.abs(sp.getCenterX() - p.getCenterX());
        check("spitter backs away to keep distance (>=190)", dist >= 190);
        // run until it spits
        boolean spat = false;
        int hpP = p.getHealth();
        for (int i = 0; i < 60 * 8 && !spat; i++) {
            g.update(DT, in);
            if (!spits(g).isEmpty()) spat = true;
        }
        check("spitter fires a projectile", spat);
        // keep going: spit should eventually damage standing player
        for (int i = 0; i < 60 * 3; i++) g.update(DT, in);
        check("spit damages a standing player (arc is aimed)", p.getHealth() < hpP);
        // Spit physics: arc lands near target
        Spit s = new Spit(0, 400, 400, 400);
        double maxUp = 400;
        double endX = 0;
        for (int i = 0; i < 120; i++) { s.update(DT); maxUp = Math.min(maxUp, s.getY()); if (s.getY() > 400 && i > 5) { endX = s.getX(); break; } }
        check("spit follows an arc (rises above launch height)", maxUp < 395);
        check("spit lands within 40px of aim point", Math.abs(endX - 400) < 40);
        // spitter shot while winding up cancels windup
        Zombie sp2 = new Zombie(Zombie.Type.SPITTER, 1000, Level.GROUND_Y, 1, 1);
        set(sp2, "spitWindup", 0.4);
        sp2.hit(1, 1, 100);
        check("hitting spitter interrupts spit windup", (double) get(sp2, "spitWindup") == 0);

        // ---------- runner pounce ----------
        g = fresh(sound); p = g.getPlayer();
        Zombie run = new Zombie(Zombie.Type.RUNNER, p.getX() + 180, Level.GROUND_Y, 1, 1);
        set(run, "pounceCooldown", 0.0);
        zombies(g).add(run);
        double maxVx = 0;
        boolean wasAir = false;
        for (int i = 0; i < 40; i++) {
            g.update(DT, in);
            maxVx = Math.max(maxVx, Math.abs((double) get(run, "vx")));
            if (!run.isOnGround()) wasAir = true;
        }
        check("runner pounces (burst speed > 400 and airborne)", maxVx > 400 && wasAir);

        // ---------- tank ----------
        g = fresh(sound); p = g.getPlayer();
        Zombie tank = new Zombie(Zombie.Type.BRUTE, p.getX() + 400, Level.GROUND_Y, 1, 1);
        zombies(g).add(tank);
        double tx0 = tank.getX();
        for (int i = 0; i < 60; i++) g.update(DT, in);
        check("tank moves slowly (<90px/s)", Math.abs(tank.getX() - tx0) < 90 && Math.abs(tank.getX() - tx0) > 20);
        tank.hit(1, 1, 480);
        check("tank resists knockback", Math.abs((double) get(tank, "vx")) < 250);

        // ---------- spawning balance ----------
        Method spawn = Game.class.getDeclaredMethod("spawnZombie");
        spawn.setAccessible(true);
        int[] testWaves = {1, 2, 3, 4, 6, 8, 12};
        for (int w : testWaves) {
            EnumMap<Zombie.Type, Integer> counts = new EnumMap<>(Zombie.Type.class);
            int maxSp = 0, maxBr = 0;
            for (int rep = 0; rep < 400; rep++) {
                Game gg = new Game(sound);
                set(gg, "wave", w);
                for (int k = 0; k < 20; k++) {
                    spawn.invoke(gg);
                }
                int sc = 0, bc = 0;
                for (Zombie z : zombies(gg)) {
                    counts.merge(z.getType(), 1, Integer::sum);
                    if (z.getType() == Zombie.Type.SPITTER) sc++;
                    if (z.getType() == Zombie.Type.BRUTE) bc++;
                }
                maxSp = Math.max(maxSp, sc);
                maxBr = Math.max(maxBr, bc);
            }
            System.out.println("  wave " + w + " spawn mix: " + counts + " maxSpitters=" + maxSp + " maxTanks=" + maxBr);
            if (w == 1) check("wave1 only normal zombies", counts.size() == 1 && counts.containsKey(Zombie.Type.WALKER));
            if (w == 2) check("wave2 adds runners only", counts.containsKey(Zombie.Type.RUNNER) && !counts.containsKey(Zombie.Type.SPITTER) && !counts.containsKey(Zombie.Type.BRUTE));
            if (w == 3) check("wave3 introduces spitters", counts.containsKey(Zombie.Type.SPITTER) && !counts.containsKey(Zombie.Type.BRUTE));
            if (w == 4) check("wave4 introduces tanks", counts.containsKey(Zombie.Type.BRUTE));
            check("wave " + w + " spitter cap respected (<=3)", maxSp <= 3);
            check("wave " + w + " tank cap respected (<=3)", maxBr <= 3);
            check("wave " + w + " never spawns boss via normal spawner", !counts.containsKey(Zombie.Type.BOSS));
        }

        // ---------- boss encounter ----------
        g = fresh(sound); p = g.getPlayer();
        check("no boss before wave 5", g.getBoss() == null);
        Game gap = fresh(sound);
        zombies(gap).clear();
        set(gap, "time", Config.WAVE_SECONDS);
        set(gap, "spawnTimer", 0.0);
        gap.update(DT, in);
        check("five-second intermission keeps the current wave and shows its countdown",
                gap.getWave() == 1 && gap.getWaveCountdown() > 4.9 && gap.getWaveCountdown() <= Config.WAVE_GAP_SECONDS
                        && zombies(gap).isEmpty());
        set(gap, "time", Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS - 0.01);
        gap.update(DT, in);
        check("next wave starts after the five-second intermission", gap.getWave() == 2 && gap.getWaveCountdown() == 0);

        double waveCycle = Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS;
        set(g, "time", 4 * waveCycle - 0.01);
        set(g, "wave", 4);
        g.update(DT, in);
        check("wave 5 reached", g.getWave() == 5);
        Zombie boss = g.getBoss();
        check("boss spawns at wave 5", boss != null && boss.isBoss());
        check("wave 5 flagged as boss wave", g.isBossWave());
        int boss5Hp = boss.getMaxHealth();
        // wave 4 no boss, wave 6 none: boss only when wave%5==0
        Game g6 = fresh(sound);
        set(g6, "time", 5 * waveCycle - 0.01); set(g6, "wave", 5);
        g6.update(DT, in);
        check("no boss at wave 6", g6.getBoss() == null && !g6.isBossWave());
        Game g10 = fresh(sound);
        set(g10, "time", 9 * waveCycle - 0.01); set(g10, "wave", 9);
        g10.update(DT, in);
        check("boss at wave 10 is tougher than wave 5", g10.getBoss() != null && g10.getBoss().getMaxHealth() > boss5Hp);

        // boss AI: observe states over time with player standing still, invulnerable-ish
        Zombie b = boss;
        // place boss at fixed distance 450 to trigger charge
        set(b, "x", p.getX() + 450);
        set(b, "abilityTimer", 0.0);
        java.util.Set<String> seen = new java.util.HashSet<>();
        boolean sawCharge = false, sawStomp = false, shockwave = false;
        int healthMin = p.getHealth();
        for (int i = 0; i < 60 * 25 && !p.isDead(); i++) {
            // keep player alive and in place so we can watch the boss
            if (p.getHealth() < 40) p.heal(100);
            g.update(DT, in);
            seen.add(String.valueOf(get(b, "bossState")));
            if (!waves(g).isEmpty()) shockwave = true;
        }
        System.out.println("  boss states seen: " + seen);
        check("boss uses charge", seen.contains("CHARGING") && seen.contains("CHARGE_WINDUP"));
        check("boss uses stomp", seen.contains("STOMP_AIR") && seen.contains("STOMP_WINDUP"));
        check("boss has recovery window", seen.contains("RECOVER"));
        check("stomp creates shockwave", shockwave);
        check("boss keeps chasing between attacks", seen.contains("CHASE"));

        // stomp damages grounded player nearby, not an airborne one
        Game gs = fresh(sound);
        Player ps = gs.getPlayer();
        Zombie bs = new Zombie(Zombie.Type.BOSS, ps.getX() + 150, Level.GROUND_Y, 1, 1);
        zombies(gs).add(bs);
        Method stomp = Game.class.getDeclaredMethod("bossStomp", Zombie.class);
        stomp.setAccessible(true);
        int h0 = ps.getHealth();
        stomp.invoke(gs, bs);
        check("stomp hurts grounded player in range", ps.getHealth() < h0);
        Game ga = fresh(sound);
        Player pa = ga.getPlayer();
        Zombie ba = new Zombie(Zombie.Type.BOSS, pa.getX() + 150, Level.GROUND_Y, 1, 1);
        zombies(ga).add(ba);
        set(pa, "onGround", false);
        int h1 = pa.getHealth();
        stomp.invoke(ga, ba);
        check("jumping avoids stomp damage", pa.getHealth() == h1);

        // boss resists stun/knockback
        Zombie bk = new Zombie(Zombie.Type.BOSS, 2000, Level.GROUND_Y, 1, 1);
        bk.hit(1, 1, 480);
        check("boss is never stunned", (double) get(bk, "stunTimer") == 0);
        check("boss barely knocked back", Math.abs((double) get(bk, "vx")) < 40);

        // enrage
        Zombie be = new Zombie(Zombie.Type.BOSS, 2000, Level.GROUND_Y, 1, 1);
        check("boss starts calm", !be.isEnraged());
        be.hit(be.getMaxHealth() / 2 + 1, 1, 0);
        be.update(DT, p, levelOf(g));
        check("boss enrages below 50% health", be.isEnraged());

        // killing boss: reward
        Game gk = fresh(sound);
        Zombie bkill = new Zombie(Zombie.Type.BOSS, gk.getPlayer().getX() + 300, Level.GROUND_Y, 1, 1);
        zombies(gk).add(bkill);
        int scoreBefore = gk.getScore();
        int killsBefore = gk.getKills();
        Method dmg = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);
        dmg.setAccessible(true);
        dmg.invoke(gk, bkill, 999, 1.0, 0.0, bkill.getCenterX(), bkill.getCenterY());
        check("boss death removes it & awards 500 pts", gk.getBoss() == null && gk.getScore() >= scoreBefore + 500 && gk.getKills() == killsBefore + 1);
        @SuppressWarnings("unchecked")
        List<Pickup> pk = (List<Pickup>) get(gk, "pickups");
        check("boss drops guaranteed loot", pk.size() >= 3);

        // while boss alive, spawner is limited to normal/runner
        Game gb = fresh(sound);
        set(gb, "wave", 10);
        zombies(gb).add(new Zombie(Zombie.Type.BOSS, 3000, Level.GROUND_Y, 1, 1));
        boolean specials = false;
        for (int rep = 0; rep < 200; rep++) {
            int before = zombies(gb).size();
            spawn.invoke(gb);
            Zombie nz = zombies(gb).get(zombies(gb).size() - 1);
            if (nz.getType() == Zombie.Type.SPITTER || nz.getType() == Zombie.Type.BRUTE) specials = true;
            zombies(gb).remove(zombies(gb).size() - 1);
        }
        check("no spitters/tanks spawn during boss fight", !specials);

        // far-away non-boss removal still works, boss never removed
        Game gr = fresh(sound);
        Zombie far = new Zombie(Zombie.Type.WALKER, 7000, Level.GROUND_Y, 1, 1);
        Zombie farBoss = new Zombie(Zombie.Type.BOSS, 7000, Level.GROUND_Y, 1, 1);
        zombies(gr).add(far);
        zombies(gr).add(farBoss);
        for (int i = 0; i < 3; i++) gr.update(DT, in);
        check("distant normal zombie culled, boss kept", !zombies(gr).contains(far) && zombies(gr).contains(farBoss));

        // bullets still kill all new types (existing combat intact)
        Game gc2 = fresh(sound);
        Zombie t1 = new Zombie(Zombie.Type.SPITTER, gc2.getPlayer().getX() + 200, Level.GROUND_Y, 0, 1);
        zombies(gc2).add(t1);
        dmg.invoke(gc2, t1, 4, 1.0, 0.0, t1.getCenterX(), t1.getCenterY());
        check("spitter can be killed (drops via normal path)", !zombies(gc2).contains(t1));

        // ---------- visuals ----------
        Game gv = fresh(sound);
        Player pv = gv.getPlayer();
        set(gv, "wave", 6);
        pv.reset(1000, Level.GROUND_Y - Player.HEIGHT);
        for (int i = 0; i < 30; i++) gv.update(DT, in);
        set(gv, "spawnTimer", 9999.0);
        zombies(gv).clear();
        double bx = pv.getX() + 60;
        Zombie zw = new Zombie(Zombie.Type.WALKER, bx + 80, Level.GROUND_Y, 0, 1);
        Zombie zr = new Zombie(Zombie.Type.RUNNER, bx + 170, Level.GROUND_Y, 0, 1);
        Zombie zt = new Zombie(Zombie.Type.BRUTE, bx + 260, Level.GROUND_Y, 0, 1);
        Zombie zs = new Zombie(Zombie.Type.SPITTER, bx + 370, Level.GROUND_Y, 0, 1);
        Zombie zb = new Zombie(Zombie.Type.BOSS, bx + 470, Level.GROUND_Y, 0, 1);
        for (Zombie z : new Zombie[]{zw, zr, zt, zs, zb}) { zombies(gv).add(z); set(z, "facingRight", false); }
        set(get(gv, "camera"), "x", bx + 40);
        snap(gv, out + "/p2_lineup.png");

        // attack poses
        set(zw, "attackAnim", 0.15); set(zr, "pounceAnim", 0.2); set(zt, "attackAnim", 0.40);
        set(zs, "spitWindup", 0.4); set(zb, "bossState", Enum.valueOf((Class<Enum>) Class.forName("com.deadzone.Zombie$BossState"), "CHARGE_WINDUP"));
        snap(gv, out + "/p2_attacks.png");
        spits(gv).add(new Spit(zs.getMouthX(), zs.getMouthY(), pv.getCenterX(), pv.getCenterY()));
        for (int i = 0; i < 12; i++) spits(gv).get(0).update(DT);
        waves(gv).add(new double[]{zb.getCenterX(), 0.15});
        snap(gv, out + "/p2_boss_spit.png");
    }

    static void snap(Game game, String file) throws Exception {
        // camera follow the lineup: run an update so camera settles, then draw HUD too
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
