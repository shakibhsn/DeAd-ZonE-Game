package com.deadzone;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * StageGoals = একটি কাম্পেইন স্টেজের উদ্দেশ্য-তালিকা (checklist) ও তার অগ্রগতি।
 * সব উদ্দেশ্য শেষ হলে স্টেজের দরজা খোলে; তারপর দরজায় পৌঁছালে স্টেজ শেষ।
 *
 * ধরন: COLLECT = রসদের ক্যাশ তোলা · KEY = লুকানো চাবি খোঁজা · GENERATOR = জেনারেটর চালু (E চাপ)
 *       KILL = নির্দিষ্ট জম্বি মারা · SURVIVE = নির্দিষ্ট সময় টেকা · BOSS = বস হারানো
 */
public final class StageGoals {

    public enum Type { COLLECT, KEY, GENERATOR, KILL, SURVIVE, BOSS }

    /** একটি উদ্দেশ্য। enemy শুধু KILL এর জন্য (অন্যদের null) */
    public record Goal(Type type, int target, String label, Zombie.Type enemy) {

        public static Goal of(Type type, int target, String label) {
            return new Goal(type, target, label, null);
        }

        public static Goal kill(Zombie.Type enemy, int target, String label) {
            return new Goal(Type.KILL, target, label, enemy);
        }
    }

    private final List<Goal> goals;
    private final int[] progress;
    private final boolean[] announced;
    private final Deque<Integer> justCompleted = new ArrayDeque<>();

    public StageGoals(List<Goal> goals) {
        this.goals = goals;
        this.progress = new int[goals.size()];
        this.announced = new boolean[goals.size()];
    }

    public List<Goal> goals() {
        return goals;
    }

    public int progress(int index) {
        return progress[index];
    }

    public boolean isDone(int index) {
        return progress[index] >= goals.get(index).target();
    }

    public boolean allDone() {
        for (int i = 0; i < goals.size(); i++) {
            if (!isDone(i)) {
                return false;
            }
        }
        return true;
    }

    public int doneCount() {
        int n = 0;
        for (int i = 0; i < goals.size(); i++) {
            if (isDone(i)) {
                n++;
            }
        }
        return n;
    }

    /** সব উদ্দেশ্য মিলিয়ে অগ্রগতি ০..১ */
    public double fraction() {
        double total = 0;
        double done = 0;
        for (int i = 0; i < goals.size(); i++) {
            total += goals.get(i).target();
            done += Math.min(progress[i], goals.get(i).target());
        }
        return total == 0 ? 1 : done / total;
    }

    /** প্রথম অসম্পূর্ণ উদ্দেশ্যের নাম (দরজা বন্ধ বার্তায় দেখানোর জন্য) */
    public String firstRemaining() {
        for (int i = 0; i < goals.size(); i++) {
            if (!isDone(i)) {
                return goals.get(i).label();
            }
        }
        return "";
    }

    /** একটি উদ্দেশ্য এইমাত্র শেষ হলে তার index (না হলে -১); একবার করে পাওয়া যায় */
    public int pollCompleted() {
        Integer i = justCompleted.poll();
        return i == null ? -1 : i;
    }

    // ---------- Game থেকে খবর ----------
    public void add(Type type, int amount) {
        for (int i = 0; i < goals.size(); i++) {
            if (goals.get(i).type() == type) {
                progress[i] = Math.min(goals.get(i).target(), progress[i] + amount);
                check(i);
            }
        }
    }

    public void onKill(Zombie.Type killed) {
        for (int i = 0; i < goals.size(); i++) {
            Goal g = goals.get(i);
            if (g.type() == Type.KILL && g.enemy() == killed) {
                progress[i] = Math.min(g.target(), progress[i] + 1);
                check(i);
            }
        }
    }

    /** SURVIVE উদ্দেশ্য: সময় (সেকেন্ড) থেকে অগ্রগতি */
    public void updateTime(double time) {
        for (int i = 0; i < goals.size(); i++) {
            Goal g = goals.get(i);
            if (g.type() == Type.SURVIVE) {
                progress[i] = Math.min(g.target(), (int) time);
                check(i);
            }
        }
    }

    private void check(int i) {
        if (isDone(i) && !announced[i]) {
            announced[i] = true;
            justCompleted.add(i);
        }
    }
}
