package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.Blend;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.ColorInput;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * Player = বেঁচে থাকা মানুষ। হাঁটে, দৌড়ায়, লাফায়, মাউসের দিকে তাকায়।
 * অস্ত্র ও স্বাস্থ্যের অবস্থা এখানে; গুলি ছোড়ার নিয়ম আছে Game এ।
 */
public class Player extends Entity {

    public static final double WIDTH = 30;
    public static final double HEIGHT = 66;

    private static final double WALK_SPEED = 260;
    private static final double RUN_SPEED = 400;
    private static final double GROUND_ACCEL = 2600;
    private static final double AIR_ACCEL = 1700;
    private static final double JUMP_SPEED = 760;
    private static final double COYOTE_TIME = 0.10;
    private static final double JUMP_BUFFER = 0.12;
    private static final double TURN_BRAKE = 1.6;        // উল্টো দিকে ঘুরলে দ্রুত থামার গুণক
    private static final double GROUND_FRICTION = 3200;  // কী ছাড়লে মাটিতে থামার হার
    private static final double HURT_TIME = 0.4;         // আঘাতের অ্যানিমেশনের সময়
    private static final double FLIP_SPEED = 14;         // মুখ ঘোরানোর গতি (বেশি = দ্রুত)

    private boolean facingRight = true;
    private double coyoteTimer = 0;
    private double bufferTimer = 0;
    private double animTimer = 0;
    private int walkFrame = 0;

    // অ্যানিমেশনের অবস্থা (শুধু আঁকার জন্য, খেলার নিয়মে প্রভাব নেই)
    private double facingScale = 1;   // +1 ডানে, -1 বামে; মাঝখানে মসৃণভাবে ঘোরে
    private double idleTime = 0;
    private double squash = 0;        // + মানে চ্যাপ্টা (নামার সময়), - মানে লম্বা (লাফের সময়)
    private double lean = 0;          // চলার দিকে ঝোঁকা (ডিগ্রি)
    private double recoil = 0;        // ১ থেকে ০; গুলির ধাক্কা
    private double sinceShot = 9;     // শেষ গুলির পর কত সেকেন্ড (অস্ত্র-ভিত্তিক ভঙ্গির জন্য)
    private double meleeTimer = 0;    // আঘাতের অ্যানিমেশনের বাকি সময়
    private static final double MELEE_ANIM = 0.26;
    private double hurtTimer = 0;
    private double hurtDir = 1;
    private boolean wasOnGround = true;
    private double lastFallSpeed = 0;

    // স্বাস্থ্য
    private int health = Config.PLAYER_MAX_HEALTH;
    private int armor = 0;                 // বর্ম (০–৫০): আসা ক্ষতির ৬০% পর্যন্ত শুষে নেয়
    private double adrenaline = 0;         // বাকি সেকেন্ড; চলাকালীন দৌড় ২৫% দ্রুত
    public static final int MAX_ARMOR = 50;
    private double damageTimer = 0;
    // চরিত্রের বোনাস (Soldier = কোনো বোনাস নেই); সব সংখ্যা CharacterType এর টেবিলে
    private CharacterStats stats = CharacterStats.IDENTITY;
    private CharacterProfile.Loadout look = CharacterProfile.Loadout.defaults();   // কসমেটিক (শুধু চেহারা, গেমপ্লেতে প্রভাব নেই)
    private double sinceDamage = 0;        // শেষ আঘাতের পর কত সেকেন্ড (পুনরুদ্ধারের জন্য)
    private double regenFraction = 0;      // জমে থাকা ভগ্নাংশ স্বাস্থ্য

    // অস্ত্র: [0] পিস্তল (শুরু থেকেই), [1] শটগান (খুঁজে পেতে হবে)
    // স্লট = WeaponType এর ক্রম; নতুন অস্ত্র WeaponType এ যোগ করলে এখানে নিজে থেকে জায়গা হয়ে যায়
    private final AmmoPool ammo = new AmmoPool();
    private final WeaponState[] weapons = new WeaponState[WeaponType.values().length];
    private double heat = 0;   // লাগাতার গুলিতে বাড়ে (০..১), থামলে কমে — SMG এর ছড়ানো বাড়ায়
    private int current = 0;
    private boolean reloading = false;
    private double reloadTimer = 0;

