package com.deadzone;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Hud = পর্দার উপরের তথ্য আঁকা (শুধু আঁকে, গেমের নিয়মে হাত দেয় না)। গাঢ় পিক্সেল-অ্যাপোক্যালিপ্স থিম:
 * চৌকো কোণ, মোটা বর্ডার, মনোস্পেস অক্ষর।
 *
 *  উপরে-বামে : স্বাস্থ্য (ক্ষতির "ট্রেইল" সহ)       উপরে-মাঝে : ওয়েভ, পরের ওয়েভের অগ্রগতি, সময়, জম্বি
 *  উপরে-ডানে : স্কোর, সেরা, কিল             তার নিচে  : মিশন তালিকা (H দিয়ে লুকানো যায়)
 *  নিচে-বামে  : বর্তমান অস্ত্রের ammo ও reload   তার ডানে  : অস্ত্র ইনভেন্টরি (১-৪ স্লট)
 */
public final class Hud {

    private static final Color PANEL_FILL = Color.rgb(10, 8, 12, 0.80);
    private static final Color PANEL_EDGE = Color.rgb(112, 30, 30, 0.95);
    private static final Color PANEL_LIGHT = Color.rgb(190, 80, 70, 0.30);
    private static final Color GOLD = Color.rgb(241, 196, 15);
    private static final Color TEXT_DIM = Color.rgb(150, 150, 150);

    private static final String FONT = "Consolas";

    // ক্ষতির ট্রেইল ও অস্ত্র-বদলের অ্যানিমেশনের জন্য (আঁকা-ফ্রেমের মধ্যে মনে রাখতে হয়)
    private static double trailHealth = -1;
    private static long lastNano = 0;
    private static int lastSlot = -1;
    private static double switchFlash = 0;     // সেকেন্ড, অস্ত্রের নাম দেখানোর বাকি সময়

    private Hud() {
    }

    // Font বানানো ধীর ও প্রতিবার নতুন অবজেক্ট তৈরি করে (প্রতি ফ্রেমে ৪০+ বার) — তাই একবার বানিয়ে মনে রাখি
    private static final java.util.Map<String, Font> FONT_CACHE = new java.util.HashMap<>();

    private static Font cached(String family, FontWeight weight, double size) {
        return FONT_CACHE.computeIfAbsent(family + weight + size, k -> Font.font(family, weight, size));
    }

    private static Font bold(double size) {
        return cached(FONT, FontWeight.BOLD, size);
    }

    private static Font normal(double size) {
        return cached(FONT, FontWeight.NORMAL, size);
    }

    private static Font impact(double size) {
        return cached("Impact", FontWeight.NORMAL, size);
    }

