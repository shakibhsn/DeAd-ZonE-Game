package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.Blend;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.ColorInput;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * Zombie = শত্রু। প্লেয়ারের দিকে হাঁটে; দেয়ালে ঠেকলে বা প্লেয়ার উপরে থাকলে লাফ দেয়।
 *
 * পাঁচ ধরনের আচরণ:
 *  WALKER  (সাধারণ)      : সোজা হেঁটে এসে থাবা মারে।
 *  RUNNER  (দ্রুত)       : কাছে এলে একটু নিচু হয়ে প্লেয়ারের দিকে ঝাঁপ (pounce) দেয়।
 *  BRUTE   (ভারী ট্যাংক)  : ধীর, অনেক শক্ত; হাত তুলে মাটিতে থাবড়া মারে।
 *  SPITTER (দূরের থুতু)   : দূরে থেকে অ্যাসিডের থুতু ছোড়ে, কাছে এলে পিছিয়ে যায়।
 *  BOSS    (বিশেষ বস)    : চার্জ (ধেয়ে আসা) ও স্টম্প (লাফিয়ে শকওয়েভ) — রেগে গেলে আরও দ্রুত।
 */
public class Zombie extends Entity {

    public enum Type {
        //      স্বাস্থ্য, গতি, চওড়া, উঁচু, স্কোর, ক্ষতি, ছবি, ছবির scale, লাফ, আক্রমণ-অ্যানিমেশন, আক্রমণের বিরতি
        WALKER(3, 75, 28, 64, 10, 12, "zombie_walker.png", 3, 700, 0.30, 0.9),
        RUNNER(2, 165, 26, 62, 15, 9, "zombie_runner.png", 3, 760, 0.25, 0.9),
        BRUTE(9, 55, 40, 88, 40, 26, "zombie_brute.png", 4, 600, 0.55, 0.9),
        SPITTER(4, 60, 28, 64, 25, 8, "zombie_walker.png", 3, 650, 0.30, 1.0),
        BOSS(36, 70, 56, 112, 500, 30, "zombie_brute.png", 5, 560, 0.60, 1.3),
        // নতুন ধরন (Phase 5): শেষে যোগ, কারণ Ambush ordinal সেভ করে। ছবি = বিদ্যমান শিট + রঙের ছোপ
        CRAWLER(2, 95, 34, 26, 12, 8, "zombie_walker.png", 2, 0, 0.30, 0.9),
        ARMORED(12, 45, 34, 70, 45, 14, "zombie_walker.png", 3, 600, 0.45, 1.0),
        EXPLODER(3, 110, 30, 62, 30, 6, "zombie_runner.png", 3, 700, 0.25, 0.9),
        STALKER(4, 120, 26, 62, 30, 11, "zombie_runner.png", 3, 760, 0.25, 0.9);

        final int health;
        final double speed;
        final double w;
        final double h;
        final int points;
        final int damage;
        final String sprite;
        final int scale;
        final double jump;
        final double attackAnim;      // থাবার অ্যানিমেশন কতক্ষণ চলে
        final double attackCooldown;  // ছোঁয়ার পর পরের আক্রমণ পর্যন্ত বিরতি

        Type(int health, double speed, double w, double h, int points, int damage,
             String sprite, int scale, double jump, double attackAnim, double attackCooldown) {
            this.health = health;
            this.speed = speed;
            this.w = w;
            this.h = h;
            this.points = points;
            this.damage = damage;
            this.sprite = sprite;
            this.scale = scale;
            this.jump = jump;
            this.attackAnim = attackAnim;
            this.attackCooldown = attackCooldown;
        }
    }

    /** বসের অবস্থা (state machine): এক সময়ে একটাই কাজ করে */
    private enum BossState { CHASE, CHARGE_WINDUP, CHARGING, STOMP_WINDUP, STOMP_AIR, RECOVER, ROAR, SUMMON, SPIT_WINDUP }

    // ---- স্পিটারের নিয়ম ----
    private static final double SPITTER_MIN_RANGE = 210;   // এর কাছে এলে পিছিয়ে যায়
    private static final double SPITTER_MAX_RANGE = 400;   // এর দূরে থাকলে এগিয়ে আসে
    private static final double SPIT_WINDUP = 0.55;
    private static final double SPIT_RANGE = 540;

    // ---- রানারের ঝাঁপ ----
    private static final double POUNCE_WINDUP = 0.20;
    private static final double POUNCE_MIN = 90;
    private static final double POUNCE_MAX = 210;

    // ---- বসের নিয়ম ----
    private static final double CHARGE_SPEED = 430;
    private static final double CHARGE_TIME = 0.85;

    private final Type type;
    private final double speed;
    private int health;
    private final int maxHealth;

