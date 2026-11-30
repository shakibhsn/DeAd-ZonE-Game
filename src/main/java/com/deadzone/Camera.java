package com.deadzone;

/**
 * Camera = জগতের কোন অংশ পর্দায় দেখা যাচ্ছে তা ঠিক করে।
 * শুধু ডানে-বামে চলে (উচ্চতা স্থির)। প্লেয়ারকে মসৃণভাবে অনুসরণ করে।
 */
public class Camera {

    private double x = 0;

    public double getX() {
        return x;
    }

    public void update(double dt, Player player, double levelWidth, double screenWidth) {
        // প্লেয়ার যেদিকে তাকিয়ে সেদিকে একটু আগে দেখি (look-ahead)
        double lookAhead = player.isFacingRight() ? 80 : -80;
        double target = player.getCenterX() - screenWidth / 2 + lookAhead;

        // lerp: প্রতি ফ্রেমে লক্ষ্যের দিকে কিছুটা এগোনো (মসৃণ অনুসরণ)
        // (exp ব্যবহারে ফ্রেম-রেট যা-ই হোক একই মসৃণতা থাকে; একটু দ্রুত সাড়া দেয়)
        x = x + (target - x) * (1 - Math.exp(-dt * 6));

        // জগতের বাইরে দেখানো বন্ধ
        x = Math.max(0, Math.min(levelWidth - screenWidth, x));
    }

    public void snapTo(Player player, double levelWidth, double screenWidth) {
        x = Math.max(0, Math.min(levelWidth - screenWidth, player.getCenterX() - screenWidth / 2));
    }
}
