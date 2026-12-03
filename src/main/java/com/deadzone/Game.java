package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.ArcType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Game = খেলার ভেতরের সব নিয়ম (UI/মেনু ছাড়া): প্লেয়ার, জম্বি, গুলি, ammo, লুট, ওয়েভ, স্কোর।
 * Main শুধু বলে "এই ফ্রেমের জন্য update করো" ও "আঁকো"।
 */
public class Game {

    private static final Color BLOOD = Color.rgb(150, 20, 20);
    private static final Color SPARK = Color.rgb(255, 210, 90);
    private static final Color BRASS = Color.rgb(230, 180, 60);
    private static final Color ACID = Color.rgb(120, 220, 50);
    private static final Color DUST = Color.rgb(150, 125, 95);
    private static final Color SMOKE = Color.rgb(110, 105, 110);
    private static final double HIT_PAD = 4;           // গুলির সংঘর্ষে জম্বির হিটবক্স কতটা মোটা ধরা হয়
    private static final double SHAKE_DECAY = 2.4;     // কাঁপুনি কত দ্রুত থামে
    private static final double MAX_SHAKE_PIXELS = 14; // সবচেয়ে বড় কাঁপুনিতে সর্বোচ্চ কত পিক্সেল সরে

    private final SoundManager sound;
    private final Level endlessLevel = new Level(Config.LEVEL_WIDTH);
    private Level level = endlessLevel;      // কাম্পেইন স্টেজে স্টেজের নিজস্ব Level বসে

    // কাম্পেইন: null = Endless Survival (আগের মতো)। stage থাকলে সেটার সেটিং প্রযোজ্য।
    private Campaign.Stage stage;
    private boolean stageComplete;
    private final Camera camera = new Camera();
    private final Background background = new Background(Config.WIDTH, Config.HEIGHT);
    private final Player player = new Player(200, Level.GROUND_Y - Player.HEIGHT);
    private final Random random = new Random();
    private final MissionTracker missions = new MissionTracker();   // মিশন ও অ্যাচিভমেন্ট
    private final java.util.ArrayDeque<MissionTracker.Notice> noticeQueue = new java.util.ArrayDeque<>();
    private MissionTracker.Notice notice;        // এখন পর্দায় দেখানো বার্তা
    private double noticeTimer;
    private boolean showMissionPanel = true;

    private final List<Zombie> zombies = new ArrayList<>();
    private final List<double[]> blasts = new ArrayList<>();   // Exploder বিস্ফোরণের সারি {x, y, গভীরতা}
    private int blastDepth = 0;
    private static final double BLAST_RADIUS = 110;
    private static final int BLAST_PLAYER_DAMAGE = 25;
    private static final int BLAST_ZOMBIE_DAMAGE = 6;
    private static final int BLAST_CHAIN_DEPTH = 3;
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Spit> spits = new ArrayList<>();
    private final List<Corpse> corpses = new ArrayList<>();         // মরার অ্যানিমেশন চলছে এমন জম্বি (শুধু আঁকার জন্য)
    private final List<double[]> impactFlashes = new ArrayList<>(); // {x, y, বয়স, আকার} গুলি লাগার ক্ষণস্থায়ী ঝলক
    private final List<double[]> shockwaves = new ArrayList<>();   // {x, বয়স}
    private final List<Pickup> pickups = new ArrayList<>();
    private final List<LootBox> boxes = new ArrayList<>();
    private final Particle[] particles = new Particle[300];

    private Settings.Difficulty difficulty = Settings.Difficulty.NORMAL;

    // পরিসংখ্যান
    private double time;
    private int wave;
    private int kills;
    private int killScore;
    private int bestScore;
    private boolean over;

    // টাইমার
    private double spawnTimer;
    private double shotCooldown;
    private double shotBuffer;
    private double meleeCooldown;
    private double meleeFx;
    private double muzzleFlash;
    private double muzzleSize = 1;
    private double shake;          // কাঁপুনির মাত্রা (০ থেকে ১)
    private double hurtFlash;
    private double waveBanner;
    private double emergencyTimer;
    private double groanTimer;
    private double heartbeatTimer;
    private String toast = "";
    private double toastTimer;

    private LootBox promptBox;
    private double mouseWorldX;
    private double mouseWorldY;

    public Game(SoundManager sound) {
        this.sound = sound;
        for (int i = 0; i < particles.length; i++) {
            particles[i] = new Particle();
        }
        reset(Settings.getDifficulty(), 0);
    }

    /** নতুন খেলা শুরু */
    public void reset(Settings.Difficulty newDifficulty, int best) {
        recordRun();                    // আগের খেলা (বাকি থাকলে) প্রোফাইলে জমা, তারপর সব নতুন
        runRecorded = false;
        stage = null;
        level = endlessLevel;                // Endless: আগের ম্যাপ ও পরিবেশ
        background.setTheme(null);
        ambushes.clear();
        stageComplete = false;
        bossSpawned = false;
        goals = null;
        stageItems.clear();
        upgradeKits = 0;
        promptItem = null;
        runResult = null;
        difficulty = newDifficulty;
        bestScore = best;
        zombies.clear();
        blasts.clear();
        bullets.clear();
        spits.clear();
        corpses.clear();
        impactFlashes.clear();
        shockwaves.clear();
        pickups.clear();
        boxes.clear();
        for (Particle p : particles) {
            p.kill();
        }
        player.reset(200, Level.GROUND_Y - Player.HEIGHT);

        time = 0;
        wave = 1;
        kills = 0;
        killScore = 0;
        over = false;
        spawnTimer = 2.5;
        shotCooldown = 0;
        shotBuffer = 0;
        meleeCooldown = 0;
        meleeFx = 0;
        muzzleFlash = 0;
        shake = 0;
        hurtFlash = 0;
        waveBanner = 2.5;
        emergencyTimer = 0;
        groanTimer = 3;
        toast = "";
        toastTimer = 0;
        promptBox = null;

        missions.startRun();          // আগের খেলা (বাকি থাকলে) মোটে জমা; মিশন শূন্য থেকে
        noticeQueue.clear();
        notice = null;
        noticeTimer = 0;

        spawnBoxes(Config.START_BOXES);
        camera.snapTo(player, level.getWidth(), Config.WIDTH);
    }

    // =========================== getters (HUD এর জন্য) ===========================
    public Player getPlayer() {
        return player;
    }

    public double getTime() {
        return time;
    }

    public int getWave() {
        return wave;
    }

    /** পরের ওয়েভ শুরু হওয়া পর্যন্ত বাকি সময়; বিরতি না থাকলে ০। */
    public double getWaveCountdown() {
        double cycle = Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS;
        double elapsed = time % cycle;
        return elapsed >= Config.WAVE_SECONDS ? cycle - elapsed : 0;
    }

    public int getKills() {
        return kills;
    }

    /** স্কোর = জম্বি মারার পয়েন্ট + বেঁচে থাকা প্রতি সেকেন্ডের পয়েন্ট */
    public int getScore() {
        // Endless এর মিশন-বোনাস কাম্পেইনে ধরা হয় না (কাম্পেইনের নিজস্ব উদ্দেশ্য আছে)
        return killScore + (int) time * Config.SCORE_PER_SECOND + (stage == null ? missions.getBonusScore() : 0);
    }

    public int getBestScore() {
        return Math.max(bestScore, getScore());
    }

    public boolean isOver() {
        return over;
    }

    public double getWaveBanner() {
        return waveBanner;
    }

    public String getToast() {
        return toastTimer > 0 ? toast : "";
    }

    private static boolean isBossWaveNumber(int w) {
        return w > 1 && w % Config.BOSS_EVERY_WAVES == 0;
    }

    /** এখন বস-ওয়েভ চলছে? (ব্যানারে "BOSS" দেখাতে) */
    public boolean isBossWave() {
        return stage == null && isBossWaveNumber(wave);
    }

    /** জীবিত বস (না থাকলে null) — HUD এর বড় স্বাস্থ্য-বারের জন্য */
    public Zombie getBoss() {
        for (Zombie z : zombies) {
            if (z.isBoss()) {
                return z;
            }
        }
        return null;
    }

    public double getHurtFlash() {
        return hurtFlash;
    }

    public LootBox getPromptBox() {
        return promptBox;
    }

    public int getZombieCount() {
        return zombies.size();
    }

    public double getCameraX() {
        return camera.getX();
    }

    public Settings.Difficulty getDifficulty() {
        return difficulty;
    }

    // =========================== update ===========================
    public void update(double dt, Input input) {
        if (over || stageComplete) {
            return;
        }

        time = time + dt;
        double waveCycle = Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS;
        int newWave = baseWave() + (int) (time / waveCycle);
        if (newWave != wave) {
            wave = newWave;
            waveBanner = 2.5;
            sound.play("wave", 0.7);
            spawnBoxes(Config.BOXES_PER_WAVE);
            showToast("New supplies appeared!");
            if (stage == null && isBossWaveNumber(wave)) {      // কাম্পেইনে এলোমেলো boss নয়
                spawnBoss();
            }
        }

        mouseWorldX = input.getMouseX() + camera.getX();
        mouseWorldY = input.getMouseY();

        player.aimAt(mouseWorldX, mouseWorldY);   // আগে লক্ষ্য, তারপর চলা (মুখ ঠিক দিকে থাকে)
        player.update(dt, input, level);
        player.aimAt(mouseWorldX, mouseWorldY);

        updateCombat(dt, input);
        updateZombies(dt);
        separateZombies(dt);
        updateStageBoss();
        updateSpits(dt);
        updateBullets(dt);
        processBlasts();
        updatePickups(dt);
        updateStageItems(dt, input);          // generator E-key must be read before the crates see it
        updateBoxes(dt, input);
        updateSpawning(dt);
        updateAmbushes();
        updateEmergency(dt);
        updateMissions(dt);
        updateHeartbeat(dt);
        updateEffects(dt);

        camera.update(dt, player, level.getWidth(), Config.WIDTH);

        if (player.isDead()) {
            over = true;
            missions.endRun();          // এই খেলার সংখ্যা সারাজীবনের মোটে জমা ও সেভ
            recordRun();                // প্রোফাইল ও খেলার ইতিহাসে জমা
            sound.play("gameover", 0.9);
        } else if (stage != null && isStageGoalReached()) {
            // কাম্পেইন লক্ষ্য পূর্ণ (দরজায় পৌঁছানো বা সময় টেকা): স্টেজ শেষ (অগ্রগতি সেভ করে Main)
            stageComplete = true;
            missions.endRun();
            recordRun();
            sound.play("achievement", 0.8);
        }
    }

    // ---------- বসের ঘটনা, ভিড়ের ঠেলা, স্টেজের বস ----------
    private static final double STAGE_BOSS_ARRIVAL = 30;     // কাম্পেইনের শেষ স্টেজে বস আসে এত সেকেন্ড পর
    private boolean bossSpawned;

