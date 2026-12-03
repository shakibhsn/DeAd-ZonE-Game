package com.deadzone;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * CharacterProfile = নির্বাচিত চরিত্র, আনলক করা চরিত্র ও কসমেটিক পছন্দের সেভ (Phase 1: শুধু সেভ-ভিত্তি, গেমপ্লে নয়)।
 *
 * নিয়ম:
 *  - সেভ হয় Settings.PREFS এ, শুধু নতুন key দিয়ে (char.*, cos.*, schema.version)। কোনো পুরনো key পড়া/বদলানো/মোছা হয় না।
 *  - পড়া সবসময় নিরাপদ: key না থাকলে বা মান ভুল/অজানা হলে ডিফল্ট ফেরে। পড়ার সময় কিছুই লেখা হয় না।
 *  - প্রথম নতুন লেখার আগে SaveBackup দিয়ে সম্পূর্ণ ব্যাকআপ নেওয়া হয় (schema.version না থাকলে)।
 *    ব্যাকআপ ব্যর্থ হলে কিছুই লেখা হয় না (false ফেরে) এবং সেভ আগের মতোই থাকে।
 *  - চরিত্র/আইটেমের id এখানে String (পরের ধাপের ক্লাসের উপর নির্ভর করে না)।
 */
public final class CharacterProfile {

    public static final int SCHEMA_VERSION = 2;

    public static final List<String> CHARACTERS = List.of("SOLDIER", "SCOUT", "ENGINEER", "MEDIC");
    public static final List<String> OUTFITS = List.of("default", "military", "tactical", "survivor");
    public static final List<String> HEADWEAR = List.of("none", "cap", "helmet", "beanie");
    public static final List<String> FACE = List.of("none", "mask", "bandana", "glasses");
    public static final int COLOR_COUNT = 8;        // প্রতিটি রঙের জন্য palette index 0..7, -১ = আসল রঙ

    static final String K_VERSION = "schema.version";
    static final String K_CHARACTER = "char.selected";
    static final String K_CHARACTERS = "char.unlocked";
    static final String K_OUTFIT = "cos.outfit";
    static final String K_HEAD = "cos.head";
    static final String K_FACE = "cos.face";
    static final String K_BACKPACK = "cos.backpack";
    static final String K_GLOVES = "cos.gloves";
    static final String K_JACKET = "cos.color.jacket";
    static final String K_PANTS = "cos.color.pants";
    static final String K_ACCENT = "cos.color.accent";
    static final String K_ITEMS = "cos.unlocked";

    /** শুধু এই class যে key লেখে (পুরনো কোনো key এখানে নেই) */
    static final List<String> OWN_KEYS = List.of(K_VERSION, K_CHARACTER, K_CHARACTERS, K_OUTFIT, K_HEAD, K_FACE,
            K_BACKPACK, K_GLOVES, K_JACKET, K_PANTS, K_ACCENT, K_ITEMS);

    /** একটি সম্পূর্ণ পছন্দ। সবসময় ডিফল্টে ফেরার মতো বৈধ মান থাকে। */
    public record Loadout(String character, String outfit, String head, String face,
                          boolean backpack, boolean gloves, int jacket, int pants, int accent) {
        public static Loadout defaults() {
            return new Loadout("SOLDIER", "default", "none", "none", false, false, -1, -1, -1);
        }
    }

    private CharacterProfile() {
    }

    private static Preferences storeOverride;   // শুধু টেস্টের জন্য
    private static String lastError = "";

    private static Preferences store() {
        return storeOverride != null ? storeOverride : Settings.PREFS;
    }

    /** শুধু টেস্টে: অন্য (নকল) Preferences ব্যবহার, null দিলে স্বাভাবিক। টেস্ট property ছাড়া অস্বীকার করে। */
    static void setStoreForTests(Preferences p) {
        if (System.getProperty("deadzone.test") == null) {
            throw new IllegalStateException("setStoreForTests is only allowed with -Ddeadzone.test");
        }
        storeOverride = p;
    }

    // =========================== পড়া (কখনো লেখে না) ===========================