    private boolean facingRight = true;
    private double attackTimer = 0;   // ছোঁয়ার পর পরের আক্রমণ পর্যন্ত বিরতি
    private double stunTimer = 0;     // গুলি খেলে একটু থমকে যায়
    private double flashTimer = 0;
    private double hitTimer = 0;      // গুলি/আঘাত খাওয়ার প্রতিক্রিয়া (পিছিয়ে হেলা + সাদা ঝলক)
    private double hitDir = 1;
    private static final double HIT_ANIM = 0.2;
    private double jumpTimer = 0;
    private double animTimer;
    private int frame = 0;

    // অ্যানিমেশন
    private double attackAnim = 0;    // বাকি সময় (সেকেন্ড); 0 হলে অ্যানিমেশন নেই
    private double time = 0;

    // স্পিটার
    private double spitCooldown = 1.0 + Math.random() * 1.5;
    private double spitWindup = 0;
    private boolean pendingSpit = false;

    // রানার
    private double pounceCooldown = 0.5 + Math.random();
    private double pounceWindup = 0;
    private double pounceAnim = 0;

    // বস
    private BossState bossState = BossState.CHASE;
    private double bossTimer = 0;
    private double abilityTimer = 2.0;
    private double chargeDir = 1;
    private double airTime = 0;
    private boolean pendingShockwave = false;
    private boolean enraged = false;
    private boolean advanced = false;        // কাম্পেইনের শেষ বস: তিন ধাপ
    private int phase = 1;
    private boolean pendingRoar = false;
    private boolean pendingSummon = false;
    private int pendingVolley = 0;
    private double summonTimer = 8;
    private double echoTimer = 0;            // ধাপ ৩ এ স্টম্পের দ্বিতীয় ঢেউ

    // ট্যাংক
    private double slamCooldown = 3 + Math.random() * 3;
    private double slamWindup = 0;

    // সাধারণ জম্বির ঝাঁপ (walker surge)
    private double surgeAt = 2 + Math.random() * 4;

    // নতুন ধরন: Exploder (ফিউজ ও বিস্ফোরণ), Stalker (অদৃশ্য ভাব), Armored (সামনে বর্ম)
    private static final double EXPLODER_TRIGGER = 90;
    private static final double EXPLODER_FUSE = 0.9;
    private static final double STALKER_CLOAK_SPEED = 1.35;
    private static final double ARMOR_FRONT_FACTOR = 0.4;      // সামনে থেকে লাগলে ক্ষতির ৪০%
    private double fuse = 0;
    private boolean pendingBlast = false;
    private double playerDist = 1000;
    private double revealTimer = 0;

    public Zombie(Type type, double x, double groundY, double speedMultiplier, double healthBonusMultiplier) {
        super(x, groundY - type.h, type.w, type.h);
        this.type = type;
        this.speed = type.speed * speedMultiplier * (0.9 + Math.random() * 0.25);
        this.maxHealth = (int) Math.ceil(type.health * healthBonusMultiplier);
        this.health = maxHealth;
        this.animTimer = Math.random() * 0.3; // সবাই একসাথে একই ভঙ্গিতে হাঁটবে না
    }

    public Type getType() {
        return type;
    }

    public int getDamage() {
        return type.damage;
    }

    public int getPoints() {
        return type.points;
    }

    public int getHealth() {
        return health;
    }

    public int getMaxHealth() {
        return maxHealth;
    }

    public boolean isFacingRight() {
        return facingRight;
    }

    public boolean isBoss() {
        return type == Type.BOSS;
    }

    public boolean isEnraged() {
        return enraged;
    }

    /** থুতু ছোড়ার সময় হলে একবার true দেয় (Game থুতুর বস্তু বানায়) */
    public boolean takeSpit() {
        boolean r = pendingSpit;
        pendingSpit = false;
        return r;
    }

    /** বস লাফিয়ে নামলে একবার true দেয় (Game শকওয়েভ বানায়) */
    public boolean takeShockwave() {
        boolean r = pendingShockwave;
        pendingShockwave = false;
        return r;
    }

    public double getMouthX() {
        return getCenterX() + (facingRight ? 14 : -14);
    }

    public double getMouthY() {
        return y + 16;
    }