    // লক্ষ্য (রেডিয়ানে, জগতের স্থানাঙ্কে)
    private double aimAngle = 0;

    public Player(double startX, double startY) {
        super(startX, startY, WIDTH, HEIGHT);
        CharacterProfile.Loadout saved = CharacterProfile.load();
        stats = CharacterType.fromId(saved.character()).stats();
        look = saved;
        resetWeapons();
    }

    public void reset(double startX, double startY) {
        x = startX;
        y = startY;
        vx = 0;
        vy = 0;
        health = Config.PLAYER_MAX_HEALTH;
        damageTimer = 0;
        sinceDamage = 0;
        regenFraction = 0;
        CharacterProfile.Loadout saved = CharacterProfile.load();
        stats = CharacterType.fromId(saved.character()).stats();
        look = saved;
        reloading = false;
        current = 0;
        facingRight = true;
        facingScale = 1;
        squash = 0;
        lean = 0;
        recoil = 0;
        hurtTimer = 0;
        armor = 0;
        adrenaline = 0;
        wasOnGround = true;
        lastFallSpeed = 0;
        resetWeapons();
    }

    private void resetWeapons() {
        // শুরুতে শুধু পিস্তল (পূর্ণ ম্যাগাজিন + ২৪ রিজার্ভ); বাকিগুলো খুঁজে পেতে হবে
        ammo.clear();
        ammo.add(AmmoType.PISTOL, 24);
        for (WeaponType t : WeaponType.values()) {
            boolean start = t == WeaponType.PISTOL;
            weapons[t.slot()] = new WeaponState(t, ammo, start, start ? t.magazine : 0);
        }
        current = 0;
        heat = 0;
    }

    // =========================== ammo ও অস্ত্র পাওয়া ===========================
    /** ammo রিজার্ভে যোগ (সীমা পর্যন্ত); আসলে কত যোগ হলো ফেরত দেয় */
    public int addAmmo(AmmoType type, int amount) {
        return ammo.add(type, scaledAmmo(amount));
    }

    public int getAmmo(AmmoType type) {
        return ammo.get(type);
    }

    public int getWeaponCount() {
        return weapons.length;
    }

    /** অস্ত্র পাওয়া: প্রথমবার হলে হাতে নেয় (পূর্ণ ম্যাগাজিন)। আগে থেকে থাকলে শুধু ammo। ফেরত: নতুন অস্ত্র কিনা */
    public boolean giveWeapon(WeaponType type, int extraReserve) {
        WeaponState w = weapons[type.slot()];
        if (w.isOwned()) {
            w.addReserve(extraReserve);
            return false;
        }
        w.give(extraReserve);
        switchTo(type.slot());
        return true;
    }

    public double getHeat() {
        return heat;
    }

    /** একটি গুলির পর গরম হওয়া। cooldown যত কম (দ্রুত অস্ত্র), তত দ্রুত বাড়ে। */
    public void addHeat(double amount) {
        heat = Math.min(1, heat + amount);
    }

