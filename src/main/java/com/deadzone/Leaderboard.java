package com.deadzone;

import java.util.ArrayList;
import java.util.List;
import java.util.prefs.BackingStoreException;

/**
 * Leaderboard = সেরা ১০টি স্কোর, নামসহ, সবচেয়ে বেশি স্কোর আগে। Easy, Normal ও Hard এর আলাদা তালিকা। একটি লেখা হিসেবে Preferences এ সেভ হয়।
 * প্রতিটি লাইন: নাম;স্কোর;সেকেন্ড;জম্বি;ওয়েভ;তারিখ(millis)
 * (আগের ৫-ঘরের পুরনো সেভও পড়া যায় — তারিখ তখন ০ ধরা হয়, তাই আগের স্কোর হারায় না।)
 */
public final class Leaderboard {

    /** when = খেলা শেষের সময় (millis); পুরনো সেভে ০ */
    public record Entry(String name, int score, int seconds, int kills, int wave, long when) {

        /** পুরনো কোডের সাথে মেলাতে: তারিখ ছাড়া (এখনকার সময় বসে) */
        public Entry(String name, int score, int seconds, int kills, int wave) {
            this(name, score, seconds, kills, wave, System.currentTimeMillis());
        }
    }

    private static final String KEY = "leaderboard";

    private Leaderboard() {
    }

    // প্রতিটি কঠিনতার আলাদা তালিকা: leaderboard.easy / leaderboard.normal / leaderboard.hard
    private static String key(Settings.Difficulty d) {
        return KEY + "." + d.name().toLowerCase();
    }

    /**
     * আগের (কঠিনতা-ছাড়া) একটি তালিকার সেভ থাকলে সেটা Normal তালিকায় মিশিয়ে পুরনো key মুছে দেয়।
     * (আগে ডিফল্ট কঠিনতা Normal ছিল, তাই সেখানেই রাখা সবচেয়ে ন্যায্য; কোনো স্কোর হারায় না।)
     */
    private static void migrateLegacy() {
        String legacy = Settings.PREFS.get(KEY, null);
        if (legacy == null) {
            return;
        }
        List<Entry> merged = parse(Settings.PREFS.get(key(Settings.Difficulty.NORMAL), ""));
        merged.addAll(parse(legacy));
        sort(merged);
        while (merged.size() > Config.LEADERBOARD_SIZE) {
            merged.remove(merged.size() - 1);
        }
        save(Settings.Difficulty.NORMAL, merged);
        Settings.PREFS.remove(KEY);
    }

    public static List<Entry> load() {
        return load(Settings.getDifficulty());
    }

    public static List<Entry> load(Settings.Difficulty d) {
        migrateLegacy();
        List<Entry> list = parse(Settings.PREFS.get(key(d), ""));
        sort(list);
        return list;
    }

    // নষ্ট লাইন বাদ; ৫-ঘর (পুরনো) ও ৬-ঘর দুটোই পড়া যায়
    private static List<Entry> parse(String raw) {
        List<Entry> list = new ArrayList<>();
        for (String line : raw.split("\n")) {
            String[] p = line.split(";");
            if (p.length == 5 || p.length == 6) {
                try {
                    long when = p.length == 6 ? Long.parseLong(p[5]) : 0;
                    list.add(new Entry(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]), Integer.parseInt(p[4]), when));
                } catch (NumberFormatException ignored) {
                    // নষ্ট লাইন বাদ
                }
            }
        }
        return list;
    }

    // বেশি স্কোর আগে; স্কোর সমান হলে যে আগে করেছে সে আগে (পুরনো সেভে তারিখ ০ — তারা সবার আগে)
    private static void sort(List<Entry> list) {
        list.sort((a, b) -> {
            int c = Integer.compare(b.score(), a.score());
            return c != 0 ? c : Long.compare(a.when(), b.when());
        });
    }

    private static void save(Settings.Difficulty d, List<Entry> list) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : list) {
            sb.append(cleanName(e.name())).append(';').append(e.score()).append(';').append(e.seconds()).append(';')
                    .append(e.kills()).append(';').append(e.wave()).append(';').append(e.when()).append('\n');
        }
        Settings.PREFS.put(key(d), sb.toString());
        try {
            Settings.PREFS.flush();
        } catch (BackingStoreException ex) {
            System.out.println("Could not save leaderboard: " + ex.getMessage());
        }
    }

    public static int bestScore() {
        return bestScore(Settings.getDifficulty());
    }

    public static int bestScore(Settings.Difficulty d) {
        List<Entry> list = load(d);
        return list.isEmpty() ? 0 : list.get(0).score();
    }

    /** এই স্কোর তালিকায় ঢুকবে কিনা */
    public static boolean qualifies(int score) {
        return rankFor(score) > 0;
    }

    public static boolean qualifies(Settings.Difficulty d, int score) {
        return rankFor(d, score) > 0;
    }

    public static int rankFor(int score) {
        return rankFor(Settings.getDifficulty(), score);
    }

    /**
     * এই স্কোর ওই কঠিনতার তালিকায় কত নম্বরে বসবে (১ = সেরা)। না ঢুকলে ০।
     * সমান স্কোর হলে আগের জনই এগিয়ে থাকে, তাই নতুনটা তাদের পরে বসে।
     */
    public static int rankFor(Settings.Difficulty d, int score) {
        if (score <= 0) {
            return 0;
        }
        int rank = 1;
        for (Entry e : load(d)) {
            if (e.score() >= score) {
                rank++;
            }
        }
        return rank <= Config.LEADERBOARD_SIZE ? rank : 0;
    }

    public static int add(Entry entry) {
        return add(Settings.getDifficulty(), entry);
    }

    /** নতুন এন্ট্রি ওই কঠিনতার তালিকায় যোগ করে সেরা ১০টি রাখে। ফেরত দেয়: কত নম্বরে বসল (না ঢুকলে ০) */
    public static int add(Settings.Difficulty d, Entry entry) {
        List<Entry> list = load(d);
        list.add(entry);
        sort(list);
        int rank = list.indexOf(entry) + 1;
        while (list.size() > Config.LEADERBOARD_SIZE) {
            list.remove(list.size() - 1);
        }
        save(d, list);
        return rank <= Config.LEADERBOARD_SIZE ? rank : 0;
    }

    // নামে ';' বা নতুন লাইন থাকলে ফাইল নষ্ট হতো, তাই পরিষ্কার করি
    public static String cleanName(String raw) {
        String name = raw == null ? "" : raw.replaceAll("[;\\n\\r]", "").trim();
        if (name.length() > 12) {
            name = name.substring(0, 12);
        }
        return name.isEmpty() ? "Survivor" : name;
    }

    /** (আগের নাম বজায় রাখা হলো) এখন প্রোফাইলের নামই ব্যবহার হয় */
    public static String getLastName() {
        return Profile.getName();
    }

    public static void setLastName(String name) {
        Profile.setName(name);
    }
}
