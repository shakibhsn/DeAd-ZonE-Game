package com.deadzone;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Achievements = স্থায়ী ব্যাজ (badge)। একবার পেলে চিরকালের জন্য থাকে — অ্যাপ বন্ধ করে খুললেও।
 * সাথে সব খেলা মিলিয়ে মোট সংখ্যা (lifetime) জমা রাখে, যেমন "মোট ৫০০ জম্বি"।
 *
 * সেভ হয় Java Preferences এ (লিডারবোর্ডের মতোই):
 *   ach.unlocked = পাওয়া ব্যাজের id এর তালিকা (কমা দিয়ে আলাদা)
 *   life.KILLS, life.BOSSES ... = মোট সংখ্যা
 *
 * ===== নতুন ব্যাজ যোগ করতে =====
 * নিচের LIST এ এক লাইন যোগ করুন: Def(id, নাম, বর্ণনা, কী মাপা হবে (Stat), সব-খেলা-মিলিয়ে কিনা, লক্ষ্য, বোনাস স্কোর)।
 */
public final class Achievements {

    /**
     * একটি ব্যাজের সংজ্ঞা।
     * lifetime = true হলে সব খেলার মোট ধরা হয় (Stat অবশ্যই cumulative হতে হবে), না হলে একটি খেলার মধ্যে।
     */
    public record Def(String id, String title, String description, Stat stat, boolean lifetime,
                      int target, int reward) {
    }

    public static final List<Def> LIST = List.of(
            new Def("first_blood", "First Blood", "Kill your first zombie", Stat.KILLS, true, 1, 50),
            new Def("killing_spree", "Killing Spree", "Kill 5 zombies within 5 seconds", Stat.STREAK, false, 5, 200),
            new Def("exterminator", "Exterminator", "Kill 500 zombies in total", Stat.KILLS, true, 500, 500),
            new Def("tank_buster", "Tank Buster", "Destroy 10 heavy tanks in total", Stat.TANKS, true, 10, 300),
            new Def("untouchable", "Untouchable", "Go 2 minutes without taking damage", Stat.CLEAN, false, 120, 300),
            new Def("survivor", "Survivor", "Survive 5 minutes in one game", Stat.SURVIVAL, false, 300, 300),
            new Def("marathon", "Marathon", "Survive 10 minutes in one game", Stat.SURVIVAL, false, 600, 800),
            new Def("wave_rider", "Wave Rider", "Reach wave 10", Stat.WAVE, false, 10, 500),
            new Def("boss_slayer", "Boss Slayer", "Defeat a boss", Stat.BOSSES, true, 1, 500),
            new Def("boss_hunter", "Boss Hunter", "Defeat 5 bosses in total", Stat.BOSSES, true, 5, 1500),
            new Def("fully_armed", "Fully Armed", "Own every weapon in one game", Stat.WEAPONS, false,
                    WeaponType.values().length, 300),
            new Def("scavenger", "Scavenger", "Open 25 crates in total", Stat.CRATES, true, 25, 250),
            new Def("ammo_hoarder", "Ammo Hoarder", "Collect 500 ammo in total", Stat.AMMO, true, 500, 300),
            new Def("cartographer", "Cartographer", "Explore 100% of the map in one game", Stat.MAP, false, 100, 500));

    private static final Preferences STORE = Settings.PREFS;

    private static final Set<String> unlocked = new HashSet<>();
    private static final Map<Stat, Integer> lifetime = new EnumMap<>(Stat.class);

    static {
        load();
    }

    private Achievements() {
    }

    private static void load() {
        unlocked.clear();
        lifetime.clear();
        for (String id : STORE.get("ach.unlocked", "").split(",")) {
            if (!id.isBlank() && find(id) != null) {      // অচেনা/পুরনো id বাদ
                unlocked.add(id.trim());
            }
        }
        for (Stat s : Stat.values()) {
            if (s.cumulative) {
                lifetime.put(s, Math.max(0, STORE.getInt("life." + s.name(), 0)));
            }
        }
    }

    private static void save() {
        STORE.put("ach.unlocked", String.join(",", unlocked));
        for (Map.Entry<Stat, Integer> e : lifetime.entrySet()) {
            STORE.putInt("life." + e.getKey().name(), e.getValue());
        }
        try {
            STORE.flush();     // এখনই ডিস্কে লেখা, যেন হঠাৎ বন্ধ হলেও হারায় না
        } catch (BackingStoreException e) {
            System.out.println("Could not save achievements: " + e.getMessage());
        }
    }

    public static Def find(String id) {
        for (Def d : LIST) {
            if (d.id().equals(id)) {
                return d;
            }
        }
        return null;
    }

    public static boolean isUnlocked(String id) {
        return unlocked.contains(id);
    }

    public static int unlockedCount() {
        return unlocked.size();
    }

    /** ব্যাজ দেওয়া। আগে থেকে থাকলে false (দ্বিতীয়বার বোনাস মেলে না)। */
    static boolean unlock(String id) {
        if (find(id) == null || !unlocked.add(id)) {
            return false;
        }
        save();
        return true;
    }

    /** সব খেলা মিলিয়ে মোট (এখনকার চলমান খেলা বাদে) */
    public static int lifetime(Stat stat) {
        return lifetime.getOrDefault(stat, 0);
    }

    /** একটি খেলা শেষে সেই খেলার সংখ্যা মোটের সাথে যোগ */
    static void addLifetime(Stat stat, int amount) {
        if (stat.cumulative && amount > 0) {
            lifetime.merge(stat, amount, Integer::sum);
        }
    }

    static void flush() {
        save();
    }

    /** সব মুছে ফেলা (শুধু টেস্টের জন্য; আসল গেমে কোথাও ডাকা হয় না) */
    static void resetForTests() {
        unlocked.clear();
        lifetime.clear();
        for (Stat s : Stat.values()) {
            if (s.cumulative) {
                lifetime.put(s, 0);
            }
        }
        save();
    }

    /** ফাইল থেকে আবার পড়া — "অ্যাপ বন্ধ করে খোলা" নকল করতে টেস্টে ব্যবহার */
    static void reloadFromDisk() {
        load();
    }

    public static List<Def> all() {
        return new ArrayList<>(LIST);
    }
}