    // =========================== update ===========================
    public void update(double dt, Input input, Level level) {
        regenerate(dt);
        double direction = 0;
        if (input.left()) {
            direction = direction - 1;
        }
        if (input.right()) {
            direction = direction + 1;
        }

        double target = direction * (input.run() ? RUN_SPEED : WALK_SPEED) * (adrenaline > 0 ? 1.25 : 1.0) * stats.speedMult();
        double accel = onGround ? GROUND_ACCEL : AIR_ACCEL;
        if (direction == 0 && onGround) {
            accel = GROUND_FRICTION;              // কী ছাড়লে পিছলে না গিয়ে দ্রুত থামে
        } else if (direction != 0 && vx * direction < 0) {
            accel = accel * TURN_BRAKE;           // উল্টো দিকে ঘুরলে দ্রুত ব্রেক
        }
        if (vx < target) {
            vx = Math.min(target, vx + accel * dt);
        } else if (vx > target) {
            vx = Math.max(target, vx - accel * dt);
        }

        // লাফ (coyote + buffer + ছোট ট্যাপে ছোট লাফ)
        coyoteTimer = onGround ? COYOTE_TIME : coyoteTimer - dt;
        bufferTimer = bufferTimer - dt;
        if (input.consumeJumpPress()) {
            bufferTimer = JUMP_BUFFER;
        }
        if (bufferTimer > 0 && coyoteTimer > 0) {
            vy = -JUMP_SPEED;
            bufferTimer = 0;
            coyoteTimer = 0;
            onGround = false;
        }

        boolean cutJump = vy < 0 && !input.jumpHeld();
        double gravityScale = cutJump ? 2.4 : 1.0;
        if (!cutJump && !onGround && Math.abs(vy) < 140) {
            gravityScale = 0.7;                   // লাফের শীর্ষে একটু ভেসে থাকা (নিয়ন্ত্রণ সহজ)
        }
        applyGravity(dt, gravityScale);

        moveX(dt, level);
        moveY(dt, level);
        clampToLevel(level);

        if (damageTimer > 0) {
            damageTimer = damageTimer - dt;
        }
        if (hurtTimer > 0) {
            hurtTimer = hurtTimer - dt;
        }
        if (adrenaline > 0) {
            adrenaline = Math.max(0, adrenaline - dt);
        }
        if (!onGround) {
            lastFallSpeed = Math.max(lastFallSpeed, vy);
        }
        updateAnimation(dt);
    }

    private void updateAnimation(double dt) {
        boolean moving = Math.abs(vx) > 20;
        if (onGround && moving) {
            // দৌড়ালে পা দ্রুত পড়ে
            double frameTime = Math.abs(vx) > WALK_SPEED + 40 ? 0.07 : 0.12;
            animTimer = animTimer + dt;
            while (animTimer >= frameTime) {
                animTimer = animTimer - frameTime;
                walkFrame = (walkFrame + 1) % 4;
            }
        } else {
            animTimer = 0;
            walkFrame = 0;
        }

        // দাঁড়িয়ে থাকলে শ্বাসের মতো ওঠানামা
        idleTime = idleTime + dt;

        // মসৃণ মুখ ঘোরানো: facingScale ধীরে ধীরে +1 / -1 এ যায়
        double goal = facingRight ? 1 : -1;
        if (facingScale < goal) {
            facingScale = Math.min(goal, facingScale + FLIP_SPEED * dt);
        } else if (facingScale > goal) {
            facingScale = Math.max(goal, facingScale - FLIP_SPEED * dt);
        }

        // মাটি ছোঁয়ার মুহূর্তে চ্যাপ্টা, লাফের সময় লম্বা
        if (onGround && !wasOnGround) {
            squash = Math.min(0.28, 0.06 + lastFallSpeed / 4500.0);
            lastFallSpeed = 0;
        } else if (!onGround && wasOnGround && vy < 0) {
            squash = -0.18;
        }
        wasOnGround = onGround;

        double squashGoal = onGround ? 0 : Math.max(-0.14, Math.min(0.1, vy / 6500.0));
        if (!onGround && squash > 0) {
            squash = 0;
        }
        squash = squash + (squashGoal - squash) * Math.min(1, dt * 14);

        // চলার দিকে সামান্য ঝোঁকা
        double leanGoal = vx / RUN_SPEED * (onGround ? 6 : 3);
        lean = lean + (leanGoal - lean) * Math.min(1, dt * 12);

        sinceShot = Math.min(9, sinceShot + dt);
        meleeTimer = Math.max(0, meleeTimer - dt);
        if (recoil > 0) {
            recoil = Math.max(0, recoil - dt * 7);
        }
        if (heat > 0) {
            heat = Math.max(0, heat - dt * 0.8);
        }
    }

