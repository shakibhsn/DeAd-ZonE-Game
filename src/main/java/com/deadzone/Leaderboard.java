package com.deadzone;

import java.util.ArrayList;
import java.util.List;

/**
 * Leaderboard = সেরা ১০টি স্কোর, নামসহ। একটি লেখা হিসেবে Preferences এ সেভ হয়।
 * প্রতিটি লাইন: নাম;স্কোর;সেকেন্ড;জম্বি;ওয়েভ
 */
public final class Leaderboard {

    public record Entry(String name, int score, int seconds, int kills, int wave) {
    }

    private static final String KEY = "leaderboard";

    private Leaderboard() {
    }

    public static List<Entry> load() {
        List<Entry> list = new ArrayList<>();
        String raw = Settings.PREFS.get(KEY, "");
        for (String line : raw.split("\n")) {
            String[] p = line.split(";");
            if (p.length == 5) {
                try {
                    list.add(new Entry(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                            Integer.parseInt(p[3]), Integer.parseInt(p[4])));
                } catch (NumberFormatException ignored) {
                    // নষ্ট লাইন বাদ
                }
            }
        }
        return list;
    }

    private static void save(List<Entry> list) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : list) {
            sb.append(e.name()).append(';').append(e.score()).append(';').append(e.seconds()).append(';')
                    .append(e.kills()).append(';').append(e.wave()).append('\n');
        }
        Settings.PREFS.put(KEY, sb.toString());
    }

    public static int bestScore() {
        List<Entry> list = load();
        return list.isEmpty() ? 0 : list.get(0).score();
    }

    /** এই স্কোর তালিকায় ঢুকবে কিনা */
    public static boolean qualifies(int score) {
        if (score <= 0) {
            return false;
        }
        List<Entry> list = load();
        return list.size() < Config.LEADERBOARD_SIZE || score > list.get(list.size() - 1).score();
    }

    /** নতুন এন্ট্রি যোগ করে সাজিয়ে সেরা ১০টি রাখে */
    public static void add(Entry entry) {
        List<Entry> list = load();
        list.add(entry);
        list.sort((a, b) -> Integer.compare(b.score(), a.score()));
        while (list.size() > Config.LEADERBOARD_SIZE) {
            list.remove(list.size() - 1);
        }
        save(list);
    }

    // নামে ';' বা নতুন লাইন থাকলে ফাইল নষ্ট হতো, তাই পরিষ্কার করি
    public static String cleanName(String raw) {
        String name = raw == null ? "" : raw.replaceAll("[;\\n\\r]", "").trim();
        if (name.length() > 12) {
            name = name.substring(0, 12);
        }
        return name.isEmpty() ? "Survivor" : name;
    }

    public static String getLastName() {
        return Settings.PREFS.get("lastName", "");
    }

    public static void setLastName(String name) {
        Settings.PREFS.put("lastName", name);
    }
}