    // =========================== AI ===========================
    public void update(double dt, Player player, Level level) {
        attackTimer = attackTimer - dt;
        jumpTimer = jumpTimer - dt;
        flashTimer = flashTimer - dt;
        hitTimer = Math.max(0, hitTimer - dt);
        attackAnim = Math.max(0, attackAnim - dt);
        revealTimer = Math.max(0, revealTimer - dt);
        pounceAnim = Math.max(0, pounceAnim - dt);
        time = time + dt;
        if (echoTimer > 0) {
            echoTimer = echoTimer - dt;
            if (echoTimer <= 0) {
                pendingShockwave = true;       // ধাপ ৩: দ্বিতীয় ঢেউ
            }
        }

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        playerDist = Math.abs(dx);
        double target = 0;
        boolean busy = false;   // বিশেষ কাজে ব্যস্ত থাকলে সাধারণ লাফ দেয় না

        if (stunTimer > 0) {
            stunTimer = stunTimer - dt;   // থমকে আছে: চলে না
        } else {
            switch (type) {
                case SPITTER -> target = spitterAi(dt, dx, dy);
                case BRUTE -> {
                    target = chase(dx);
                    if (bruteSlamAi(dt, dx, dy)) {
                        target = 0;
                        busy = true;
                    }
                }
                case BOSS -> {
                    target = bossAi(dt, dx);
                    busy = bossState != BossState.CHASE;
                }
                case RUNNER -> {
                    target = chase(dx);
                    if (runnerPounceAi(dt, dx, dy)) {
                        target = 0;
                        busy = true;
                    }
                }
                case EXPLODER -> {
                    target = chase(dx);
                    exploderAi(dt, dx);
                }
                case STALKER -> target = chase(dx) * (cloakAlpha() < 0.9 ? STALKER_CLOAK_SPEED : 1.0);
                default -> target = chase(dx);
            }
        }

        double accel = onGround ? 1800 : 900;
        if (vx < target) {
            vx = Math.min(target, vx + accel * dt);
        } else if (vx > target) {
            vx = Math.max(target, vx - accel * dt);
        }
        if (type == Type.BOSS && bossState == BossState.CHARGING) {
            vx = chargeDir * CHARGE_SPEED;   // চার্জের সময় গতি জোর করে ধরে রাখা
        }

        applyGravity(dt, 1.0);
        boolean blocked = moveX(dt, level);
        moveY(dt, level);
        clampToLevel(level);

        if (type == Type.BOSS) {
            bossAfterMove(blocked);
        }

        // লাফ: (১) সামনে দেয়াল, অথবা (২) প্লেয়ার উপরের প্ল্যাটফর্মে ও কাছাকাছি
        boolean playerAbove = player.getY() + Player.HEIGHT < y + height - 40 && Math.abs(dx) < 220;
        if (onGround && jumpTimer <= 0 && (blocked || playerAbove) && stunTimer <= 0 && !busy) {
            vy = -type.jump;
            onGround = false;
            jumpTimer = 0.9;
        }

        // হাঁটার অ্যানিমেশন
        double frameTime = type == Type.RUNNER ? 0.09 : (type == Type.BRUTE || type == Type.BOSS ? 0.2 : 0.16);
        animTimer = animTimer + dt;
        if (animTimer >= frameTime) {
            animTimer = animTimer - frameTime;
            frame = (frame + 1) % 4;
        }
    }

    /** সাধারণ: প্লেয়ারের দিকে হাঁটা */
    private double chase(double dx) {
        if (Math.abs(dx) > 10) {
            facingRight = dx > 0;
            double mult = 1.0;
            if (type == Type.WALKER) {                       // সাধারণ জম্বি মাঝে মাঝে হঠাৎ ঝাঁপ দিয়ে এগোয় (০.৬ সেকেন্ড, ১.৭ গুণ)
                if (time >= surgeAt && time < surgeAt + 0.6 && Math.abs(dx) > 120) {
                    mult = 1.7;
                } else if (time >= surgeAt + 0.6) {
                    surgeAt = time + 3 + Math.random() * 3;
                }
            }
            return Math.signum(dx) * speed * mult;
        }
        return 0;
    }

    // ---- বসের ঘটনা: Game একবার করে নেয় ----
    public int getPhase() {
        return phase;
    }

    public boolean isAdvanced() {
        return advanced;
    }

    /** কাম্পেইনের শেষ বস বানানো: তিন ধাপ, মিনিয়ন, থুতুর ঝাঁক */
    public void setAdvanced(boolean on) {
        this.advanced = on;
    }

    public boolean takeRoar() {
        boolean r = pendingRoar;
        pendingRoar = false;
        return r;
    }

    public boolean takeSummon() {
        boolean r = pendingSummon;
        pendingSummon = false;
        return r;
    }

    /** থুতুর ঝাঁকে কয়টি ছুড়তে হবে (না থাকলে ০) */
    public int takeSpitVolley() {
        int n = pendingVolley;
        pendingVolley = 0;
        return n;
    }

    /** ভিড়ে জম্বিরা এক জায়গায় জমে না যাক — Game ছোট ধাক্কা দেয় */
    public void nudgeX(double dxPixels) {
        x = x + dxPixels;
    }

