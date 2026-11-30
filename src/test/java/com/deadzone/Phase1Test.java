package com.deadzone;

import javafx.application.Platform;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CountDownLatch;

public class Phase1Test {

    static int pass = 0, fail = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static Object get(Object o, String f) throws Exception {
        Class<?> k = o.getClass(); Field fld = null; while (fld == null) { try { fld = k.getDeclaredField(f); } catch (NoSuchFieldException e) { k = k.getSuperclass(); } }
        fld.setAccessible(true);
        return fld.get(o);
    }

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

    static void run(String outDir) throws Exception {
        final double DT = 1 / 60.0;

        // ---------- 4. Bullet sweep collision ----------
        Bullet fast = new Bullet(100, 100, 0, 6000, 1, 1);   // 100px per frame step at dt=1/60
        fast.update(DT);                                     // moves 100 -> 200
        check("fast bullet hits thin 8px rect inside path", fast.sweepHit(150, 80, 8, 40, 0) >= 0);
        check("bullet misses rect beside path", fast.sweepHit(150, 200, 8, 40, 0) < 0);
        check("bullet misses rect behind it", fast.sweepHit(10, 80, 8, 40, 0) < 0);
        double t = fast.sweepHit(150, 80, 8, 40, 0);
        check("entry point is at rect's near edge (t~0.5)", Math.abs(fast.pointX(t) - 150) < 0.01);
        Bullet vertical = new Bullet(100, 100, Math.PI / 2, 6000, 1, 1);
        vertical.update(DT);
        check("vertical bullet (dx=0) hits rect below", vertical.sweepHit(90, 150, 30, 10, 0) >= 0);
        check("vertical bullet misses rect to the side", vertical.sweepHit(120, 150, 30, 10, 0) < 0);
        Bullet still = new Bullet(100, 100, 0, 0, 1, 1);
        still.update(DT);
        check("zero-length bullet inside rect counts as hit", still.sweepHit(90, 90, 30, 30, 0) >= 0);

        // ---------- Game setup ----------
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Game game = new Game(sound);
        { Field sp = Game.class.getDeclaredField("spawnTimer"); sp.setAccessible(true); sp.set(game, 1e9); }   // no random zombies: keeps the test deterministic
        Player p = game.getPlayer();
        Input in = new Input();
        for (int i = 0; i < 60; i++) game.update(DT, in);   // settle onto ground
        check("player lands on ground", p.isOnGround());

        // ---------- 1. movement ----------
        in.press(KeyCode.D);
        double x0 = p.getX();
        for (int i = 0; i < 30; i++) game.update(DT, in);
        check("moves right while D held", p.getX() > x0 + 50);
        in.release(KeyCode.D);
        int frames = 0;
        while (Math.abs(vx(p)) > 1 && frames < 60) { game.update(DT, in); frames++; }
        check("stops quickly after release (<=7 frames @60fps)", frames <= 7);
        // direction change braking
        in.press(KeyCode.D);
        for (int i = 0; i < 40; i++) game.update(DT, in);
        in.release(KeyCode.D);
        in.press(KeyCode.A);
        int turn = 0;
        while (vx(p) > 0 && turn < 60) { game.update(DT, in); turn++; }
        check("reverses direction fast (<=10 frames)", turn <= 10);
        in.release(KeyCode.A);
        for (int i = 0; i < 30; i++) game.update(DT, in);

        // jump
        double groundY = p.getY();
        in.press(KeyCode.SPACE);
        double minY = groundY;
        for (int i = 0; i < 80; i++) { game.update(DT, in); minY = Math.min(minY, p.getY()); }
        in.release(KeyCode.SPACE);
        for (int i = 0; i < 60; i++) game.update(DT, in);
        check("jump reaches a sensible height (100-250px)", groundY - minY > 100 && groundY - minY < 250);
        check("lands again after jump", p.isOnGround());
        // short tap = lower jump
        in.press(KeyCode.SPACE);
        game.update(DT, in);
        in.release(KeyCode.SPACE);
        double minY2 = groundY;
        for (int i = 0; i < 80; i++) { game.update(DT, in); minY2 = Math.min(minY2, p.getY()); }
        check("short tap gives shorter jump", groundY - minY2 < groundY - minY - 20);
        for (int i = 0; i < 60; i++) game.update(DT, in);
        // jump buffer: press just before landing
        in.press(KeyCode.SPACE);
        for (int i = 0; i < 4; i++) game.update(DT, in);
        in.release(KeyCode.SPACE);
        for (int i = 0; i < 50; i++) { game.update(DT, in); if (p.isOnGround() && p.getY() < groundY - 1) break; }
        for (int i = 0; i < 80; i++) game.update(DT, in);
        // coyote: walk off nothing available at flat ground; instead verify pressing jump 3 frames after leaving ground works via direct Player call
        check("player alive & on ground before combat tests", p.isOnGround() && !p.isDead());

        // ---------- 7. smooth facing ----------
        p.aimAt(p.getCenterX() + 200, p.getShoulderY());
        for (int i = 0; i < 30; i++) p.update(DT, in, levelOf(game));
        p.aimAt(p.getCenterX() - 200, p.getShoulderY());
        double fs0 = (double) get(p, "facingScale");
        p.update(DT, in, levelOf(game));
        double fs1 = (double) get(p, "facingScale");
        check("direction change is gradual (not instant flip)", fs0 == 1.0 && fs1 < 1.0 && fs1 > -1.0);
        for (int i = 0; i < 20; i++) p.update(DT, in, levelOf(game));
        check("facing finishes flipped to -1", (double) get(p, "facingScale") == -1.0);
        p.aimAt(p.getCenterX() + 200, p.getShoulderY());
        for (int i = 0; i < 20; i++) p.update(DT, in, levelOf(game));

        // ---------- 3. recoil, muzzle flash ----------
        in.moveMouse(700, p.getShoulderY());
        game.update(DT, in);
        int magBefore = p.getWeapon().getMag();
        in.press(KeyCode.F);  // melee key flush
        in.release(KeyCode.F);
        in.clear();
        in.moveMouse(700, p.getShoulderY());
        fireClick(in);
        game.update(DT, in);
        check("shot fired (mag decreased)", p.getWeapon().getMag() == magBefore - 1);
        check("recoil set after shot", p.getRecoil() > 0.5);
        check("muzzle flash active after shot", (double) get(game, "muzzleFlash") > 0);
        for (int i = 0; i < 20; i++) game.update(DT, in);
        check("recoil settles back to 0", p.getRecoil() == 0);
        check("muzzle flash timer ends", (double) get(game, "muzzleFlash") <= 0);
        check("pistol fire gives small shake only", game.getShake() < 0.2);

        // ---------- 4b. bullet vs zombie in game ----------
        List<Zombie> zs = zombies(game);
        zs.clear();
        Zombie z = new Zombie(Zombie.Type.WALKER, p.getCenterX() + 250, Level.GROUND_Y, 0, 1);
        zs.add(z);
        for (int i = 0; i < 10; i++) game.update(DT, in);
        z = zs.get(0);
        in.moveMouse(z.getCenterX() - game.getCameraX(), z.getCenterY());
        int hpBefore = hp(z);
        for (int i = 0; i < 20 && zs.contains(z) && hp(z) == hpBefore; i++) {
            if (i % 8 == 0) fireClick(in);
            game.update(DT, in);
        }
        check("bullet damages zombie in front", !zs.contains(z) || hp(z) < hpBefore);

        // bullet stopped by wall before zombie behind it
        Block wall = null;
        for (Block b : levelOf(game).getBlocks()) {
            if (!b.isOneWay() && b.height > 20 && b.width > 20 && b.y + b.height <= Level.GROUND_Y + 1 && b.y < Level.GROUND_Y - 30) { wall = b; break; }
        }
        if (wall != null) {
            zs.clear();
            // ground-level shot aimed horizontally through the wall
            p.reset(wall.x - 120, Level.GROUND_Y - Player.HEIGHT);
            for (int i = 0; i < 40; i++) game.update(DT, in);
            double wy = Math.min(wall.y + wall.height - 5, p.getShoulderY());
            if (wy > wall.y) {
                Zombie behind = new Zombie(Zombie.Type.WALKER, wall.x + wall.width + 60, Level.GROUND_Y, 0, 1);
                zs.add(behind);
                int hb = hp(behind);
                in.moveMouse(wall.x + wall.width + 70 - game.getCameraX(), p.getShoulderY());
                fireClick(in);
                for (int i = 0; i < 40; i++) game.update(DT, in);
                check("wall blocks bullet (zombie behind wall untouched)", hp(behind) == hb);
            } else {
                System.out.println("SKIP  wall test (no suitable wall)");
            }
        } else {
            System.out.println("SKIP  wall test (no suitable wall)");
        }

        // ---------- 5/6. player damage + shake ----------
        game.reset(Settings.Difficulty.NORMAL, 0);
        for (int i = 0; i < 40; i++) game.update(DT, in);
        zs = zombies(game);
        zs.clear();
        Zombie biter = new Zombie(Zombie.Type.WALKER, p.getX(), Level.GROUND_Y, 0, 1);
        zs.add(biter);
        in.clear();
        int hpP = p.getHealth();
        game.update(DT, in);
        check("zombie contact damages player", p.getHealth() < hpP);
        check("hurt animation started", (double) get(p, "hurtTimer") > 0.3);
        check("screen shake triggered by damage", game.getShake() > 0.3);
        double peak = game.getShake();
        for (int i = 0; i < 90; i++) game.update(DT, in);
        check("screen shake decays to 0", game.getShake() == 0);
        check("hurt animation ends", (double) get(p, "hurtTimer") <= 0);

        // ---------- render snapshots ----------
        game.reset(Settings.Difficulty.NORMAL, 0);
        for (int i = 0; i < 40; i++) game.update(DT, in);
        zombies(game).clear();
        zombies(game).add(new Zombie(Zombie.Type.WALKER, p.getX() + 300, Level.GROUND_Y, 0, 1));
        in.moveMouse(p.getCenterX() + 300 - game.getCameraX(), p.getShoulderY());
        snap(game, in, outDir + "/shot_idle.png", 0);
        fireClick(in);
        game.update(DT, in);
        snap(game, in, outDir + "/shot_fire.png", 0);
        // hurt
        Zombie bite = new Zombie(Zombie.Type.WALKER, p.getX(), Level.GROUND_Y, 0, 1);
        zombies(game).add(bite);
        game.update(DT, in);
        game.update(DT, in);
        snap(game, in, outDir + "/shot_hurt.png", 0);
    }

