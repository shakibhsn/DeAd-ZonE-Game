package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * Zombie = শত্রু। প্লেয়ারের দিকে হাঁটে; দেয়ালে ঠেকলে বা প্লেয়ার উপরে থাকলে লাফ দেয়।
 * তিন ধরনের আচরণ: WALKER (সাধারণ), RUNNER (দ্রুত, দুর্বল), BRUTE (ধীর, শক্ত, বেশি ক্ষতি)।
 */
public class Zombie extends Entity {

    public enum Type {
        //      স্বাস্থ্য, গতি, চওড়া, উঁচু, স্কোর, ক্ষতি, ছবি, ছবির scale, লাফ
        WALKER(3, 75, 28, 64, 10, 12, "zombie_walker.png", 3, 700),
        RUNNER(2, 165, 26, 62, 15, 9, "zombie_runner.png", 3, 760),
        BRUTE(9, 55, 40, 88, 40, 26, "zombie_brute.png", 4, 600);

        final int health;
        final double speed;
        final double w;
        final double h;
        final int points;
        final int damage;
        final String sprite;
        final int scale;
        final double jump;

        Type(int health, double speed, double w, double h, int points, int damage,
             String sprite, int scale, double jump) {
            this.health = health;
            this.speed = speed;
            this.w = w;
            this.h = h;
            this.points = points;
            this.damage = damage;
            this.sprite = sprite;
            this.scale = scale;
            this.jump = jump;
        }
    }

    private final Type type;
    private final double speed;
    private int health;
    private final int maxHealth;

    private boolean facingRight = true;
    private double attackTimer = 0;   // ছোঁয়ার পর পরের আক্রমণ পর্যন্ত বিরতি
    private double stunTimer = 0;     // গুলি খেলে একটু থমকে যায়
    private double flashTimer = 0;
    private double jumpTimer = 0;
    private double animTimer;
    private int frame = 0;

    public Zombie(Type type, double x, double groundY, double speedMultiplier, double healthBonusMultiplier) {
        super(x, groundY - type.h, type.w, type.h);
        this.type = type;
        this.speed = type.speed * speedMultiplier * (0.9 + Math.random() * 0.25);
        this.maxHealth = (int) Math.ceil(type.health * healthBonusMultiplier);
        this.health = maxHealth;
        this.animTimer = Math.random() * 0.3; // সবাই একসাথে একই ভঙ্গিতে হাঁটবে না
    }

    public Type getType() {
        return type;
    }

    public int getDamage() {
        return type.damage;
    }

    public int getPoints() {
        return type.points;
    }

    // =========================== AI ===========================
    public void update(double dt, Player player, Level level) {
        attackTimer = attackTimer - dt;
        jumpTimer = jumpTimer - dt;
        flashTimer = flashTimer - dt;

        double dx = player.getCenterX() - getCenterX();
        double target = 0;

        if (stunTimer > 0) {
            stunTimer = stunTimer - dt;   // থমকে আছে: চলে না
        } else if (Math.abs(dx) > 10) {
            // প্লেয়ারের দিকে হাঁটা
            target = Math.signum(dx) * speed;
            facingRight = dx > 0;
        }

        double accel = onGround ? 1800 : 900;
        if (vx < target) {
            vx = Math.min(target, vx + accel * dt);
        } else if (vx > target) {
            vx = Math.max(target, vx - accel * dt);
        }

        applyGravity(dt, 1.0);
        boolean blocked = moveX(dt, level);
        moveY(dt, level);
        clampToLevel(level);

        // লাফ: (১) সামনে দেয়াল, অথবা (২) প্লেয়ার উপরের প্ল্যাটফর্মে ও কাছাকাছি
        boolean playerAbove = player.getY() + Player.HEIGHT < y + height - 40 && Math.abs(dx) < 220;
        if (onGround && jumpTimer <= 0 && (blocked || playerAbove) && stunTimer <= 0) {
            vy = -type.jump;
            onGround = false;
            jumpTimer = 0.9;
        }

        // হাঁটার অ্যানিমেশন
        double frameTime = type == Type.RUNNER ? 0.09 : (type == Type.BRUTE ? 0.2 : 0.16);
        animTimer = animTimer + dt;
        if (animTimer >= frameTime) {
            animTimer = animTimer - frameTime;
            frame = (frame + 1) % 4;
        }
    }

    /** আক্রমণ করা যাবে কিনা; করলে বিরতি শুরু */
    public boolean tryAttack() {
        if (attackTimer <= 0) {
            attackTimer = 0.9;
            return true;
        }
        return false;
    }

    /** আঘাত লাগা: স্বাস্থ্য কমে, ধাক্কা খায়। মরলে true দেয়। */
    public boolean hit(int damage, double knockDirection, double knockStrength) {
        health = health - damage;
        flashTimer = 0.09;
        stunTimer = type == Type.BRUTE ? 0.08 : 0.18;
        vx = knockDirection * knockStrength * (type == Type.BRUTE ? 0.4 : 1.0);
        return health <= 0;
    }

    // =========================== আঁকা ===========================
    public void draw(GraphicsContext gc) {
        gc.setFill(Color.rgb(0, 0, 0, 0.3));
        gc.fillOval(x - 2, y + height - 5, width + 4, 8);

        double drawW = 16 * type.scale;
        double drawH = 24 * type.scale;
        double drawX = x + width / 2 - drawW / 2;
        double drawY = y + height - drawH + type.scale;
        Image sheet = Assets.image(type.sprite);

        // গুলি খেলে মুহূর্তের জন্য আধা-স্বচ্ছ (ঝলক)
        if (flashTimer > 0) {
            gc.setGlobalAlpha(0.45);
        }

        gc.save();
        if (facingRight) {
            gc.drawImage(sheet, frame * 16, 0, 16, 24, drawX, drawY, drawW, drawH);
        } else {
            gc.translate(drawX + drawW, drawY);
            gc.scale(-1, 1);
            gc.drawImage(sheet, frame * 16, 0, 16, 24, 0, 0, drawW, drawH);
        }
        gc.restore();
        gc.setGlobalAlpha(1.0);

        // আহত হলে মাথার উপর ছোট স্বাস্থ্য-রেখা
        if (health < maxHealth) {
            double bw = width + 10;
            double bx = x + width / 2 - bw / 2;
            gc.setFill(Color.rgb(0, 0, 0, 0.6));
            gc.fillRect(bx, y - 12, bw, 5);
            gc.setFill(Color.rgb(200, 40, 40));
            gc.fillRect(bx, y - 12, bw * Math.max(0, (double) health / maxHealth), 5);
        }
    }
}