    private void handleBossEvents(Zombie z) {
        if (z.takeRoar()) {                                    // নতুন ধাপে গর্জন
            sound.play("boss_roar", 1.0);
            addShake(0.6);
            hurtFlash = Math.max(hurtFlash, 0.15);
            showToast("THE WARDEN ENRAGES!  Phase " + z.getPhase() + " / 3");
        }
        if (z.takeSummon()) {
            summonMinions();
        }
        int volley = z.takeSpitVolley();
        for (int i = 0; i < volley; i++) {                     // তিনটি থুতু ছড়িয়ে (বামে, মাঝে, ডানে)
            double aimX = player.getCenterX() + (i - (volley - 1) / 2.0) * 150;
            spits.add(new Spit(z.getMouthX(), z.getMouthY(), aimX, player.getCenterY()));
        }
        if (volley > 0) {
            sound.playVaried("spit", 0.9);
            spawnBurst(z.getMouthX(), z.getMouthY(), 6, 140, ACID);
        }
    }

    // বস ডাকলে পর্দার দুই পাশ থেকে ছোট জম্বি আসে (মোট সংখ্যার সীমা মেনে)
    private void summonMinions() {
        int cap = (stage == null ? 28 : stage.zombieCap()) + 4;
        for (int i = 0; i < 3 && zombies.size() < cap; i++) {
            boolean right = (i % 2 == 0);
            double camX = camera.getX();
            double x = right ? camX + Config.WIDTH + 60 + i * 50 : camX - 100 - i * 50;
            x = Math.max(0, Math.min(level.getWidth() - 60, x));
            zombies.add(new Zombie(i == 1 ? Zombie.Type.RUNNER : Zombie.Type.WALKER, x, Level.GROUND_Y, 1.0, 1.0));
        }
        showToast("The Warden calls for help!");
        sound.playVaried("groan", 0.7);
    }

    // জম্বিরা একে অপরের ভেতর ঢুকে এক সারিতে জমে না যায় — খুব কাছাকাছি হলে ধীরে সরিয়ে দেয়
    private void separateZombies(double dt) {
        double push = 90 * dt;
        for (int i = 0; i < zombies.size(); i++) {
            Zombie a = zombies.get(i);
            if (a.isBoss()) {
                continue;
            }
            for (int j = i + 1; j < zombies.size(); j++) {
                Zombie b = zombies.get(j);
                if (b.isBoss() || Math.abs(a.getY() - b.getY()) > 40) {
                    continue;
                }
                double d = a.getCenterX() - b.getCenterX();
                double min = (a.getWidth() + b.getWidth()) * 0.45;
                if (Math.abs(d) < min) {
                    double s = (d >= 0 ? 1 : -1) * Math.min(push, (min - Math.abs(d)) / 2 + 0.01);
                    a.nudgeX(s);
                    b.nudgeX(-s);
                }
            }
        }
    }

    // কাম্পেইনের শেষ স্টেজ: কিছুক্ষণ টিকলে "The Warden" আসে
    private void updateStageBoss() {
        if (stage != null && stage.hasBossGoal() && !bossSpawned && time >= STAGE_BOSS_ARRIVAL) {
            bossSpawned = true;
            Zombie boss = new Zombie(Zombie.Type.BOSS, spawnX(), Level.GROUND_Y, 1.0, 1.5);
            boss.setAdvanced(true);
            zombies.add(boss);
            spawnBoxes(2);                                      // লড়াইয়ের জন্য বাড়তি রসদ
            sound.play("boss_roar", 1.0);
            addShake(0.7);
            showToast("THE WARDEN has arrived! Defeat it to finish the campaign.");
        }
    }

    /** শেষ-স্টেজে বস এসেছে কিনা (HUD এর লেখার জন্য) */
    public boolean isStageBossSpawned() {
        return bossSpawned;
    }

    /** বস আসতে আর কত সেকেন্ড (এসে গেলে ০) */
    public double getStageBossCountdown() {
        return bossSpawned ? 0 : Math.max(0, STAGE_BOSS_ARRIVAL - time);
    }

    // স্টেজ অনুযায়ী শুরুর অস্ত্র: ৩+ এ শটগান, ৫+ এ SMG, ৬ এ রাইফেল (গুলি সীমিতই, শুধু মজুদ ছোট)
    private void grantStageLoadout(int stageNumber) {
        if (stageNumber >= 3) {
            player.giveWeapon(WeaponType.SHOTGUN, 10);
        }
        if (stageNumber >= 5) {
            player.giveWeapon(WeaponType.SMG, 30);
        }
        if (stageNumber >= 6) {
            player.giveWeapon(WeaponType.RIFLE, 10);
        }
        player.switchTo(0);
    }

    // =========================== স্টেজের পরিবেশ: লক্ষ্য, ওত-পাতা জম্বি, লুট, আলো ===========================
    private final List<double[]> ambushes = new ArrayList<>();   // {x, Zombie.Type ordinal, count, triggered(0/1)}

    // =========================== স্টেজের উদ্দেশ্য ও জিনিসপত্র (কাম্পেইন) ===========================
    private StageGoals goals;                                   // null = Endless
    private final List<StageItem> stageItems = new ArrayList<>();
    private StageItem promptItem;                               // এখন E চাপলে চালু করা যায় এমন জেনারেটর
    private double exitLockToast;
    private int upgradeKits;

    public StageGoals getGoals() {
        return goals;
    }

    public List<StageItem> getStageItems() {
        return stageItems;
    }

    public StageItem getPromptItem() {
        return promptItem;
    }

    public boolean isExitOpen() {
        return level.isExitOpen();
    }

    public int getUpgradeKits() {
        return upgradeKits;
    }

    private boolean isStageGoalReached() {
        return goals.allDone() && player.getCenterX() >= level.getExitX() + 20;     // সব উদ্দেশ্য শেষ + দরজা ছুঁয়েছে
    }

    /** স্টেজ শেষে তারা: ১ = শেষ করেছেন · +১ স্বাস্থ্য ≥ ৫০ · +১ নির্দিষ্ট সময়ের (par) মধ্যে */
    public int getStageStars() {
        if (stage == null) {
            return 0;
        }
        return 1 + (player.getHealth() >= 50 ? 1 : 0) + (time <= stage.parSeconds() ? 1 : 0);
    }

    // ক্যাশ/চাবি গায়ে লাগলে তোলা; জেনারেটরে কাছে E চাপলে চালু; উদ্দেশ্য শেষ হলে বার্তা ও দরজা খোলা
    private void updateStageItems(double dt, Input input) {
        promptItem = null;
        if (stage == null || goals == null) {
            return;
        }
        double best = StageItem.ACTIVATE_RANGE;
        for (StageItem item : stageItems) {
            item.update(dt);
            if (item.isDone()) {
                continue;
            }
            if (item.getKind() == StageItem.Kind.GENERATOR) {
                double d = Math.abs(item.getCenterX() - player.getCenterX());
                if (item.inReach(player) && d < best) {
                    best = d;
                    promptItem = item;
                }
            } else if (item.touches(player)) {
                item.setDone();
                if (item.getKind() == StageItem.Kind.KEY) {
                    goals.add(StageGoals.Type.KEY, 1);
                    sound.play("key", 0.8);
                    showToast("You found the key!");
                } else {
                    goals.add(StageGoals.Type.COLLECT, 1);
                    sound.play("pickup_ammo", 0.8);
                    player.heal(8);
                    int pistol = player.addAmmo(AmmoType.PISTOL, 8);
                    missions.onAmmoCollected(pistol);
                    showToast("Supplies collected  (+" + player.scaledHeal(8) + " health, +" + player.scaledAmmo(8) + " ammo)");
                }
            }
        }
        if (promptItem != null && input.consumeInteract()) {
            promptItem.setDone();
            goals.add(StageGoals.Type.GENERATOR, 1);
            sound.play("generator_on", 0.9);
            addShake(0.25);
            showToast("Generator online!");
            promptItem = null;
        }

        goals.updateTime(time);
        int done;
        while ((done = goals.pollCompleted()) >= 0) {
            sound.play("mission", 0.8);
            showToast("Objective complete: " + goals.goals().get(done).label());
            if (goals.allDone() && !level.isExitOpen()) {
                level.setExitOpen(true);
                sound.play("door_open", 0.9);
                showToast("The EXIT is open! Reach the door.");
            }
        }
        // দরজা বন্ধ থাকতে ছুঁলে কারণ বলা
        exitLockToast = exitLockToast - dt;
        if (!goals.allDone() && player.getCenterX() >= level.getExitX() - 20 && exitLockToast <= 0) {
            exitLockToast = 3;
            showToast("Exit locked - " + goals.firstRemaining());
        }
    }

    // ম্যাপ জুড়ে উদ্দেশ্যের জিনিস বসানো (প্রতিবার একই জায়গা: seed স্টেজ নম্বরে)
    private void planStageItems(Campaign.Stage s) {
        stageItems.clear();
        Random plan = new Random(700L + s.number());
        double width = level.getWidth();
        for (StageGoals.Goal goal : s.goals()) {
            switch (goal.type()) {
                case COLLECT -> {                                   // প্রয়োজনের চেয়ে একটি বেশি ক্যাশ
                    int n = goal.target() + 1;
                    double seg = (width - 1800) / n;
                    for (int i = 0; i < n; i++) {
                        double lo = 900 + i * seg;
                        double[] p = level.randomSurfacePointIn(plan, 48, i % 2 == 1, lo, lo + seg);
                        stageItems.add(new StageItem(StageItem.Kind.CACHE, p[0] + 24, p[1]));
                    }
                }
                case KEY -> {                                       // লুকানো: উঁচু প্ল্যাটফর্মে, ম্যাপের শেষ দিকে
                    double[] p = level.randomSurfacePointIn(plan, 48, true, width * 0.5, width * 0.78);
                    stageItems.add(new StageItem(StageItem.Kind.KEY, p[0] + 24, p[1]));
                }
                case GENERATOR -> {                                 // সমান দূরত্বে, মাটিতে
                    int n = goal.target();
                    for (int i = 1; i <= n; i++) {
                        double cx = 900 + i * (width - 1800) / (n + 1);
                        double[] p = level.randomSurfacePointIn(plan, 72, false, cx - 160, cx + 160);
                        stageItems.add(new StageItem(StageItem.Kind.GENERATOR, p[0] + 36, Level.GROUND_Y));
                    }
                }
                default -> { }
            }
        }
    }