    /** গুলি ছোড়ার ধাক্কা (০ থেকে ১): হাত পিছিয়ে যায়, বন্দুক উপরে ওঠে, শরীর সামান্য পিছোয়। */
    public void kick(double strength) {
        sinceShot = 0;
        recoil = Math.min(1.0, strength);
    }

    public double getRecoil() {
        return recoil;
    }

    // =========================== লক্ষ্য ===========================
    /** জগতের (worldX, worldY) বিন্দুর দিকে তাকানো। কাঁধ থেকে কোণ বের করা হয়। */
    public void aimAt(double worldX, double worldY) {
        aimAngle = Math.atan2(worldY - getShoulderY(), worldX - getShoulderX());
        facingRight = worldX >= getCenterX();
    }

    public double getShoulderX() {
        return getCenterX();
    }

    public double getShoulderY() {
        return y + 26;
    }

    public double getAimAngle() {
        return aimAngle;
    }

    // বন্দুকের মুখের অবস্থান
    public double getMuzzleX() {
        return getShoulderX() + Math.cos(aimAngle) * getWeapon().getType().armLength * Level.SCALE;
    }

    public double getMuzzleY() {
        return getShoulderY() + Math.sin(aimAngle) * getWeapon().getType().armLength * Level.SCALE;
    }

    public boolean isFacingRight() {
        return facingRight;
    }

    // =========================== অস্ত্র ===========================
    public WeaponState getWeapon() {
        return weapons[current];
    }

    public WeaponState getWeaponSlot(int index) {
        return weapons[index];
    }

    public int getCurrentSlot() {
        return current;
    }

    /** অস্ত্র বদলানো (থাকলে)। reload বাতিল হয়। */
    public boolean switchTo(int index) {
        if (index < 0 || index >= weapons.length || !weapons[index].isOwned() || index == current) {
            return false;
        }
        current = index;
        reloading = false;
        recoil = 0;
        return true;
    }

    /** পরের অস্ত্রে যাওয়া (মালিকানাধীনগুলোর মধ্যে) */
    public boolean cycleWeapon() {
        for (int i = 1; i < weapons.length; i++) {
            int next = (current + i) % weapons.length;
            if (switchTo(next)) {
                return true;
            }
        }
        return false;
    }

    public boolean isReloading() {
        return reloading;
    }

    public double getReloadProgress() {
        double total = reloadDuration();
        return reloading ? 1 - Math.max(0, reloadTimer) / total : 0;
    }

    /** এই চরিত্রের জন্য reload এর মোট সময় (অস্ত্র × চরিত্রের গুণক) */
    private double reloadDuration() {
        return getWeapon().reloadTime() * stats.reloadTimeMult();
    }

    /** একটি স্বাস্থ্য-আইটেমের নামমাত্র পরিমাণ এই চরিত্রের জন্য আসলে কত (heal() ও বার্তা একই সংখ্যা ব্যবহার করে) */
    public int scaledHeal(int amount) {
        return CharacterStats.scale(amount, stats.healMult());
    }

    /** একটি ammo আইটেমের নামমাত্র পরিমাণ এই চরিত্রের জন্য আসলে কত (addAmmo() ও বার্তা একই সংখ্যা ব্যবহার করে) */
    public int scaledAmmo(int amount) {
        return CharacterStats.scale(amount, stats.ammoPickupMult());
    }

    public CharacterStats getStats() {
        return stats;
    }

    /** বোনাস বদলানো (null = কোনো বোনাস নেই)। চরিত্র বদলানো Phase 3 এর কাজ; এখন শুধু সেভ থেকে ও টেস্টে। */
    public CharacterProfile.Loadout getLook() {
        return look;
    }

    public void setLook(CharacterProfile.Loadout newLook) {
        look = newLook == null ? CharacterProfile.Loadout.defaults() : newLook;
    }

    public void setStats(CharacterStats newStats) {
        stats = newStats == null ? CharacterStats.IDENTITY : newStats;
    }

