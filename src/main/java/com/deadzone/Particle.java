package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Particle = ছোট কণা (রক্ত, স্ফুলিঙ্গ)। Game এ আগে থেকে বানানো pool এ থাকে এবং বারবার ব্যবহার হয়,
 * তাই প্রতি আঘাতে নতুন অবজেক্ট তৈরি হয় না (মেমরি ও গতি ভালো)।
 */
public class Particle {

    private boolean active = false;
    private double x;
    private double y;
    private double vx;
    private double vy;
    private double life;
    private double maxLife;
    private double size;
    private Color color;
    private double gravity = 900;
    private double grow = 0;        // ধোঁয়ার মতো কণা সময়ের সাথে বড় হয়

    /** ধোঁয়া: উপরে ওঠে, বড় হয়, ধীরে মিলিয়ে যায় (একই pool, নতুন অবজেক্ট নয়) */
    public void spawnSmoke(double x, double y, double vx, double vy, double life, double size, Color color) {
        spawn(x, y, vx, vy, life, size, color);
        this.gravity = -35;
        this.grow = size * 1.4;
    }

    public boolean isActive() {
        return active;
    }

    public void kill() {
        active = false;
    }

    public void spawn(double x, double y, double vx, double vy, double life, double size, Color color) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.life = life;
        this.maxLife = life;
        this.size = size;
        this.color = color;
        this.gravity = 900;
        this.grow = 0;
        this.active = true;
    }

    public void update(double dt) {
        if (!active) {
            return;
        }
        vy = vy + gravity * dt;   // মাধ্যাকর্ষণে নিচে পড়ে (ধোঁয়ায় সামান্য উপরে)
        size = size + grow * dt;
        x = x + vx * dt;
        y = y + vy * dt;
        life = life - dt;
        if (life <= 0) {
            active = false;
        }
    }

    public void draw(GraphicsContext gc) {
        if (!active) {
            return;
        }
        gc.setGlobalAlpha(Math.max(0, life / maxLife) * (grow > 0 ? 0.45 : 1));
        gc.setFill(color);
        gc.fillRect(Math.round(x - size / 2), Math.round(y - size / 2), size, size); // চৌকো কণা: পিক্সেল-আর্টের সাথে মানায়
        gc.setGlobalAlpha(1.0);
    }
}
