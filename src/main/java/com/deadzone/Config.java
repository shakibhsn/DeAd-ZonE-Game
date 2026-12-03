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
    public static final int MAX_RESERVE_RIFLE = 30;

    // ---------- অস্ত্র পাওয়ার সম্ভাবনা ----------
    public static final double DROP_WEAPON_BRUTE = 0.08;    // ট্যাংক মরলে নতুন অস্ত্র পড়ার সম্ভাবনা
    public static final double DROP_WEAPON_SPITTER = 0.03;

    // ---------- জম্বির ড্রপের সম্ভাবনা (০ থেকে ১) ----------
    public static final double DROP_AMMO_WALKER = 0.22;
    public static final double DROP_AMMO_RUNNER = 0.18;
    public static final double DROP_AMMO_BRUTE = 0.70;
    public static final double DROP_HEALTH_WALKER = 0.05;
    public static final double DROP_HEALTH_RUNNER = 0.05;
    public static final double DROP_HEALTH_BRUTE = 0.30;
    public static final double DROP_AMMO_SPITTER = 0.30;
    public static final double DROP_HEALTH_SPITTER = 0.10;

    // ---------- নতুন জম্বি ও বস ----------
    public static final int SPIT_DAMAGE = 10;             // থুতুর ক্ষতি (কঠিনতার গুণক প্রযোজ্য)
    public static final int BOSS_EVERY_WAVES = 5;         // প্রতি ৫ম ওয়েভে বস (৫, ১০, ১৫...)
    public static final double BOSS_HEALTH_GROWTH = 0.35; // প্রতিবার বসের স্বাস্থ্য এতটা বাড়ে
    public static final double BOSS_STOMP_RANGE = 280;    // শকওয়েভ কতদূর পর্যন্ত লাগে
    public static final int BOSS_MINION_LIMIT = 8;        // বস থাকলে সাধারণ জম্বি সর্বোচ্চ কত

    // ---------- লুট বাক্স ----------
    public static final int START_BOXES = 6;          // শুরুতে বাক্সের সংখ্যা
    public static final int BOXES_PER_WAVE = 3;       // প্রতি নতুন ওয়েভে নতুন বাক্স
    public static final int MAX_BOXES = 9;            // একসাথে সর্বোচ্চ
    public static final double SUPPLY_BOX_CHANCE = 0.45;       // লুকানো সাপ্লাই বাক্সের অনুপাত
    public static final double SUPPLY_WEAPON_CHANCE = 0.35;    // সাপ্লাই বাক্সে নতুন অস্ত্র পাওয়ার সম্ভাবনা
    public static final double BOX_INTERACT_RANGE = 85;

    // ---------- জরুরি সাহায্য: ammo একদম শেষ হয়ে গেলে ----------
    public static final double EMERGENCY_SECONDS = 22;

    // ---------- বেঁচে থাকা ও স্কোর ----------
    public static final double WAVE_SECONDS = 40;     // ওয়েভের সক্রিয় সময়
    public static final double WAVE_GAP_SECONDS = 5;  // পরের ওয়েভের আগে বিরতি
    public static final int SCORE_PER_SECOND = 2;
    public static final int LEADERBOARD_SIZE = 10;
}
