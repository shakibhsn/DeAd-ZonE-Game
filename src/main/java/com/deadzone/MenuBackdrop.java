package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * MenuBackdrop = মেইন মেনুর পেছনের চলমান দৃশ্য (শুধু আঁকা; গেমের নিয়মে কোনো যোগ নেই):
 *   • শহর ও আকাশ ধীরে সরছে (parallax) — মনে হয় বেঁচে-থাকা মানুষটি দৌড়াচ্ছে
 *   • সামনে থেকে জম্বি আসছে, মানুষটি গুলি করে একটা-একটা করে ফেলছে (রক্ত, ফুলকি, মুখের আলো)
 *   • ছাই/স্ফুলিঙ্গ বাতাসে উড়ছে, মাঝে মাঝে বিদ্যুৎ চমকায়
 */
public class MenuBackdrop {

    private static final double GROUND = Level.GROUND_Y;
    private static final double SURVIVOR_X = 150;
    private static final double SCROLL = 70;            // পৃথিবী সরার গতি (px/s)
    private static final int SCALE = Level.SCALE;

    private static final class Mob {
        double x;
        double speed;
        int type;          // 0 walker, 1 runner, 2 brute
        double frameTimer;
        int frame;
        double hitFlash;
        int hp;
    }

    private static final class Spark {
        double x;
        double y;
        double vx;
        double vy;
        double life;
        double max;
        double size;
        Color color;
    }

    private final Background background = new Background(Config.WIDTH, Config.HEIGHT);
    private final Level level = new Level(Config.LEVEL_WIDTH);
    private final Random random = new Random(11);
    private final List<Mob> mobs = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private final Spark[] embers = new Spark[70];

    private double time;
    private double cameraX = 900;
    private double runTimer;
    private int runFrame;
    private double shootTimer = 1.2;
    private double flash;                 // মুখের আলোর বাকি সময়
    private double recoil;
    private double tracerLife;
    private double tracerEndX;
    private double lightning;             // বিদ্যুতের উজ্জ্বলতা
    private double nextLightning = 5;
    private double spawnTimer = 0.5;

    public MenuBackdrop() {
        for (int i = 0; i < embers.length; i++) {
            embers[i] = newEmber(true);
        }
    }

    private Spark newEmber(boolean anywhere) {
        Spark e = new Spark();
        e.x = anywhere ? random.nextDouble() * Config.WIDTH : Config.WIDTH + 10;
        e.y = anywhere ? random.nextDouble() * Config.HEIGHT : random.nextDouble() * Config.HEIGHT;
        e.vx = -(30 + random.nextDouble() * 60);
        e.vy = -(5 + random.nextDouble() * 25);
        e.size = 1 + random.nextInt(3);
        e.life = e.max = 4 + random.nextDouble() * 6;
        e.color = random.nextInt(3) == 0 ? Color.rgb(255, 170, 60) : Color.rgb(170, 160, 150);
        return e;
    }

