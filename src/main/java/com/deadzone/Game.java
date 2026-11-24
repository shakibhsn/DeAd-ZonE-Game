package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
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

    private final SoundManager sound;
    private final Level level = new Level(Config.LEVEL_WIDTH);
    private final Camera camera = new Camera();
    private final Background background = new Background(Config.WIDTH, Config.HEIGHT);
    private final Player player = new Player(200, Level.GROUND_Y - Player.HEIGHT);
    private final Random random = new Random();

    private final List<Zombie> zombies = new ArrayList<>();
    private final List<Bullet> bullets = new ArrayList<>();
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
    private double hurtFlash;
    private double waveBanner;
    private double emergencyTimer;
    private double groanTimer;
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
        difficulty = newDifficulty;
        bestScore = best;
        zombies.clear();
        bullets.clear();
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
        hurtFlash = 0;
        waveBanner = 2.5;
        emergencyTimer = 0;
        groanTimer = 3;
        toast = "";
        toastTimer = 0;
        promptBox = null;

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

    public int getKills() {
        return kills;
    }

    /** স্কোর = জম্বি মারার পয়েন্ট + বেঁচে থাকা প্রতি সেকেন্ডের পয়েন্ট */
    public int getScore() {
        return killScore + (int) time * Config.SCORE_PER_SECOND;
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
        if (over) {
            return;
        }

        time = time + dt;
        int newWave = 1 + (int) (time / Config.WAVE_SECONDS);
        if (newWave != wave) {
            wave = newWave;
            waveBanner = 2.5;
            sound.play("wave", 0.7);
            spawnBoxes(Config.BOXES_PER_WAVE);
            showToast("New supplies appeared!");
        }

        mouseWorldX = input.getMouseX() + camera.getX();
        mouseWorldY = input.getMouseY();

        player.aimAt(mouseWorldX, mouseWorldY);   // আগে লক্ষ্য, তারপর চলা (মুখ ঠিক দিকে থাকে)
        player.update(dt, input, level);
        player.aimAt(mouseWorldX, mouseWorldY);

        updateCombat(dt, input);
        updateZombies(dt);
        updateBullets(dt);
        updatePickups(dt);
        updateBoxes(dt, input);
        updateSpawning(dt);
        updateEmergency(dt);
        updateEffects(dt);

        camera.update(dt, player, level.getWidth(), Config.WIDTH);

        if (player.isDead()) {
            over = true;
            sound.play("hurt", 1.0);
        }
    }

    // ---------- লড়াই: অস্ত্র বদল, reload, গুলি, হাতাহাতি ----------
    private void updateCombat(double dt, Input input) {
        int slot = input.consumeSlot();
        if (slot >= 0 && player.switchTo(slot)) {
            sound.play("click", 0.5);
        }
        if (input.consumeCycle() && player.cycleWeapon()) {
            sound.play("click", 0.5);
        }

        if (input.consumeReload() && player.startReload()) {
            sound.play("reload", 0.6);
        }
        player.tickReload(dt);

        shotCooldown = shotCooldown - dt;
        meleeCooldown = meleeCooldown - dt;
        meleeFx = meleeFx - dt;
        muzzleFlash = muzzleFlash - dt;

        // ক্লিক একটু আগে চাপলেও কাজ করে (buffer), তাই ধরা-ধরা লাগে না
        if (input.consumeShot()) {
            shotBuffer = 0.12;
        }
        shotBuffer = shotBuffer - dt;
        if (shotBuffer > 0 && !player.isReloading() && shotCooldown <= 0) {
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
        for (int i = 0; i < type.pellets; i++) {
            double angle = player.getAimAngle() + (random.nextDouble() - 0.5) * 2 * type.spread;
            double life = type.range * (0.85 + random.nextDouble() * 0.3);
            bullets.add(new Bullet(player.getMuzzleX(), player.getMuzzleY(), angle,
                    type.bulletSpeed, type.damage, life));
        }

        shotCooldown = type.cooldown;
        muzzleFlash = 0.06;
        sound.play(type.shootSound, 0.6);
        spawnBurst(player.getMuzzleX(), player.getMuzzleY(), 3, 160, SPARK);

        // ম্যাগাজিন শেষ হলে (রিজার্ভ থাকলে) নিজে reload
        if (weapon.getMag() == 0 && player.startReload()) {
            sound.play("reload", 0.6);
        }
    }

    private void melee() {
        meleeCooldown = Config.MELEE_COOLDOWN;
        meleeFx = 0.18;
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
        spawnBurst(hx, hy, dead ? 16 : 5, dead ? 260 : 170, BLOOD);

        if (dead) {
            kills++;
            killScore = killScore + z.getPoints();
            sound.play("death", 0.7);
            rollDrops(z);
            zombies.remove(z);
        } else {
            sound.play("hit", 0.5);
        }
    }

    // ---------- জম্বি ----------
    private void updateZombies(double dt) {
        for (int i = zombies.size() - 1; i >= 0; i--) {
            Zombie z = zombies.get(i);
            z.update(dt, player, level);

            // অনেক পেছনে ফেলে এলে মুছে দিই (তালিকা ভরে যাওয়া ঠেকাতে)
            if (Math.abs(z.getCenterX() - player.getCenterX()) > 1500) {
                zombies.remove(i);
                continue;
            }

            if (z.overlapsEntity(player) && z.tryAttack()) {
                int dmg = (int) Math.max(1, Math.round(z.getDamage() * difficulty.damageMultiplier));
                if (player.takeDamage(dmg)) {
                    sound.play("hurt", 0.9);
                    hurtFlash = 0.3;
                    double away = player.getCenterX() >= z.getCenterX() ? 1 : -1;
                    player.knockback(away);
                    spawnBurst(player.getCenterX(), player.getCenterY(), 9, 200, BLOOD);
                }
            }
        }
    }

    private void updateSpawning(double dt) {
        spawnTimer = spawnTimer - dt;
        int maxAlive = Math.min(28, 4 + 2 * wave);

        if (spawnTimer <= 0) {
            double interval = Math.max(0.6, 3.2 - 0.2 * (wave - 1)) * difficulty.spawnIntervalMultiplier;
            spawnTimer = interval * (0.7 + random.nextDouble() * 0.6);
            if (zombies.size() < maxAlive) {
                spawnZombie();
            }
        }

        groanTimer = groanTimer - dt;
        if (groanTimer <= 0) {
            if (!zombies.isEmpty()) {
                sound.play("groan", 0.3);
            }
            groanTimer = 2.5 + random.nextDouble() * 3;
        }
    }

    // ওয়েভ বাড়লে কঠিন জম্বি আসার ওজন (weight) বাড়ে
    private void spawnZombie() {
        int walkerW = 100;
        int runnerW = wave >= 2 ? Math.min(60, 12 * (wave - 1)) : 0;
        int bruteW = wave >= 4 ? Math.min(30, 6 * (wave - 3)) : 0;
        int roll = random.nextInt(walkerW + runnerW + bruteW);

        Zombie.Type type = Zombie.Type.WALKER;
        if (roll >= walkerW + runnerW) {
            type = Zombie.Type.BRUTE;
        } else if (roll >= walkerW) {
            type = Zombie.Type.RUNNER;
        }

        double speedMultiplier = Math.min(1.6, 1 + 0.04 * (wave - 1));
        double healthMultiplier = Math.min(1.8, 1 + 0.05 * (wave - 1));

        // পর্দার ঠিক বাইরে বাম বা ডান দিকে জন্ম
        double camX = camera.getX();
        boolean fromRight = random.nextBoolean();
        double x = fromRight ? camX + Config.WIDTH + 60 + random.nextDouble() * 80
                : camX - 100 - random.nextDouble() * 80;
        if (x < 0 || x > level.getWidth() - 60) {   // জগতের কিনারা: উল্টো দিক
            x = fromRight ? camX - 120 : camX + Config.WIDTH + 80;
        }
        x = Math.max(0, Math.min(level.getWidth() - 60, x));

        zombies.add(new Zombie(type, x, Level.GROUND_Y, speedMultiplier, healthMultiplier));
    }

    // ---------- গুলি ----------
    private void updateBullets(double dt) {
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.update(dt);

            if (b.isExpired()) {
                bullets.remove(i);
                continue;
            }

            // দেয়াল/বাক্সে লাগলে স্ফুলিঙ্গ দিয়ে শেষ
            boolean removed = false;
            for (Block block : level.getBlocks()) {
                if (b.hitsBlock(block)) {
                    spawnBurst(b.getX(), b.getY(), 2, 120, SPARK);
                    bullets.remove(i);
                    removed = true;
                    break;
                }
            }
            if (removed) {
                continue;
            }

            // জম্বিতে লাগলে
            for (int j = zombies.size() - 1; j >= 0; j--) {
                Zombie z = zombies.get(j);
                if (b.hits(z.getX(), z.getY(), z.getWidth(), z.getHeight())) {
                    double dir = Math.signum(b.getVx());
                    damageZombie(z, b.getDamage(), dir, 240, b.getX(), b.getY());
                    bullets.remove(i);
                    break;
                }
            }
        }
    }

    // ---------- ড্রপ ও পিকআপ ----------
    private void rollDrops(Zombie z) {
        double ammoChance;
        double healthChance;
        switch (z.getType()) {
            case RUNNER -> {
                ammoChance = Config.DROP_AMMO_RUNNER;
                healthChance = Config.DROP_HEALTH_RUNNER;
            }
            case BRUTE -> {
                ammoChance = Config.DROP_AMMO_BRUTE;
                healthChance = Config.DROP_HEALTH_BRUTE;
            }
            default -> {
                ammoChance = Config.DROP_AMMO_WALKER;
                healthChance = Config.DROP_HEALTH_WALKER;
            }
        }
        ammoChance = ammoChance * difficulty.dropMultiplier;
        healthChance = healthChance * difficulty.dropMultiplier;

        if (random.nextDouble() < ammoChance) {
            boolean shotgunOwned = player.getWeaponSlot(1).isOwned();
            if (shotgunOwned && random.nextInt(100) < 40) {
                spawnPickup(Pickup.Kind.AMMO_SHELL, 4 + random.nextInt(3), z.getCenterX(), z.getCenterY());
            } else {
                spawnPickup(Pickup.Kind.AMMO_PISTOL, 8 + random.nextInt(5), z.getCenterX(), z.getCenterY());
            }
        } else if (random.nextDouble() < healthChance) {
            spawnPickup(Pickup.Kind.HEALTH, 20, z.getCenterX(), z.getCenterY());
        }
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
                sound.play("pickup", 0.7);
                pickups.remove(i);
            }
        }
    }

    /** আইটেম তোলা: কাজে না লাগলে (যেমন স্বাস্থ্য পূর্ণ) false, মাটিতেই থাকে */
    private boolean collect(Pickup p) {
        switch (p.getKind()) {
            case HEALTH -> {
                if (player.getHealth() >= Config.PLAYER_MAX_HEALTH) {
                    return false;
                }
                player.heal(p.getAmount());
                showToast("+" + p.getAmount() + " Health");
                return true;
            }
            case AMMO_PISTOL -> {
                int added = player.getWeaponSlot(0).addReserve(p.getAmount());
                if (added == 0) {
                    return false;
                }
                showToast("+" + added + " 9mm");
                return true;
            }
            case AMMO_SHELL -> {
                int added = player.getWeaponSlot(1).addReserve(p.getAmount());
                if (added == 0) {
                    return false;
                }
                showToast("+" + added + " Shells");
                return true;
            }
            case WEAPON_SHOTGUN -> {
                WeaponState shotgun = player.getWeaponSlot(1);
                if (!shotgun.isOwned()) {
                    shotgun.give(8);
                    player.switchTo(1);
                    showToast("Shotgun acquired!  (Press 1 / 2 to switch)");
                    return true;
                }
                int added = shotgun.addReserve(8);
                if (added == 0) {
                    return false;
                }
                showToast("+" + added + " Shells");
                return true;
            }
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

        if (input.consumeInteract() && promptBox != null) {
            openBox(promptBox);
        }
    }

    private void openBox(LootBox box) {
        box.open();
        sound.play("crate", 0.8);
        double cx = box.getCenterX();
        double cy = box.getY();
        boolean shotgunOwned = player.getWeaponSlot(1).isOwned();

        if (box.getKind() == LootBox.Kind.AMMO_CRATE) {
            spawnPickup(Pickup.Kind.AMMO_PISTOL, 12 + random.nextInt(7), cx, cy);
            if (shotgunOwned) {
                spawnPickup(Pickup.Kind.AMMO_SHELL, 5 + random.nextInt(4), cx, cy);
            } else if (random.nextInt(100) < 30) {
                spawnPickup(Pickup.Kind.AMMO_SHELL, 5, cx, cy);
            }
            if (random.nextInt(100) < 25) {
                spawnPickup(Pickup.Kind.HEALTH, 25, cx, cy);
            }
        } else {
            spawnPickup(Pickup.Kind.HEALTH, 35, cx, cy);
            spawnPickup(Pickup.Kind.AMMO_PISTOL, 10, cx, cy);
            if (!shotgunOwned && random.nextDouble() < Config.SUPPLY_SHOTGUN_CHANCE) {
                spawnPickup(Pickup.Kind.WEAPON_SHOTGUN, 1, cx, cy);
            } else {
                spawnPickup(Pickup.Kind.AMMO_SHELL, 6, cx, cy);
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
            if (p.getKind() == Pickup.Kind.AMMO_PISTOL || p.getKind() == Pickup.Kind.AMMO_SHELL) {
                ammoOnField = true;
                break;
            }
        }

        if (player.totalAmmo() == 0 && !ammoOnField) {
            emergencyTimer = emergencyTimer + dt;
            if (emergencyTimer >= Config.EMERGENCY_SECONDS) {
                emergencyTimer = 0;
                double ahead = player.isFacingRight() ? 380 : -380;
                double x = Math.max(100, Math.min(level.getWidth() - 160, player.getCenterX() + ahead));
                boxes.add(new LootBox(LootBox.Kind.AMMO_CRATE, x, Level.GROUND_Y));
                showToast("Emergency supply crate nearby!");
            }
        } else {
            emergencyTimer = 0;
        }
    }

    // ---------- ইফেক্ট ----------
    private void updateEffects(double dt) {
        for (Particle p : particles) {
            p.update(dt);
        }
        if (hurtFlash > 0) {
            hurtFlash = hurtFlash - dt;
        }
        if (waveBanner > 0) {
            waveBanner = waveBanner - dt;
        }
        if (toastTimer > 0) {
            toastTimer = toastTimer - dt;
        }
    }

    private void showToast(String text) {
        toast = text;
        toastTimer = 2.4;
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
        for (Zombie z : zombies) {
            z.draw(gc);
        }
        player.draw(gc);
        for (Bullet b : bullets) {
            b.draw(gc);
        }
        for (Particle p : particles) {
            p.draw(gc);
        }

        // বন্দুকের মুখের আলো
        if (muzzleFlash > 0) {
            gc.setFill(Color.rgb(255, 230, 140, 0.9));
            gc.fillOval(player.getMuzzleX() - 11, player.getMuzzleY() - 11, 22, 22);
            gc.setFill(Color.rgb(255, 255, 255, 0.9));
            gc.fillOval(player.getMuzzleX() - 5, player.getMuzzleY() - 5, 10, 10);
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

        if (hurtFlash > 0) {
            gc.setFill(Color.rgb(170, 0, 0, Math.min(0.4, hurtFlash)));
            gc.fillRect(0, 0, Config.WIDTH, Config.HEIGHT);
        }
    }
}
