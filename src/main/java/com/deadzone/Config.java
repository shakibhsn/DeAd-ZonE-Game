package com.deadzone;

/**
 * Config = গেমের সব বদলানো-যায় এমন সংখ্যা এক জায়গায়।
 * ভারসাম্য (balance) ঠিক করতে শুধু এই ফাইল বদলালেই হয়।
 * অস্ত্রের ম্যাগাজিন/ক্ষতি ইত্যাদি আছে WeaponType এ।
 */
public final class Config {

    private Config() {
    }

    // ---------- পর্দা ----------
    public static final int WIDTH = 960;
    public static final int HEIGHT = 540;
    public static final double LEVEL_WIDTH = 8000;

    // ---------- প্লেয়ার ----------
    public static final int PLAYER_MAX_HEALTH = 100;
    public static final double PLAYER_DAMAGE_COOLDOWN = 0.7;   // আঘাতের পর কতক্ষণ নিরাপদ

    // ---------- হাতাহাতি (ammo শেষ হলে) ----------
    public static final int MELEE_DAMAGE = 2;
    public static final double MELEE_RANGE = 78;
    public static final double MELEE_COOLDOWN = 0.45;

    // ---------- Ammo সীমা: রিজার্ভে সর্বোচ্চ কত রাখা যায় ----------
    public static final int MAX_RESERVE_PISTOL = 90;
    public static final int MAX_RESERVE_SHELL = 36;

    // ---------- জম্বির ড্রপের সম্ভাবনা (০ থেকে ১) ----------
    public static final double DROP_AMMO_WALKER = 0.22;
    public static final double DROP_AMMO_RUNNER = 0.18;
    public static final double DROP_AMMO_BRUTE = 0.70;
    public static final double DROP_HEALTH_WALKER = 0.05;
    public static final double DROP_HEALTH_RUNNER = 0.05;
    public static final double DROP_HEALTH_BRUTE = 0.30;

    // ---------- লুট বাক্স ----------
    public static final int START_BOXES = 6;          // শুরুতে বাক্সের সংখ্যা
    public static final int BOXES_PER_WAVE = 3;       // প্রতি নতুন ওয়েভে নতুন বাক্স
    public static final int MAX_BOXES = 9;            // একসাথে সর্বোচ্চ
    public static final double SUPPLY_BOX_CHANCE = 0.45;       // লুকানো সাপ্লাই বাক্সের অনুপাত
    public static final double SUPPLY_SHOTGUN_CHANCE = 0.35;   // সাপ্লাই বাক্সে শটগান পাওয়ার সম্ভাবনা
    public static final double BOX_INTERACT_RANGE = 85;

    // ---------- জরুরি সাহায্য: ammo একদম শেষ হয়ে গেলে ----------
    public static final double EMERGENCY_SECONDS = 22;

    // ---------- বেঁচে থাকা ও স্কোর ----------
    public static final double WAVE_SECONDS = 40;     // প্রতি ৪০ সেকেন্ডে নতুন ওয়েভ
    public static final int SCORE_PER_SECOND = 2;
    public static final int LEADERBOARD_SIZE = 10;
}