    // ---------- স্পিটার: দূরত্ব রাখে, দাঁড়িয়ে থুতু ছোড়ে ----------
    private double spitterAi(double dt, double dx, double dy) {
        double dist = Math.abs(dx);
        facingRight = dx > 0;
        spitCooldown = spitCooldown - dt;

        if (spitWindup > 0) {                 // থুতু জমাচ্ছে: স্থির দাঁড়িয়ে
            spitWindup = spitWindup - dt;
            if (spitWindup <= 0) {
                pendingSpit = true;
                spitCooldown = 2.2 + Math.random() * 1.2;
                attackAnim = 0.25;             // ছুড়ে দেওয়ার ঝাঁকুনি
            }
            return 0;
        }
        if (dist < SPITTER_MIN_RANGE) {
            return -Math.signum(dx) * speed;   // খুব কাছে: পিছিয়ে যায়
        }
        if (dist > SPITTER_MAX_RANGE) {
            return Math.signum(dx) * speed;    // বেশি দূরে: এগিয়ে আসে
        }
        if (spitCooldown <= 0 && dist < SPIT_RANGE) {
            spitWindup = SPIT_WINDUP;
        }
        return 0;
    }

    // ---------- রানার: কাছে এলে ঝাঁপ। ঝাঁপের প্রস্তুতিতে true দেয় (স্থির থাকে) ----------
    private boolean runnerPounceAi(double dt, double dx, double dy) {
        pounceCooldown = pounceCooldown - dt;
        if (pounceWindup > 0) {
            pounceWindup = pounceWindup - dt;
            facingRight = dx > 0;
            if (pounceWindup <= 0 && onGround) {
                vx = Math.signum(dx) * 560;
                vy = -300;
                onGround = false;
                pounceAnim = 0.35;
                pounceCooldown = 2.0 + Math.random();
            }
            return true;
        }
        double dist = Math.abs(dx);
        if (onGround && pounceCooldown <= 0 && dist > POUNCE_MIN && dist < POUNCE_MAX && Math.abs(dy) < 70) {
            pounceWindup = POUNCE_WINDUP;
            return true;
        }
        return false;
    }

    // ---------- বস: অবস্থা-যন্ত্র (state machine) ----------
    // advanced (কাম্পেইনের শেষ বস) = তিন ধাপ: ১) চার্জ+স্টম্প  ২) মিনিয়ন ডাকে, দ্রুত  ৩) অ্যাসিড থুতুর ঝাঁক, দ্বিগুণ স্টম্প।
    // advanced নয় (Endless এর বস) = আগের মতোই: অর্ধেক স্বাস্থ্যে রেগে যায়।
    private void updateBossPhase() {
        double ratio = (double) health / maxHealth;
        int np = !advanced ? (ratio <= 0.5 ? 2 : 1) : (ratio > 2.0 / 3 ? 1 : ratio > 1.0 / 3 ? 2 : 3);
        if (np > phase) {
            phase = np;
            if (advanced) {                      // নতুন ধাপে গর্জন: এক সেকেন্ড থেমে দাঁড়ায় (প্লেয়ারের শ্বাস নেওয়ার সুযোগ)
                bossState = BossState.ROAR;
                bossTimer = 1.0;
                pendingRoar = true;
            }
        }
        enraged = phase >= 2;
    }

    private double phaseSpeed() {
        return phase >= 3 ? 1.45 : phase == 2 ? 1.25 : 1.0;
    }

    private double abilityCooldown() {
        return phase >= 3 ? 1.7 : phase == 2 ? 2.4 : 3.6;
    }

    private double bossAi(double dt, double dx) {
        updateBossPhase();
        bossTimer = bossTimer - dt;
        abilityTimer = abilityTimer - dt;
        summonTimer = summonTimer - dt;
        double dir = dx >= 0 ? 1 : -1;

        switch (bossState) {
            case ROAR -> {
                facingRight = dx > 0;
                if (bossTimer <= 0) {
                    bossState = BossState.CHASE;
                    abilityTimer = 1.0;
                }
                return 0;
            }
            case CHASE -> {
                if (abilityTimer <= 0 && onGround && Math.abs(dx) < 760) {
                    facingRight = dx > 0;
                    double dist = Math.abs(dx);
                    if (advanced && phase >= 2 && summonTimer <= 0) {            // মিনিয়ন ডাকা
                        bossState = BossState.SUMMON;
                        bossTimer = 0.7;
                        summonTimer = 11;
                    } else if (advanced && phase >= 3 && Math.random() < 0.4) {   // থুতুর ঝাঁক (কাছে-দূরে যেকোনো দূরত্বে)
                        bossState = BossState.SPIT_WINDUP;
                        bossTimer = 0.6;
                    } else {
                        // দূরে থাকলে চার্জ, কাছে থাকলে স্টম্প; রাগলে মাঝে মাঝে উল্টোটাও
                        boolean charge = (dist > 260) ^ (enraged && Math.random() < 0.3);
                        if (charge) {
                            bossState = BossState.CHARGE_WINDUP;
                            bossTimer = phase >= 2 ? 0.6 : 0.85;
                        } else {
                            bossState = BossState.STOMP_WINDUP;
                            bossTimer = phase >= 2 ? 0.45 : 0.65;
                        }
                    }
                    return 0;
                }
                return chase(dx) != 0 ? Math.signum(dx) * speed * phaseSpeed() : 0;
            }
            case CHARGE_WINDUP -> {
                facingRight = dx > 0;                  // লক্ষ্য ঠিক করে (প্রস্তুতির শেষে দিক স্থির)
                if (bossTimer <= 0) {
                    chargeDir = dir;
                    bossState = BossState.CHARGING;
                    bossTimer = CHARGE_TIME;
                }
                return 0;
            }
            case CHARGING -> {
                if (bossTimer <= 0) {
                    bossState = BossState.RECOVER;
                    bossTimer = 0.7;
                }
                return chargeDir * CHARGE_SPEED;
            }
            case STOMP_WINDUP -> {
                facingRight = dx > 0;
                if (bossTimer <= 0) {
                    vy = -640;
                    vx = dir * 110;
                    onGround = false;
                    airTime = 0;
                    bossState = BossState.STOMP_AIR;
                }
                return 0;
            }
            case STOMP_AIR -> {
                airTime = airTime + dt;
                return dir * 110;
            }
            case SUMMON -> {
                facingRight = dx > 0;
                if (bossTimer <= 0) {
                    pendingSummon = true;              // Game মিনিয়ন বানায়
                    bossState = BossState.RECOVER;
                    bossTimer = 0.5;
                }
                return 0;
            }
            case SPIT_WINDUP -> {
                facingRight = dx > 0;
                if (bossTimer <= 0) {
                    pendingVolley = 3;                 // Game তিনটি থুতু ছোড়ে
                    bossState = BossState.RECOVER;
                    bossTimer = 0.6;
                }
                return 0;
            }
            default -> {   // RECOVER: হাঁপাচ্ছে — এই সময়টাই প্লেয়ারের সুযোগ
                if (bossTimer <= 0) {
                    bossState = BossState.CHASE;
                    abilityTimer = abilityCooldown();
                }
                return 0;
            }
        }
    }

