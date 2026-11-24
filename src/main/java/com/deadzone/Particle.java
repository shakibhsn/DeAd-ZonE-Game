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
        this.active = true;
    }

    public void update(double dt) {
        if (!active) {
            return;
        }
        vy = vy + 900 * dt;       // মাধ্যাকর্ষণে নিচে পড়ে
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
        gc.setGlobalAlpha(Math.max(0, life / maxLife));
        gc.setFill(color);
        gc.fillRect(Math.round(x - size / 2), Math.round(y - size / 2), size, size); // চৌকো কণা: পিক্সেল-আর্টের সাথে মানায়
        gc.setGlobalAlpha(1.0);
    }
}