    /** প্রথম সেভ হওয়ার আগে/ডেটা নেই = ডিফল্ট; ভুল মান = সেই ক্ষেত্রের ডিফল্ট */
    public static Loadout load() {
        Preferences p = store();
        Set<String> chars = unlockedCharacters();
        Set<String> items = unlockedItems();
        String character = p.get(K_CHARACTER, "SOLDIER");
        if (!CHARACTERS.contains(character) || !chars.contains(character)) {
            character = "SOLDIER";
        }
        return new Loadout(character,
                pick(p.get(K_OUTFIT, "default"), OUTFITS, items, "default"),
                pick(p.get(K_HEAD, "none"), HEADWEAR, items, "none"),
                pick(p.get(K_FACE, "none"), FACE, items, "none"),
                p.getBoolean(K_BACKPACK, false) && items.contains("backpack"),
                p.getBoolean(K_GLOVES, false) && items.contains("gloves"),
                color(p.getInt(K_JACKET, -1)), color(p.getInt(K_PANTS, -1)), color(p.getInt(K_ACCENT, -1)));
    }

    /** আনলক করা চরিত্র (SOLDIER সবসময়; অজানা id বাদ) */
    public static Set<String> unlockedCharacters() {
        Set<String> out = new LinkedHashSet<>();
        out.add("SOLDIER");
        for (String token : rawTokens(store().get(K_CHARACTERS, "SOLDIER"))) {
            if (CHARACTERS.contains(token)) {
                out.add(token);
            }
        }
        return out;
    }

    /** আনলক করা কসমেটিক আইটেম (ডিফল্টগুলো সবসময়; অজানা id বাদ) */
    public static Set<String> unlockedItems() {
        Set<String> out = new LinkedHashSet<>(List.of("default", "none"));
        for (String token : rawTokens(store().get(K_ITEMS, ""))) {
            if (isKnownItem(token)) {
                out.add(token);
            }
        }
        return out;
    }

    public static boolean isMigrated() {
        return store().getInt(K_VERSION, 0) >= SCHEMA_VERSION;
    }

    private static String pick(String value, List<String> allowed, Set<String> unlocked, String fallback) {
        return allowed.contains(value) && unlocked.contains(value) ? value : fallback;
    }

    private static int color(int v) {
        return v >= 0 && v < COLOR_COUNT ? v : -1;
    }

    static boolean isKnownItem(String id) {
        return OUTFITS.contains(id) || HEADWEAR.contains(id) || FACE.contains(id) || id.equals("backpack") || id.equals("gloves");
    }