    // ---------- ট্যাংকের মাটিতে থাবড়া (ছোট শকওয়েভ) ----------
    private boolean bruteSlamAi(double dt, double dx, double dy) {
        slamCooldown = slamCooldown - dt;
        if (slamWindup > 0) {
            slamWindup = slamWindup - dt;
            facingRight = dx > 0;
            if (slamWindup <= 0) {
                pendingShockwave = true;
                slamCooldown = 6 + Math.random() * 3;
            }
            return true;                                // প্রস্তুতির সময় দাঁড়িয়ে থাকে
        }
        if (onGround && slamCooldown <= 0 && Math.abs(dx) < 230 && Math.abs(dy) < 80) {
            slamWindup = 0.55;
            attackAnim = 0.55;                          // হাত তুলে নামানোর ভঙ্গি (আগের brute অ্যানিমেশন)
            return true;
        }
        return false;
    }

    // চলার পরে বসের অবস্থা: দেয়ালে ঠেকলে চার্জ থামে, লাফিয়ে নামলে শকওয়েভ
    private void bossAfterMove(boolean blocked) {
        if (bossState == BossState.CHARGING && blocked) {
            bossState = BossState.RECOVER;
            bossTimer = 0.9;
        }
        if (bossState == BossState.STOMP_AIR && onGround && airTime > 0.15) {
            pendingShockwave = true;
            if (advanced && phase >= 3) {
                echoTimer = 0.35;                       // ধাপ ৩: দ্বিতীয় ঢেউ একটু পরে
            }
            bossState = BossState.RECOVER;
            bossTimer = 0.6;
        }
    }

    // ---- নতুন ধরন ----
    /** Exploder: কাছে এলে ফিউজ জ্বলে; ফিউজ শেষে একবার বিস্ফোরণের সংকেত */
    private void exploderAi(double dt, double dx) {
        if (fuse <= 0 && Math.abs(dx) < EXPLODER_TRIGGER) {
            fuse = EXPLODER_FUSE;
        } else if (fuse > 0) {
            fuse -= dt;
            if (fuse <= 0) {
                pendingBlast = true;
            }
        }
    }

    public boolean isFusing() {
        return fuse > 0;
    }

    /** ফিউজ শেষ হলে একবার true (Game জম্বিটিকে মেরে বিস্ফোরণ ঘটায়) */
    public boolean takeBlast() {
        boolean r = pendingBlast;
        pendingBlast = false;
        return r;
    }

    /** Stalker: দূরে প্রায় অদৃশ্য (০.৩), কাছে/আঘাত/আক্রমণের সময় পুরো দৃশ্যমান। অন্য ধরনে সবসময় ১.০ */
    public double cloakAlpha() {
        if (type != Type.STALKER || revealTimer > 0 || attackAnim > 0) {
            return 1.0;
        }
        return Math.max(0.3, Math.min(1.0, 0.3 + (260 - playerDist) / 200.0));
    }