    /** আঘাত না পেয়ে নির্দিষ্ট সময় গেলে ধীরে স্বাস্থ্য ফেরে (শুধু regen থাকা চরিত্রে), সীমা পর্যন্ত; মৃত বা সীমার উপরে হলে কিছু না */
    private void regenerate(double dt) {
        sinceDamage = sinceDamage + dt;
        if (!stats.hasRegen() || health <= 0 || health >= stats.regenCapHp() || sinceDamage < stats.regenDelaySeconds()) {
            regenFraction = 0;
            return;
        }
        regenFraction = regenFraction + stats.regenPerSecond() * dt;
        int whole = (int) regenFraction;
        if (whole > 0) {
            regenFraction = regenFraction - whole;
            health = Math.min(stats.regenCapHp(), health + whole);
        }
    }

    public boolean startReload() {
        if (!reloading && getWeapon().canReload()) {
            reloading = true;
            reloadTimer = reloadDuration();
            return true;
        }
        return false;
    }

    /** reload এর সময় কাটায়। শেষ হলে true দেয়। */
    public boolean tickReload(double dt) {
        if (!reloading) {
            return false;
        }
        reloadTimer = reloadTimer - dt;
        if (reloadTimer <= 0) {
            reloading = false;
            getWeapon().finishReload();
            return true;
        }
        return false;
    }

    /** সব অস্ত্র মিলিয়ে মোট গুলি (শেয়ার করা রিজার্ভ দুবার গোনা হয় না) */
    public int totalAmmo() {
        int total = 0;
        boolean[] counted = new boolean[AmmoType.values().length];
        for (WeaponState w : weapons) {
            if (!w.isOwned()) {
                continue;
            }
            total = total + w.getMag();
            AmmoType t = w.getType().ammoType;
            if (!counted[t.ordinal()]) {
                counted[t.ordinal()] = true;
                total = total + ammo.get(t);
            }
        }
        return total;
    }

    // =========================== স্বাস্থ্য ===========================
    /** আঘাত লাগলে true (নিরাপদ সময়ে false)। সাথে আঘাতের অ্যানিমেশন শুরু হয়। */
    public boolean takeDamage(int amount) {
        if (damageTimer > 0) {
            return false;
        }
        int absorbed = Math.min(armor, (int) Math.round(amount * 0.6));     // বর্ম আগে ক্ষতি শুষে
        armor = armor - absorbed;
        health = Math.max(0, health - (amount - absorbed));
        damageTimer = Config.PLAYER_DAMAGE_COOLDOWN;
        sinceDamage = 0;
        hurtTimer = HURT_TIME;
        squash = 0.2;
        return true;
    }

    public void knockback(double dirX) {
        vx = dirX * 320 * stats.knockbackMult();
        vy = -280;
        onGround = false;
        hurtDir = dirX >= 0 ? 1 : -1;
    }

    public void heal(int amount) {
        health = Math.min(Config.PLAYER_MAX_HEALTH, health + scaledHeal(amount));
    }

    public int getArmor() {
        return armor;
    }

    /** বর্ম যোগ (সীমা ৫০); আসলে কত যোগ হলো ফেরত দেয় */
    public int addArmor(int amount) {
        int added = Math.max(0, Math.min(MAX_ARMOR - armor, amount));
        armor = armor + added;
        return added;
    }

    public double getAdrenaline() {
        return adrenaline;
    }

    public void addAdrenaline(double seconds) {
        adrenaline = Math.min(20, adrenaline + seconds);
    }

    public int getHealth() {
        return health;
    }

    public boolean isDead() {
        return health <= 0;
    }