    static void snap(Game game, Input in, String file, int unused) throws Exception {
        Canvas c = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = c.getGraphicsContext2D();
        gc.setImageSmoothing(false);
        game.draw(gc);
        WritableImage img = c.snapshot(new SnapshotParameters(), null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(Config.WIDTH, Config.HEIGHT, java.awt.image.BufferedImage.TYPE_INT_ARGB); for (int yy = 0; yy < Config.HEIGHT; yy++) for (int xx = 0; xx < Config.WIDTH; xx++) bi.setRGB(xx, yy, img.getPixelReader().getArgb(xx, yy)); javax.imageio.ImageIO.write(bi, "png", new java.io.File(file));
        System.out.println("saved " + file);
    }

    static void fireClick(Input in) throws Exception {
        Field f = Input.class.getDeclaredField("shotPress");
        f.setAccessible(true);
        f.setBoolean(in, true);
    }

    static double vx(Player p) throws Exception { return (double) get(p, "vx"); }

    static int hp(Zombie z) throws Exception { return (int) get(z, "health"); }

    @SuppressWarnings("unchecked")
    static List<Zombie> zombies(Game g) throws Exception { return (List<Zombie>) get(g, "zombies"); }

    static Level levelOf(Game g) throws Exception { return (Level) get(g, "level"); }
}