    /** live = true মানে খেলা এখন চলছে (পজ/গেম ওভারে ক্রসহেয়ার ও ব্যানার দেখানো হয় না) */
    public static void draw(GraphicsContext gc, Game game, Input input, boolean muted, boolean live) {
        long now = System.nanoTime();
        double dt = lastNano == 0 ? 0 : Math.min(0.1, (now - lastNano) / 1e9);
        lastNano = now;

        gc.setTextBaseline(VPos.CENTER);
        updateAnimations(game, dt);

        drawHealth(gc, game, muted);
        drawWavePlate(gc, game);
        drawScorePlate(gc, game);
        drawBossBar(gc, game);
        drawMissionPanel(gc, game);
        drawAmmoPanel(gc, game);
        drawInventory(gc, game);
        if (live) {
            drawMessages(gc, game);
            drawNotice(gc, game);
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

    private static void updateAnimations(Game game, double dt) {
        double health = game.getPlayer().getHealth();
        if (trailHealth < 0 || health > trailHealth) {
            trailHealth = health;                          // হেলথ বাড়লে ট্রেইল সাথে সাথে
        } else {
            trailHealth = Math.max(health, trailHealth - 28 * dt);   // কমলে ধীরে ধীরে নামে
        }
        int slot = game.getPlayer().getCurrentSlot();
        if (lastSlot >= 0 && slot != lastSlot) {
            switchFlash = 1.3;
        }
        lastSlot = slot;
        switchFlash = Math.max(0, switchFlash - dt);
    }

    // ---------- সাধারণ আঁকার সাহায্যকারী ----------
    /** পিক্সেল-স্টাইল প্যানেল: গাঢ় ভরাট, মোটা লাল-খয়েরি বর্ডার, উপরে-বামে হালকা আলোর রেখা */
    private static void panel(GraphicsContext gc, double x, double y, double w, double h, Color edge) {
        gc.setFill(PANEL_FILL);
        gc.fillRect(x, y, w, h);
        gc.setStroke(edge);
        gc.setLineWidth(2);
        gc.strokeRect(x + 1, y + 1, w - 2, h - 2);
        gc.setStroke(PANEL_LIGHT);
        gc.setLineWidth(1);
        gc.strokeLine(x + 3, y + 3, x + w - 3, y + 3);
        gc.strokeLine(x + 3, y + 3, x + 3, y + h - 3);
        // চার কোণে ছোট চৌকো "রিভেট"
        gc.setFill(edge);
        double r = 3;
        gc.fillRect(x, y, r, r);
        gc.fillRect(x + w - r, y, r, r);
        gc.fillRect(x, y + h - r, r, r);
        gc.fillRect(x + w - r, y + h - r, r, r);
    }

    private static void panel(GraphicsContext gc, double x, double y, double w, double h) {
        panel(gc, x, y, w, h, PANEL_EDGE);
    }

    /** ছোট "অক্ষর-ছায়া" সহ লেখা (গাঢ় পটভূমিতে পরিষ্কার পড়া যায়) */
    private static void text(GraphicsContext gc, String s, double x, double y, Font font, Color color, TextAlignment align) {
        gc.setFont(font);
        gc.setTextAlign(align);
        gc.setFill(Color.rgb(0, 0, 0, 0.75));
        gc.fillText(s, x + 1.5, y + 1.5);
        gc.setFill(color);
        gc.fillText(s, x, y);
    }

    // ---------- উপরে-বামে: স্বাস্থ্য ----------
    private static void drawHealth(GraphicsContext gc, Game game, boolean muted) {
        Player p = game.getPlayer();
        double x = 10;
        double y = 8;
        double w = 300;
        double h = 56;
        panel(gc, x, y, w, h);

        // পিক্সেল হার্ট
        double pulse = p.getHealth() <= 30 ? 1 + 0.12 * Math.sin(game.getTime() * 12) : 1;
        gc.save();
        gc.translate(x + 26, y + 22);
        gc.scale(pulse, pulse);
        gc.setFill(Color.rgb(215, 40, 50));
        gc.fillRect(-10, -9, 7, 7);
        gc.fillRect(3, -9, 7, 7);
        gc.fillRect(-12, -5, 24, 7);
        gc.fillRect(-10, 2, 20, 4);
        gc.fillRect(-6, 6, 12, 3);
        gc.fillRect(-2, 9, 4, 2);
        gc.setFill(Color.rgb(255, 140, 140));
        gc.fillRect(-9, -8, 3, 3);
        gc.restore();

        double max = Config.PLAYER_MAX_HEALTH;
        double bx = x + 50;
        double by = y + 12;
        double bw = w - 62;
        double bh = 20;
        double ratio = p.getHealth() / max;

        gc.setFill(Color.rgb(34, 8, 10));
        gc.fillRect(bx, by, bw, bh);
        // ক্ষতির ট্রেইল (সাদাটে অংশ যা ধীরে সরে যায়)
        gc.setFill(Color.rgb(235, 225, 200, 0.85));
        gc.fillRect(bx, by, bw * Math.max(ratio, trailHealth / max), bh);
        // আসল স্বাস্থ্য
        Color fill = ratio > 0.5 ? Color.rgb(70, 190, 80) : ratio > 0.25 ? Color.rgb(230, 150, 30) : Color.rgb(220, 45, 45);
        gc.setFill(fill);
        gc.fillRect(bx, by, bw * ratio, bh);
        gc.setFill(Color.rgb(255, 255, 255, 0.22));          // উপরে হালকা চকচকে রেখা
        gc.fillRect(bx, by, bw * ratio, 4);
        // ১০% পর পর দাগ (পিক্সেল বার-এর মতো)
        gc.setFill(Color.rgb(0, 0, 0, 0.55));
        for (int i = 1; i < 10; i++) {
            gc.fillRect(bx + bw * i / 10.0 - 1, by, 2, bh);
        }
        gc.setStroke(Color.rgb(230, 230, 230));
        gc.setLineWidth(2);
        gc.strokeRect(bx, by, bw, bh);
        text(gc, p.getHealth() + " / " + Config.PLAYER_MAX_HEALTH, bx + bw / 2, by + bh / 2 + 1, bold(14), Color.WHITE, TextAlignment.CENTER);

        text(gc, game.getDifficulty().getLabel().toUpperCase() + (muted ? "   [MUTED]" : ""), bx, y + 44,
                normal(12), TEXT_DIM, TextAlignment.LEFT);
    }

    // ---------- উপরে-মাঝে: ওয়েভ ----------
    private static void drawWavePlate(GraphicsContext gc, Game game) {
        double w = 250;
        double h = 56;
        double x = Config.WIDTH / 2.0 - w / 2;
        double y = 8;
        boolean boss = game.isBossWave();
        panel(gc, x, y, w, h, boss ? Color.rgb(210, 60, 50) : PANEL_EDGE);

        text(gc, "WAVE " + game.getWave() + (boss ? "  BOSS" : ""), x + w / 2, y + 17,
                impact(22), boss ? Color.rgb(255, 100, 85) : Color.WHITE, TextAlignment.CENTER);

        // পরের ওয়েভ পর্যন্ত অগ্রগতি
        double progress = (game.getTime() % Config.WAVE_SECONDS) / Config.WAVE_SECONDS;
        double bx = x + 14;
        double bw = w - 28;
        gc.setFill(Color.rgb(40, 40, 46));
        gc.fillRect(bx, y + 31, bw, 5);
        gc.setFill(boss ? Color.rgb(220, 70, 60) : Color.rgb(200, 140, 40));
        gc.fillRect(bx, y + 31, bw * progress, 5);

        text(gc, formatTime(game.getTime()) + "   ZOMBIES " + game.getZombieCount(), x + w / 2, y + 46,
                normal(13), Color.rgb(205, 205, 205), TextAlignment.CENTER);
    }

    // ---------- উপরে-ডানে: স্কোর ----------
    private static void drawScorePlate(GraphicsContext gc, Game game) {
        double w = 230;
        double h = 56;
        double x = Config.WIDTH - w - 10;
        double y = 8;
        panel(gc, x, y, w, h);
        text(gc, "SCORE " + game.getScore(), x + w - 14, y + 20, bold(22), Color.WHITE, TextAlignment.RIGHT);
        text(gc, "BEST " + game.getBestScore() + "   KILLS " + game.getKills(), x + w - 14, y + 42,
                normal(13), GOLD, TextAlignment.RIGHT);
    }

    // ---------- বস থাকলে বড় স্বাস্থ্য-বার (রেগে গেলে লাল) ----------
    private static void drawBossBar(GraphicsContext gc, Game game) {
        Zombie boss = game.getBoss();
        if (boss == null) {
            return;
        }
        double w = 360;
        double x = Config.WIDTH / 2.0 - w / 2;
        double y = 72;
        double ratio = Math.max(0, (double) boss.getHealth() / boss.getMaxHealth());

        panel(gc, x - 8, y - 4, w + 16, 40, Color.rgb(210, 160, 30));
        gc.setFill(Color.rgb(40, 10, 10));
        gc.fillRect(x, y + 14, w, 12);
        gc.setFill(boss.isEnraged() ? Color.rgb(230, 30, 30) : Color.rgb(150, 50, 190));
        gc.fillRect(x, y + 14, w * ratio, 12);
        gc.setFill(Color.rgb(255, 255, 255, 0.2));
        gc.fillRect(x, y + 14, w * ratio, 3);
        gc.setStroke(GOLD);
        gc.setLineWidth(2);
        gc.strokeRect(x, y + 14, w, 12);
        text(gc, boss.isEnraged() ? "BOSS ZOMBIE  -  ENRAGED" : "BOSS ZOMBIE", Config.WIDTH / 2.0, y + 5, bold(13), GOLD, TextAlignment.CENTER);
    }

    // ---------- মিশন তালিকা (উপরে-ডানে): প্রতিটি ধারার এখনকার মিশন, লক্ষ্য, অগ্রগতি-বার ও বোনাস ----------
    private static void drawMissionPanel(GraphicsContext gc, Game game) {
        if (!game.isMissionPanelVisible()) {
            return;
        }
        java.util.List<MissionTracker.Active> list = game.getMissions().activeMissions();
        double w = 250;
        double rowH = 31;
        double x = Config.WIDTH - w - 10;
        double y = 72;
        double h = 26 + rowH * list.size();

        panel(gc, x, y, w, h);
        text(gc, "MISSIONS", x + 12, y + 15, bold(12), GOLD, TextAlignment.LEFT);
        text(gc, "H = hide", x + w - 12, y + 15, normal(11), TEXT_DIM, TextAlignment.RIGHT);

        for (int i = 0; i < list.size(); i++) {
            MissionTracker.Active m = list.get(i);
            double ry = y + 28 + i * rowH;

            text(gc, (m.finished() ? "[done] " : "") + m.label(), x + 12, ry + 4, bold(12),
                    m.finished() ? Color.rgb(120, 200, 120) : Color.WHITE, TextAlignment.LEFT);
            if (!m.finished()) {
                text(gc, "+" + m.reward(), x + w - 12, ry + 4, bold(12), GOLD, TextAlignment.RIGHT);
            }

            double bx = x + 12;
            double by = ry + 12;
            double bw = w - 24;
            gc.setFill(Color.rgb(40, 40, 46));
            gc.fillRect(bx, by, bw, 10);
            gc.setFill(m.finished() ? Color.rgb(80, 170, 90) : Color.rgb(220, 150, 40));
            gc.fillRect(bx, by, bw * m.ratio(), 10);
            gc.setFill(Color.rgb(0, 0, 0, 0.45));              // ১০টি ঘর (পিক্সেল বার)
            for (int c = 1; c < 10; c++) {
                gc.fillRect(bx + bw * c / 10.0 - 0.5, by, 1, 10);
            }
            text(gc, m.progressText(), bx + bw / 2, by + 5.5, bold(9), Color.WHITE, TextAlignment.CENTER);
        }
    }

    // ---------- মিশন সম্পন্ন / ব্যাজ পাওয়ার বার্তা (নিচের দিকে, ধীরে ফুটে ওঠে) ----------
    private static void drawNotice(GraphicsContext gc, Game game) {
        MissionTracker.Notice n = game.getNotice();
        if (n == null) {
            return;
        }
        double a = game.getNoticeAlpha();
        double w = 480;
        double h = 56;
        double x = Config.WIDTH / 2.0 - w / 2;
        double y = Config.HEIGHT - 232 + (1 - a) * 14;          // নিচ থেকে ভেসে ওঠে
        Color accent = n.achievement() ? Color.rgb(250, 200, 40) : Color.rgb(110, 210, 120);

        gc.setGlobalAlpha(a);
        panel(gc, x, y, w, h, accent);

        // আইকন: ব্যাজ = সোনালি পদক (ফিতাসহ), মিশন = সবুজ টিক
        double cx = x + 34;
        double cy = y + h / 2;
        if (n.achievement()) {
            gc.setFill(Color.rgb(200, 50, 50));
            gc.fillPolygon(new double[]{cx - 10, cx - 3, cx - 12}, new double[]{cy + 6, cy + 6, cy + 22}, 3);
            gc.fillPolygon(new double[]{cx + 10, cx + 3, cx + 12}, new double[]{cy + 6, cy + 6, cy + 22}, 3);
            gc.setFill(Color.rgb(250, 200, 40));
            gc.fillOval(cx - 15, cy - 20, 30, 30);
            gc.setFill(Color.rgb(200, 150, 20));
            gc.fillOval(cx - 9, cy - 14, 18, 18);
            gc.setFill(Color.rgb(255, 235, 140));
            gc.fillOval(cx - 5, cy - 10, 8, 8);
        } else {
            gc.setFill(Color.rgb(40, 120, 55));
            gc.fillOval(cx - 17, cy - 17, 34, 34);
            gc.setStroke(Color.WHITE);
            gc.setLineWidth(4);
            gc.strokePolyline(new double[]{cx - 9, cx - 2, cx + 10}, new double[]{cy + 1, cy + 8, cy - 7}, 3);
        }

        text(gc, n.title(), x + 66, y + 18, bold(13), accent, TextAlignment.LEFT);
        text(gc, n.detail(), x + 66, y + 39, bold(15), Color.WHITE, TextAlignment.LEFT);
        text(gc, "+" + n.reward(), x + w - 14, y + h / 2, bold(20), GOLD, TextAlignment.RIGHT);
        gc.setGlobalAlpha(1.0);
    }

    // ---------- নিচে-বামে: বর্তমান অস্ত্রের ammo ----------
    private static void drawAmmoPanel(GraphicsContext gc, Game game) {
        Player p = game.getPlayer();
        WeaponState w = p.getWeapon();
        double x = 10;
        double h = 82;
        double y = Config.HEIGHT - h - 10;
        double pw = 214;

        panel(gc, x, y, pw, h);

        text(gc, w.getType().label.toUpperCase(), x + 14, y + 16, bold(14), GOLD, TextAlignment.LEFT);
        text(gc, w.getType().ammoType.label, x + pw - 12, y + 16, normal(12), TEXT_DIM, TextAlignment.RIGHT);

        // ম্যাগাজিন (বড়) / রিজার্ভ
        boolean empty = w.getMag() == 0;
        text(gc, String.format("%02d", w.getMag()), x + 14, y + 47, bold(34), empty ? Color.rgb(230, 60, 60) : Color.WHITE, TextAlignment.LEFT);
        text(gc, "/ " + w.getReserve(), x + 76, y + 50, bold(20),
                w.getReserve() == 0 ? Color.rgb(230, 60, 60) : Color.rgb(200, 200, 200), TextAlignment.LEFT);

        // গুলির ঘর: প্রতিটি গুলি একটি দাগ (বড় ম্যাগাজিনে সরু)
        int cap = w.getType().magazine;
        double cells = 76;
        double step = Math.min(14, cells / cap);
        for (int i = 0; i < cap; i++) {
            double bx = x + 130 + i * step;
            gc.setFill(i < w.getMag() ? Color.rgb(255, 205, 80) : Color.rgb(60, 55, 45));
            gc.fillRect(bx, y + 30, Math.max(2, step - 2), 22);
        }

        // reload এর অগ্রগতি
        if (p.isReloading()) {
            gc.setFill(Color.rgb(0, 0, 0, 0.6));
            gc.fillRect(x + 12, y + h - 18, pw - 24, 9);
            gc.setFill(Color.ORANGE);
            gc.fillRect(x + 12, y + h - 18, (pw - 24) * p.getReloadProgress(), 9);
            text(gc, "RELOADING", x + pw / 2, y + h - 13.5, bold(9), Color.BLACK, TextAlignment.CENTER);
        } else {
            text(gc, "R reload", x + 14, y + h - 11, normal(11), TEXT_DIM, TextAlignment.LEFT);
        }

        // ammo একদম শেষ: সতর্কতা
        if (p.totalAmmo() == 0 && ((int) (game.getTime() * 2)) % 2 == 0) {
            text(gc, "NO AMMO!  Melee: F / Right-click", x, y - 14, bold(15), Color.rgb(255, 80, 80), TextAlignment.LEFT);
        }
    }

    // ---------- অস্ত্র ইনভেন্টরি: ১–৪ স্লট (WeaponType যত, তত) ----------
    private static void drawInventory(GraphicsContext gc, Game game) {
        Player p = game.getPlayer();
        int count = p.getWeaponCount();
        double cardW = 76;
        double cardH = 70;
        double gap = 6;
        double x0 = 232;
        double baseY = Config.HEIGHT - cardH - 10;

        for (int i = 0; i < count; i++) {
            WeaponState s = p.getWeaponSlot(i);
            boolean selected = i == p.getCurrentSlot();
            boolean owned = s.isOwned();
            double x = x0 + i * (cardW + gap);
            double y = baseY - (selected ? 8 : 0);        // বাছাইকৃতটি একটু উঁচুতে

            // কার্ড
            gc.setFill(selected ? Color.rgb(46, 34, 10, 0.88) : Color.rgb(10, 8, 12, 0.78));
            gc.fillRect(x, y, cardW, cardH);
            Color edge = selected ? GOLD : owned ? Color.rgb(112, 60, 55) : Color.rgb(55, 50, 52);
            gc.setStroke(edge);
            gc.setLineWidth(selected ? 3 : 2);
            gc.strokeRect(x + 1, y + 1, cardW - 2, cardH - 2);
            if (selected) {                               // হালকা সোনালি আভা
                gc.setStroke(Color.rgb(250, 200, 40, 0.28));
                gc.setLineWidth(2);
                gc.strokeRect(x - 2, y - 2, cardW + 4, cardH + 4);
            }

            // স্লট নম্বর
            text(gc, String.valueOf(i + 1), x + 8, y + 11, bold(12), selected ? GOLD : TEXT_DIM, TextAlignment.LEFT);

            // অস্ত্রের ছবি (হাতের ছবি ২ গুণ বড় করে; না থাকলে ম্লান)
            Image icon = Assets.image(s.getType().armSprite);
            double scale = 2;
            double iw = icon.getWidth() * scale;
            double ih = icon.getHeight() * scale;
            gc.setGlobalAlpha(owned ? 1.0 : 0.22);
            gc.drawImage(icon, x + (cardW - iw) / 2 + 4, y + 26 - ih / 2 + 4, iw, ih);
            gc.setGlobalAlpha(1.0);

            if (owned) {
                // ম্যাগাজিনের ভরা অংশ (ছোট বার) ও রিজার্ভ সংখ্যা
                double frac = (double) s.getMag() / s.getType().magazine;
                gc.setFill(Color.rgb(40, 36, 30));
                gc.fillRect(x + 8, y + cardH - 24, cardW - 16, 5);
                gc.setFill(frac > 0.25 ? Color.rgb(255, 205, 80) : Color.rgb(230, 70, 60));
                gc.fillRect(x + 8, y + cardH - 24, (cardW - 16) * frac, 5);
                text(gc, s.getMag() + " / " + s.getReserve(), x + cardW / 2, y + cardH - 11, bold(12),
                        s.total() == 0 ? Color.rgb(230, 70, 60) : Color.rgb(215, 215, 215), TextAlignment.CENTER);
            } else {
                text(gc, "EMPTY SLOT", x + cardW / 2, y + cardH - 12, normal(9), Color.rgb(100, 100, 100), TextAlignment.CENTER);
            }
        }

        // অস্ত্র বদলালে নামটি ইনভেন্টরির উপরে ভেসে ওঠে ও মিলিয়ে যায়
        if (switchFlash > 0) {
            double a = Math.min(1, switchFlash * 2);
            gc.setGlobalAlpha(a);
            text(gc, p.getWeapon().getType().label.toUpperCase(), x0 + (cardW + gap) * p.getCurrentSlot() + cardW / 2,
                    baseY - 24 - (1 - a) * 8, bold(15), GOLD, TextAlignment.CENTER);
            gc.setGlobalAlpha(1.0);
        }
    }

    // ---------- মাঝের বার্তা: ওয়েভ ব্যানার, তোলার খবর, E চিহ্ন ----------
    private static void drawMessages(GraphicsContext gc, Game game) {
        gc.setTextAlign(TextAlignment.CENTER);

        double banner = game.getWaveBanner();
        if (banner > 0) {
            double alpha = Math.min(1, banner);
            boolean bossWave = game.isBossWave();
            gc.setFill(bossWave ? Color.rgb(255, 70, 60, alpha) : Color.rgb(255, 255, 255, alpha));
            gc.setFont(impact(56));
            gc.fillText("WAVE " + game.getWave() + (bossWave ? "  -  BOSS!" : ""), Config.WIDTH / 2.0, 150);
        }

        String toast = game.getToast();
        if (!toast.isEmpty()) {
            double w = Math.max(300, toast.length() * 9.5 + 40);
            panel(gc, Config.WIDTH / 2.0 - w / 2, Config.HEIGHT - 150, w, 30);
            text(gc, toast, Config.WIDTH / 2.0, Config.HEIGHT - 134, bold(15), Color.rgb(255, 230, 120), TextAlignment.CENTER);
        }

        LootBox box = game.getPromptBox();
        if (box != null) {
            double bx = box.getCenterX() - game.getCameraX();
            double by = box.getY() - 26;
            panel(gc, bx - 40, by - 13, 80, 26, GOLD);
            text(gc, "E  Open", bx, by, bold(13), Color.WHITE, TextAlignment.CENTER);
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