    /** আক্রমণ করা যাবে কিনা; করলে বিরতি শুরু ও আক্রমণের অ্যানিমেশন চালু */
    public boolean tryAttack() {
        if (attackTimer <= 0) {
            attackTimer = type.attackCooldown;
            attackAnim = type.attackAnim;
            return true;
        }
        return false;
    }

    /** আঘাত লাগা: স্বাস্থ্য কমে, ধাক্কা খায়। মরলে true দেয়। */
    public boolean hit(int damage, double knockDirection, double knockStrength) {
        if (type == Type.ARMORED && facingRight == (knockDirection < 0)) {
            damage = Math.max(1, (int) Math.round(damage * ARMOR_FRONT_FACTOR));   // সামনে থেকে লাগলে বর্মে কমে; পেছন থেকে পুরো
        }
        revealTimer = 1.0;
        health = health - damage;
        flashTimer = 0.09;
        hitTimer = HIT_ANIM;
        hitDir = knockDirection >= 0 ? 1 : -1;
        switch (type) {
            case BOSS -> {
                // বস থমকায় না; ধাক্কাও প্রায় লাগে না (চার্জের সময় একদমই না)
                if (bossState != BossState.CHARGING && bossState != BossState.STOMP_AIR) {
                    vx = knockDirection * knockStrength * 0.05;
                }
            }
            case BRUTE -> {
                stunTimer = 0.08;
                vx = knockDirection * knockStrength * 0.4;
            }
            default -> {
                stunTimer = 0.18;
                vx = knockDirection * knockStrength;
                if (type == Type.SPITTER && spitWindup > 0) {
                    spitWindup = 0;              // গুলি খেলে থুতু জমানো ভেঙে যায়
                }
                pounceWindup = 0;
            }
        }
        return health <= 0;
    }

