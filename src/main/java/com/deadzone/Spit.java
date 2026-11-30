package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

/**
 * Spit = স্পিটার জম্বির ছোড়া অ্যাসিডের থুতু। ধনুকের মতো বাঁকা পথে উড়ে (মাধ্যাকর্ষণ আছে)।
 * প্লেয়ারকে লাগলে ক্ষতি; দেয়াল/মাটিতে লাগলে ছিটকে শেষ। লাফ দিয়ে বা সরে গিয়ে এড়ানো যায়।
 */
public class Spit {

    private static final double GRAVITY = 900;
    private static final double RADIUS = 8;
    private static final double FLIGHT_TIME = 0.8;   // প্লেয়ার পর্যন্ত পৌঁছাতে মোটামুটি কত সময়

    private double x;
    private double y;
    private double vx;
    private double vy;
    private double life = 4;

    /**
     * (fromX, fromY) থেকে (toX, toY) এর দিকে ছোড়া। আগে থেকে হিসাব করে নেওয়া হয় কতটা বেগ লাগবে,
     * যাতে থুতু ঠিক প্লেয়ারের কাছে গিয়ে পড়ে (সরাসরি নয়, বাঁকা পথে)।
     */
    public Spit(double fromX, double fromY, double toX, double toY) {
        this.x = fromX;
        this.y = fromY;
        double t = FLIGHT_TIME;
        double dist = Math.abs(toX - fromX);
        t = Math.max(0.45, Math.min(1.0, t * (dist / 380.0 + 0.4)));   // কাছে হলে দ্রুত, দূরে হলে ধীরে
        this.vx = (toX - fromX) / t;
        this.vy = (toY - fromY - 0.5 * GRAVITY * t * t) / t;
    }

    public void update(double dt) {
        vy = vy + GRAVITY * dt;
        x = x + vx * dt;
        y = y + vy * dt;
        life = life - dt;
    }

    public boolean isExpired() {
        return life <= 0 || y > Config.HEIGHT + 100 || x < -100 || x > Config.LEVEL_WIDTH + 100;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public boolean hitsEntity(Entity e) {
        return x + RADIUS > e.getX() && x - RADIUS < e.getX() + e.getWidth()
                && y + RADIUS > e.getY() && y - RADIUS < e.getY() + e.getHeight();
    }

    public boolean hitsBlock(Block block) {
        return !block.isOneWay()
                && x + RADIUS * 0.6 > block.x && x - RADIUS * 0.6 < block.x + block.width
                && y + RADIUS * 0.6 > block.y && y - RADIUS * 0.6 < block.y + block.height;
    }

    public void draw(GraphicsContext gc) {
        // লেজ: গতির উল্টো দিকে ঝাপসা সবুজ রেখা
        gc.setStroke(Color.rgb(120, 230, 50, 0.35));
        gc.setLineWidth(RADIUS);
        gc.strokeLine(x - vx * 0.035, y - vy * 0.035, x, y);

        gc.setFill(Color.rgb(90, 200, 40));
        gc.fillOval(x - RADIUS, y - RADIUS, RADIUS * 2, RADIUS * 2);
        gc.setFill(Color.rgb(190, 255, 110));
        gc.fillOval(x - RADIUS * 0.5, y - RADIUS * 0.6, RADIUS * 0.8, RADIUS * 0.7);
    }
}
