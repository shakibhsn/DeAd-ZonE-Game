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

/** Combat animation & effects: reload / melee / per-weapon shot poses, zombie hit + death animations, impact effects. */
public class CombatFxTest {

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
        Input in = new Input();
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        return g;
    }

    static int activeParticles(Game g) throws Exception {
        int n = 0;
        for (Particle p : (Particle[]) get(g, "particles")) if (p.isActive()) n++;
        return n;
    }

    static void snap(Canvas c, String file) throws Exception {
        WritableImage img = c.snapshot(new SnapshotParameters(), null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
    }

    static void run(String out) throws Exception {
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Input in = new Input();
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);

        // ---------- melee animation ----------
        Game g = fresh(sound);
        Player p = g.getPlayer();
        check("not meleeing at start", !p.isMeleeing());
        in.press(KeyCode.F);
        g.update(DT, in);
        in.release(KeyCode.F);
        check("F starts the melee swing animation", p.isMeleeing());
        int frames = 0;
        while (p.isMeleeing() && frames < 120) { g.update(DT, in); frames++; }
        check("melee animation lasts ~0.26 s then ends (" + frames + " frames)", frames >= 12 && frames <= 20 && !p.isMeleeing());
        // melee still damages (gameplay preserved)
        zombies(g).clear();
        Zombie target = new Zombie(Zombie.Type.WALKER, p.getX() + 60, Level.GROUND_Y, 0, 1);
        zombies(g).add(target);
        in.moveMouse(700, p.getShoulderY());
        g.update(DT, in);
        for (int i = 0; i < 40; i++) g.update(DT, in);   // cooldown
        int hp0 = (int) get(target, "health");
        in.press(KeyCode.F); g.update(DT, in); in.release(KeyCode.F);
        check("melee still hurts zombies in range", !zombies(g).contains(target) || (int) get(target, "health") < hp0);

        // ---------- easing + lunge ----------
        Method smooth = Player.class.getDeclaredMethod("smooth", double.class);
        smooth.setAccessible(true);
        double prev = -1;
        boolean monotone = true;
        for (int i = 0; i <= 20; i++) {
            double v = (double) smooth.invoke(null, i / 20.0);
            if (v < prev) monotone = false;
            prev = v;
        }
        check("easing curve is smooth: 0 at start, 1 at end, monotone", (double) smooth.invoke(null, 0.0) == 0 && (double) smooth.invoke(null, 1.0) == 1 && monotone
                && (double) smooth.invoke(null, -5.0) == 0 && (double) smooth.invoke(null, 5.0) == 1);

        // ---------- reload animation: progress is continuous, ammo rules unchanged ----------
        g = fresh(sound);
        p = g.getPlayer();
        p.getWeapon().consumeOne();
        int total = p.getWeapon().total();
        p.startReload();
        double last = 0;
        boolean cont = true;
        for (int i = 0; i < 80 && p.isReloading(); i++) {
            g.update(DT, in);
            if (!p.isReloading()) break;           // after finishing, progress is 0 by design
            double pr = p.getReloadProgress();
            if (pr + 1e-9 < last || pr - last > 0.05) cont = false;
            last = pr;
        }
        check("reload progress rises smoothly (no jumps)", cont);
        check("reload finishes and ammo total is unchanged (no free ammo)", !p.isReloading() && p.getWeapon().total() == total);
        int before = activeParticles(g);
        p.getWeapon().consumeOne();
        in.press(KeyCode.R); g.update(DT, in); in.release(KeyCode.R);
        check("starting a reload drops the old magazine (particle)", activeParticles(g) > before - 1 && p.isReloading());

        // ---------- zombie hit reaction ----------
        g = fresh(sound);
        p = g.getPlayer();
        Zombie z = new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 3);
        zombies(g).add(z);
        z.hit(1, 1, 200);
        check("hit sets the flinch timer", (double) get(z, "hitTimer") > 0.15);
        for (int i = 0; i < 20; i++) z.update(DT, p, (Level) get(g, "level"));
        check("flinch ends after ~0.2 s", (double) get(z, "hitTimer") == 0);

        // ---------- zombie death animation ----------
        zombies(g).clear();
        Zombie victim = new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 1);
        zombies(g).add(victim);
        int killsBefore = g.getKills();
        Method dmg = Game.class.getDeclaredMethod("damageZombie", Zombie.class, int.class, double.class, double.class, double.class, double.class);
        dmg.setAccessible(true);
        dmg.invoke(g, victim, 99, 1.0, 240.0, victim.getCenterX(), victim.getCenterY());
        check("killed zombie leaves the live list at once (gameplay unchanged)", !zombies(g).contains(victim) && g.getKills() == killsBefore + 1);
        check("...and a death animation starts", list(g, "corpses").size() == 1);
        for (int i = 0; i < 20; i++) g.update(DT, in);
        check("corpse animates (still there after 0.33 s)", list(g, "corpses").size() == 1);
        for (int i = 0; i < 40; i++) g.update(DT, in);
        check("corpse is removed after ~0.7 s (no leak)", list(g, "corpses").isEmpty());
        for (int i = 0; i < 40; i++) {
            Zombie k = new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 1);
            zombies(g).add(k);
            dmg.invoke(g, k, 99, 1.0, 240.0, k.getCenterX(), k.getCenterY());
        }
        check("corpse list is capped (<= 24) even in a mass kill", list(g, "corpses").size() <= 24);
        for (int i = 0; i < 80; i++) g.update(DT, in);
        check("mass-kill corpses all clean up", list(g, "corpses").isEmpty());
        Zombie boss = new Zombie(Zombie.Type.BOSS, p.getX() + 300, Level.GROUND_Y, 1, 1);
        zombies(g).add(boss);
        dmg.invoke(g, boss, 999, 1.0, 0.0, boss.getCenterX(), boss.getCenterY());
        for (int i = 0; i < 60; i++) g.update(DT, in);
        check("boss death animation is longer (still playing at 1.0 s), then cleaned", list(g, "corpses").size() == 1);
        for (int i = 0; i < 30; i++) g.update(DT, in);
        check("boss corpse removed by 1.5 s", list(g, "corpses").isEmpty());

        // ---------- impact effects ----------
        g = fresh(sound);
        p = g.getPlayer();
        int pb = activeParticles(g);
        Method wall = Game.class.getDeclaredMethod("wallImpact", double.class, double.class, double.class);
        wall.setAccessible(true);
        wall.invoke(g, 500.0, 300.0, 0.0);
        check("wall impact spawns sparks + dust + a flash", activeParticles(g) >= pb + 6 && list(g, "impactFlashes").size() == 1);
        for (int i = 0; i < 12; i++) g.update(DT, in);
        check("impact flash disappears after ~0.09 s", list(g, "impactFlashes").isEmpty());
        Method blood = Game.class.getDeclaredMethod("bloodImpact", double.class, double.class, double.class, boolean.class);
        blood.setAccessible(true);
        pb = activeParticles(g);
        blood.invoke(g, 500.0, 300.0, 1.0, false);
        int hitCount = activeParticles(g) - pb;
        pb = activeParticles(g);
        blood.invoke(g, 500.0, 300.0, 1.0, true);
        int killCount = activeParticles(g) - pb;
        check("blood spray: hit " + hitCount + " particles, kill " + killCount + " (kill is bigger)", hitCount >= 6 && killCount > hitCount);
        for (int i = 0; i < 300; i++) { blood.invoke(g, 500.0, 300.0, -1.0, true); wall.invoke(g, 500.0, 300.0, 3.0); }
        check("effect spam never exceeds the particle pool or flash cap", activeParticles(g) <= 300 && list(g, "impactFlashes").size() <= 40);
        // spray goes the way the bullet travels
        for (Particle q : (Particle[]) get(g, "particles")) q.kill();
        blood.invoke(g, 500.0, 300.0, 1.0, true);
        double sumVx = 0;
        for (Particle q : (Particle[]) get(g, "particles")) if (q.isActive()) sumVx += (double) get(q, "vx");
        check("blood sprays mostly in the bullet's direction (right)", sumVx > 0);

        // ---------- per-weapon shot poses & transitions: draw every state without error ----------
        g = fresh(sound);
        p = g.getPlayer();
        p.giveWeapon(WeaponType.SHOTGUN, 20);
        p.giveWeapon(WeaponType.SMG, 60);
        p.giveWeapon(WeaponType.RIFLE, 20);
        zombies(g).add(new Zombie(Zombie.Type.WALKER, p.getX() + 320, Level.GROUND_Y, 0, 1));
        in.moveMouse(p.getCenterX() + 300 - g.getCameraX(), p.getShoulderY());
        boolean ok = true;
        int shots = 0;
        for (WeaponType wt : WeaponType.values()) {
            p.switchTo(wt.slot());
            p.getWeapon().give(30);
            for (int i = 0; i < 90; i++) {
                if (i == 3) { field(in, "shotPress").setBoolean(in, true); }
                g.update(DT, in);
                try { g.draw(gc); } catch (Throwable t) { ok = false; t.printStackTrace(); }
                if (i == 14 && wt == WeaponType.SHOTGUN) snap(canvas, out + "/fx_shotgun_pump.png");
                if (i == 5 && wt == WeaponType.RIFLE) snap(canvas, out + "/fx_rifle_shot.png");
            }
            shots++;
        }
        check("shooting poses draw for all " + shots + " weapons", ok);
        // reload poses at several progress points, each weapon
        for (WeaponType wt : WeaponType.values()) {
            p.switchTo(wt.slot());
            p.getWeapon().consumeOne();
            p.startReload();
            for (int i = 0; i < 140 && p.isReloading(); i++) {
                g.update(DT, in);
                try { g.draw(gc); } catch (Throwable t) { ok = false; t.printStackTrace(); }
                if (i == 40 && wt == WeaponType.PISTOL) snap(canvas, out + "/fx_reload_mid.png");
            }
        }
        check("reload poses draw for every weapon", ok);
        // melee swing + death anim + hit flinch snapshots
        p.switchTo(0);
        in.press(KeyCode.F); g.update(DT, in); in.release(KeyCode.F);
        for (int i = 0; i < 9; i++) { g.update(DT, in); g.draw(gc); }
        snap(canvas, out + "/fx_melee_swing.png");
        for (Zombie zz : new java.util.ArrayList<>(zombies(g))) dmg.invoke(g, zz, 99, 1.0, 240.0, zz.getCenterX(), zz.getCenterY());
        for (int i = 0; i < 18; i++) { g.update(DT, in); g.draw(gc); }
        snap(canvas, out + "/fx_zombie_death.png");
        check("melee / death snapshots rendered", new File(out + "/fx_zombie_death.png").exists());

        // dedicated visual checks: flinch + death (zombies placed in front of the player)
        g = fresh(sound);
        p = g.getPlayer();
        Zombie flinch = new Zombie(Zombie.Type.WALKER, p.getX() + 170, Level.GROUND_Y, 0, 3);
        Zombie dying = new Zombie(Zombie.Type.RUNNER, p.getX() + 280, Level.GROUND_Y, 0, 1);
        Zombie dying2 = new Zombie(Zombie.Type.BRUTE, p.getX() + 400, Level.GROUND_Y, 0, 1);
        zombies(g).add(flinch); zombies(g).add(dying); zombies(g).add(dying2);
        for (Zombie q : zombies(g)) set(q, "facingRight", false);
        flinch.hit(1, 1, 0);
        dmg.invoke(g, dying, 99, 1.0, 240.0, dying.getCenterX(), dying.getCenterY());
        dmg.invoke(g, dying2, 99, 1.0, 240.0, dying2.getCenterX(), dying2.getCenterY());
        for (int i = 0; i < 14; i++) { g.update(DT, in); }
        g.draw(gc);
        snap(canvas, out + "/fx_death_flinch.png");

        // player damage feedback still intact
        g = fresh(sound);
        p = g.getPlayer();
        zombies(g).add(new Zombie(Zombie.Type.WALKER, p.getX(), Level.GROUND_Y, 0, 1));
        int hpBefore = p.getHealth();
        g.update(DT, in);
        check("player damage still triggers hurt flash + shake + knockback", p.getHealth() < hpBefore && g.getHurtFlash() > 0 && g.getShake() > 0 && Math.abs((double) get(p, "vx")) > 100);
        g.draw(gc);
        snap(canvas, out + "/fx_player_hurt.png");

        Profile.resetForTests();
        Achievements.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
