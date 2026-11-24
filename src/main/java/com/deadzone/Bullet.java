package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Bullet = একটি গুলি বা শটগানের ছররা। সোজা উড়ে যায়; পাল্লা (life) শেষ হলে বা কিছুতে লাগলে শেষ।
 */
public class Bullet {

    private double x;
    private double y;
    private double previousX;
    private double previousY;
    private final double vx;
    private final double vy;
    private final int damage;
    private double life;

    public Bullet(double x, double y, double angle, double speed, int damage, double life) {
        this.x = x;
        this.y = y;
        this.previousX = x;
        this.previousY = y;
        // কোণ থেকে বেগ: cos → আনুভূমিক, sin → উল্লম্ব
        this.vx = Math.cos(angle) * speed;
        this.vy = Math.sin(angle) * speed;
        this.damage = damage;
        this.life = life;
    }

    public void update(double dt) {
        previousX = x;
        previousY = y;
        x = x + vx * dt;
        y = y + vy * dt;
        life = life - dt;
    }

    public boolean isExpired() {
        return life <= 0 || x < -50 || x > Config.LEVEL_WIDTH + 50 || y < -200 || y > Config.HEIGHT + 100;
    }

    public int getDamage() {
        return damage;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getVx() {
        return vx;
    }

    /**
     * আগের অবস্থান থেকে এখনকার অবস্থান পর্যন্ত পথে কি আয়তক্ষেত্রটিকে ছুঁয়েছে?
     * (বেশি বেগে এক ফ্রেমে লাফিয়ে জম্বির ভেতর দিয়ে যাওয়া আটকাতে পথকে ৫ ভাগে ভেঙে দেখি)
     */
    public boolean hits(double rx, double ry, double rw, double rh) {
        for (int i = 0; i <= 5; i++) {
            double t = i / 5.0;
            double px = previousX + (x - previousX) * t;
            double py = previousY + (y - previousY) * t;
            if (px >= rx && px <= rx + rw && py >= ry && py <= ry + rh) {
                return true;
            }
        }
        return false;
    }

    /** পথ ব্লকের ভেতরে ঢুকেছে? */
    public boolean hitsBlock(Block block) {
        return !block.isOneWay() && hits(block.x, block.y, block.width, block.height);
    }

    public void draw(GraphicsContext gc) {
        // লেজ (tracer) ও উজ্জ্বল মাথা
        gc.setStroke(Color.rgb(255, 210, 90, 0.55));
        gc.setLineWidth(3);
        gc.strokeLine(x - vx * 0.018, y - vy * 0.018, x, y);
        gc.setFill(Color.rgb(255, 250, 200));
        gc.fillRect(x - 2, y - 2, 4, 4);
    }
}
