package com.deadzone;

import java.util.List;
import java.util.prefs.BackingStoreException;

/**
 * Campaign = কাম্পেইন মোডের ছয়টি স্টেজের সংজ্ঞা ও অগ্রগতি (কোন স্টেজ খোলা, কোনটা শেষ, সেরা স্কোর)।
 * Endless Survival মোডের কোনো কোডের সাথে মিশে নেই — Game শুধু একটি Stage পেলে সেটার সেটিং প্রয়োগ করে।
 *
 * অগ্রগতি Java Preferences এ সেভ (নতুন key, তাই আগের সেভ অক্ষত):
 *   campaign.unlocked   = কয়টি স্টেজ খোলা (১ থেকে ৬; প্রথমটি সবসময় খোলা)
 *   campaign.done       = শেষ করা স্টেজের bitmask
 *   campaign.best.N     = N নম্বর স্টেজের সেরা স্কোর
 *
 * এখনকার লক্ষ্য সব স্টেজে "নির্দিষ্ট সময় টিকে থাকা"; পরের ফেজে প্রতিটি স্টেজের নিজস্ব পরিবেশ ও লক্ষ্য (বের হওয়ার পথ,
 * চাবি, জেনারেটর) যোগ হবে — সেজন্য Stage এর সেটিংগুলো আলাদা রাখা।
 */
public final class Campaign {

    /**
     * একটি স্টেজের সেটিং।
     *
     * @param parSeconds  "দ্রুত শেষ" এর সময়সীমা — এর মধ্যে শেষ করলে একটি তারা (star) বাড়তি
     * @param waveOffset  জম্বির কঠিনতা কত ওয়েভ থেকে শুরু (০ = ওয়েভ ১ এর মতো)
     * @param zombieCap   একসাথে সর্বোচ্চ কত জম্বি
     * @param spawnMult   জম্বি আসার বিরতির গুণক (কম = ঘন ঘন)
     * @param startBoxes  রসদের ammo বাক্সের সংখ্যা
     * @param levelWidth  এই স্টেজের ম্যাপের দৈর্ঘ্য (px)
     * @param goals       স্টেজের উদ্দেশ্য-তালিকা; সব শেষ হলে দরজা খোলে, দরজায় পৌঁছালে স্টেজ শেষ
     */
    public record Stage(int number, String name, String tagline, int parSeconds, int waveOffset,
                        int zombieCap, double spawnMult, int startBoxes, double levelWidth,
                        List<StageGoals.Goal> goals) {

        /** এই স্টেজের পরিবেশ (পেছনের দৃশ্য, টাইল, আলো...) */
        public StageTheme theme() {
            return StageTheme.ALL.get(number - 1);
        }

        public boolean hasBossGoal() {
            return goals.stream().anyMatch(g -> g.type() == StageGoals.Type.BOSS);
        }

        /** স্টেজ-কার্ডে দেখানোর লক্ষ্য-সারাংশ */
        public String goalText() {
            return goals.size() + (goals.size() == 1 ? " objective + exit" : " objectives + exit");
        }
    }

    private static StageGoals.Goal g(StageGoals.Type t, int n, String label) {
        return StageGoals.Goal.of(t, n, label);
    }

    public static final List<Stage> STAGES = List.of(
            new Stage(1, "The Fallen City", "Ruined streets. Learn the basics.", 150, 0, 8, 1.2, 6, 4800,
                    List.of(g(StageGoals.Type.COLLECT, 3, "Collect survival supplies"))),
            new Stage(2, "The Dark Forest", "Something moves between the trees.", 200, 1, 10, 1.1, 6, 5600,
                    List.of(g(StageGoals.Type.KEY, 1, "Find the hidden key"),
                            g(StageGoals.Type.COLLECT, 2, "Collect survival supplies"))),
            new Stage(3, "The Silent Hospital", "Too quiet. Keep your ammo.", 220, 2, 12, 1.0, 6, 5600,
                    List.of(g(StageGoals.Type.KEY, 1, "Find the security keycard"),
                            StageGoals.Goal.kill(Zombie.Type.SPITTER, 2, "Defeat the Spitters"))),
            new Stage(4, "The Underground", "No light. No way back.", 260, 3, 14, 0.95, 5, 6000,
                    List.of(g(StageGoals.Type.GENERATOR, 2, "Activate the generators"),
                            g(StageGoals.Type.SURVIVE, 60, "Survive until power returns"))),
            new Stage(5, "The Dead Factory", "The machines are still running.", 300, 4, 16, 0.9, 5, 6400,
                    List.of(g(StageGoals.Type.GENERATOR, 3, "Activate the generators"),
                            StageGoals.Goal.kill(Zombie.Type.BRUTE, 2, "Defeat the Tanks"))),
            new Stage(6, "The Last Stand", "Hold the line. This is the end.", 240, 6, 20, 0.8, 5, 3200,
                    List.of(g(StageGoals.Type.BOSS, 1, "Defeat THE WARDEN"))));

