package com.deadzone;

/**
 * CharacterType = চারটি খেলার যোগ্য চরিত্র ও তাদের বোনাসের কেন্দ্রীয় টেবিল।
 * id (enum নাম) CharacterProfile.CHARACTERS এর সাথে মেলে। বোনাস বদলাতে শুধু এই টেবিলের সংখ্যা বদলান।
 * Player/Game এ কোথাও চরিত্রের নাম ধরে if নেই; তারা শুধু CharacterStats এর সংখ্যা ব্যবহার করে।
 */
public enum CharacterType {

    //                                          গতি   ধাক্কা  reload  ammo  heal  regen: দেরি, হার/সেকেন্ড, সীমা
    SOLDIER("Soldier", "Balanced", "Balanced fighter. Plays exactly like the original game.", CharacterStats.IDENTITY),
    SCOUT("Scout", "Mobility", "Fast and light. Moves quicker and is knocked back less.", new CharacterStats(1.08, 0.75, 1.00, 1.00, 1.00, 4.0, 0.0, 0)),
    ENGINEER("Engineer", "Weapon specialist", "Weapon expert. Reloads faster and gets more ammo from pickups.", new CharacterStats(1.00, 1.00, 0.80, 1.15, 1.00, 4.0, 0.0, 0)),
    MEDIC("Medic", "Support", "Support. Heals more from health items and slowly regenerates.", new CharacterStats(1.00, 1.00, 1.00, 1.00, 1.50, 4.0, 0.5, 60));

    private final String label;
    private final String role;
    private final String description;
    private final CharacterStats stats;

    CharacterType(String label, String role, String description, CharacterStats stats) {
        this.label = label;
        this.role = role;
        this.description = description;
        this.stats = stats;
    }

    public String label() {
        return label;
    }

    public String role() {
        return role;
    }

    /** চরিত্র-নির্বাচন স্ক্রিনের ছোট বর্ণনা */
    public String description() {
        return description;
    }

    /** স্ক্রিনে দেখানোর বোনাসের তালিকা; সরাসরি stats() এর সংখ্যা থেকে তৈরি, তাই টেবিল বদলালে লেখাও নিজে বদলায় */
    public java.util.List<String> abilityLines() {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (stats.speedMult() != 1.0) {
            out.add("Move speed " + signed(stats.speedMult() - 1) + "%");
        }
        if (stats.knockbackMult() != 1.0) {
            out.add("Knockback taken " + signed(stats.knockbackMult() - 1) + "%");
        }
        if (stats.reloadTimeMult() != 1.0) {
            out.add("Reload " + Math.abs(Math.round((1 - stats.reloadTimeMult()) * 100)) + "% "
                    + (stats.reloadTimeMult() < 1 ? "faster" : "slower"));
        }
        if (stats.ammoPickupMult() != 1.0) {
            out.add("Ammo from pickups " + signed(stats.ammoPickupMult() - 1) + "%");
        }
        if (stats.healMult() != 1.0) {
            out.add("Healing from health items " + signed(stats.healMult() - 1) + "%");
        }
        if (stats.hasRegen()) {
            out.add("Regenerates " + stats.regenPerSecond() + " HP/s after " + Math.round(stats.regenDelaySeconds())
                    + "s without damage (up to " + stats.regenCapHp() + " HP)");
        }
        if (out.isEmpty()) {
            out.add("No bonuses - the original fighter");
        }
        return out;
    }

    private static String signed(double fraction) {
        long pct = Math.round(fraction * 100);
        return (pct >= 0 ? "+" : "") + pct;
    }

    public CharacterStats stats() {
        return stats;
    }

    /** অজানা বা ভুল id হলে Soldier (আগের গেমের মতো) */
    public static CharacterType fromId(String id) {
        for (CharacterType t : values()) {
            if (t.name().equals(id)) {
                return t;
            }
        }
        return SOLDIER;
    }

    /** সেভ থেকে নির্বাচিত চরিত্র (নির্বাচন না থাকলে বা ভুল/লক করা হলে Soldier) */
    public static CharacterType selected() {
        return fromId(CharacterProfile.load().character());
    }
}
