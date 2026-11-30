package com.deadzone;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.BackingStoreException;

/**
 * Profile = প্লেয়ারের স্থায়ী প্রোফাইল ও পরিসংখ্যান। Java Preferences এ সেভ হয় (লিডারবোর্ডের মতোই),
 * তাই গেম বন্ধ করে আবার খুললেও থাকে।
 *
 * জমা থাকে:
 *   • নাম
 *   • সেরা স্কোর, সেরা টিকে-থাকার সময়, সর্বোচ্চ ওয়েভ   (personal best)
 *   • মোট মারা জম্বি, মোট খেলা, মোট খেলার সময়
 *   • সর্বশেষ ২০টি খেলার রেকর্ড (history)
 *
 * একটি খেলা শেষ হলে (মারা গেলে, মেনুতে ফিরলে বা গেম বন্ধ করলে) Game একবার recordGame() ডাকে।
 * লিডারবোর্ডে ওঠা আলাদা — সেটা প্লেয়ার নাম দিয়ে SAVE চাপলে হয় (Leaderboard)।
 */
public final class Profile {

    /** একটি সম্পন্ন খেলার রেকর্ড */
    public record GameRecord(String name, int score, int seconds, int kills, int wave, long when, String mode) {
    }

    /** একটি খেলা জমা করার ফল: কোন কোন রেকর্ড ভাঙল, আর লিডারবোর্ডে কত নম্বরে উঠত */
    public record Result(boolean newBestScore, boolean newBestTime, boolean newBestWave, int leaderboardRank,
                         GameRecord record) {

        public boolean anyRecord() {
            return newBestScore || newBestTime || newBestWave;
        }
    }

    public static final int HISTORY_SIZE = 20;
    /** এর চেয়ে ছোট খেলা (ভুলে চালু করে বন্ধ করা) গোনা হয় না */
    public static final int MIN_SECONDS = 5;

    private static final String HISTORY_KEY = "history";

    private Profile() {
    }

    // =========================== নাম ===========================
    public static String getName() {
        String name = Settings.PREFS.get("lastName", "");
        return name.isBlank() ? "Survivor" : name;
    }

    /** নাম পরিষ্কার করে (সর্বোচ্চ ১২ অক্ষর, বিশেষ চিহ্ন বাদ) সেভ; সেভ হওয়া নাম ফেরত দেয় */
    public static String setName(String raw) {
        String clean = Leaderboard.cleanName(raw);
        Settings.PREFS.put("lastName", clean);
        flush();
        return clean;
    }

    // =========================== পরিসংখ্যান ===========================
    public static int getBestScore() {
        return Settings.PREFS.getInt("profile.bestScore", 0);
    }

    public static int getBestTime() {
        return Settings.PREFS.getInt("profile.bestTime", 0);
    }

    public static int getBestWave() {
        return Settings.PREFS.getInt("profile.bestWave", 0);
    }

    public static int getTotalKills() {
        return Settings.PREFS.getInt("profile.totalKills", 0);
    }

    public static int getGamesPlayed() {
        return Settings.PREFS.getInt("profile.games", 0);
    }

    public static long getTotalPlaySeconds() {
        return Settings.PREFS.getLong("profile.playSeconds", 0);
    }

    /**
     * খেলা জমা: পরিসংখ্যান হালনাগাদ, ইতিহাসে যোগ, ডিস্কে লেখা।
     * খুব ছোট খেলা (MIN_SECONDS এর কম) বাদ — তখন null ফেরত দেয়।
     */
    public static Result recordGame(GameRecord r) {
        if (r.seconds() < MIN_SECONDS) {
            return null;
        }
        boolean campaign = r.mode().startsWith("Campaign");        // কাম্পেইন খেলা Endless এর সেরা স্কোর/সময়/ওয়েভ বা লিডারবোর্ডে মেশে না
        boolean bestScore = !campaign && r.score() > getBestScore();
        boolean bestTime = !campaign && r.seconds() > getBestTime();
        boolean bestWave = !campaign && r.wave() > getBestWave();
        int rank = campaign ? 0 : Leaderboard.rankFor(Settings.Difficulty.fromLabel(r.mode()), r.score());

        if (bestScore) {
            Settings.PREFS.putInt("profile.bestScore", r.score());
        }
        if (bestTime) {
            Settings.PREFS.putInt("profile.bestTime", r.seconds());
        }
        if (bestWave) {
            Settings.PREFS.putInt("profile.bestWave", r.wave());
        }
        Settings.PREFS.putInt("profile.totalKills", getTotalKills() + r.kills());
        Settings.PREFS.putInt("profile.games", getGamesPlayed() + 1);
        Settings.PREFS.putLong("profile.playSeconds", getTotalPlaySeconds() + r.seconds());

        List<GameRecord> list = history();
        list.add(0, r);                                   // নতুনটা সবার উপরে
        while (list.size() > HISTORY_SIZE) {
            list.remove(list.size() - 1);
        }
        saveHistory(list);
        flush();
        return new Result(bestScore, bestTime, bestWave, rank, r);
    }

    // =========================== ইতিহাস ===========================
    /** সর্বশেষ খেলাগুলো, নতুন আগে। নষ্ট লাইন বাদ। প্রতি লাইন: নাম;স্কোর;সেকেন্ড;জম্বি;ওয়েভ;সময়;মোড */
    public static List<GameRecord> history() {
        List<GameRecord> list = new ArrayList<>();
        for (String line : Settings.PREFS.get(HISTORY_KEY, "").split("\n")) {
            String[] p = line.split(";");
            if (p.length == 7) {
                try {
                    list.add(new GameRecord(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]), Integer.parseInt(p[4]), Long.parseLong(p[5]), p[6]));
                } catch (NumberFormatException ignored) {
                    // নষ্ট লাইন বাদ
                }
            }
        }
        return list;
    }

    private static void saveHistory(List<GameRecord> list) {
        StringBuilder sb = new StringBuilder();
        for (GameRecord r : list) {
            sb.append(Leaderboard.cleanName(r.name())).append(';').append(r.score()).append(';').append(r.seconds())
                    .append(';').append(r.kills()).append(';').append(r.wave()).append(';').append(r.when())
                    .append(';').append(r.mode().replace(";", "").replace("\n", "")).append('\n');
        }
        Settings.PREFS.put(HISTORY_KEY, sb.toString());
    }

    // =========================== সাহায্যকারী ===========================
    private static void flush() {
        try {
            Settings.PREFS.flush();       // এখনই ডিস্কে, যেন হঠাৎ বন্ধ হলেও হারায় না
        } catch (BackingStoreException e) {
            System.out.println("Could not save profile: " + e.getMessage());
        }
    }

    /** প্রোফাইল ও ইতিহাস মোছা (শুধু টেস্টের জন্য) */
    static void resetForTests() {
        for (String key : new String[]{"profile.bestScore", "profile.bestTime", "profile.bestWave", "profile.totalKills",
                "profile.games", "profile.playSeconds", HISTORY_KEY, "lastName", "leaderboard", "leaderboard.easy",
                "leaderboard.normal", "leaderboard.hard"}) {
            Settings.PREFS.remove(key);
        }
        flush();
    }
}
