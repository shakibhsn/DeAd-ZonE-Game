package com.deadzone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * MissionTracker = এক খেলার মিশন ও অ্যাচিভমেন্টের হিসাব। Game একে খবর দেয় ("একটা জম্বি মরল", "৫টা গুলি তোলা হলো"),
 * সে হিসাব করে মিশন সম্পন্ন হলো কিনা, বোনাস স্কোর জমায় এবং পর্দায় দেখানোর জন্য বার্তা (Notice) তৈরি করে।
 *
 * ===== মিশন কীভাবে কাজ করে =====
 * ৫ ধরনের মিশন-ধারা (chain) আছে: জম্বি মারা, টিকে থাকা, ammo তোলা, বস হারানো, ম্যাপ ঘোরা।
 * প্রতিটি ধারায় একসাথে একটাই মিশন চলে। সেটা শেষ হলে বোনাস স্কোর মেলে এবং পরের (কঠিন) ধাপ শুরু হয়।
 * মিশনের অগ্রগতি প্রতিটি নতুন খেলায় শূন্য থেকে শুরু। ব্যাজ (Achievements) স্থায়ী।
 */
public class MissionTracker {

    /** মিশন-ধারা: একটি Stat, আর ধাপে ধাপে লক্ষ্য ও পুরস্কার */
    public record Chain(Stat stat, int[] targets, int[] rewards) {

        public String label(int target) {
            return switch (stat) {
                case KILLS -> "Kill " + target + " zombies";
                case SURVIVAL -> "Survive " + Hud.formatTime(target);
                case AMMO -> "Collect " + target + " ammo";
                case BOSSES -> "Defeat " + target + (target == 1 ? " boss" : " bosses");
                case MAP -> "Explore " + target + "% of the map";
                default -> stat.name() + " " + target;
            };
        }
    }

    /** সব মিশন এখানে। নতুন ধাপ বা ধারা যোগ করতে শুধু এই তালিকা বদলান। */
    public static final List<Chain> CHAINS = List.of(
            new Chain(Stat.KILLS, new int[]{10, 30, 60, 100, 200}, new int[]{100, 200, 400, 700, 1500}),
            new Chain(Stat.SURVIVAL, new int[]{60, 180, 300, 600, 900}, new int[]{100, 250, 500, 1000, 2000}),
            new Chain(Stat.AMMO, new int[]{30, 80, 150, 300}, new int[]{100, 200, 400, 700}),
            new Chain(Stat.BOSSES, new int[]{1, 2, 3}, new int[]{500, 1000, 2000}),
            new Chain(Stat.MAP, new int[]{25, 50, 75, 100}, new int[]{100, 250, 500, 1000}));

    /** পর্দায় একবার দেখানোর বার্তা */
    public record Notice(boolean achievement, String title, String detail, int reward) {
    }

    /** HUD তে দেখানোর জন্য একটি চলমান মিশন */
    public record Active(Stat stat, String label, double value, int target, int reward, boolean finished) {

        public double ratio() {
            return finished ? 1 : Math.max(0, Math.min(1, value / target));
        }

        /** "4 / 10" ধরনের লেখা (সময় হলে 1:23 / 3:00, ম্যাপ হলে 37% / 50%) */
        public String progressText() {
            if (finished) {
                return "All done";
            }
            return switch (stat) {
                case SURVIVAL -> Hud.formatTime(value) + " / " + Hud.formatTime(target);
                case MAP -> (int) value + "% / " + target + "%";
                default -> (int) value + " / " + target;
            };
        }
    }

    private static final double CELL = 100;          // ম্যাপকে ১০০px এর ঘরে ভাগ করা
    private static final double STREAK_WINDOW = 5;   // সেকেন্ড

    private final double[] run = new double[Stat.values().length];
    private final int[] tier = new int[CHAINS.size()];
    private final boolean[] visited = new boolean[(int) Math.ceil(Config.LEVEL_WIDTH / CELL)];
    private final Deque<Double> recentKills = new ArrayDeque<>();
    private final Deque<Notice> notices = new ArrayDeque<>();

    private int bonusScore;
    private int missionsDone;
    private int badgesThisRun;
    private boolean committed = true;   // (নতুন খেলা শুরুর আগে জমানোর কিছু নেই)
    private double lastX = -1;

    public MissionTracker() {
        startRun();
    }

    /** নতুন খেলা: আগের খেলা (না জমানো থাকলে) মোটে জমা, তারপর সব শূন্য */
    public void startRun() {
        endRun();
        java.util.Arrays.fill(run, 0);
        java.util.Arrays.fill(tier, 0);
        java.util.Arrays.fill(visited, false);
        recentKills.clear();
        notices.clear();
        bonusScore = 0;
        missionsDone = 0;
        badgesThisRun = 0;
        lastX = -1;
        committed = false;
    }

    /** খেলা শেষ (বা বাতিল): এই খেলার সংখ্যা সারাজীবনের মোটে যোগ ও সেভ। বারবার ডাকলেও একবারই যোগ হয়। */
    public void endRun() {
        if (committed) {
            return;
        }
        committed = true;
        for (Stat s : Stat.values()) {
            if (s.cumulative) {
                Achievements.addLifetime(s, (int) run[s.ordinal()]);
            }
        }
        Achievements.flush();
    }