    // =========================== আঁকা ===========================
    public void draw(GraphicsContext gc) {
        gc.setFill(Color.rgb(0, 0, 0, 0.3));
        gc.fillOval(x - 2, y + HEIGHT - 5, WIDTH + 4, 8);

        // আঘাতের পর ঝলকানি
        if (damageTimer > 0 && ((int) (damageTimer * 20)) % 2 == 0) {
            gc.setGlobalAlpha(0.55);
        }

        double drawW = 16 * Level.SCALE;
        double drawH = 24 * Level.SCALE;
        int frame = !onGround ? 5 : (Math.abs(vx) > 20 ? 1 + walkFrame : 0);

        // শরীরের ছোট নড়াচড়া: দাঁড়ালে শ্বাস, দৌড়ালে ওঠানামা, আঘাতে কাঁপুনি, গুলিতে পিছোনো
        double bob = 0;
        if (onGround && Math.abs(vx) <= 20) {
            bob = Math.sin(idleTime * 3.2) * 1.2;
        } else if (onGround) {
            bob = (walkFrame % 2 == 0 ? -1.5 : 0);
        }
        double hurtK = hurtTimer > 0 ? hurtTimer / HURT_TIME : 0;
        double shiver = Math.sin(hurtTimer * 90) * 2.5 * hurtK;
        double push = -recoil * 3 * (facingRight ? 1 : -1);
        double hurtLean = -hurtDir * 12 * hurtK;   // আঘাতের পর পেছনে হেলে যায়

        double lunge = (facingRight ? 1 : -1) * meleeLunge();      // আঘাতের সময় সামনে ঝাঁপ
        double footX = x + WIDTH / 2 + push + shiver + lunge;
        double footY = y + HEIGHT + 3 + bob;

        Image sheet = Cosmetics.sheet(look);
        gc.save();
        gc.translate(footX, footY);                              // পায়ের গোড়া = ঘোরার কেন্দ্র
        double meleeLean = meleeTimer > 0 ? (facingRight ? 1 : -1) * 9 * Math.sin(Math.PI * (1 - meleeTimer / MELEE_ANIM)) : 0;
        gc.rotate(lean + hurtLean + meleeLean);
        gc.scale(facingScale * (1 + squash * 0.6), 1 - squash);  // squash & stretch + মসৃণ মুখ ঘোরা

        if (hurtTimer > 0) {
            // আঘাতের সময় শরীর লাল হয়ে যায়
            Blend tint = new Blend(BlendMode.SRC_ATOP);
            // শুরুর ০.০৮ সেকেন্ড সাদা ঝলক (আঘাতের "ধাক্কা"), তারপর লালে মিলিয়ে যায়
            boolean whiteFlash = hurtTimer > HURT_TIME - 0.08;
            tint.setTopInput(new ColorInput(-drawW / 2, -drawH, drawW, drawH,
                    whiteFlash ? Color.rgb(255, 255, 255, 0.85) : Color.rgb(255, 30, 30, 0.65 * hurtK)));
            gc.setEffect(tint);
        }
        gc.drawImage(sheet, frame * 16, 0, 16, 24, -drawW / 2, -drawH, drawW, drawH);
        gc.setEffect(null);
        gc.restore();

        drawWeaponArm(gc);
        gc.setGlobalAlpha(1.0);
    }

    // easing: 0→1 মসৃণভাবে (শুরু ও শেষে ধীর) — অ্যানিমেশনের ধাপগুলো ঝাঁকুনি ছাড়া জোড়া লাগে
    private static double smooth(double t) {
        double c = Math.max(0, Math.min(1, t));
        return c * c * (3 - 2 * c);
    }

    /** ঘুষি/আঘাতের সময় শরীর সামনে ঝাঁপায় (px), ডান-মুখী ধরে */
    private double meleeLunge() {
        if (meleeTimer <= 0) {
            return 0;
        }
        double t = 1 - meleeTimer / MELEE_ANIM;
        return Math.sin(Math.PI * Math.min(1, t * 1.15)) * 7;
    }

    /** আঘাতের অ্যানিমেশন শুরু (Game.melee() ডাকে) */
    public void startMelee() {
        meleeTimer = MELEE_ANIM;
    }

    public boolean isMeleeing() {
        return meleeTimer > 0;
    }