    private static List<String> rawTokens(String csv) {
        List<String> out = new ArrayList<>();
        for (String t : csv.split(",")) {
            String s = t.trim();
            if (!s.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }

    // =========================== লেখা (ব্যাকআপ সফল না হলে কিছুই নয়) ===========================

    /**
     * পছন্দ সেভ। সব মান বৈধ ও আনলক করা না হলে false (কিছুই লেখা হয় না, ব্যাকআপও নয়)।
     * ব্যাকআপ ব্যর্থ হলেও false এবং কিছুই লেখা হয় না।
     */
    public static boolean save(Loadout l) {
        if (l == null || !isValid(l)) {
            return false;
        }
        return guardedWrite(p -> {
            p.put(K_CHARACTER, l.character());
            p.put(K_OUTFIT, l.outfit());
            p.put(K_HEAD, l.head());
            p.put(K_FACE, l.face());
            p.putBoolean(K_BACKPACK, l.backpack());
            p.putBoolean(K_GLOVES, l.gloves());
            p.putInt(K_JACKET, l.jacket());
            p.putInt(K_PANTS, l.pants());
            p.putInt(K_ACCENT, l.accent());
        });
    }

    /**
     * খেলোয়াড়ের চরিত্র নির্বাচন (চারটিই শুরু থেকে নির্বাচনযোগ্য, কোনো আনলক শর্ত নেই)। অজানা id হলে false, কিছু লেখা হয় না।
     * ইতিমধ্যে নির্বাচিত হলে কিছু লেখে না (তাই পুরনো খেলোয়াড়ের সেভ শুধু "নিশ্চিত" করায় বদলায় না)।
     * শুধু char.selected ও char.unlocked লেখে; কসমেটিক/অন্য মান বা পুরনো key ছোঁয়া হয় না। ব্যর্থ হলে rollback ও false।
     */
    public static boolean selectCharacter(String id) {
        if (id == null || !CHARACTERS.contains(id)) {
            return false;
        }
        if (load().character().equals(id)) {
            return true;
        }
        return guardedWrite(p -> {
            if (!id.equals("SOLDIER") && !rawTokens(p.get(K_CHARACTERS, "")).contains(id)) {
                p.put(K_CHARACTERS, appended(p.get(K_CHARACTERS, "SOLDIER"), id));
            }
            p.put(K_CHARACTER, id);
        });
    }

    /**
     * পুরো পছন্দ (চরিত্র + কসমেটিক) সেভ, কোনো আনলক শর্ত ছাড়াই (সব আইটেম শুরু থেকে নির্বাচনযোগ্য)। সব id/রঙ বৈধ হতে হবে, নইলে false ও কিছুই লেখা হয় না।
     * প্রয়োজনীয় আইটেম/চরিত্র আনলক তালিকায় যোগ হয় (অজানা ভবিষ্যৎ token অক্ষত)। নতুন key ছাড়া কিছু লেখা হয় না; ব্যর্থ হলে rollback ও false।
     */
    public static boolean selectLoadout(Loadout l) {
        if (l == null || !CHARACTERS.contains(l.character()) || !OUTFITS.contains(l.outfit()) || !HEADWEAR.contains(l.head())
                || !FACE.contains(l.face()) || l.jacket() < -1 || l.jacket() >= COLOR_COUNT || l.pants() < -1 || l.pants() >= COLOR_COUNT
                || l.accent() < -1 || l.accent() >= COLOR_COUNT) {
            return false;
        }
        if (l.equals(load())) {
            return true;
        }
        return guardedWrite(p -> {
            String chars = p.get(K_CHARACTERS, "SOLDIER");
            if (!l.character().equals("SOLDIER") && !rawTokens(chars).contains(l.character())) {
                p.put(K_CHARACTERS, appended(chars, l.character()));
            }
            String items = p.get(K_ITEMS, "");
            for (String id : new String[]{l.outfit(), l.head(), l.face(), l.backpack() ? "backpack" : "default", l.gloves() ? "gloves" : "default"}) {
                if (!id.equals("default") && !id.equals("none") && !rawTokens(items).contains(id)) {
                    items = appended(items, id);
                }
            }
            if (!items.equals(p.get(K_ITEMS, ""))) {
                p.put(K_ITEMS, items);
            }
            p.put(K_CHARACTER, l.character());
            p.put(K_OUTFIT, l.outfit());
            p.put(K_HEAD, l.head());
            p.put(K_FACE, l.face());
            p.putBoolean(K_BACKPACK, l.backpack());
            p.putBoolean(K_GLOVES, l.gloves());
            p.putInt(K_JACKET, l.jacket());
            p.putInt(K_PANTS, l.pants());
            p.putInt(K_ACCENT, l.accent());
        });
    }

    /** চরিত্র আনলক। অজানা id হলে false। আগে থেকে আনলক থাকলে true (কিছু লেখে না)। অজানা (ভবিষ্যতের) id মুছে ফেলে না। */
    public static boolean unlockCharacter(String id) {
        if (id == null || !CHARACTERS.contains(id)) {
            return false;
        }
        if (id.equals("SOLDIER") || rawTokens(store().get(K_CHARACTERS, "")).contains(id)) {
            return true;                          // Soldier সবসময় আনলক; আগে থেকে থাকলে কিছু লেখার দরকার নেই
        }
        return guardedWrite(p -> p.put(K_CHARACTERS, appended(p.get(K_CHARACTERS, "SOLDIER"), id)));
    }

    /** কসমেটিক আইটেম আনলক (একইভাবে নিরাপদ) */
    public static boolean unlockItem(String id) {
        if (id == null || !isKnownItem(id)) {
            return false;
        }
        if (rawTokens(store().get(K_ITEMS, "")).contains(id)) {
            return true;
        }
        return guardedWrite(p -> p.put(K_ITEMS, appended(p.get(K_ITEMS, ""), id)));
    }

    private static String appended(String csv, String id) {
        Set<String> all = new LinkedHashSet<>(rawTokens(csv));      // অজানা token ও ক্রম অক্ষত
        all.add(id);
        return String.join(",", all);
    }

    private static boolean isValid(Loadout l) {
        Set<String> chars = unlockedCharacters();
        Set<String> items = unlockedItems();
        return CHARACTERS.contains(l.character()) && chars.contains(l.character())
                && OUTFITS.contains(l.outfit()) && items.contains(l.outfit())
                && HEADWEAR.contains(l.head()) && items.contains(l.head())
                && FACE.contains(l.face()) && items.contains(l.face())
                && (!l.backpack() || items.contains("backpack"))
                && (!l.gloves() || items.contains("gloves"))
                && l.jacket() >= -1 && l.jacket() < COLOR_COUNT
                && l.pants() >= -1 && l.pants() < COLOR_COUNT
                && l.accent() >= -1 && l.accent() < COLOR_COUNT;
    }

    /**
     * সব লেখা এই এক পথ দিয়ে:
     *  (১) schema.version না থাকলে আগে ব্যাকআপ; ব্যর্থ হলে থামো (কিছু লেখা হয়নি);
     *  (২) নিজের key গুলোর বর্তমান মান মনে রাখো; (৩) নতুন key লেখো; (৪) schema.version = ২; (৫) flush।
     *  লেখা বা flush এর যেকোনো ধাপে ত্রুটি হলে: মনে রাখা মান ফিরিয়ে দেওয়া হয় (rollback) এবং আবার flush এর চেষ্টা হয়; false ফেরে।
     *  সফলতা শুধু তখনই true যখন flush সফল হয়েছে। পুরনো key কখনো ছোঁয়া হয় না।
     *
     * সীমাবদ্ধতা (যা নিশ্চিত করা যায় না): flush ব্যর্থ হলে স্টোর (যেমন Windows registry) আংশিক লিখে ফেলেছে কিনা তা Java
     * জানায় না। rollback তখন মেমরির মান ঠিক করে ও আবার flush করে ডিস্কের মানও ঠিক করার চেষ্টা করে। সেই দ্বিতীয় flush-ও ব্যর্থ হলে
     * মেমরিতে মান আগের অবস্থায় থাকে কিন্তু ডিস্ক নিশ্চিত নয়; তখন lastError() এ তা লেখা থাকে। পুরনো key এই ধাপে কখনো লেখা হয় না, তাই
     * সবচেয়ে খারাপ অবস্থায়ও শুধু নতুন (চরিত্র/কসমেটিক) key প্রভাবিত হতে পারে, প্লেয়ারের মূল সেভ নয়; আর ব্যাকআপ ফাইল আগে থেকেই আছে।
     */
    private static boolean guardedWrite(java.util.function.Consumer<Preferences> writer) {
        Preferences p = store();
        lastError = "";
        if (!isMigrated() && !SaveBackup.backup(p)) {
            lastError = "backup failed: " + SaveBackup.lastError();
            System.out.println("Character profile NOT saved: backup failed (" + SaveBackup.lastError() + "). Existing save is unchanged.");
            return false;
        }
        Map<String, String> before = new LinkedHashMap<>();
        for (String key : OWN_KEYS) {
            before.put(key, p.get(key, null));
        }
        try {
            writer.accept(p);
            p.putInt(K_VERSION, SCHEMA_VERSION);
            p.flush();
            return true;
        } catch (BackingStoreException | RuntimeException e) {
            lastError = "write failed: " + e.getMessage();
            System.out.println("Could not save character profile: " + e.getMessage() + " - restoring the previous values.");
            rollback(p, before);
            return false;
        }
    }

    /** নিজের key গুলো আগের মানে ফেরানো (আগে না থাকলে মুছে) এবং আবার flush; কোনো ধাপ ব্যর্থ হলেও বাকিগুলো চেষ্টা হয় */
    private static void rollback(Preferences p, Map<String, String> before) {
        for (Map.Entry<String, String> e : before.entrySet()) {
            try {
                if (e.getValue() == null) {
                    p.remove(e.getKey());
                } else {
                    p.put(e.getKey(), e.getValue());
                }
            } catch (RuntimeException ex) {
                lastError += " | could not restore " + e.getKey() + ": " + ex.getMessage();
            }
        }
        try {
            p.flush();
        } catch (BackingStoreException | RuntimeException ex) {
            lastError += " | restore flush failed (" + ex.getMessage() + "): values are restored in memory, the disk state is not confirmed";
            System.out.println("Warning: " + lastError);
        }
    }

    /** সবশেষ লেখার ব্যর্থতার কারণ (ফাঁকা = ব্যর্থতা নেই) */
    public static String lastError() {
        return lastError;
    }

    // =========================== শুধু টেস্টের জন্য ===========================

    /**
     * শুধু এই class এর নিজের নতুন key মোছে (পুরনো কোনো key নয়)। টেস্ট node ছাড়া চলতে অস্বীকার করে,
     * তাই আসল প্লেয়ারের সেভ কখনো মোছা যায় না।
     */
    static void resetForTests() {
        if (System.getProperty("deadzone.test") == null) {
            throw new IllegalStateException("CharacterProfile.resetForTests() is only allowed with -Ddeadzone.test");
        }
        for (String key : OWN_KEYS) {
            store().remove(key);
        }
        try {
            store().flush();
        } catch (BackingStoreException ignored) {
            // টেস্ট node
        }
    }

}