    // =========================== Game থেকে খবর ===========================
    public void onKill(Zombie.Type type, double time) {
        add(Stat.KILLS, 1);
        if (type == Zombie.Type.BRUTE) {
            add(Stat.TANKS, 1);
        }
        if (type == Zombie.Type.BOSS) {
            add(Stat.BOSSES, 1);
        }
        recentKills.addLast(time);
        while (!recentKills.isEmpty() && time - recentKills.peekFirst() > STREAK_WINDOW) {
            recentKills.removeFirst();
        }
        setMax(Stat.STREAK, recentKills.size());
        evaluate();
    }

    public void onAmmoCollected(int amount) {
        add(Stat.AMMO, amount);
        evaluate();
    }

    public void onCrateOpened() {
        add(Stat.CRATES, 1);
        evaluate();
    }

    public void onPlayerHurt() {
        run[Stat.CLEAN.ordinal()] = 0;
    }

    /** প্রতি ফ্রেমে: সময়, ওয়েভ, অস্ত্র, ম্যাপ-ঘোরা ও "আঘাতহীন সময়" হালনাগাদ */
    public void update(double dt, double time, int wave, int weaponsOwned, double playerCenterX) {
        run[Stat.SURVIVAL.ordinal()] = time;
        run[Stat.WAVE.ordinal()] = wave;
        run[Stat.WEAPONS.ordinal()] = weaponsOwned;
        run[Stat.CLEAN.ordinal()] += dt;
        markVisited(playerCenterX);
        evaluate();
    }

    // ম্যাপের যে ঘরে প্লেয়ার আছে (এবং আগের অবস্থান থেকে এখন পর্যন্ত পথের ঘরগুলো) "দেখা হয়েছে" ধরা হয়
    private void markVisited(double x) {
        double from = lastX < 0 ? x : lastX;
        int a = cellOf(Math.min(from, x));
        int b = cellOf(Math.max(from, x));
        for (int i = a; i <= b; i++) {
            visited[i] = true;
        }
        lastX = x;
        int count = 0;
        for (boolean v : visited) {
            if (v) {
                count++;
            }
        }
        run[Stat.MAP.ordinal()] = Math.floor(100.0 * count / visited.length);
    }

    private int cellOf(double x) {
        return Math.max(0, Math.min(visited.length - 1, (int) (x / CELL)));
    }

    // =========================== হিসাব ===========================
    private void add(Stat stat, double amount) {
        run[stat.ordinal()] += amount;
    }

    private void setMax(Stat stat, double value) {
        run[stat.ordinal()] = Math.max(run[stat.ordinal()], value);
    }

    public double value(Stat stat) {
        return run[stat.ordinal()];
    }

    /** মিশন ও ব্যাজ পরীক্ষা: লক্ষ্য ছুঁলেই বোনাস, বার্তা, আর (মিশনে) পরের ধাপ */
    private void evaluate() {
        for (int c = 0; c < CHAINS.size(); c++) {
            Chain chain = CHAINS.get(c);
            while (tier[c] < chain.targets().length && value(chain.stat()) >= chain.targets()[tier[c]]) {
                int reward = chain.rewards()[tier[c]];
                bonusScore += reward;
                missionsDone++;
                notices.add(new Notice(false, "MISSION COMPLETE", chain.label(chain.targets()[tier[c]]), reward));
                tier[c]++;
            }
        }
        for (Achievements.Def d : Achievements.LIST) {
            if (Achievements.isUnlocked(d.id())) {
                continue;
            }
            double current = d.lifetime() ? Achievements.lifetime(d.stat()) + value(d.stat()) : value(d.stat());
            if (current >= d.target() && Achievements.unlock(d.id())) {
                bonusScore += d.reward();
                badgesThisRun++;
                notices.add(new Notice(true, "ACHIEVEMENT UNLOCKED", d.title() + " - " + d.description(), d.reward()));
            }
        }
    }

    // =========================== দেখানোর জন্য ===========================
    public int getBonusScore() {
        return bonusScore;
    }

    public int getMissionsDone() {
        return missionsDone;
    }

    public int getBadgesThisRun() {
        return badgesThisRun;
    }

    /** পরের দেখানোর মতো বার্তা (না থাকলে null); নিলে তালিকা থেকে মুছে যায় */
    public Notice pollNotice() {
        return notices.poll();
    }

    /** প্রতিটি ধারার এখনকার মিশন (HUD এর জন্য) */
    public List<Active> activeMissions() {
        List<Active> list = new ArrayList<>();
        for (int c = 0; c < CHAINS.size(); c++) {
            Chain chain = CHAINS.get(c);
            if (tier[c] >= chain.targets().length) {
                int last = chain.targets().length - 1;
                list.add(new Active(chain.stat(), chain.label(chain.targets()[last]), chain.targets()[last],
                        chain.targets()[last], 0, true));
            } else {
                int target = chain.targets()[tier[c]];
                list.add(new Active(chain.stat(), chain.label(target), value(chain.stat()), target,
                        chain.rewards()[tier[c]], false));
            }
        }
        return list;
    }
}
