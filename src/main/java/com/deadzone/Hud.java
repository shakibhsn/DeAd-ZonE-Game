package com.deadzone;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Hud = পর্দার উপরের তথ্য আঁকা (শুধু আঁকে, গেমের নিয়মে হাত দেয় না)।
 * উপরে: স্বাস্থ্য, ওয়েভ ও সময়, স্কোর। নিচে-বামে: অস্ত্র ও ammo (ম্যাগাজিন / রিজার্ভ)।
 */
public final class Hud {

    private static final Color PANEL = Color.rgb(8, 8, 12, 0.62);
    private static final Color BORDER = Color.rgb(150, 35, 35, 0.85);

    private Hud() {
    }

    /** live = true মানে খেলা এখন চলছে (পজ/গেম ওভারে ক্রসহেয়ার ও ব্যানার দেখানো হয় না) */
    public static void draw(GraphicsContext gc, Game game, Input input, boolean muted, boolean live) {
        gc.setTextBaseline(VPos.CENTER);
        drawTopBar(gc, game, muted);
        drawWeaponPanel(gc, game);
        if (live) {
            drawMessages(gc, game);
            drawCrosshair(gc, input);
        }

        // স্বাস্থ্য কম হলে স্ক্রিনের কিনারা লাল স্পন্দন
        if (game.getPlayer().getHealth() <= 30) {
            double pulse = 0.25 + 0.15 * Math.sin(game.getTime() * 7);
            gc.setStroke(Color.rgb(200, 0, 0, pulse));
            gc.setLineWidth(14);
            gc.strokeRect(0, 0, Config.WIDTH, Config.HEIGHT);
        }
    }

