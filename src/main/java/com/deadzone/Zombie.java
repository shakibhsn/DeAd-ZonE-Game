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
        BOSS(36, 70, 56, 112, 500, 30, "zombie_brute.png", 5, 560, 0.60, 1.3);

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
    private enum BossState { CHASE, CHARGE_WINDUP, CHARGING, STOMP_WINDUP, STOMP_AIR, RECOVER }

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
        pounceAnim = Math.max(0, pounceAnim - dt);
        time = time + dt;

        double dx = player.getCenterX() - getCenterX();
        double dy = player.getCenterY() - getCenterY();
        double target = 0;
        boolean busy = false;   // বিশেষ কাজে ব্যস্ত থাকলে সাধারণ লাফ দেয় না

        if (stunTimer > 0) {
            stunTimer = stunTimer - dt;   // থমকে আছে: চলে না
        } else {
            switch (type) {
                case SPITTER -> target = spitterAi(dt, dx, dy);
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
            return Math.signum(dx) * speed;
        }
        return 0;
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
    private double bossAi(double dt, double dx) {
        enraged = health * 2 <= maxHealth;             // অর্ধেক স্বাস্থ্যে রেগে যায়: দ্রুত ও ঘন ঘন আক্রমণ
        bossTimer = bossTimer - dt;
        abilityTimer = abilityTimer - dt;
        double dir = dx >= 0 ? 1 : -1;

        switch (bossState) {
            case CHASE -> {
                double chaseSpeed = speed * (enraged ? 1.35 : 1.0);
                if (abilityTimer <= 0 && onGround && Math.abs(dx) < 720) {
                    boolean farAway = Math.abs(dx) > 260;
                    // দূরে থাকলে চার্জ, কাছে থাকলে স্টম্প; রাগলে মাঝে মাঝে উল্টোটাও
                    boolean charge = farAway ^ (enraged && Math.random() < 0.3);
                    facingRight = dx > 0;
                    if (charge) {
                        bossState = BossState.CHARGE_WINDUP;
                        bossTimer = enraged ? 0.6 : 0.85;
                    } else {
                        bossState = BossState.STOMP_WINDUP;
                        bossTimer = enraged ? 0.45 : 0.65;
                    }
                    return 0;
                }
                return chase(dx) != 0 ? Math.signum(dx) * chaseSpeed : 0;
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
            default -> {   // RECOVER: হাঁপাচ্ছে — এই সময়টাই প্লেয়ারের সুযোগ
                if (bossTimer <= 0) {
                    bossState = BossState.CHASE;
                    abilityTimer = enraged ? 2.2 : 3.6;
                }
                return 0;
            }
        }
    }

    // চলার পরে বসের অবস্থা: দেয়ালে ঠেকলে চার্জ থামে, লাফিয়ে নামলে শকওয়েভ
    private void bossAfterMove(boolean blocked) {
        if (bossState == BossState.CHARGING && blocked) {
            bossState = BossState.RECOVER;
            bossTimer = 0.9;
        }
        if (bossState == BossState.STOMP_AIR && onGround && airTime > 0.15) {
            pendingShockwave = true;
            bossState = BossState.RECOVER;
            bossTimer = 0.6;
        }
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

        double footX = x + width / 2 + off;
        double footY = y + height + type.scale;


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
            case BOSS:
                if (bossState == BossState.CHARGE_WINDUP) {
                    return Color.rgb(255, 40, 20, 0.35 + 0.25 * Math.sin(time * 25));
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