    // আপগ্রেড: Upgrade Kit থাকলে U চেপে বর্তমান অস্ত্র আরও ভালো (সর্বোচ্চ ৩ স্তর)
    private void tryUpgrade(Input input) {
        if (!input.consumeUpgrade()) {
            return;
        }
        WeaponState w = player.getWeapon();
        if (upgradeKits <= 0) {
            showToast("No Upgrade Kit. Find one in a supply box.");
        } else if (!w.canUpgrade()) {
            showToast(w.getType().label + " is fully upgraded.");
        } else {
            upgradeKits--;
            w.upgrade();
            sound.play("upgrade", 0.8);
            String[] what = {"", "Bigger magazine, faster reload", "Faster fire rate", "More damage"};
            showToast(w.getType().label + " upgraded to level " + w.getLevel() + ": " + what[w.getLevel()]);
        }
    }


    /** স্টেজের দরজার x (Endless এ -১) — HUD এর তীরের জন্য */
    public double getExitX() {
        return level.getExitX();
    }

    // প্লেয়ার কাছে এলে ওত-পাতা দল পর্দার বাইরে ডানদিক থেকে বেরোয়
    private void updateAmbushes() {
        for (double[] a : ambushes) {
            if (a[3] == 0 && player.getCenterX() >= a[0] - 700) {
                a[3] = 1;
                Zombie.Type type = Zombie.Type.values()[(int) a[1]];
                for (int i = 0; i < (int) a[2]; i++) {
                    double zx = Math.min(level.getWidth() - 100, Math.max(a[0], camera.getX() + Config.WIDTH + 80) + i * 70);
                    zombies.add(new Zombie(type, zx, Level.GROUND_Y, 1.0, 1.0));
                }
            }
        }
    }

    // স্টেজের রসদ: ম্যাপকে সমান ভাগ করে প্রতি ভাগে একটি ammo বাক্স, একটি-পর-একটি ভাগে লুকানো সাপ্লাই (উঁচুতে)
    private void planStageLoot(Campaign.Stage s) {
        boxes.clear();
        int segments = Math.max(3, Math.min(6, s.startBoxes()));       // স্টেজের startBoxes = ammo বাক্সের সংখ্যা
        double seg = (level.getWidth() - 900) / segments;          // শেষের ~৪০০px (দরজার কাছে) ফাঁকা
        Random plan = new Random(900L + s.number());
        for (int i = 0; i < segments; i++) {
            double lo = 500 + i * seg;
            double[] ammo = level.randomSurfacePointIn(plan, LootBox.WIDTH, false, lo, lo + seg);
            boxes.add(new LootBox(LootBox.Kind.AMMO_CRATE, ammo[0], ammo[1]));
            if (i % 2 == 1 && boxes.size() < Config.MAX_BOXES) {
                double[] hidden = level.randomSurfacePointIn(plan, LootBox.WIDTH, true, lo, lo + seg);
                boxes.add(new LootBox(LootBox.Kind.SUPPLY_BOX, hidden[0], hidden[1]));
            }
        }
    }

    /** স্টেজ অনুযায়ী পরিবেশের কণা: শুধু হিসাব + ছোট চৌকো (নতুন অবজেক্ট বা ছবি ছাড়া), প্রতি স্টেজে ২৪–৩০টি */
    private void drawStageParticles(GraphicsContext gc, StageTheme.Layout layout, double camX) {
        double w = Config.WIDTH;
        double h = Config.HEIGHT;
        for (int i = 0; i < 28; i++) {
            double seed = i * 37.7;
            double phase = (time * (0.5 + (i % 5) * 0.12) + seed) % 1000;
            double px = ((seed * 13.1 - camX * (0.3 + (i % 3) * 0.15) + Math.sin(phase * 0.9) * 22) % w + w) % w;
            switch (layout) {
                case FOREST -> {
                    if (i < 16) {                                          // জোনাকি: নরম জ্বলে-নেভে
                        double py = h * 0.35 + (i * 41.0 % (h * 0.5)) + Math.sin(phase * 1.3) * 14;
                        double a = 0.5 + 0.5 * Math.sin(time * 2.2 + i * 1.7);
                        gc.setFill(Color.rgb(190, 255, 110, 0.12 * a));
                        gc.fillRect(Math.round(px) - 2, Math.round(py) - 2, 5, 5);
                        gc.setFill(Color.rgb(230, 255, 150, 0.35 + 0.6 * a));
                        gc.fillRect(Math.round(px), Math.round(py), 2, 2);
                    } else {                                               // ঝরা পাতা
                        double py = (time * (22 + i % 4 * 6) + seed * 7) % (h * 0.85);
                        gc.setFill(Color.rgb(120, 90, 40, 0.7));
                        gc.fillRect(Math.round(px + Math.sin(py * 0.05) * 12), Math.round(py), 3, 2);
                    }
                }
                case HOSPITAL -> {                                         // ভাসমান ফ্যাকাশে ধুলোকণা
                    double py = (seed * 5 % (h * 0.75)) + Math.sin(phase) * 10 + 30;
                    gc.setFill(Color.rgb(210, 235, 225, 0.22 + 0.12 * Math.sin(time + i)));
                    gc.fillRect(Math.round(px), Math.round(py), i % 4 == 0 ? 3 : 2, i % 4 == 0 ? 3 : 2);
                }
                case TUNNEL -> {
                    if (i < 8) {                                           // ছাদ থেকে জলের ফোঁটা
                        double cycle = (time * 0.9 + i * 0.37) % 1.0;
                        double py = 30 + cycle * cycle * (Level.GROUND_Y - 30);
                        gc.setFill(Color.rgb(150, 190, 220, 0.6));
                        gc.fillRect(Math.round((i * 211.0 - camX * 0.5 + w * 4) % w), Math.round(py), 1, 3);
                    } else {                                               // সুড়ঙ্গের ঠান্ডা ধুলো
                        double py = (seed * 3 % (h * 0.7)) + 40 + Math.sin(phase) * 8;
                        gc.setFill(Color.rgb(160, 150, 190, 0.18));
                        gc.fillRect(Math.round(px), Math.round(py), 2, 2);
                    }
                }
                case FACTORY -> {                                          // উপরে ওঠা ফুলকি ও ছাই
                    double up = (time * (30 + i % 4 * 14) + seed * 3) % (h * 0.8);
                    double py = Level.GROUND_Y - up;
                    double fade = 1 - up / (h * 0.8);
                    gc.setFill(i % 3 == 0 ? Color.rgb(255, 210, 90, 0.9 * fade) : Color.rgb(255, 120, 40, 0.75 * fade));
                    gc.fillRect(Math.round(px + Math.sin(up * 0.06 + i) * 9), Math.round(py), 2, 2);
                }
                case ARENA -> {
                    if (i < 18) {                                          // ঝরে পড়া ছাই
                        double py = (time * (18 + i % 5 * 5) + seed * 9) % (h * 0.88);
                        gc.setFill(Color.rgb(170, 165, 165, 0.45));
                        gc.fillRect(Math.round(px + Math.sin(py * 0.04 + i) * 14), Math.round(py), i % 3 == 0 ? 3 : 2, 2);
                    } else {                                               // আগুনের লাল ফুলকি উপরে
                        double up = (time * (26 + i % 3 * 10) + seed * 5) % (h * 0.6);
                        gc.setFill(Color.rgb(255, 90, 40, 0.8 * (1 - up / (h * 0.6))));
                        gc.fillRect(Math.round(px), Math.round(Level.GROUND_Y - up), 2, 2);
                    }
                }
                default -> { }
            }
        }
    }