    // =========================== আঁকা ===========================
    public void draw(GraphicsContext gc) {
        double dir = facingRight ? 1 : -1;

        // ছায়া (বসের নিচে লালচে আভা)
        if (type == Type.BOSS) {
            double pulse = 0.25 + 0.1 * Math.sin(time * 4);
            gc.setFill(Color.rgb(enraged ? 220 : 140, 0, 20, pulse));
            gc.fillOval(x - 22, y + height - 14, width + 44, 20);
        }
        gc.setFill(Color.rgb(0, 0, 0, 0.3));
        gc.fillOval(x - 2, y + height - 5, width + 4, 8);

        if (type == Type.BOSS && bossState == BossState.CHARGE_WINDUP) {
            // চার্জের সতর্কতা: সামনে লাল পথ
            double a = 0.18 + 0.12 * Math.sin(time * 25);
            gc.setFill(Color.rgb(255, 40, 40, a));
            double len = CHARGE_SPEED * CHARGE_TIME;
            gc.fillRect(facingRight ? x + width : x - len, y + height - 10, len, 10);
        }

        double drawW = 16 * type.scale;
        double drawH = 24 * type.scale;
        Image sheet = Assets.image(type.sprite);

        // ---- ভঙ্গি: ঘোরানো (lean), চ্যাপ্টা/লম্বা (sx, sy), সরানো (off) ----
        double lean = 0;
        double sx = 1;
        double sy = 1;
        double off = 0;
        double glow = 0;   // স্পিটারের গলার আভা

        if (attackAnim > 0 && type != Type.SPITTER) {
            double t = 1 - attackAnim / type.attackAnim;      // 0 → 1
            double s = Math.sin(t * Math.PI);
            switch (type) {
                case WALKER -> {            // সামনে ঝুঁকে থাবা
                    lean = dir * s * 14;
                    off = dir * s * 6;
                }
                case RUNNER -> {            // দ্রুত খামচি
                    lean = dir * s * 20;
                    sx = 1 + 0.12 * s;
                    sy = 1 - 0.1 * s;
                }
                default -> {                // BRUTE / BOSS: হাত তুলে মাটিতে থাবড়া
                    if (t < 0.5) {
                        double u = t / 0.5;
                        sy = 1 + 0.12 * u;
                        lean = -dir * 8 * u;
                    } else {
                        double u = (t - 0.5) / 0.5;
                        sy = 1.12 - 0.3 * u;
                        sx = 1 + 0.15 * u;
                        lean = dir * 14 * u;
                    }
                }
            }
        }
        if (type == Type.SPITTER) {
            if (spitWindup > 0) {           // মাথা পেছনে, গলা ফোলে ও জ্বলে
                double u = 1 - spitWindup / SPIT_WINDUP;
                lean = -dir * 14 * u;
                sx = 1 + 0.12 * u;
                sy = 1 + 0.06 * u;
                glow = u;
            } else if (attackAnim > 0) {    // ছোড়ার ঝাঁকুনি: সামনে ঝুঁকে
                double u = attackAnim / 0.25;
                lean = dir * 16 * u;
                off = dir * 5 * u;
            }
        }
        if (type == Type.RUNNER) {
            if (pounceWindup > 0) {         // ঝাঁপের আগে নিচু হওয়া
                sy = 0.82;
                sx = 1.12;
                lean = dir * 8;
            } else if (pounceAnim > 0) {    // শূন্যে ছুটে যাওয়া
                lean = dir * 22;
                sx = 1.12;
                sy = 0.9;
            }
        }
        if (type == Type.BOSS) {
            switch (bossState) {
                case CHARGE_WINDUP -> {     // কাঁপে ও পেছনে ঝুঁকে
                    off = (Math.random() - 0.5) * 6;
                    lean = -dir * 10;
                    sy = 0.94;
                }
                case CHARGING -> {
                    lean = dir * 16;
                    sx = 1.1;
                    sy = 0.92;
                }
                case STOMP_WINDUP -> {      // হাঁটু ভেঙে নিচু হয়
                    sy = 0.8;
                    sx = 1.12;
                }
                case STOMP_AIR -> {
                    sy = 1.1;
                    sx = 0.92;
                }
                case ROAR -> {              // গর্জন: পেছনে ঝুঁকে কাঁপে
                    off = (Math.random() - 0.5) * 4;
                    lean = -dir * 12;
                    sy = 1.08;
                    sx = 1.05;
                }
                case SUMMON -> {            // দুই হাত তুলে ডাকে
                    sy = 1.12;
                    lean = -dir * 4;
                }
                case SPIT_WINDUP -> {       // মাথা পেছনে, থুতু জমায়
                    lean = -dir * 16;
                    sx = 1.08;
                }
                case RECOVER -> {           // হাঁপাচ্ছে
                    lean = dir * 6;
                    sy = 0.95 + 0.02 * Math.sin(time * 14);
                }
                default -> { }
            }
        }

        // আঘাতের প্রতিক্রিয়া: গুলির দিক থেকে পেছনে হেলে যায়, সামান্য চেপে যায়, সাদা ঝলক দেয়
        double hk = hitTimer > 0 ? hitTimer / HIT_ANIM : 0;
        lean -= hitDir * 14 * hk;
        sy *= 1 - 0.08 * hk;
        sx *= 1 + 0.06 * hk;
        if (type == Type.CRAWLER) {                  // নিচু ও চওড়া ভঙ্গি (একই স্প্রাইট চেপে)
            sy *= 0.55;
            sx *= 1.15;
        }

        double footX = x + width / 2 + off;
        double footY = y + height + type.scale;


        if (type == Type.STALKER) {
            gc.setGlobalAlpha(cloakAlpha());
        }
        gc.save();
        gc.translate(footX, footY);
        gc.rotate(lean);
        gc.scale(dir * sx, sy);

        Color tint = hk > 0 ? Color.rgb(255, 255, 255, 0.75 * hk) : tintColor();
        if (tint != null) {
            Blend blend = new Blend(BlendMode.SRC_ATOP);
            blend.setTopInput(new ColorInput(-drawW / 2, -drawH, drawW, drawH, tint));
            gc.setEffect(blend);
        }
        gc.drawImage(sheet, frame * 16, 0, 16, 24, -drawW / 2, -drawH, drawW, drawH);
        gc.setEffect(null);

        decorate(gc, drawW, drawH, glow);
        gc.restore();
        gc.setGlobalAlpha(1.0);

        // আহত হলে মাথার উপর ছোট স্বাস্থ্য-রেখা (বসের জন্য আলাদা বড় বার HUD এ)
        if (health < maxHealth && type != Type.BOSS) {
            double bw = width + 10;
            double bx = x + width / 2 - bw / 2;
            gc.setFill(Color.rgb(0, 0, 0, 0.6));
            gc.fillRect(bx, y - 12, bw, 5);
            gc.setFill(type == Type.SPITTER ? Color.rgb(110, 200, 50) : Color.rgb(200, 40, 40));
            gc.fillRect(bx, y - 12, bw * Math.max(0, (double) health / maxHealth), 5);
        }
    }

