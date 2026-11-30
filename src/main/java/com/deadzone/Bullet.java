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
    private int pierceLeft = 0;                                  // আরও কতজনকে ভেদ করতে পারবে
    private final java.util.Set<Object> alreadyHit = new java.util.HashSet<>(); // যাদের ইতিমধ্যে লেগেছে (একই জম্বিকে দুবার নয়)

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

    public void setPierce(int count) {
        this.pierceLeft = count;
    }

    public boolean hasHit(Object target) {
        return alreadyHit.contains(target);
    }

    /**
     * কাউকে লাগার পর ডাকা হয়। আরও ভেদ করতে পারলে true (গুলি উড়তে থাকে), নইলে false (গুলি শেষ)।
     * প্রতিবার ভেদ করলে ক্ষতি কমে না, তবে পাল্লা সীমিত থাকে।
     */
    public boolean registerHit(Object target) {
        alreadyHit.add(target);
        if (pierceLeft > 0) {
            pierceLeft--;
            return true;
        }
        return false;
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

    public double getVy() {
        return vy;
    }

    public double getVx() {
        return vx;
    }

    /**
     * আগের অবস্থান থেকে এখনকার অবস্থান পর্যন্ত পথে কি আয়তক্ষেত্রটিকে ছুঁয়েছে?
     * (বেশি বেগে এক ফ্রেমে লাফিয়ে জম্বির ভেতর দিয়ে যাওয়া আটকাতে পথকে ৫ ভাগে ভেঙে দেখি)
     */
    public boolean hits(double rx, double ry, double rw, double rh) {
        return sweepHit(rx, ry, rw, rh, 0) >= 0;
    }

    /**
     * আগের বিন্দু থেকে এখনকার বিন্দু পর্যন্ত সরলরেখা আয়তক্ষেত্রকে কখন ছুঁয়েছে?
     * ফেরত দেয় 0..1 (0 = আগের বিন্দু, 1 = এখনকার বিন্দু); না ছুঁলে -1।
     * নিখুঁত হিসাব (slab method), তাই বেশি গতিতেও পাতলা জম্বির ভেতর দিয়ে গুলি গলে যায় না।
     * pad = আয়তক্ষেত্র সামান্য মোটা করা (গুলির নিজের আকারের জন্য)।
     */
    public double sweepHit(double rx, double ry, double rw, double rh, double pad) {
        double minX = rx - pad;
        double maxX = rx + rw + pad;
        double minY = ry - pad;
        double maxY = ry + rh + pad;
        double dx = x - previousX;
        double dy = y - previousY;

        double tMin = 0;
        double tMax = 1;

        if (Math.abs(dx) < 1e-9) {
            if (previousX < minX || previousX > maxX) {
                return -1;
            }
        } else {
            double t1 = (minX - previousX) / dx;
            double t2 = (maxX - previousX) / dx;
            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));
        }

        if (Math.abs(dy) < 1e-9) {
            if (previousY < minY || previousY > maxY) {
                return -1;
            }
        } else {
            double t1 = (minY - previousY) / dy;
            double t2 = (maxY - previousY) / dy;
            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));
        }

        return tMin <= tMax ? tMin : -1;
    }

    /** পথ ব্লকে কখন ঢুকেছে (0..1), না ঢুকলে -1। একমুখী প্ল্যাটফর্ম গুলি আটকায় না। */
    public double sweepBlock(Block block) {
        return block.isOneWay() ? -1 : sweepHit(block.x, block.y, block.width, block.height, 0);
    }

    /** পথের t অংশের বিন্দু */
    public double pointX(double t) {
        return previousX + (x - previousX) * t;
    }

    public double pointY(double t) {
        return previousY + (y - previousY) * t;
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