    private Campaign() {
    }

    public static int stageCount() {
        return STAGES.size();
    }

    // =========================== অগ্রগতি ===========================
    public static int unlockedCount() {
        return Math.max(1, Math.min(STAGES.size(), Settings.PREFS.getInt("campaign.unlocked", 1)));
    }

    /** index: ০ থেকে */
    public static boolean isUnlocked(int index) {
        return index >= 0 && index < STAGES.size() && (index == 0 || index < unlockedCount());
    }

    public static boolean isCompleted(int index) {
        return index >= 0 && index < STAGES.size() && (Settings.PREFS.getInt("campaign.done", 0) & (1 << index)) != 0;
    }

    public static int completedCount() {
        int n = 0;
        for (int i = 0; i < STAGES.size(); i++) {
            if (isCompleted(i)) {
                n++;
            }
        }
        return n;
    }

    public static boolean allCompleted() {
        return completedCount() == STAGES.size();
    }

    public static int bestScore(int index) {
        return Settings.PREFS.getInt("campaign.best." + (index + 1), 0);
    }

    /**
     * স্টেজ শেষ হলে ডাকা হয়: শেষ-চিহ্ন, সেরা স্কোর, পরের স্টেজ খোলা। আগেই শেষ করা স্টেজ আবার খেললে কিছু কমে না।
     * ফেরত: এটাই কি প্রথমবার শেষ করা।
     */
    /** (আগের সংস্করণ) তারা ও সময় ছাড়া: ১ তারা ধরা হয় */
    public static boolean complete(int index, int score) {
        return complete(index, score, 1, 0);
    }

    public static int stars(int index) {
        return Settings.PREFS.getInt("campaign.stars." + (index + 1), 0);
    }

    /** সবচেয়ে দ্রুত শেষ করার সময় (সেকেন্ড), না থাকলে ০ */
    public static int bestTime(int index) {
        return Settings.PREFS.getInt("campaign.time." + (index + 1), 0);
    }

    public static int totalStars() {
        int n = 0;
        for (int i = 0; i < STAGES.size(); i++) {
            n += stars(i);
        }
        return n;
    }

    public static boolean complete(int index, int score, int stars, int seconds) {
        if (index < 0 || index >= STAGES.size()) {
            return false;
        }
        boolean first = !isCompleted(index);
        Settings.PREFS.putInt("campaign.done", Settings.PREFS.getInt("campaign.done", 0) | (1 << index));
        if (index + 1 > unlockedCount() - 1 && index + 1 < STAGES.size()) {
            Settings.PREFS.putInt("campaign.unlocked", index + 2);     // index+1 নম্বর (০-ভিত্তিক) স্টেজ খোলা
        }
        if (stars > stars(index)) {
            Settings.PREFS.putInt("campaign.stars." + (index + 1), Math.min(3, stars));
        }
        if (seconds > 0 && (bestTime(index) == 0 || seconds < bestTime(index))) {
            Settings.PREFS.putInt("campaign.time." + (index + 1), seconds);
        }
        if (score > bestScore(index)) {
            Settings.PREFS.putInt("campaign.best." + (index + 1), score);
        }
        try {
            Settings.PREFS.flush();
        } catch (BackingStoreException e) {
            System.out.println("Could not save campaign progress: " + e.getMessage());
        }
        return first;
    }

    /** অগ্রগতি মোছা (শুধু টেস্টের জন্য) */
    static void resetForTests() {
        Settings.PREFS.remove("campaign.unlocked");
        Settings.PREFS.remove("campaign.done");
        for (int i = 1; i <= STAGES.size(); i++) {
            Settings.PREFS.remove("campaign.best." + i);
            Settings.PREFS.remove("campaign.stars." + i);
            Settings.PREFS.remove("campaign.time." + i);
        }
    }
}