    // ---------- উপরের পট্টি ----------
    private static void drawTopBar(GraphicsContext gc, Game game, boolean muted) {
        gc.setFill(PANEL);
        gc.fillRect(0, 0, Config.WIDTH, 62);
        gc.setStroke(BORDER);
        gc.setLineWidth(2);
        gc.strokeLine(0, 62, Config.WIDTH, 62);

        Player p = game.getPlayer();

        // হার্ট আইকন (পিক্সেল)
        gc.setFill(Color.rgb(210, 40, 50));
        gc.fillRect(18, 16, 6, 6);
        gc.fillRect(30, 16, 6, 6);
        gc.fillRect(16, 20, 22, 6);
        gc.fillRect(18, 26, 18, 4);
        gc.fillRect(22, 30, 10, 3);
        gc.fillRect(25, 33, 4, 2);

        // স্বাস্থ্য বার
        double ratio = (double) p.getHealth() / Config.PLAYER_MAX_HEALTH;
        gc.setFill(Color.rgb(40, 10, 10));
        gc.fillRect(48, 14, 210, 22);
        gc.setFill(ratio > 0.5 ? Color.LIMEGREEN : ratio > 0.25 ? Color.ORANGE : Color.RED);
        gc.fillRect(48, 14, 210 * ratio, 22);
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(2);
        gc.strokeRect(48, 14, 210, 22);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.WHITE);
        gc.fillText(p.getHealth() + " / " + Config.PLAYER_MAX_HEALTH, 153, 25);

        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 13));
        gc.setFill(Color.rgb(170, 170, 170));
        gc.fillText(game.getDifficulty().getLabel() + (muted ? "   MUTED" : ""), 50, 50);

        // মাঝে: ওয়েভ, সময়, জীবিত জম্বি
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 22));
        gc.fillText("WAVE " + game.getWave(), Config.WIDTH / 2.0, 20);
        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 15));
        gc.fillText(formatTime(game.getTime()) + "   |   Zombies: " + game.getZombieCount(), Config.WIDTH / 2.0, 44);

        // ডানে: স্কোর, সেরা, মারা জম্বি
        gc.setTextAlign(TextAlignment.RIGHT);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 22));
        gc.fillText("SCORE  " + game.getScore(), Config.WIDTH - 18, 20);
        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 14));
        gc.setFill(Color.rgb(241, 196, 15));
        gc.fillText("BEST " + game.getBestScore() + "     KILLS " + game.getKills(), Config.WIDTH - 18, 44);
    }

    // ---------- নিচে-বামে: অস্ত্র ও ammo ----------
    private static void drawWeaponPanel(GraphicsContext gc, Game game) {
        Player p = game.getPlayer();
        WeaponState w = p.getWeapon();
        double px = 16;
        double py = Config.HEIGHT - 96;

        gc.setFill(PANEL);
        gc.fillRect(px, py, 290, 82);
        gc.setStroke(BORDER);
        gc.setLineWidth(2);
        gc.strokeRect(px, py, 290, 82);

        // অস্ত্রের স্লট: [1] PISTOL  [2] SHOTGUN
        gc.setTextAlign(TextAlignment.LEFT);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 14));
        double sx = px + 12;
        for (int i = 0; i < 2; i++) {
            WeaponState s = p.getWeaponSlot(i);
            String label = "[" + (i + 1) + "] " + s.getType().label.toUpperCase();
            if (!s.isOwned()) {
                gc.setFill(Color.rgb(90, 90, 90));
            } else if (i == p.getCurrentSlot()) {
                gc.setFill(Color.rgb(255, 215, 90));
            } else {
                gc.setFill(Color.rgb(190, 190, 190));
            }
            gc.fillText(label, sx, py + 18);
            sx = sx + 125;
        }

        // ম্যাগাজিন (বড়) / রিজার্ভ
        boolean empty = w.getMag() == 0;
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 36));
        gc.setFill(empty ? Color.rgb(230, 60, 60) : Color.WHITE);
        gc.fillText(String.format("%02d", w.getMag()), px + 14, py + 52);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 22));
        gc.setFill(w.getReserve() == 0 ? Color.rgb(230, 60, 60) : Color.rgb(200, 200, 200));
        gc.fillText("/ " + w.getReserve(), px + 70, py + 54);

        gc.setFont(Font.font("Arial", FontWeight.NORMAL, 12));
        gc.setFill(Color.rgb(150, 150, 150));
        gc.fillText(w.getType().ammoType.label, px + 14, py + 72);

        // ম্যাগাজিনের গুলির ঘর (প্রতিটি গুলি একটি দাগ)
        int cap = w.getType().magazine;
        for (int i = 0; i < cap; i++) {
            double bx = px + 150 + i * (cap > 8 ? 11 : 16);
            gc.setFill(i < w.getMag() ? Color.rgb(255, 205, 80) : Color.rgb(60, 55, 45));
            gc.fillRect(bx, py + 36, cap > 8 ? 8 : 12, 20);
        }

        // reload এর অগ্রগতি
        if (p.isReloading()) {
            gc.setFill(Color.rgb(0, 0, 0, 0.6));
            gc.fillRect(px + 150, py + 62, 124, 10);
            gc.setFill(Color.ORANGE);
            gc.fillRect(px + 150, py + 62, 124 * p.getReloadProgress(), 10);
            gc.setFill(Color.ORANGE);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 12));
            gc.fillText("RELOADING", px + 150, py + 76);
        }

        // ammo একদম শেষ: সতর্কতা
        if (p.totalAmmo() == 0 && ((int) (game.getTime() * 2)) % 2 == 0) {
            gc.setTextAlign(TextAlignment.LEFT);
            gc.setFill(Color.rgb(255, 80, 80));
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 16));
            gc.fillText("NO AMMO!  Melee: F / Right-click", px, py - 14);
        }
    }

    // ---------- মাঝের বার্তা: ওয়েভ ব্যানার, তোলার খবর, E চিহ্ন ----------
    private static void drawMessages(GraphicsContext gc, Game game) {
        gc.setTextAlign(TextAlignment.CENTER);

        double banner = game.getWaveBanner();
        if (banner > 0) {
            double alpha = Math.min(1, banner);
            gc.setFill(Color.rgb(255, 255, 255, alpha));
            gc.setFont(Font.font("Impact", FontWeight.NORMAL, 56));
            gc.fillText("WAVE " + game.getWave(), Config.WIDTH / 2.0, 140);
        }

        String toast = game.getToast();
        if (!toast.isEmpty()) {
            gc.setFill(Color.rgb(0, 0, 0, 0.55));
            gc.fillRoundRect(Config.WIDTH / 2.0 - 200, Config.HEIGHT - 150, 400, 30, 10, 10);
            gc.setFill(Color.rgb(255, 230, 120));
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 16));
            gc.fillText(toast, Config.WIDTH / 2.0, Config.HEIGHT - 135);
        }

        LootBox box = game.getPromptBox();
        if (box != null) {
            double bx = box.getCenterX() - game.getCameraX();
            double by = box.getY() - 26;
            gc.setFill(Color.rgb(0, 0, 0, 0.7));
            gc.fillRoundRect(bx - 38, by - 12, 76, 24, 8, 8);
            gc.setStroke(Color.rgb(255, 215, 90));
            gc.setLineWidth(1.5);
            gc.strokeRoundRect(bx - 38, by - 12, 76, 24, 8, 8);
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 14));
            gc.fillText("E  Open", bx, by);
        }
    }

    private static void drawCrosshair(GraphicsContext gc, Input input) {
        double mx = input.getMouseX();
        double my = input.getMouseY();
        gc.setStroke(Color.rgb(255, 255, 255, 0.9));
        gc.setLineWidth(2);
        gc.strokeOval(mx - 9, my - 9, 18, 18);
        gc.strokeLine(mx - 15, my, mx - 5, my);
        gc.strokeLine(mx + 5, my, mx + 15, my);
        gc.strokeLine(mx, my - 15, mx, my - 5);
        gc.strokeLine(mx, my + 5, mx, my + 15);
    }

    public static String formatTime(double seconds) {
        int total = (int) seconds;
        return String.format("%02d:%02d", total / 60, total % 60);
    }
}