    /**
     * মৃত্যুর অ্যানিমেশন (শুধু আঁকা): গুলির দিকে ঠেলে পেছনে পড়ে যায়, মাটিতে একটু পিছলায়, শেষে মিলিয়ে যায়।
     * age = মরার পর কত সেকেন্ড, total = পুরো অ্যানিমেশন কত সেকেন্ড, dir = ঠেলার দিক (+১ ডানে)।
     */
    public void drawDeath(GraphicsContext gc, double age, double total, double dir) {
        double t = Math.min(1, age / total);
        double fallT = Math.min(1, t / 0.55);
        double fall = fallT * fallT * (3 - 2 * fallT);                // মসৃণ পড়া
        double slide = dir * 46 * (1 - (1 - t) * (1 - t));            // ঠেলা, ধীরে থামে
        double alpha = t < 0.7 ? 1 : 1 - (t - 0.7) / 0.3;             // শেষ ৩০% এ মিলিয়ে যায়

        double drawW = 16 * type.scale;
        double drawH = 24 * type.scale;
        double face = facingRight ? 1 : -1;
        Image sheet = Assets.image(type.sprite);

        gc.setFill(Color.rgb(0, 0, 0, 0.3 * alpha));                  // ছায়া মাটিতে থাকে
        gc.fillOval(x + slide - 2, y + height - 5, width + 4 + 20 * fall, 8);

        gc.setGlobalAlpha(Math.max(0, alpha));
        gc.save();
        gc.translate(x + width / 2 + slide, y + height + type.scale);
        gc.rotate(-dir * 86 * fall);                                  // পেছনে উল্টে পড়ে
        gc.scale(face * (1 + 0.08 * fall), 1 - 0.12 * fall);
        Blend blend = new Blend(BlendMode.SRC_ATOP);
        blend.setTopInput(new ColorInput(-drawW / 2, -drawH, drawW, drawH, Color.rgb(90, 0, 0, 0.35 * fall)));
        gc.setEffect(blend);
        gc.drawImage(sheet, 0, 0, 16, 24, -drawW / 2, -drawH, drawW, drawH);
        gc.setEffect(null);
        gc.restore();
        gc.setGlobalAlpha(1.0);
    }

    // প্রতিটি ধরনের নিজস্ব রঙের ছোপ — এক নজরে চেনা যায়
    private Color tintColor() {
        switch (type) {
            case SPITTER:
                return Color.rgb(90, 220, 40, 0.45);          // বিষাক্ত সবুজ
            case CRAWLER:
                return Color.rgb(120, 70, 30, 0.40);
            case ARMORED:
                return Color.rgb(140, 155, 175, 0.50);
            case EXPLODER:
                return fuse > 0 ? Color.rgb(255, 120, 0, 0.40 + 0.30 * Math.sin(time * 30)) : Color.rgb(220, 90, 30, 0.30);
            case STALKER:
                return Color.rgb(60, 70, 120, 0.35);
            case BOSS:
                if (bossState == BossState.CHARGE_WINDUP) {
                    return Color.rgb(255, 40, 20, 0.35 + 0.25 * Math.sin(time * 25));
                }
                if (phase >= 3) {
                    return Color.rgb(200, 10, 40, 0.45 + 0.15 * Math.sin(time * 8));   // ধাপ ৩: স্পন্দিত গাঢ় লাল
                }
                return enraged ? Color.rgb(230, 20, 20, 0.45) : Color.rgb(120, 20, 150, 0.35);
            default:
                return null;
        }
    }

    // স্থানীয় স্থানাঙ্কে (পায়ের গোড়া = (0,0)) অতিরিক্ত সাজ
    private void decorate(GraphicsContext gc, double drawW, double drawH, double glow) {
        if (type == Type.SPITTER) {
            // ফোলা বিষের থলি (বুকে) — স্পন্দিত হয়
            double pulse = 1 + 0.08 * Math.sin(time * 5 + glow * 6);
            gc.setFill(Color.rgb(150, 255, 60, 0.85));
            gc.fillOval(-9 * pulse, -drawH * 0.52, 18 * pulse, 14 * pulse);
            gc.setFill(Color.rgb(230, 255, 150, 0.8));
            gc.fillOval(-4, -drawH * 0.52 + 2, 5, 4);
            if (glow > 0) {                              // মুখে জমা থুতুর আভা
                gc.setFill(Color.rgb(170, 255, 70, 0.35 + 0.5 * glow));
                double r = 6 + 10 * glow;
                gc.fillOval(10 - r / 2, -drawH * 0.82 - r / 2, r, r);
            }
} else if (type == Type.ARMORED) {            gc.setFill(Color.rgb(70, 78, 90));                 // বুকের ধাতব প্লেট            gc.fillRect(-11, -drawH * 0.64, 22, 20);            gc.setFill(Color.rgb(150, 162, 180));            gc.fillRect(-9, -drawH * 0.64 + 2, 18, 5);        } else if (type == Type.EXPLODER) {            gc.setFill(Color.rgb(170, 30, 30));                // বুকে বাঁধা বিস্ফোরক            gc.fillRect(-8, -drawH * 0.52, 16, 11);            gc.setFill(fuse > 0 && ((int) (time * 14)) % 2 == 0 ? Color.rgb(255, 255, 120) : Color.rgb(250, 190, 40));            gc.fillOval(-2, -drawH * 0.52 + 3, 5, 5);
        } else if (type == Type.BOSS) {
            // সোনালি মুকুট
            double top = -drawH - 2;
            gc.setFill(Color.rgb(250, 200, 40));
            gc.fillPolygon(new double[]{-16, -16, -8, 0, 8, 16, 16},
                    new double[]{top, top - 12, top - 5, top - 16, top - 5, top - 12, top},
                    7);
            gc.setFill(Color.rgb(220, 30, 30));
            gc.fillRect(-2, top - 8, 4, 4);
        }
    }
}