    // আলো ও পরিবেশ: রঙের আস্তরণ, হাসপাতাল/কারখানায় বাতির ঝিলিক, ভূগর্ভে অন্ধকার ও টর্চের আলো
    private void drawAtmosphere(GraphicsContext gc, double camX) {
        // ভাসমান ধুলো-ছাই: ৩৬টি কণা, প্রতি ফ্রেমে শুধু অবস্থান হিসাব (নতুন অবজেক্ট নয়), ক্যামেরার সাথে ধীরে সরে
        gc.setFill(Color.rgb(220, 200, 170, 0.28));
        for (int i = 0; i < 36; i++) {
            double sx = ((i * 97.0 + time * (6 + i % 5 * 2) - camX * (0.25 + (i % 4) * 0.1)) % Config.WIDTH + Config.WIDTH) % Config.WIDTH;
            double sy = (i * 53.0 % Config.HEIGHT * 0.8 + 20 + Math.sin(time * 0.7 + i) * 9 + time * 3 * (1 + i % 3)) % (Config.HEIGHT * 0.9);
            gc.fillRect(Math.round(sx), Math.round(sy), i % 3 == 0 ? 2 : 1, i % 3 == 0 ? 2 : 1);
        }
        StageTheme t = stage == null ? null : stage.theme();
        if (t == null) {
            return;
        }
        drawStageParticles(gc, t.layout(), camX);
        double alpha = t.tint().getOpacity();
        if (alpha > 0) {
            double flick = 0;
            if (t.flicker()) {                                        // বাতি মাঝে মাঝে ঝিলিক দেয়
                double n = Math.sin(time * 37) * Math.sin(time * 11.3);
                flick = n > 0.82 ? 0.28 : 0;
            }
            gc.setFill(Color.color(t.tint().getRed(), t.tint().getGreen(), t.tint().getBlue(), Math.min(1, alpha + flick)));
            gc.fillRect(0, 0, Config.WIDTH, Config.HEIGHT);
        }
        if (t.darkness() > 0) {                                       // অন্ধকার, প্লেয়ারের চারপাশে টর্চের আলো
            double px = player.getCenterX() - camX;
            double py = player.getCenterY();
            double radius = 230 + (muzzleFlash > 0 ? 90 : 0);          // গুলির আলোয় বেশি দেখা যায়
            gc.setFill(new RadialGradient(0, 0, px, py, radius, false, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.color(0, 0, 0, 0)),
                    new Stop(0.45, Color.color(0, 0, 0, t.darkness() * 0.25)),
                    new Stop(1, Color.color(0, 0, 0, t.darkness()))));
            gc.fillRect(0, 0, Config.WIDTH, Config.HEIGHT);
            // টর্চের আলোর শঙ্কু: লক্ষ্যের দিকে হালকা উষ্ণ রেখা (ধীরে কাঁপে)
            double beam = 0.07 + 0.015 * Math.sin(time * 9);
            gc.save();
            gc.translate(player.getMuzzleX() - camX, player.getMuzzleY());
            gc.rotate(Math.toDegrees(player.getAimAngle()));
            gc.setFill(Color.rgb(255, 235, 170, beam));
            gc.fillPolygon(new double[]{0, 260, 260}, new double[]{0, -60, 60}, 3);
            gc.setFill(Color.rgb(255, 245, 200, beam * 0.8));
            gc.fillPolygon(new double[]{0, 180, 180}, new double[]{0, -28, 28}, 3);
            gc.restore();
        }
    }

    // =========================== কাম্পেইন ===========================
    /** কাম্পেইন স্টেজে শুরুর ওয়েভ: stage.waveOffset অনুযায়ী (Endless এ ১) */
    private int baseWave() {
        return stage == null ? 1 : 1 + stage.waveOffset();
    }

    /** একটি কাম্পেইন স্টেজ শুরু। আগের খেলা (বাকি থাকলে) রেকর্ড হয়, তারপর স্টেজের সেটিং বসে। */
    public void startStage(Campaign.Stage newStage, Settings.Difficulty newDifficulty, int best) {
        reset(newDifficulty, best);
        stage = newStage;
        StageTheme theme = newStage.theme();
        level = new Level(newStage.levelWidth(), theme);       // স্টেজের নিজস্ব ম্যাপ
        background.setTheme(theme);                            // নিজস্ব পেছনের দৃশ্য, কুয়াশা, আলো
        wave = baseWave();
        goals = new StageGoals(newStage.goals());
        planStageItems(newStage);                              // চাবি, ক্যাশ, জেনারেটর
        planStageLoot(newStage);                               // রসদের জায়গা ম্যাপ জুড়ে
        grantStageLoadout(newStage.number());                  // স্টেজ অনুযায়ী অস্ত্র
        ambushes.clear();
        for (StageTheme.Ambush a : theme.ambushes()) {         // জম্বির ওত-পাতা জায়গা
            ambushes.add(new double[]{a.fraction() * (level.getWidth() - 700) + 400, a.type().ordinal(), a.count(), 0});
        }
        camera.snapTo(player, level.getWidth(), Config.WIDTH);
        waveBanner = 2.5;
    }

    public Campaign.Stage getStage() {
        return stage;
    }

    public boolean isStageComplete() {
        return stageComplete;
    }

    /** স্টেজের লক্ষ্যের অগ্রগতি ০..১ (Endless এ ০) */
    public double getStageProgress() {
        if (stage == null || goals == null) {
            return 0;
        }
        if (!goals.allDone()) {
            return goals.fraction();                                 // উদ্দেশ্যগুলোর অগ্রগতি
        }
        return Math.max(0, Math.min(1, player.getCenterX() / level.getExitX()));   // তারপর দরজার দিকে
    }

    // ---------- লড়াই: অস্ত্র বদল, reload, গুলি, হাতাহাতি ----------
    private void updateCombat(double dt, Input input) {
        tryUpgrade(input);
        int slot = input.consumeSlot();
        if (slot >= 0 && player.switchTo(slot)) {
            sound.play("click", 0.5);
        }
        if (input.consumeCycle() && player.cycleWeapon()) {
            sound.play("click", 0.5);
        }

        if (input.consumeReload() && player.startReload()) {
            ejectMagazine();
            sound.play("reload", 0.6);
        }
        if (player.tickReload(dt)) {
            sound.play("reload_done", 0.6);       // reload শেষের "খটাস"
        }

        shotCooldown = shotCooldown - dt;
        meleeCooldown = meleeCooldown - dt;
        meleeFx = meleeFx - dt;
        muzzleFlash = muzzleFlash - dt;

        // ক্লিক একটু আগে চাপলেও কাজ করে (buffer), তাই ধরা-ধরা লাগে না
        if (input.consumeShot()) {
            shotBuffer = 0.12;
        }
        // অটো অস্ত্র (SMG): ক্লিক ধরে রাখলে লাগাতার গুলি। ম্যাগাজিন খালি হলে আর জোর করে চলে না।
        // (অটো গুলি buffer এ জমে না: ক্লিক ছাড়লেই সঙ্গে সঙ্গে থামে, বাড়তি গুলি যায় না)
        WeaponState current = player.getWeapon();
        boolean autoFire = current.getType().isAutomatic() && input.shotHeld() && current.getMag() > 0;
        shotBuffer = shotBuffer - dt;
        if ((shotBuffer > 0 || autoFire) && !player.isReloading() && shotCooldown <= 0) {
            shotBuffer = 0;
            fire();
        }

        if (input.consumeMelee() && meleeCooldown <= 0) {
            melee();
        }
    }

    private void fire() {
        WeaponState weapon = player.getWeapon();
        WeaponType type = weapon.getType();
        WeaponType.Traits traits = type.traits;

        // ম্যাগাজিন খালি: গুলি চলে না
        if (weapon.getMag() <= 0) {
            sound.play("empty", 0.6);
            shotCooldown = 0.3;
            if (player.startReload()) {
                sound.play("reload", 0.6);
            } else {
                showToast("Out of ammo! Melee: F or Right-click");
            }
            return;
        }

        weapon.consumeOne();

        // ছড়ানো: লাগাতার গুলিতে (heat) অস্ত্র ঝুঁকে যায় — শুধু bloom থাকা অস্ত্রে (SMG)
        double spread = type.spread * (1 + traits.bloom * player.getHeat());
        for (int i = 0; i < type.pellets; i++) {
            double angle = player.getAimAngle() + (random.nextDouble() - 0.5) * 2 * spread;
            double life = type.range * (0.85 + random.nextDouble() * 0.3);
            Bullet bullet = new Bullet(player.getMuzzleX(), player.getMuzzleY(), angle,
                    type.bulletSpeed, weapon.damage(), life);
            bullet.setPierce(traits.pierce);
            bullets.add(bullet);
        }
        if (traits.bloom > 0) {
            player.addHeat(0.12);
        }

        shotCooldown = weapon.cooldown();
        muzzleFlash = 0.05 + 0.03 * traits.flash;
        muzzleSize = traits.flash * (0.85 + random.nextDouble() * 0.3);
        player.kick(traits.kick);                               // হাত ও শরীরের ধাক্কা
        addShake(traits.shake);                                 // ভারী অস্ত্রে বেশি ঝাঁকুনি
        sound.playVaried(type.shootSound, 0.6);
        boolean heavy = traits.kick >= 0.9;
        spawnBurst(player.getMuzzleX(), player.getMuzzleY(), heavy ? 5 : 3, 160, SPARK);
        ejectCasing(type.pellets > 1);

        // ম্যাগাজিন শেষ হলে (রিজার্ভ থাকলে) নিজে reload
        if (weapon.getMag() == 0 && player.startReload()) {
            ejectMagazine();
            sound.play("reload", 0.6);
        }
    }

    private void melee() {
        meleeCooldown = Config.MELEE_COOLDOWN;
        meleeFx = 0.18;
        player.startMelee();                       // হাত-শরীরের আঘাতের অ্যানিমেশন
        sound.play("melee", 0.7);

        boolean right = player.isFacingRight();
        double hitX = right ? player.getX() + Player.WIDTH : player.getX() - Config.MELEE_RANGE;
        double dir = right ? 1 : -1;

        for (int i = zombies.size() - 1; i >= 0; i--) {
            Zombie z = zombies.get(i);
            boolean touching = z.getX() < hitX + Config.MELEE_RANGE && z.getX() + z.getWidth() > hitX
                    && z.getY() < player.getY() + Player.HEIGHT && z.getY() + z.getHeight() > player.getY();
            if (touching) {
                damageZombie(z, Config.MELEE_DAMAGE, dir, 480, z.getCenterX(), z.getCenterY());
            }
        }
    }

    private void damageZombie(Zombie z, int damage, double dir, double knock, double hx, double hy) {
        boolean dead = z.hit(damage, dir, knock);
        bloodImpact(hx, hy, dir, dead);

        if (dead) {
            kills++;
            if (z.getType() == Zombie.Type.EXPLODER && blasts.size() < 16) {
                blasts.add(new double[]{z.getCenterX(), z.getCenterY(), blastDepth});
            }
            missions.onKill(z.getType(), time);
            if (goals != null) {
                goals.onKill(z.getType());
                if (z.isBoss()) {
                    goals.add(StageGoals.Type.BOSS, 1);
                }
            }
            killScore = killScore + z.getPoints();
            sound.play("death", 0.7);
            if (z.isBoss()) {
                bossDrops(z);
            } else {
                rollDrops(z);
            }
            if (corpses.size() < 24) {
                corpses.add(new Corpse(z, dir, z.isBoss() ? 1.1 : 0.7));   // পড়ে যাওয়ার অ্যানিমেশন
            }
            spawnSmoke(z.getCenterX(), z.getY() + z.getHeight() - 10, z.isBoss() ? 7 : 2);   // মরলে ধুলো-ধোঁয়া
            zombies.remove(z);
        } else {
            sound.playVaried("hit", 0.5);
        }
    }

    // ---------- জম্বি ----------
    private void updateZombies(double dt) {
        for (int i = zombies.size() - 1; i >= 0; i--) {
            Zombie z = zombies.get(i);
            z.update(dt, player, level);

            // অনেক পেছনে ফেলে এলে মুছে দিই (তালিকা ভরে যাওয়া ঠেকাতে); বস কখনো মোছা হয় না
            if (!z.isBoss() && Math.abs(z.getCenterX() - player.getCenterX()) > 1500) {
                zombies.remove(i);
                continue;
            }

            // Exploder: ফিউজ শেষ = নিজে মরে বিস্ফোরণ ঘটায় (মৃত্যুর পথেই, একবারই)
            if (z.takeBlast()) {
                damageZombie(z, z.getHealth(), 0, 0, z.getCenterX(), z.getCenterY());
                continue;
            }

            // স্পিটারের থুতু ছোড়ার মুহূর্ত
            if (z.takeSpit()) {
                spits.add(new Spit(z.getMouthX(), z.getMouthY(), player.getCenterX(), player.getCenterY()));
                sound.playVaried("spit", 0.7);
                spawnBurst(z.getMouthX(), z.getMouthY(), 4, 120, ACID);
            }

            // বসের লাফিয়ে নামা: মাটিতে শকওয়েভ
            handleBossEvents(z);
            if (z.takeShockwave()) {
                bossStomp(z);
            }

            if (z.overlapsEntity(player) && z.tryAttack()) {
                sound.playVaried("zombie_attack", 0.5);
                hurtPlayer(z.getDamage(), z.getCenterX());
            }
        }
    }

    /** প্লেয়ারকে আঘাত: ক্ষতি, শব্দ, লাল ঝলক, কাঁপুনি, ধাক্কা, রক্ত (নিরাপদ সময়ে কিছুই হয় না) */
    private boolean hurtPlayer(int rawDamage, double sourceX) {
        int dmg = (int) Math.max(1, Math.round(rawDamage * difficulty.damageMultiplier));
        if (!player.takeDamage(dmg)) {
            return false;
        }
        sound.play("hurt", 0.9);
        missions.onPlayerHurt();
        hurtFlash = 0.3;
        addShake(Math.min(1.0, 0.45 + dmg * 0.03));   // আঘাত যত বেশি, কাঁপুনি তত বেশি
        double away = player.getCenterX() >= sourceX ? 1 : -1;
        player.knockback(away);
        spawnBurst(player.getCenterX(), player.getCenterY(), 9, 200, BLOOD);
        return true;
    }

    // বসের স্টম্প: মাটি কাঁপে, ধুলো ওড়ে; প্লেয়ার মাটিতে ও কাছে থাকলে আঘাত (লাফ দিলে বাঁচা যায়)
    private void bossStomp(Zombie boss) {
        sound.play("boss_stomp", 1.0);
        addShake(0.75);
        double range = boss.isBoss() ? Config.BOSS_STOMP_RANGE : 150;       // ট্যাংকের থাবড়ার ঢেউ ছোট
        shockwaves.add(new double[]{boss.getCenterX(), 0, range});
        for (int i = 0; i < 14; i++) {
            spawnBurst(boss.getCenterX() + (random.nextDouble() - 0.5) * 160, Level.GROUND_Y - 4, 1, 220, DUST);
        }
        double dist = Math.abs(player.getCenterX() - boss.getCenterX());
        if (player.isOnGround() && dist < range) {
            hurtPlayer((int) Math.round(boss.getDamage() * (boss.isBoss() ? 0.6 : 0.5)), boss.getCenterX());
        }
    }

    private void updateSpits(double dt) {
        for (int i = spits.size() - 1; i >= 0; i--) {
            Spit s = spits.get(i);
            s.update(dt);

            boolean gone = s.isExpired();
            if (!gone && s.hitsEntity(player)) {
                hurtPlayer(Config.SPIT_DAMAGE, s.getX() - 1);
                spawnBurst(s.getX(), s.getY(), 8, 180, ACID);
                gone = true;
            }
            if (!gone) {
                for (Block block : level.getBlocks()) {
                    if (s.hitsBlock(block)) {
                        spawnBurst(s.getX(), s.getY(), 6, 150, ACID);
                        gone = true;
                        break;
                    }
                }
            }
            if (gone) {
                spits.remove(i);
            }
        }

        for (int i = shockwaves.size() - 1; i >= 0; i--) {
            shockwaves.get(i)[1] += dt;
            if (shockwaves.get(i)[1] > 0.5) {
                shockwaves.remove(i);
            }
        }
    }

    private void updateSpawning(double dt) {
        boolean waveIntermission = getWaveCountdown() > 0;
        if (!waveIntermission) {
            spawnTimer = spawnTimer - dt;
        }
        int maxAlive = Math.min(stage == null ? 28 : stage.zombieCap(), 4 + 2 * wave);
        if (getBoss() != null) {
            maxAlive = Math.min(maxAlive, Config.BOSS_MINION_LIMIT);   // বস থাকলে ভিড় কম: বসই মূল লড়াই
        }

        if (!waveIntermission && spawnTimer <= 0) {
            double interval = Math.max(0.6, 3.2 - 0.2 * (wave - 1)) * difficulty.spawnIntervalMultiplier
                    * (stage == null ? 1.0 : stage.spawnMult());
            spawnTimer = interval * (0.7 + random.nextDouble() * 0.6);
            if (zombies.size() < maxAlive) {
                spawnZombie();
            }
        }

        groanTimer = groanTimer - dt;
        if (groanTimer <= 0) {
            if (!zombies.isEmpty()) {
                sound.playVaried("groan", 0.3);
            }
            groanTimer = 2.5 + random.nextDouble() * 3;
        }
    }

    // ওয়েভ বাড়লে কঠিন জম্বি আসার ওজন (weight) বাড়ে
    // স্পিটার: ওয়েভ ৩ থেকে, সর্বোচ্চ ৩ জন একসাথে। ট্যাংক (BRUTE): ওয়েভ ৪ থেকে, সর্বোচ্চ ৩ জন।
    // বস থাকলে শুধু সাধারণ ও রানার আসে — ভিড়ে বসের লড়াই ঘেঁটে না যায়।
    private void spawnZombie() {
        boolean bossAlive = getBoss() != null;
        int spitters = countAlive(Zombie.Type.SPITTER);
        int brutes = countAlive(Zombie.Type.BRUTE);

        int walkerW = 100;
        int runnerW = wave >= 2 ? Math.min(60, 12 * (wave - 1)) : 0;
        int spitterW = wave >= 3 && !bossAlive && spitters < Math.min(3, 1 + (wave - 3) / 3)
                ? Math.min(35, 9 * (wave - 2)) : 0;
        int bruteW = wave >= 4 && !bossAlive && brutes < Math.min(3, 1 + (wave - 4) / 3)
                ? Math.min(30, 6 * (wave - 3)) : 0;
        // নতুন ধরন (Endless এ, ওয়েভ ৬ থেকে ধাপে ধাপে; কাম্পেইন স্টেজ অপরিবর্তিত)। এই ওজন ০ থাকলে আগের র‍্যান্ডম ডাকই চলে।
        boolean endless = stage == null && !bossAlive;
        int crawlerW = endless && wave >= 6 ? Math.min(25, 5 * (wave - 5)) : 0;
        int armoredW = endless && wave >= 7 && countAlive(Zombie.Type.ARMORED) < 2 ? Math.min(15, 4 * (wave - 6)) : 0;
        int exploderW = endless && wave >= 8 && countAlive(Zombie.Type.EXPLODER) < 3 ? Math.min(15, 3 * (wave - 7)) : 0;
        int stalkerW = endless && wave >= 9 && countAlive(Zombie.Type.STALKER) < 2 ? Math.min(15, 3 * (wave - 8)) : 0;
        int extraW = crawlerW + armoredW + exploderW + stalkerW;
        int roll = random.nextInt(walkerW + runnerW + spitterW + bruteW + extraW);

        Zombie.Type type = Zombie.Type.WALKER;
        int extraRoll = roll - (walkerW + runnerW + spitterW + bruteW);
        if (extraRoll >= 0) {
            if (extraRoll < crawlerW) {
                type = Zombie.Type.CRAWLER;
            } else if (extraRoll < crawlerW + armoredW) {
                type = Zombie.Type.ARMORED;
            } else if (extraRoll < crawlerW + armoredW + exploderW) {
                type = Zombie.Type.EXPLODER;
            } else {
                type = Zombie.Type.STALKER;
            }
        } else if (roll >= walkerW + runnerW + spitterW) {
            type = Zombie.Type.BRUTE;
        } else if (roll >= walkerW + runnerW) {
            type = Zombie.Type.SPITTER;
        } else if (roll >= walkerW) {
            type = Zombie.Type.RUNNER;
        }

        double speedMultiplier = Math.min(1.6, 1 + 0.04 * (wave - 1));
        double healthMultiplier = Math.min(1.8, 1 + 0.05 * (wave - 1));
        zombies.add(new Zombie(type, spawnX(), Level.GROUND_Y, speedMultiplier, healthMultiplier));
    }

    private int countAlive(Zombie.Type type) {
        int n = 0;
        for (Zombie z : zombies) {
            if (z.getType() == type) {
                n++;
            }
        }
        return n;
    }

    // পর্দার ঠিক বাইরে বাম বা ডান দিকে জন্ম
    private double spawnX() {
        double camX = camera.getX();
        boolean fromRight = random.nextBoolean();
        double x = fromRight ? camX + Config.WIDTH + 60 + random.nextDouble() * 80
                : camX - 100 - random.nextDouble() * 80;
        if (x < 0 || x > level.getWidth() - 100) {   // জগতের কিনারা: উল্টো দিক
            x = fromRight ? camX - 120 : camX + Config.WIDTH + 80;
        }
        return Math.max(0, Math.min(level.getWidth() - 100, x));
    }

    /** বস আনা: প্রতিবার আগের চেয়ে বেশি স্বাস্থ্য। সাথে বাড়তি রসদের বাক্স (লড়াইয়ের জন্য গুলি লাগবে)। */
    private void spawnBoss() {
        if (getBoss() != null) {
            return;
        }
        int bossNumber = wave / Config.BOSS_EVERY_WAVES;
        double health = 1 + Config.BOSS_HEALTH_GROWTH * (bossNumber - 1);
        zombies.add(new Zombie(Zombie.Type.BOSS, spawnX(), Level.GROUND_Y, 1.0, health));
        spawnBoxes(2);
        sound.play("boss_roar", 1.0);
        addShake(0.5);
        showToast("BOSS ZOMBIE incoming! Extra supplies dropped.");
    }

    // ---------- গুলি ----------
    /** Exploder বিস্ফোরণ: প্লেয়ার ও কাছের জম্বির ক্ষতি; শৃঙ্খল সর্বোচ্চ ৩ ধাপ, সারি দিয়ে চলে (রিকার্সন নেই) */
    private void processBlasts() {
        int guard = 0;
        while (!blasts.isEmpty() && guard++ < 16) {
            double[] b = blasts.remove(0);
            int depth = (int) b[2];
            sound.play("boss_stomp", 0.7);
            addShake(0.6);
            spawnBurst(b[0], b[1], 18, 260, Color.rgb(255, 160, 40));
            spawnSmoke(b[0], b[1], 6);
            if (Math.hypot(player.getCenterX() - b[0], player.getCenterY() - b[1]) < BLAST_RADIUS) {
                hurtPlayer(BLAST_PLAYER_DAMAGE, b[0]);
            }
            if (depth < BLAST_CHAIN_DEPTH) {
                blastDepth = depth + 1;
                for (Zombie z : new ArrayList<>(zombies)) {
                    if (zombies.contains(z) && Math.hypot(z.getCenterX() - b[0], z.getCenterY() - b[1]) < BLAST_RADIUS) {
                        damageZombie(z, BLAST_ZOMBIE_DAMAGE, z.getCenterX() >= b[0] ? 1 : -1, 200, z.getCenterX(), z.getCenterY());
                    }
                }
                blastDepth = 0;
            }
        }
        blasts.clear();
    }

    private void updateBullets(double dt) {
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.update(dt);

            if (b.isExpired()) {
                bullets.remove(i);
                continue;
            }

            // এই ফ্রেমের পথে সবচেয়ে কাছের জিনিসটি খুঁজি (দেয়াল বা জম্বি), যেটা আগে লাগে সেটাই
            double wallT = -1;
            for (Block block : level.getBlocks()) {
                double t = b.sweepBlock(block);
                if (t >= 0 && (wallT < 0 || t < wallT)) {
                    wallT = t;
                }
            }

            // জম্বিতে লাগা: যেটা আগে লাগে সেটা আগে। ভেদ-করা গুলি (Rifle) একই ফ্রেমে একাধিক জম্বিকে লাগতে পারে,
            // কিন্তু একই জম্বিকে দুবার নয়, আর দেয়ালের পেছনের কাউকে নয়।
            boolean bulletAlive = true;
            while (bulletAlive) {
                Zombie target = null;
                double zombieT = -1;
                for (Zombie z : zombies) {
                    if (b.hasHit(z)) {
                        continue;
                    }
                    // গুলির আকারের জন্য হিটবক্স সামান্য মোটা (৪px) — ফসকে যাওয়ার অনুভূতি কমে
                    double t = b.sweepHit(z.getX(), z.getY(), z.getWidth(), z.getHeight(), HIT_PAD);
                    if (t >= 0 && (zombieT < 0 || t < zombieT)) {
                        zombieT = t;
                        target = z;
                    }
                }
                if (target == null || (wallT >= 0 && zombieT > wallT)) {
                    break;
                }
                // লাগার ঠিক জায়গায় রক্ত, গুলির দিকে ছিটকে
                double dir = Math.signum(b.getVx());
                damageZombie(target, b.getDamage(), dir, 240, b.pointX(zombieT), b.pointY(zombieT));
                bulletAlive = b.registerHit(target);
            }

            if (!bulletAlive) {
                bullets.remove(i);
            } else if (wallT >= 0) {
                // দেয়াল/বাক্সে লাগলে স্ফুলিঙ্গ দিয়ে শেষ
                wallImpact(b.pointX(wallT), b.pointY(wallT), Math.atan2(b.getVy(), b.getVx()));
                bullets.remove(i);
            }
        }
    }

    // ---------- ড্রপ ও পিকআপ ----------
    private void rollDrops(Zombie z) {
        double ammoChance;
        double healthChance;
        double weaponChance = 0;
        switch (z.getType()) {
            case RUNNER -> {
                ammoChance = Config.DROP_AMMO_RUNNER;
                healthChance = Config.DROP_HEALTH_RUNNER;
            }
            case BRUTE, BOSS -> {
                ammoChance = Config.DROP_AMMO_BRUTE;
                healthChance = Config.DROP_HEALTH_BRUTE;
                weaponChance = Config.DROP_WEAPON_BRUTE;
            }
            case SPITTER -> {
                ammoChance = Config.DROP_AMMO_SPITTER;
                healthChance = Config.DROP_HEALTH_SPITTER;
                weaponChance = Config.DROP_WEAPON_SPITTER;
            }
            default -> {
                ammoChance = Config.DROP_AMMO_WALKER;
                healthChance = Config.DROP_HEALTH_WALKER;
            }
        }
        ammoChance = ammoChance * difficulty.dropMultiplier;
        healthChance = healthChance * difficulty.dropMultiplier;
        weaponChance = weaponChance * difficulty.dropMultiplier;

        if (random.nextDouble() < ammoChance) {
            AmmoType type = randomOwnedAmmo();
            spawnPickup(Pickup.Kind.ofAmmo(type), dropAmount(type), z.getCenterX(), z.getCenterY());
        } else if (random.nextDouble() < healthChance) {
            spawnPickup(Pickup.Kind.HEALTH, 20, z.getCenterX(), z.getCenterY());
        }

        if (z.getType() == Zombie.Type.BRUTE && random.nextDouble() < 0.15 * difficulty.dropMultiplier) {
            spawnPickup(Pickup.Kind.ARMOR, 1, z.getCenterX(), z.getCenterY());
        }

        // বিরল: নতুন অস্ত্র (শুধু যেটা এখনো নেই এবং ওয়েভ উপযুক্ত)
        if (weaponChance > 0 && random.nextDouble() < weaponChance) {
            WeaponType w = randomFindableWeapon();
            if (w != null) {
                spawnPickup(Pickup.Kind.ofWeapon(w), 1, z.getCenterX(), z.getCenterY());
            }
        }
    }

    /** প্লেয়ারের কাছে থাকা অস্ত্রগুলোর ammo ধরনের মধ্যে একটি বেছে নেয়। পিস্তলের ammo বেশি আসে। */
    private AmmoType randomOwnedAmmo() {
        int[] weight = new int[AmmoType.values().length];
        int total = 0;
        for (int i = 0; i < player.getWeaponCount(); i++) {
            WeaponState w = player.getWeaponSlot(i);
            if (w.isOwned()) {
                AmmoType t = w.getType().ammoType;
                if (weight[t.ordinal()] == 0) {
                    weight[t.ordinal()] = t == AmmoType.PISTOL ? 3 : (t == AmmoType.RIFLE ? 1 : 2);
                    total = total + weight[t.ordinal()];
                }
            }
        }
        int roll = random.nextInt(total);
        for (AmmoType t : AmmoType.values()) {
            roll = roll - weight[t.ordinal()];
            if (roll < 0) {
                return t;
            }
        }
        return AmmoType.PISTOL;
    }

    private int dropAmount(AmmoType type) {
        return type.dropMin + random.nextInt(type.dropMax - type.dropMin + 1);
    }

    private int crateAmount(AmmoType type) {
        int base = type.crateMin + random.nextInt(type.crateMax - type.crateMin + 1);
        return Math.max(1, (int) Math.round(base * difficulty.dropMultiplier));       // কঠিনতা অনুযায়ী (Easy বেশি, Hard কম)
    }

    /**
     * এখনো-নেই, মাটিতে পড়ে-নেই এবং এই ওয়েভে আসার উপযুক্ত অস্ত্রগুলোর একটি (ওজন অনুযায়ী)। না থাকলে null।
     */
    private WeaponType randomFindableWeapon() {
        int total = 0;
        for (WeaponType t : WeaponType.values()) {
            total = total + weaponWeight(t);
        }
        if (total == 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (WeaponType t : WeaponType.values()) {
            roll = roll - weaponWeight(t);
            if (roll < 0) {
                return t;
            }
        }
        return null;
    }

    private int weaponWeight(WeaponType t) {
        if (!t.isFindable() || player.getWeaponSlot(t.slot()).isOwned() || t.traits.minWave > wave) {
            return 0;
        }
        for (Pickup p : pickups) {
            if (p.getKind().weapon == t) {
                return 0;     // একই অস্ত্র আগেই মাটিতে পড়ে আছে
            }
        }
        return t.traits.dropWeight;
    }

    // বস মরলে নিশ্চিত পুরস্কার: স্বাস্থ্য, প্রতিটি অস্ত্রের ammo, আর (সম্ভব হলে) একটি নতুন অস্ত্র
    private void bossDrops(Zombie boss) {
        double cx = boss.getCenterX();
        double cy = boss.getCenterY();
        spawnPickup(Pickup.Kind.HEALTH, 40, cx, cy);
        spawnPickup(Pickup.Kind.UPGRADE_KIT, 1, cx, cy);
        spawnPickup(Pickup.Kind.ARMOR, 1, cx, cy);
        spawnPickup(Pickup.Kind.AMMO_PISTOL, 14, cx, cy);
        spawnPickup(Pickup.Kind.AMMO_PISTOL, 12, cx, cy);
        for (int i = 0; i < player.getWeaponCount(); i++) {
            WeaponState w = player.getWeaponSlot(i);
            AmmoType t = w.getType().ammoType;
            if (w.isOwned() && t != AmmoType.PISTOL) {
                spawnPickup(Pickup.Kind.ofAmmo(t), t.dropMax, cx, cy);
            }
        }
        WeaponType reward = randomFindableWeapon();
        if (reward != null) {
            spawnPickup(Pickup.Kind.ofWeapon(reward), 1, cx, cy);
        }
        spawnBurst(cx, cy, 40, 340, BLOOD);
        addShake(0.6);
        showToast("BOSS DEFEATED!  +500");
    }

    private void spawnPickup(Pickup.Kind kind, int amount, double x, double y) {
        pickups.add(new Pickup(kind, amount, x, y, (random.nextDouble() - 0.5) * 300, -250 - random.nextDouble() * 150));
    }

    private void updatePickups(double dt) {
        for (int i = pickups.size() - 1; i >= 0; i--) {
            Pickup p = pickups.get(i);
            p.update(dt, level);

            if (p.isExpired()) {
                pickups.remove(i);
            } else if (p.overlapsEntity(player) && collect(p)) {
                sound.play(pickupSound(p.getKind()), 0.7);
                pickups.remove(i);
            }
        }
    }

    // পিকআপের ধরন অনুযায়ী আলাদা শব্দ
    private static String pickupSound(Pickup.Kind kind) {
        if (kind == Pickup.Kind.HEALTH) {
            return "pickup_health";
        }
        if (kind == Pickup.Kind.ADRENALINE) {
            return "pickup_health";
        }
        return kind.isWeapon() || kind == Pickup.Kind.ARMOR || kind == Pickup.Kind.UPGRADE_KIT ? "pickup_weapon" : "pickup_ammo";
    }

    /** আইটেম তোলা: কাজে না লাগলে (যেমন স্বাস্থ্য বা ammo পূর্ণ) false, মাটিতেই থাকে */
    private boolean collect(Pickup p) {
        Pickup.Kind kind = p.getKind();

        if (kind == Pickup.Kind.HEALTH) {
            if (player.getHealth() >= Config.PLAYER_MAX_HEALTH) {
                return false;
            }
            player.heal(p.getAmount());
            showToast("+" + player.scaledHeal(p.getAmount()) + " Health");
            return true;
        }

        if (kind == Pickup.Kind.ARMOR) {
            int added = player.addArmor(25);
            if (added == 0) {
                return false;                         // বর্ম পূর্ণ: মাটিতেই থাকে
            }
            showToast("+" + added + " Armor");
            return true;
        }
        if (kind == Pickup.Kind.ADRENALINE) {
            player.addAdrenaline(10);
            showToast("Adrenaline! Run faster for 10 seconds");
            return true;
        }
        if (kind == Pickup.Kind.UPGRADE_KIT) {
            upgradeKits++;
            showToast("Upgrade Kit!  Press U to upgrade your weapon");
            return true;
        }

        if (kind.isAmmo()) {
            int added = player.addAmmo(kind.ammo, p.getAmount());
            if (added == 0) {
                return false;                       // রিজার্ভ পূর্ণ: মাটিতেই থাকে, ammo অসীম হয় না
            }
            missions.onAmmoCollected(added);
            showToast("+" + added + " " + kind.ammo.label);
            return true;
        }

        if (kind.isWeapon()) {
            WeaponType w = kind.weapon;
            int before = player.getAmmo(w.ammoType);
            boolean fresh = player.giveWeapon(w, w.traits.pickupReserve);
            int added = player.getAmmo(w.ammoType) - before;
            missions.onAmmoCollected(added);
            if (fresh) {
                showToast(w.label + " acquired!  (Press " + (w.slot() + 1) + " to switch)");
                return true;
            }
            if (added == 0) {
                return false;
            }
            showToast("+" + added + " " + w.ammoType.label);
            return true;
        }
        return false;
    }

    // ---------- লুট বাক্স ----------
    private void updateBoxes(double dt, Input input) {
        promptBox = null;
        double best = Config.BOX_INTERACT_RANGE;

        for (LootBox box : boxes) {
            box.update(dt);
            if (box.isOpened()) {
                continue;
            }
            double dx = Math.abs(box.getCenterX() - player.getCenterX());
            double dy = Math.abs(box.getCenterY() - player.getCenterY());
            if (dx < best && dy < 90) {
                best = dx;
                promptBox = box;
            }
        }

        if (promptItem != null) {
            promptBox = null;
        }
        if (input.consumeInteract() && promptBox != null) {
            openBox(promptBox);
        }
    }

    private void openBox(LootBox box) {
        box.open();
        missions.onCrateOpened();
        sound.play("crate", 0.8);
        double cx = box.getCenterX();
        double cy = box.getY();

        if (box.getKind() == LootBox.Kind.AMMO_CRATE) {
            // ammo বাক্স: যে অস্ত্রগুলো আছে সেগুলোর ammo (পিস্তলের সবসময়)
            spawnPickup(Pickup.Kind.AMMO_PISTOL, crateAmount(AmmoType.PISTOL), cx, cy);
            boolean[] given = new boolean[AmmoType.values().length];
            given[AmmoType.PISTOL.ordinal()] = true;
            for (int i = 0; i < player.getWeaponCount(); i++) {
                WeaponState w = player.getWeaponSlot(i);
                AmmoType t = w.getType().ammoType;
                if (w.isOwned() && !given[t.ordinal()]) {
                    given[t.ordinal()] = true;        // একই ধরন (যেমন SMG ও পিস্তলের 9mm) দুবার নয়
                    spawnPickup(Pickup.Kind.ofAmmo(t), crateAmount(t), cx, cy);
                }
            }
            if (random.nextInt(100) < 25) {
                spawnPickup(Pickup.Kind.HEALTH, 25, cx, cy);
            }
            if (random.nextInt(100) < 12) {
                spawnPickup(Pickup.Kind.ARMOR, 1, cx, cy);
            }
            if (random.nextInt(100) < 10) {
                spawnPickup(Pickup.Kind.ADRENALINE, 1, cx, cy);
            }
        } else {
            // লুকানো সাপ্লাই বাক্স: স্বাস্থ্য + ammo + (সুযোগ থাকলে) নতুন অস্ত্র, নইলে বাড়তি ammo
            spawnPickup(Pickup.Kind.HEALTH, 35, cx, cy);
            if (random.nextInt(100) < 35) {
                spawnPickup(Pickup.Kind.UPGRADE_KIT, 1, cx, cy);          // আপগ্রেড কিট (বিরল)
            }
            spawnPickup(Pickup.Kind.AMMO_PISTOL, 10, cx, cy);
            WeaponType found = random.nextDouble() < Config.SUPPLY_WEAPON_CHANCE ? randomFindableWeapon() : null;
            if (found != null) {
                spawnPickup(Pickup.Kind.ofWeapon(found), 1, cx, cy);
            } else {
                AmmoType extra = randomOwnedAmmo();
                spawnPickup(Pickup.Kind.ofAmmo(extra), extra == AmmoType.PISTOL ? 10 : crateAmount(extra), cx, cy);
            }
        }
    }

    /** নতুন বাক্স বসানো (খোলা বাক্সগুলো সরিয়ে; একসাথে MAX_BOXES এর বেশি নয়) */
    private void spawnBoxes(int count) {
        boxes.removeIf(LootBox::isOpened);

        for (int n = 0; n < count && boxes.size() < Config.MAX_BOXES; n++) {
            boolean supply = random.nextDouble() < Config.SUPPLY_BOX_CHANCE;
            LootBox.Kind kind = supply ? LootBox.Kind.SUPPLY_BOX : LootBox.Kind.AMMO_CRATE;

            for (int tries = 0; tries < 12; tries++) {
                double[] spot = level.randomSurfacePoint(random, LootBox.WIDTH, supply);
                boolean crowded = false;
                for (LootBox other : boxes) {
                    if (Math.abs(other.getX() - spot[0]) < 150) {
                        crowded = true;
                        break;
                    }
                }
                if (!crowded) {
                    boxes.add(new LootBox(kind, spot[0], spot[1]));
                    break;
                }
            }
        }
    }

    // গুলি একদম শেষ হলে এবং আশেপাশে কিছু না থাকলে, কিছুক্ষণ পর কাছেই একটি জরুরি ammo বাক্স
    private void updateEmergency(double dt) {
        boolean ammoOnField = false;
        for (Pickup p : pickups) {
            if (p.getKind().isAmmo()) {
                ammoOnField = true;
                break;
            }
        }

        if (player.totalAmmo() == 0 && !ammoOnField) {
            emergencyTimer = emergencyTimer + dt;
            if (emergencyTimer >= Config.EMERGENCY_SECONDS) {
                emergencyTimer = 0;                       // ২২ সেকেন্ডের টাইমার আগের মতোই
                if (!hasUnopenedEmergencyCrate()) {       // আগেরটা না খুললে নতুন নয় (ডুপ্লিকেট বন্ধ)
                    spawnEmergencyCrate();
                }
            }
        } else {
            emergencyTimer = 0;
        }
    }

    private boolean hasUnopenedEmergencyCrate() {
        for (LootBox b : boxes) {
            if (b.isEmergency() && !b.isOpened()) {
                return true;
            }
        }
        return false;
    }

    // জরুরি বাক্স প্লেয়ারের সামনে বসানো; MAX_BOXES পূর্ণ হলে খোলা বাক্স সরিয়ে, তাতেও না হলে সবচেয়ে দূরের না-খোলা সাধারণ বাক্স বদলে
    private void spawnEmergencyCrate() {
        boxes.removeIf(LootBox::isOpened);
        if (boxes.size() >= Config.MAX_BOXES) {
            LootBox farthest = null;
            for (LootBox b : boxes) {
                if (!b.isEmergency() && (farthest == null
                        || Math.abs(b.getCenterX() - player.getCenterX()) > Math.abs(farthest.getCenterX() - player.getCenterX()))) {
                    farthest = b;
                }
            }
            if (farthest == null) {
                return;
            }
            boxes.remove(farthest);
        }
        double ahead = player.isFacingRight() ? 380 : -380;
        double x = Math.max(100, Math.min(level.getWidth() - 160, player.getCenterX() + ahead));
        LootBox crate = new LootBox(LootBox.Kind.AMMO_CRATE, x, Level.GROUND_Y);
        crate.markEmergency();
        boxes.add(crate);
        showToast("Emergency supply crate nearby!");
    }

    // স্বাস্থ্য কম (≤৩০) হলে হৃদস্পন্দনের শব্দ; যত কম, তত দ্রুত
    private void updateHeartbeat(double dt) {
        if (player.getHealth() > 30 || player.isDead()) {
            heartbeatTimer = 0;
            return;
        }
        heartbeatTimer = heartbeatTimer - dt;
        if (heartbeatTimer <= 0) {
            sound.play("heartbeat", 0.7);
            heartbeatTimer = 0.45 + 0.7 * player.getHealth() / 30.0;
        }
    }

    // ---------- লড়াইয়ের ইফেক্ট: মৃত শরীর, গুলির ছাপ ----------
    /** মরার অ্যানিমেশন চলছে এমন জম্বি; শুধু আঁকা হয়, খেলার নিয়মে নেই */
    private static final class Corpse {
        final Zombie zombie;
        final double dir;
        final double total;
        double age;

        Corpse(Zombie zombie, double dir, double total) {
            this.zombie = zombie;
            this.dir = dir == 0 ? 1 : dir;
            this.total = total;
        }
    }

    /** angle কোণের দিকে ছড়ানো কণা (spread = ছড়ানোর কোণ, রেডিয়ান) — গুলির ধাক্কার দিক বোঝায় */
    private void spawnSpray(double x, double y, double angle, int count, double speed, double spread, Color color) {
        int spawned = 0;
        for (Particle p : particles) {
            if (spawned >= count) {
                return;
            }
            if (!p.isActive()) {
                double a = angle + (random.nextDouble() - 0.5) * spread;
                double v = speed * (0.35 + random.nextDouble() * 0.65);
                p.spawn(x, y, Math.cos(a) * v, Math.sin(a) * v - 40, 0.25 + random.nextDouble() * 0.3,
                        2 + random.nextInt(3), color);
                spawned++;
            }
        }
    }

    // জম্বিতে গুলি লাগলে: গুলির দিকে ছিটকানো রক্ত + ঝলক (মরলে বেশি)
    private void bloodImpact(double hx, double hy, double dir, boolean dead) {
        double angle = dir >= 0 ? 0 : Math.PI;
        spawnSpray(hx, hy, angle, dead ? 14 : 6, dead ? 300 : 220, 1.1, BLOOD);   // গুলির যাওয়ার দিকে (exit spray)
        spawnSpray(hx, hy, angle + Math.PI, dead ? 5 : 2, 120, 1.6, BLOOD);       // পেছনে ছোট ছিটা
        spawnBurst(hx, hy, dead ? 6 : 0, 180, BLOOD);
        addFlash(hx, hy, dead ? 20 : 12);
    }

    // দেয়াল/মাটিতে গুলি: উল্টো দিকে ফুলকি + ধুলো + ঝলক
    private void wallImpact(double x, double y, double bulletAngle) {
        double back = bulletAngle + Math.PI;
        spawnSpray(x, y, back, 5, 260, 1.5, SPARK);
        spawnSpray(x, y, back, 3, 90, 2.2, DUST);
        addFlash(x, y, 10);
    }

    private void addFlash(double x, double y, double size) {
        if (impactFlashes.size() < 40) {
            impactFlashes.add(new double[]{x, y, 0, size});
        }
    }

    // reload শুরুতে পুরনো ম্যাগাজিন নিচে পড়ে (ছোট ধূসর টুকরো)
    private void ejectMagazine() {
        for (Particle p : particles) {
            if (!p.isActive()) {
                double side = player.isFacingRight() ? 1 : -1;
                p.spawn(player.getShoulderX() + side * 14, player.getShoulderY() + 8, side * 30, 40, 0.55, 5,
                        Color.rgb(90, 92, 100));
                return;
            }
        }
    }

    private void updateCorpses(double dt) {
        for (int i = corpses.size() - 1; i >= 0; i--) {
            Corpse c = corpses.get(i);
            c.age += dt;
            if (c.age >= c.total) {
                corpses.remove(i);
            }
        }
        for (int i = impactFlashes.size() - 1; i >= 0; i--) {
            double[] f = impactFlashes.get(i);
            f[2] += dt;
            if (f[2] > 0.09) {
                impactFlashes.remove(i);
            }
        }
    }

    // ---------- প্রোফাইল: খেলা শেষে একবার জমা ----------
    private boolean runRecorded;
    private Profile.Result runResult;

    private void recordRun() {
        if (runRecorded) {
            return;
        }
        runRecorded = true;
        runResult = Profile.recordGame(new Profile.GameRecord(Profile.getName(), getScore(), (int) time, kills, wave,
                System.currentTimeMillis(), stage == null ? difficulty.getLabel() : "Campaign-" + stage.number()));
    }

    /** এই খেলা শেষে কোন রেকর্ড ভাঙল (খুব ছোট খেলা বা চলমান খেলায় null) */
    public Profile.Result getRunResult() {
        return runResult;
    }

    // ---------- মিশন ও অ্যাচিভমেন্ট ----------
    private void updateMissions(double dt) {
        int owned = 0;
        for (int i = 0; i < player.getWeaponCount(); i++) {
            if (player.getWeaponSlot(i).isOwned()) {
                owned++;
            }
        }
        missions.update(dt, time, wave, owned, player.getCenterX());

        // নতুন বার্তা লাইনে রাখা; একটি করে ৩ সেকেন্ড দেখানো
        MissionTracker.Notice n;
        while ((n = missions.pollNotice()) != null) {
            if (stage != null && !n.achievement()) {
                continue;                          // Endless মিশনের বার্তা কাম্পেইনে দেখানো হয় না
            }
            noticeQueue.add(n);
        }
        if (noticeTimer > 0) {
            noticeTimer = noticeTimer - dt;
        }
        if (noticeTimer <= 0) {
            notice = noticeQueue.poll();
            if (notice != null) {
                noticeTimer = 3.2;
                sound.play(notice.achievement() ? "achievement" : "mission", notice.achievement() ? 0.7 : 0.8);
            }
        }
    }

    public MissionTracker getMissions() {
        return missions;
    }

    /** এখন দেখানোর বার্তা (নেই হলে null) */
    public MissionTracker.Notice getNotice() {
        return noticeTimer > 0 ? notice : null;
    }

    /** বার্তার স্বচ্ছতা: শুরুতে ও শেষে ধীরে ফুটে/মিলিয়ে যায় (০ থেকে ১) */
    public double getNoticeAlpha() {
        return Math.max(0, Math.min(1, Math.min(noticeTimer, 3.2 - noticeTimer) * 4));
    }

    public boolean isMissionPanelVisible() {
        return showMissionPanel && stage == null;      // কাম্পেইনের লক্ষ্য HUD এর স্টেজ-প্লেটে
    }

    public void toggleMissionPanel() {
        showMissionPanel = !showMissionPanel;
    }

    /** অ্যাপ বন্ধ করার সময়: চলমান খেলার সংখ্যা জমা করে সেভ */
    public void shutdown() {
        missions.endRun();
        recordRun();
    }

    // ---------- ইফেক্ট ----------
    private void updateEffects(double dt) {
        updateCorpses(dt);
        for (Particle p : particles) {
            p.update(dt);
        }
        if (hurtFlash > 0) {
            hurtFlash = hurtFlash - dt;
        }
        if (shake > 0) {
            shake = Math.max(0, shake - SHAKE_DECAY * dt);
        }
        if (waveBanner > 0) {
            waveBanner = waveBanner - dt;
        }
        if (toastTimer > 0) {
            toastTimer = toastTimer - dt;
        }
    }

    /** কাঁপুনি বাড়ানো (সর্বোচ্চ ১)। মাত্রার বর্গ ধরে পর্দা নড়ে, তাই ছোট ঝাঁকুনি সূক্ষ্ম, বড়টা জোরালো। */
    private void addShake(double amount) {
        if (!Settings.isScreenShake()) {
            return;                       // সেটিংসে বন্ধ করা থাকলে কাঁপে না
        }
        shake = Math.min(1.0, Math.max(shake, shake + amount * 0.6));
    }

    /** খালি খোসা ছিটকে পড়ে */
    private void ejectCasing(boolean shotgun) {
        double side = player.isFacingRight() ? -1 : 1;
        for (Particle p : particles) {
            if (!p.isActive()) {
                p.spawn(player.getShoulderX(), player.getShoulderY() - 2,
                        side * (60 + random.nextDouble() * 80), -220 - random.nextDouble() * 80,
                        0.5, shotgun ? 5 : 3, shotgun ? Color.rgb(200, 50, 40) : BRASS);
                return;
            }
        }
    }

    public double getShake() {
        return shake;
    }

    private void showToast(String text) {
        toast = text;
        toastTimer = 2.4;
    }

    /** ধুলো-ধোঁয়ার পাফ: pool-এর কণা ব্যবহার, নতুন অবজেক্ট নয় */
    private void spawnSmoke(double x, double y, int count) {
        int spawned = 0;
        for (Particle p : particles) {
            if (spawned >= count) {
                return;
            }
            if (!p.isActive()) {
                p.spawnSmoke(x + (random.nextDouble() - 0.5) * 24, y, (random.nextDouble() - 0.5) * 40,
                        -25 - random.nextDouble() * 35, 0.7 + random.nextDouble() * 0.5, 5 + random.nextInt(4), SMOKE);
                spawned++;
            }
        }
    }

    // pool থেকে অচল কণা খুঁজে চালু করা
    private void spawnBurst(double x, double y, int count, double speed, Color color) {
        int spawned = 0;
        for (Particle p : particles) {
            if (spawned >= count) {
                return;
            }
            if (!p.isActive()) {
                double angle = random.nextDouble() * Math.PI * 2;
                double v = speed * (0.3 + random.nextDouble() * 0.7);
                p.spawn(x, y, Math.cos(angle) * v, Math.sin(angle) * v - 80,
                        0.3 + random.nextDouble() * 0.4, 3 + random.nextInt(3), color);
                spawned++;
            }
        }
    }

    // =========================== আঁকা ===========================
    public void draw(GraphicsContext gc) {
        double camX = camera.getX();

        // স্ক্রিন কাঁপুনি: পুরো দৃশ্য এলোমেলো সরে। কিনারায় ফাঁকা না দেখাতে সামান্য বড় করে আঁকি।
        gc.save();
        if (shake > 0) {
            double amp = shake * shake * MAX_SHAKE_PIXELS;
            double zoom = 1 + 2 * amp / Config.HEIGHT;
            gc.translate(Config.WIDTH / 2.0 + (random.nextDouble() * 2 - 1) * amp,
                    Config.HEIGHT / 2.0 + (random.nextDouble() * 2 - 1) * amp);
            gc.scale(zoom, zoom);
            gc.translate(-Config.WIDTH / 2.0, -Config.HEIGHT / 2.0);
        }

        background.drawBack(gc, camX);

        gc.save();
        gc.translate(-camX, 0);

        level.draw(gc, camX, Config.WIDTH);

        for (LootBox box : boxes) {
            box.draw(gc, box == promptBox);
        }
        for (Pickup p : pickups) {
            p.draw(gc);
        }
        for (Corpse c : corpses) {                          // মরার অ্যানিমেশন (জীবিতদের নিচে)
            c.zombie.drawDeath(gc, c.age, c.total, c.dir);
        }
        for (Zombie z : zombies) {
            z.draw(gc);
        }
        for (StageItem item : stageItems) {
            item.draw(gc);
        }
        player.draw(gc);
        for (Bullet b : bullets) {
            b.draw(gc);
        }
        for (Spit s : spits) {
            s.draw(gc);
        }
        // শকওয়েভ: মাটি বরাবর দুই দিকে ছড়ানো বলয়
        for (double[] w : shockwaves) {
            double k = w[1] / 0.5;
            double r = 30 + k * (w.length > 2 ? w[2] : Config.BOSS_STOMP_RANGE);
            gc.setStroke(Color.rgb(230, 200, 150, 0.8 * (1 - k)));
            gc.setLineWidth(6 * (1 - k) + 1);
            gc.strokeOval(w[0] - r, Level.GROUND_Y - 14, r * 2, 22);
        }
        for (Particle p : particles) {
            p.draw(gc);
        }
        // গুলি লাগার ঝলক: ছোট তারার মতো, ০.০৯ সেকেন্ডে মিলিয়ে যায়
        for (double[] f : impactFlashes) {
            double k = 1 - f[2] / 0.09;
            double r = f[3] * (0.6 + 0.4 * k);
            gc.setFill(Color.rgb(255, 245, 200, 0.85 * k));
            gc.fillPolygon(new double[]{f[0] - r, f[0], f[0] + r, f[0]}, new double[]{f[1], f[1] - r * 0.6, f[1], f[1] + r * 0.6}, 4);
            gc.fillPolygon(new double[]{f[0] - r * 0.4, f[0], f[0] + r * 0.4, f[0]}, new double[]{f[1], f[1] - r, f[1], f[1] + r}, 4);
        }

        // বন্দুকের মুখের আলো (নলের দিকে লম্বা শিখা + গোল আভা)
        if (muzzleFlash > 0) {
            double k = Math.min(1, muzzleFlash / 0.05);
            double len = 34 * muzzleSize * k;
            double wid = 9 * muzzleSize * k;
            gc.save();
            gc.translate(player.getMuzzleX(), player.getMuzzleY());
            gc.rotate(Math.toDegrees(player.getAimAngle()));
            gc.setFill(Color.rgb(255, 170, 40, 0.35 * k));
            gc.fillOval(-16 * muzzleSize, -16 * muzzleSize, 32 * muzzleSize, 32 * muzzleSize);
            gc.setFill(Color.rgb(255, 200, 70, 0.95));
            gc.fillPolygon(new double[]{-2, len * 0.35, len, len * 0.35},
                    new double[]{0, -wid, 0, wid}, 4);
            gc.setFill(Color.rgb(255, 255, 235, 0.95));
            gc.fillPolygon(new double[]{-1, len * 0.25, len * 0.6, len * 0.25},
                    new double[]{0, -wid * 0.45, 0, wid * 0.45}, 4);
            gc.restore();
        }

        // হাতাহাতির ঝলক (চাপের মতো রেখা)
        if (meleeFx > 0) {
            gc.setStroke(Color.rgb(255, 255, 255, meleeFx / 0.18));
            gc.setLineWidth(5);
            double cx = player.getCenterX();
            double cy = player.getY() + 32;
            gc.strokeArc(cx - 62, cy - 50, 124, 100, player.isFacingRight() ? -55 : 125, 110, ArcType.OPEN);
        }

        gc.restore();

        background.drawLighting(gc);
        drawAtmosphere(gc, camX);
        gc.restore();   // কাঁপুনির রূপান্তর শেষ (HUD ও লাল ঝলক স্থির থাকে)

        if (hurtFlash > 0) {
            gc.setFill(Color.rgb(170, 0, 0, Math.min(0.4, hurtFlash)));
            gc.fillRect(0, 0, Config.WIDTH, Config.HEIGHT);
        }
    }
}
