package com.deadzone;

import java.util.prefs.Preferences;

/**
 * Settings = ভলিউম ও কঠিনতার পছন্দ। Java Preferences এ সেভ হয়, তাই অ্যাপ বন্ধ করে খুললেও থাকে।
 */
public final class Settings {

    /** কঠিনতা: জম্বির ক্ষতি, জম্বি আসার বিরতি, ড্রপের সম্ভাবনা এর গুণক */
    public enum Difficulty {
        EASY("Easy", 0.7, 1.25, 1.3),
        NORMAL("Normal", 1.0, 1.0, 1.0),
        HARD("Hard", 1.3, 0.8, 0.8);

        final String label;
        final double damageMultiplier;
        final double spawnIntervalMultiplier;
        final double dropMultiplier;

        Difficulty(String label, double damageMultiplier, double spawnIntervalMultiplier, double dropMultiplier) {
            this.label = label;
            this.damageMultiplier = damageMultiplier;
            this.spawnIntervalMultiplier = spawnIntervalMultiplier;
            this.dropMultiplier = dropMultiplier;
        }

        public String getLabel() {
            return label;
        }

        public Difficulty next() {
            Difficulty[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    // অন্য প্রজেক্টের সেভ এর সাথে যেন মিশে না যায়, তাই আলাদা নাম
    static final Preferences PREFS = Preferences.userRoot().node("deadzone/sidescroller");

    private Settings() {
    }

    public static double getMusicVolume() {
        return PREFS.getDouble("music", 0.5);
    }

    public static void setMusicVolume(double v) {
        PREFS.putDouble("music", v);
    }

    public static double getSfxVolume() {
        return PREFS.getDouble("sfx", 1.0);
    }

    public static void setSfxVolume(double v) {
        PREFS.putDouble("sfx", v);
    }

    public static Difficulty getDifficulty() {
        int index = PREFS.getInt("difficulty", 1);
        Difficulty[] all = Difficulty.values();
        return all[Math.max(0, Math.min(all.length - 1, index))];
    }

    public static void setDifficulty(Difficulty d) {
        PREFS.putInt("difficulty", d.ordinal());
    }
}