    // হাত + অস্ত্র কাঁধ থেকে মাউসের দিকে ঘোরানো। প্রতিটি অস্ত্রের নিজস্ব গুলির ভঙ্গি, মসৃণ reload ও melee swing।
    private void drawWeaponArm(GraphicsContext gc) {
        WeaponType type = getWeapon().getType();
        Image arm = Cosmetics.arm(type.armSprite, look);
        double side = facingRight ? 1 : -1;

        double angle = aimAngle;
        double kickAngle = 0.09 + 0.13 * type.traits.kick;      // ধাক্কা যত বেশি, নল তত উপরে ওঠে
        angle = angle - side * recoil * kickAngle;              // নল উপরে ওঠে
        double pullBack = recoil * (4 + 5 * type.traits.kick);

        // ---- অস্ত্র-ভিত্তিক গুলির পরের ভঙ্গি (sinceShot = শেষ গুলির পর কত সেকেন্ড) ----
        switch (type) {
            case SHOTGUN -> {            // pump: হাত পেছনে টেনে আবার সামনে
                if (sinceShot > 0.16 && sinceShot < 0.5) {
                    pullBack += Math.sin((sinceShot - 0.16) / 0.34 * Math.PI) * 8;
                    angle += side * 0.05 * Math.sin((sinceShot - 0.16) / 0.34 * Math.PI);
                }
            }
            case RIFLE -> {              // bolt: নল সামান্য উঠে নামে, হাত একটু পেছনে
                if (sinceShot > 0.22 && sinceShot < 0.62) {
                    double s = Math.sin((sinceShot - 0.22) / 0.4 * Math.PI);
                    angle -= side * 0.07 * s;
                    pullBack += 3 * s;
                }
            }
            case SMG -> {                // দ্রুত কাঁপুনি (জিটার)
                angle += side * Math.sin(sinceShot * 140) * 0.022 * recoil;
            }
            default -> {                 // পিস্তল: slide পেছনে কিক (recoil এ আছে)
                if (sinceShot < 0.1) {
                    pullBack += 2 * (1 - sinceShot / 0.1);
                }
            }
        }

        // ---- মসৃণ reload: হাত নামে → থাকে → ওঠে (আগে এক ঝটকায় নামত) ----
        if (reloading) {
            double p = getReloadProgress();
            double down = smooth(p / 0.18) * (1 - smooth((p - 0.82) / 0.18));
            angle += side * 0.95 * down;
            pullBack += 3 * down;
            // ম্যাগাজিন বদলের "ঝাঁকুনি" মাঝামাঝি সময়ে
            double mid = Math.sin(Math.PI * Math.min(1, Math.max(0, (p - 0.35) / 0.3)));
            angle += side * 0.08 * mid * Math.sin(p * 40);
            if (type == WeaponType.SHOTGUN) {
                pullBack += Math.abs(Math.sin(p * Math.PI * 5)) * 3 * down;   // শেল ঢোকানোর ওঠানামা
            }
        }

        // ---- melee swing: প্রস্তুতি (উপরে) → আঘাত (নিচে) → ফেরা ----
        double reach = 0;
        if (meleeTimer > 0) {
            double t = 1 - meleeTimer / MELEE_ANIM;
            double swing;
            if (t < 0.3) {
                swing = -0.9 * smooth(t / 0.3);
            } else if (t < 0.62) {
                swing = -0.9 + 2.1 * smooth((t - 0.3) / 0.32);
            } else {
                swing = 1.2 * (1 - smooth((t - 0.62) / 0.38));
            }
            angle += side * swing;
            reach = t >= 0.3 && t < 0.7 ? 6 * Math.sin((t - 0.3) / 0.4 * Math.PI) : 0;
        }

        gc.save();
        gc.translate(getShoulderX() + (facingRight ? 1 : -1) * meleeLunge(), getShoulderY());
        gc.rotate(Math.toDegrees(angle));
        if (!facingRight) {
            gc.scale(1, -1); // বামে তাকালে অস্ত্র উল্টো না হয়ে সোজা থাকে
        }
        gc.drawImage(arm, -pullBack + reach, -2.5 * Level.SCALE, arm.getWidth() * Level.SCALE, arm.getHeight() * Level.SCALE);
        gc.restore();
    }
}
