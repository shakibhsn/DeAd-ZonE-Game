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

        // পর্দার মাপ canvas থেকে (হার্ডকোড নয়), তাই মাপ বদলালেও সব জায়গা মতো বসে
        if (gc.getCanvas() != null && gc.getCanvas().getWidth() > 0) {
            W = gc.getCanvas().getWidth();
            H = gc.getCanvas().getHeight();
        }
        gc.setTextBaseline(VPos.CENTER);
        updateAnimations(game, dt);
        zones.clear();

        drawTopBar(gc, game, muted);
        drawExitHint(gc, game);
        drawObjectives(gc, game);
        drawBossBar(gc, game);
        drawMissionPanel(gc, game);
        drawWeaponHud(gc, game);
        if (live) {
            drawMessages(gc, game);
            drawNotice(gc, game);
            drawCrosshair(gc, input);              // সবার শেষে, কিন্তু HUD এর উপরে এলে ছোট বিন্দু হয়ে যায়
        }

        // স্বাস্থ্য কম হলে স্ক্রিনের কিনারা লাল স্পন্দন (লাল শুধু সংকটে)
        if (game.getPlayer().getHealth() <= 30) {
            double pulse = 0.25 + 0.15 * Math.sin(game.getTime() * 7);
            gc.setStroke(Color.rgb(200, 0, 0, pulse));
            gc.setLineWidth(14);
            gc.strokeRect(0, 0, W, H);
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

    // =========================== পরিষ্কার HUD: সাধারণ উপাদান ===========================
    // সব মাপ canvas এর মাপ (W, H) থেকে; margin ও উপরের বারের উচ্চতা স্থির। প্যানেল একে অপরের উপর পড়ে না:
    //   উপরে: একটি পাতলা বার (বামে স্বাস্থ্য · মাঝে ওয়েভ/স্টেজ · ডানে স্কোর)
    //   বামে নিচে উপরের বারের: কাম্পেইন উদ্দেশ্য · ডানে: মিশন তালিকা · মাঝে: বস-বার
    //   নিচে-বামে: অস্ত্র ও ammo (একবারই) + স্লট
    private static double W = Config.WIDTH;
    private static double H = Config.HEIGHT;
    private static final double M = 8;            // কিনারার ফাঁক
    private static final double TOP_H = 40;       // উপরের বারের উচ্চতা

    private static final Color SOFT_FILL = Color.rgb(8, 8, 12, 0.62);
    private static final Color SOFT_EDGE = Color.rgb(255, 255, 255, 0.10);
    private static final Color HEALTH_OK = Color.rgb(80, 200, 90);
    private static final Color WARN = Color.rgb(235, 165, 40);
    private static final Color CRIT = Color.rgb(225, 55, 50);
    private static final Color INFO = Color.rgb(205, 205, 205);

    // HUD এর দখল-করা আয়তক্ষেত্র: crosshair এখানে আঁকা হয় না (প্যানেলের উপর না চড়তে)
    private static final java.util.List<double[]> zones = new java.util.ArrayList<>();

    private static void zone(double x, double y, double w, double h) {
        zones.add(new double[]{x, y, w, h});
    }

    private static boolean inZone(double px, double py) {
        for (double[] z : zones) {
            if (px >= z[0] - 6 && px <= z[0] + z[2] + 6 && py >= z[1] - 6 && py <= z[1] + z[3] + 6) {
                return true;
            }
        }
        return false;
    }

    /** পাতলা, আধা-স্বচ্ছ প্যানেল: একটি সূক্ষ্ম বর্ডার, কোণে কোনো সাজ নেই */
    private static void soft(GraphicsContext gc, double x, double y, double w, double h) {
        gc.setFill(SOFT_FILL);
        gc.fillRect(x, y, w, h);
        gc.setStroke(SOFT_EDGE);
        gc.setLineWidth(1);
        gc.strokeRect(x + 0.5, y + 0.5, w - 1, h - 1);
        zone(x, y, w, h);
    }

    private static void thinBar(GraphicsContext gc, double x, double y, double w, double h, double ratio, Color fill) {
        gc.setFill(Color.rgb(255, 255, 255, 0.10));
        gc.fillRect(x, y, w, h);
        gc.setFill(fill);
        gc.fillRect(x, y, w * Math.max(0, Math.min(1, ratio)), h);
    }

    // ---------- উপরের বার: বামে স্বাস্থ্য · মাঝে ওয়েভ/স্টেজ · ডানে স্কোর ----------
    private static void drawTopBar(GraphicsContext gc, Game game, boolean muted) {
        Player p = game.getPlayer();
        gc.setFill(Color.rgb(8, 8, 12, 0.66));
        gc.fillRect(0, 0, W, TOP_H);
        gc.setFill(Color.rgb(150, 50, 45, 0.75));                // নিচে একটি পাতলা রেখা
        gc.fillRect(0, TOP_H - 1, W, 1);
        zone(0, 0, W, TOP_H);

        // ---- বাম: স্বাস্থ্য ----
        double pulse = p.getHealth() <= 30 ? 1 + 0.12 * Math.sin(game.getTime() * 12) : 1;
        gc.save();
        gc.translate(M + 9, 15);
        gc.scale(0.62 * pulse, 0.62 * pulse);
        gc.setFill(CRIT);
        gc.fillRect(-10, -9, 7, 7);
        gc.fillRect(3, -9, 7, 7);
        gc.fillRect(-12, -5, 24, 7);
        gc.fillRect(-10, 2, 20, 4);
        gc.fillRect(-6, 6, 12, 3);
        gc.fillRect(-2, 9, 4, 2);
        gc.restore();

        double max = Config.PLAYER_MAX_HEALTH;
        double ratio = p.getHealth() / max;
        double bx = M + 24;
        double bw = 150;
        gc.setFill(Color.rgb(255, 255, 255, 0.10));
        gc.fillRect(bx, 9, bw, 12);
        gc.setFill(Color.rgb(235, 225, 200, 0.55));              // ক্ষতির ট্রেইল
        gc.fillRect(bx, 9, bw * Math.max(ratio, trailHealth / max), 12);
        gc.setFill(ratio > 0.5 ? HEALTH_OK : ratio > 0.25 ? WARN : CRIT);   // সবুজ → কমলা → লাল (শুধু সংকটে)
        gc.fillRect(bx, 9, bw * ratio, 12);
        text(gc, String.valueOf(p.getHealth()), bx + bw / 2, 15.5, bold(10), Color.WHITE, TextAlignment.CENTER);

        // কঠিনতা (ছোট, ধূসর) + বর্ম/গতি (থাকলেই)
        StringBuilder sub = new StringBuilder(game.getDifficulty().getLabel().toUpperCase());
        if (muted) {
            sub.append("  MUTED");
        }
        text(gc, sub.toString(), bx, 31, normal(9), TEXT_DIM, TextAlignment.LEFT);
        double bx2 = bx + 78;
        if (p.getArmor() > 0) {
            thinBar(gc, bx2, 29, 40, 3, (double) p.getArmor() / Player.MAX_ARMOR, Color.rgb(100, 160, 255));
            text(gc, "ARM " + p.getArmor(), bx2 + 46, 31, normal(9), Color.rgb(140, 185, 255), TextAlignment.LEFT);
            bx2 += 90;
        }
        if (p.getAdrenaline() > 0) {
            text(gc, "SPD " + (int) Math.ceil(p.getAdrenaline()) + "s", bx2, 31, normal(9), Color.rgb(255, 140, 175), TextAlignment.LEFT);
        }

        // ---- মাঝ: ওয়েভ বা স্টেজ ----
        double cx = W / 2;
        Campaign.Stage s = game.getStage();
        String line1;
        String line2;
        double progress;
        Color barColor = WARN;
        boolean boss = game.isBossWave();
        if (s != null && game.getGoals() != null) {
            line1 = "STAGE " + s.number() + "  " + s.name().toUpperCase();
            String goal;
            if (game.isExitOpen()) {
                goal = "EXIT OPEN";
                barColor = HEALTH_OK;
            } else if (game.getGoals().goals().get(0).type() == StageGoals.Type.BOSS && !game.isStageBossSpawned()) {
                goal = "boss in " + formatTime(game.getStageBossCountdown());
            } else {
                goal = "objectives " + game.getGoals().doneCount() + "/" + game.getGoals().goals().size();
            }
            line2 = "W" + game.getWave() + "  " + formatTime(game.getTime()) + "  Z " + game.getZombieCount() + "  " + goal;
            progress = game.getStageProgress();
        } else {
            line1 = "WAVE " + game.getWave() + (boss ? "  BOSS" : "");
            line2 = formatTime(game.getTime()) + "   ZOMBIES " + game.getZombieCount();
            progress = Math.min(1, (game.getTime() % (Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS))
                    / Config.WAVE_SECONDS);
            barColor = boss ? CRIT : WARN;
        }
        double waveCountdown = game.getWaveCountdown();
        if (waveCountdown > 0) {
            line2 += "   NEXT WAVE IN " + (int) Math.ceil(waveCountdown);
        }
        text(gc, line1, cx, 12, bold(s != null ? 12 : 15), s != null ? GOLD : (boss ? CRIT : Color.WHITE), TextAlignment.CENTER);
        text(gc, line2, cx, 26, normal(10), INFO, TextAlignment.CENTER);
        thinBar(gc, cx - 100, 34, 200, 3, progress, barColor);

        // ---- ডান: স্কোর ----
        text(gc, "SCORE " + game.getScore(), W - M, 13, bold(15), Color.WHITE, TextAlignment.RIGHT);
        text(gc, "BEST " + game.getBestScore() + "   KILLS " + game.getKills(), W - M, 29, normal(10), GOLD, TextAlignment.RIGHT);
    }

    // ---------- কাম্পেইন: দরজা পর্দার বাইরে থাকলে কিনারায় ছোট সংকেত ----------
    private static void drawExitHint(GraphicsContext gc, Game game) {
        if (game.getStage() == null || game.getGoals() == null) {
            return;
        }
        double exitScreenX = game.getExitX() - game.getCameraX();
        if (exitScreenX > W) {
            Color c = game.isExitOpen() ? HEALTH_OK : WARN;
            text(gc, game.isExitOpen() ? "EXIT >>" : "EXIT (locked)", W - M, H / 2.0 - 40, bold(12), c, TextAlignment.RIGHT);
            text(gc, (int) ((game.getExitX() - game.getPlayer().getCenterX()) / 48) + " m", W - M, H / 2.0 - 25,
                    normal(10), TEXT_DIM, TextAlignment.RIGHT);
        }
    }

    // ---------- কাম্পেইন উদ্দেশ্য: ছোট checklist (বামে, উপরের বারের নিচে) ----------
    private static void drawObjectives(GraphicsContext gc, Game game) {
        StageGoals goals = game.getGoals();
        if (goals == null) {
            return;
        }
        int n = goals.goals().size();
        double w = 250;
        double rowH = 19;
        double x = M;
        double y = TOP_H + 6;
        boolean kit = game.getUpgradeKits() > 0;
        soft(gc, x, y, w, 8 + n * rowH + (kit ? 13 : 0));
        for (int i = 0; i < n; i++) {
            StageGoals.Goal g = goals.goals().get(i);
            boolean done = goals.isDone(i);
            double ry = y + 8 + i * rowH;
            String count = g.type() == StageGoals.Type.SURVIVE ? formatTime(goals.progress(i)) + "/" + formatTime(g.target())
                    : goals.progress(i) + "/" + g.target();
            text(gc, (done ? "✓ " : "• ") + g.label(), x + 8, ry + 3, normal(10),
                    done ? HEALTH_OK : Color.WHITE, TextAlignment.LEFT);
            text(gc, count, x + w - 8, ry + 3, normal(9), TEXT_DIM, TextAlignment.RIGHT);
            thinBar(gc, x + 8, ry + 10, w - 16, 3, (double) goals.progress(i) / g.target(), done ? HEALTH_OK : WARN);
        }
        if (kit) {
            text(gc, "U  upgrade weapon  (kits " + game.getUpgradeKits() + ")", x + 8, y + 8 + n * rowH + 5, normal(9), GOLD, TextAlignment.LEFT);
        }
    }

    // ---------- বস থাকলে বড় স্বাস্থ্য-বার (রেগে গেলে লাল) ----------
    private static void drawBossBar(GraphicsContext gc, Game game) {
        Zombie boss = game.getBoss();
        if (boss == null) {
            return;
        }
        double w = Math.max(160, Math.min(340, W - 2 * (M + 260) - 16));   // পাশের প্যানেলের মাঝের ফাঁকা জায়গায় আঁটে
        double x = W / 2.0 - w / 2;
        double y = TOP_H + 8;                                   // উপরের বারের ঠিক নিচে, মাঝখানে
        double ratio = Math.max(0, (double) boss.getHealth() / boss.getMaxHealth());

        panel(gc, x - 8, y - 4, w + 16, 40, Color.rgb(210, 160, 30));
        zone(x - 8, y - 4, w + 16, 40);
        gc.setFill(Color.rgb(40, 10, 10));
        gc.fillRect(x, y + 14, w, 12);
        gc.setFill(boss.isEnraged() ? Color.rgb(230, 30, 30) : Color.rgb(150, 50, 190));
        gc.fillRect(x, y + 14, w * ratio, 12);
        gc.setFill(Color.rgb(255, 255, 255, 0.2));
        gc.fillRect(x, y + 14, w * ratio, 3);
        gc.setStroke(GOLD);
        gc.setLineWidth(2);
        gc.strokeRect(x, y + 14, w, 12);
        String title = boss.isAdvanced() ? "THE WARDEN  -  PHASE " + boss.getPhase() + " / 3"
                : boss.isEnraged() ? "BOSS ZOMBIE  -  ENRAGED" : "BOSS ZOMBIE";
        text(gc, title, W / 2.0, y + 5, bold(13), GOLD, TextAlignment.CENTER);
    }

    // ---------- মিশন তালিকা (Endless): ছোট ও পাতলা, ডানে উপরের বারের নিচে। H চাপলে বন্ধ/খোলা। ----------
    private static void drawMissionPanel(GraphicsContext gc, Game game) {
        if (game.getStage() != null) {
            return;                                   // কাম্পেইনে নিজস্ব উদ্দেশ্য-তালিকা আছে
        }
        double w = 190;
        double x = W - w - M;
        double y = TOP_H + 6;
        if (!game.isMissionPanelVisible()) {          // বন্ধ: শুধু ছোট সংকেত, বাকি জায়গা খালি
            soft(gc, x + w - 70, y, 70, 16);
            text(gc, "MISSIONS  H", x + w - 35, y + 8.5, normal(9), TEXT_DIM, TextAlignment.CENTER);
            return;
        }
        java.util.List<MissionTracker.Active> list = game.getMissions().activeMissions();
        double rowH = 19;
        soft(gc, x, y, w, 16 + list.size() * rowH);
        text(gc, "MISSIONS", x + 8, y + 9, bold(9), GOLD, TextAlignment.LEFT);
        text(gc, "H hide", x + w - 8, y + 9, normal(9), TEXT_DIM, TextAlignment.RIGHT);
        for (int i = 0; i < list.size(); i++) {
            MissionTracker.Active m = list.get(i);
            double ry = y + 20 + i * rowH;
            text(gc, (m.finished() ? "✓ " : "") + m.label(), x + 8, ry + 1, normal(10),
                    m.finished() ? HEALTH_OK : Color.WHITE, TextAlignment.LEFT);
            // অগ্রগতি (ডানে, প্রথম লাইনে) আর পুরস্কার (দ্বিতীয় লাইনে বারের ডানে): দুটোই সূক্ষ্ম, লেখার উপর চড়ে না
            text(gc, m.finished() ? "done" : m.progressText().replace(" ", ""), x + w - 8, ry + 1, normal(8), TEXT_DIM, TextAlignment.RIGHT);
            thinBar(gc, x + 8, ry + 8, w - 52, 3, m.ratio(), m.finished() ? HEALTH_OK : WARN);
            if (!m.finished()) {
                text(gc, "+" + m.reward(), x + w - 8, ry + 9.5, normal(8), Color.rgb(200, 170, 60, 0.75), TextAlignment.RIGHT);
            }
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
        double x = W / 2.0 - w / 2;
        double y = H - 232 + (1 - a) * 14;          // নিচ থেকে ভেসে ওঠে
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

    // ---------- নিচে-বামে: অস্ত্র ও ammo (একবারই) + পাশে স্লট ----------
    private static void drawWeaponHud(GraphicsContext gc, Game game) {
        Player p = game.getPlayer();
        WeaponState w = p.getWeapon();
        double bh = 50;
        double by = H - M - bh;
        double bw = 190;

        soft(gc, M, by, bw, bh);
        text(gc, w.getType().label.toUpperCase(), M + 8, by + 10, bold(11), GOLD, TextAlignment.LEFT);
        text(gc, w.getType().ammoType.label, M + bw - 8, by + 10, normal(9), TEXT_DIM, TextAlignment.RIGHT);

        boolean empty = w.getMag() == 0;
        text(gc, String.format("%02d", w.getMag()), M + 8, by + 30, bold(22), empty ? CRIT : Color.WHITE, TextAlignment.LEFT);
        text(gc, "/ " + w.getReserve(), M + 54, by + 32, bold(13), w.getReserve() == 0 ? CRIT : INFO, TextAlignment.LEFT);
        // ম্যাগাজিনের ভরা অংশ: একটি পাতলা বার (প্রতিটি গুলির আলাদা দাগ নয়)
        thinBar(gc, M + 108, by + 25, bw - 116, 4, (double) w.getMag() / w.magazine(), empty ? CRIT : Color.rgb(255, 205, 80));

        // নিচের লাইন: reload অগ্রগতি / সংকেত
        double ly = by + bh - 8;
        if (p.isReloading()) {
            thinBar(gc, M + 8, ly - 2, bw - 16, 4, p.getReloadProgress(), WARN);
            text(gc, "RELOADING", M + bw - 8, by + 10, bold(9), WARN, TextAlignment.RIGHT);
        } else if (empty && w.getReserve() > 0) {
            text(gc, "R  reload", M + 8, ly, bold(9), WARN, TextAlignment.LEFT);
        }
        if (p.totalAmmo() == 0 && ((int) (game.getTime() * 2)) % 2 == 0) {       // সংকট: লাল (শুধু ammo একদম শেষ হলে)
            text(gc, "NO AMMO  -  melee: F / right-click", M, by - 8, bold(10), CRIT, TextAlignment.LEFT);
        }

        // ---- স্লট: ছোট, নির্বাচিতটি সোনালি, খালিগুলো প্রায় অদৃশ্য ----
        int count = p.getWeaponCount();
        double sw = 44;
        double gap = 4;
        double sx0 = M + bw + 6;
        for (int i = 0; i < count; i++) {
            WeaponState s = p.getWeaponSlot(i);
            boolean selected = i == p.getCurrentSlot();
            boolean owned = s.isOwned();
            double x = sx0 + i * (sw + gap);

            if (owned) {
                gc.setFill(selected ? Color.rgb(60, 46, 12, 0.80) : SOFT_FILL);
                gc.fillRect(x, by, sw, bh);
                gc.setStroke(selected ? GOLD : SOFT_EDGE);
                gc.setLineWidth(selected ? 1.5 : 1);
                gc.strokeRect(x + 0.5, by + 0.5, sw - 1, bh - 1);
                zone(x, by, sw, bh);
            }
            text(gc, String.valueOf(i + 1), x + 6, by + 9, bold(9), selected ? GOLD : TEXT_DIM, TextAlignment.LEFT);

            Image icon = Assets.image(s.getType().armSprite);
            double iw = icon.getWidth() * 1.5;
            double ih = icon.getHeight() * 1.5;
            gc.setGlobalAlpha(owned ? (selected ? 1.0 : 0.75) : 0.12);   // খালি স্লট: প্রায় অদৃশ্য
            gc.drawImage(icon, x + (sw - iw) / 2, by + bh / 2 - ih / 2 + 4, iw, ih);
            gc.setGlobalAlpha(1.0);
            if (owned && s.getLevel() > 0) {                                 // আপগ্রেডের স্তর (ছোট তারা)
                text(gc, "★" + s.getLevel(), x + sw - 4, by + 9, normal(8), GOLD, TextAlignment.RIGHT);
            }
        }
    }

    // ---------- মাঝের বার্তা: ওয়েভ ব্যানার, তোলার খবর, E চিহ্ন ----------
    private static void drawMessages(GraphicsContext gc, Game game) {
        gc.setTextAlign(TextAlignment.CENTER);

        double countdown = game.getWaveCountdown();
        if (countdown > 0) {
            gc.setFill(Color.rgb(255, 215, 90, 0.95));
            gc.setFont(impact(38));
            gc.fillText("WAVE " + (game.getWave() + 1) + " IN " + (int) Math.ceil(countdown), W / 2.0, 205);
        }

        double banner = game.getWaveBanner();
        if (banner > 0) {
            double alpha = Math.min(1, banner);
            boolean bossWave = game.isBossWave();
            gc.setFill(bossWave ? Color.rgb(255, 70, 60, alpha) : Color.rgb(255, 255, 255, alpha));
            gc.setFont(impact(56));
            gc.fillText("WAVE " + game.getWave() + (bossWave ? "  -  BOSS!" : ""), W / 2.0, 150);
        }

        String toast = game.getToast();
        if (!toast.isEmpty()) {
            double w = Math.max(300, toast.length() * 9.5 + 40);
            panel(gc, W / 2.0 - w / 2, H - 150, w, 30);
            text(gc, toast, W / 2.0, H - 134, bold(15), Color.rgb(255, 230, 120), TextAlignment.CENTER);
        }

        LootBox box = game.getPromptBox();
        if (box != null) {
            double bx = box.getCenterX() - game.getCameraX();
            double by = box.getY() - 26;
            panel(gc, bx - 40, by - 13, 80, 26, GOLD);
            text(gc, "E  Open", bx, by, bold(13), Color.WHITE, TextAlignment.CENTER);
        }
        StageItem item = game.getPromptItem();                   // জেনারেটরের কাছে: E চাপলে চালু
        if (item != null) {
            double ix = item.getCenterX() - game.getCameraX();
            double iy = item.getY() - 18;
            panel(gc, ix - 62, iy - 13, 124, 26, Color.rgb(70, 255, 130));
            text(gc, "E  Activate", ix, iy, bold(13), Color.WHITE, TextAlignment.CENTER);
        }
    }

    private static void drawCrosshair(GraphicsContext gc, Input input) {
        double mx = input.getMouseX();
        double my = input.getMouseY();
        if (inZone(mx, my)) {                    // HUD এর উপরে: প্যানেলে না চড়ে শুধু ছোট বিন্দু
            gc.setFill(Color.rgb(255, 255, 255, 0.55));
            gc.fillRect(mx - 2, my - 2, 4, 4);
            return;
        }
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