    // =========================== update ===========================
    public void update(double dt) {
        time += dt;
        cameraX += SCROLL * dt;
        if (cameraX > Config.LEVEL_WIDTH - 1500) {
            cameraX = 900;                                  // অনেক দূর গেলে শুরুতে ফেরা (অনন্ত দৌড়)
        }

        runTimer += dt;
        if (runTimer > 0.11) {
            runTimer -= 0.11;
            runFrame = (runFrame + 1) % 4;
        }

        // জম্বি আসা
        spawnTimer -= dt;
        if (spawnTimer <= 0 && mobs.size() < 4) {
            Mob m = new Mob();
            m.x = Config.WIDTH + 60;
            m.type = random.nextInt(5) == 0 ? 2 : (random.nextInt(3) == 0 ? 1 : 0);
            m.speed = m.type == 1 ? 120 : (m.type == 2 ? 28 : 55);
            m.hp = m.type == 2 ? 4 : (m.type == 1 ? 1 : 2);
            mobs.add(m);
            spawnTimer = 1.4 + random.nextDouble() * 1.6;
        }
        for (int i = mobs.size() - 1; i >= 0; i--) {
            Mob m = mobs.get(i);
            m.x -= (SCROLL + m.speed) * dt;                // পৃথিবীর সরা + নিজের হাঁটা
            m.hitFlash = Math.max(0, m.hitFlash - dt);
            m.frameTimer += dt;
            if (m.frameTimer > 0.16) {
                m.frameTimer = 0;
                m.frame = (m.frame + 1) % 4;
            }
            if (m.x < SURVIVOR_X + 190) {                   // খুব কাছে এসে গেলে নিশ্চিত শেষ (মানুষটি যেন বাঁচে)
                kill(m);
                mobs.remove(i);
            }
        }

        // গুলি: সবচেয়ে কাছের জম্বির দিকে, পর্দার ভেতরে থাকলে
        shootTimer -= dt;
        if (shootTimer <= 0) {
            Mob target = null;
            for (Mob m : mobs) {
                if (m.x < Config.WIDTH - 40 && (target == null || m.x < target.x)) {
                    target = m;
                }
            }
            if (target != null) {
                shoot(target);
                shootTimer = 0.7 + random.nextDouble() * 0.7;
            } else {
                shootTimer = 0.4;
            }
        }
        flash = Math.max(0, flash - dt);
        recoil = Math.max(0, recoil - dt * 7);
        tracerLife = Math.max(0, tracerLife - dt);

        // বিদ্যুৎ চমকানো
        nextLightning -= dt;
        if (nextLightning <= 0) {
            lightning = 1;
            nextLightning = 6 + random.nextDouble() * 8;
        }
        lightning = Math.max(0, lightning - dt * 2.2);

        // কণা
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            s.vy += 700 * dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.life -= dt;
            if (s.life <= 0) {
                sparks.remove(i);
            }
        }
        for (int i = 0; i < embers.length; i++) {
            Spark e = embers[i];
            e.x += e.vx * dt;
            e.y += (e.vy + Math.sin(time * 1.5 + i) * 12) * dt;
            e.life -= dt;
            if (e.life <= 0 || e.x < -10 || e.y < -10) {
                embers[i] = newEmber(false);
            }
        }
    }

    private void shoot(Mob target) {
        flash = 0.07;
        recoil = 1;
        tracerLife = 0.08;
        tracerEndX = target.x + 14;
        target.hitFlash = 0.1;
        target.hp--;
        target.x += 8;                                     // গুলি খেয়ে সামান্য পিছোয়
        burst(target.x + 14, GROUND - 40, 5, Color.rgb(150, 20, 20), 160);
        burst(SURVIVOR_X + 52, GROUND - 46, 3, Color.rgb(255, 210, 90), 140);
        // খোসা
        Spark casing = new Spark();
        casing.x = SURVIVOR_X + 20;
        casing.y = GROUND - 48;
        casing.vx = -60 - random.nextDouble() * 50;
        casing.vy = -200;
        casing.life = casing.max = 0.5;
        casing.size = 3;
        casing.color = Color.rgb(230, 180, 60);
        sparks.add(casing);
        if (target.hp <= 0) {
            kill(target);
            mobs.remove(target);
        }
    }

    private void kill(Mob m) {
        burst(m.x + 14, GROUND - 40, 16, Color.rgb(150, 20, 20), 260);
    }

    private void burst(double x, double y, int count, Color color, double speed) {
        for (int i = 0; i < count; i++) {
            Spark s = new Spark();
            double a = random.nextDouble() * Math.PI * 2;
            double v = speed * (0.3 + random.nextDouble() * 0.7);
            s.x = x;
            s.y = y;
            s.vx = Math.cos(a) * v;
            s.vy = Math.sin(a) * v - 80;
            s.life = s.max = 0.3 + random.nextDouble() * 0.4;
            s.size = 3 + random.nextInt(3);
            s.color = color;
            sparks.add(s);
        }
    }

    // =========================== আঁকা ===========================
    public void draw(GraphicsContext gc) {
        background.drawBack(gc, cameraX);

        gc.save();
        gc.translate(-cameraX, 0);
        level.draw(gc, cameraX, Config.WIDTH);
        gc.restore();

        // জম্বি (ডান থেকে এসে বাম দিকে মুখ করে)
        for (Mob m : mobs) {
            drawMob(gc, m);
        }
        drawSurvivor(gc);

        // গুলির আলোর রেখা
        if (tracerLife > 0) {
            gc.setStroke(Color.rgb(255, 215, 110, tracerLife / 0.08 * 0.8));
            gc.setLineWidth(3);
            gc.strokeLine(SURVIVOR_X + 56, GROUND - 46, tracerEndX, GROUND - 44);
        }
        for (Spark s : sparks) {
            gc.setGlobalAlpha(Math.max(0, s.life / s.max));
            gc.setFill(s.color);
            gc.fillRect(Math.round(s.x), Math.round(s.y), s.size, s.size);
        }
        gc.setGlobalAlpha(1);

        // ছাই ও স্ফুলিঙ্গ
        for (Spark e : embers) {
            double a = Math.min(1, Math.min(e.life, e.max - e.life + 0.5) / 1.2);
            gc.setGlobalAlpha(Math.max(0, a) * 0.8);
            gc.setFill(e.color);
            gc.fillRect(Math.round(e.x), Math.round(e.y), e.size, e.size);
        }
        gc.setGlobalAlpha(1);

        background.drawLighting(gc);

        if (lightning > 0) {                               // বিদ্যুতের ঝলক
            gc.setFill(Color.rgb(210, 225, 255, 0.5 * lightning * lightning));
            gc.fillRect(0, 0, Config.WIDTH, Config.HEIGHT);
        }
    }

    private void drawSurvivor(GraphicsContext gc) {
        double w = 16 * SCALE;
        double h = 24 * SCALE;
        gc.setFill(Color.rgb(0, 0, 0, 0.3));
        gc.fillOval(SURVIVOR_X - 18, GROUND - 5, 36, 8);

        Image sheet = Assets.image("player.png");
        double bob = (runFrame % 2 == 0) ? -2 : 0;         // দৌড়ানোর সময় ওঠানামা
        gc.drawImage(sheet, (1 + runFrame) * 16, 0, 16, 24, SURVIVOR_X - w / 2, GROUND - h + 3 + bob, w, h);

        // হাত + পিস্তল (সামনে, ডান দিকে তাক করা)
        Image arm = Assets.image("arm_pistol.png");
        gc.save();
        gc.translate(SURVIVOR_X, GROUND - h + 3 + bob + 26);
        gc.rotate(-recoil * 6);
        gc.drawImage(arm, -recoil * 4, -2.5 * SCALE, arm.getWidth() * SCALE, arm.getHeight() * SCALE);
        gc.restore();

        if (flash > 0) {
            double mx = SURVIVOR_X + 14 * SCALE;
            double my = GROUND - h + 3 + bob + 26;
            gc.setFill(Color.rgb(255, 170, 40, 0.35));
            gc.fillOval(mx - 14, my - 14, 28, 28);
            gc.setFill(Color.rgb(255, 205, 70, 0.95));
            gc.fillPolygon(new double[]{mx - 2, mx + 10, mx + 34, mx + 10}, new double[]{my, my - 8, my, my + 8}, 4);
            gc.setFill(Color.rgb(255, 255, 235, 0.95));
            gc.fillPolygon(new double[]{mx - 1, mx + 8, mx + 20, mx + 8}, new double[]{my, my - 4, my, my + 4}, 4);
        }
    }

    private void drawMob(GraphicsContext gc, Mob m) {
        String sprite = m.type == 2 ? "zombie_brute.png" : (m.type == 1 ? "zombie_runner.png" : "zombie_walker.png");
        int scale = m.type == 2 ? 4 : 3;
        double w = 16 * scale;
        double h = 24 * scale;

        gc.setFill(Color.rgb(0, 0, 0, 0.3));
        gc.fillOval(m.x - 4, GROUND - 5, w * 0.7, 8);

        if (m.hitFlash > 0) {
            gc.setGlobalAlpha(0.5);
        }
        // স্প্রাইট ডান-মুখী; জম্বি বাঁয়ে হাঁটছে, তাই উল্টে আঁকি
        gc.save();
        gc.translate(m.x + w / 2 - w * 0.15 + w / 2, GROUND - h + scale);
        gc.scale(-1, 1);
        gc.drawImage(Assets.image(sprite), m.frame * 16, 0, 16, 24, 0, 0, w, h);
        gc.restore();
        gc.setGlobalAlpha(1);
    }
}
