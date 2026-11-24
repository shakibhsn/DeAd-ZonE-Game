package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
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
    private static final double COYOTE_TIME = 0.08;
    private static final double JUMP_BUFFER = 0.1;

    private boolean facingRight = true;
    private double coyoteTimer = 0;
    private double bufferTimer = 0;
    private double animTimer = 0;
    private int walkFrame = 0;

    // স্বাস্থ্য
    private int health = Config.PLAYER_MAX_HEALTH;
    private double damageTimer = 0;

    // অস্ত্র: [0] পিস্তল (শুরু থেকেই), [1] শটগান (খুঁজে পেতে হবে)
    private final WeaponState[] weapons = new WeaponState[2];
    private int current = 0;
    private boolean reloading = false;
    private double reloadTimer = 0;

    // লক্ষ্য (রেডিয়ানে, জগতের স্থানাঙ্কে)
    private double aimAngle = 0;

    public Player(double startX, double startY) {
        super(startX, startY, WIDTH, HEIGHT);
        resetWeapons();
    }

    public void reset(double startX, double startY) {
        x = startX;
        y = startY;
        vx = 0;
        vy = 0;
        health = Config.PLAYER_MAX_HEALTH;
        damageTimer = 0;
        reloading = false;
        current = 0;
        facingRight = true;
        resetWeapons();
    }

    private void resetWeapons() {
        weapons[0] = new WeaponState(WeaponType.PISTOL, true, WeaponType.PISTOL.magazine, 24);
        weapons[1] = new WeaponState(WeaponType.SHOTGUN, false, 0, 0);
        current = 0;
    }

    // =========================== update ===========================
    public void update(double dt, Input input, Level level) {
        double direction = 0;
        if (input.left()) {
            direction = direction - 1;
        }
        if (input.right()) {
            direction = direction + 1;
        }

        double target = direction * (input.run() ? RUN_SPEED : WALK_SPEED);
        double accel = onGround ? GROUND_ACCEL : AIR_ACCEL;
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
        applyGravity(dt, cutJump ? 2.4 : 1.0);

        moveX(dt, level);
        moveY(dt, level);
        clampToLevel(level);

        if (damageTimer > 0) {
            damageTimer = damageTimer - dt;
        }
        updateAnimation(dt);
    }

    private void updateAnimation(double dt) {
        boolean moving = Math.abs(vx) > 20;
        if (onGround && moving) {
            double frameTime = Math.abs(vx) > WALK_SPEED + 40 ? 0.07 : 0.12;
            animTimer = animTimer + dt;
            if (animTimer >= frameTime) {
                animTimer = animTimer - frameTime;
                walkFrame = (walkFrame + 1) % 4;
            }
        } else {
            animTimer = 0;
            walkFrame = 0;
        }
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
        double total = getWeapon().getType().reloadTime;
        return reloading ? 1 - Math.max(0, reloadTimer) / total : 0;
    }

    public boolean startReload() {
        if (!reloading && getWeapon().canReload()) {
            reloading = true;
            reloadTimer = getWeapon().getType().reloadTime;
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

    /** সব অস্ত্র মিলিয়ে মোট গুলি */
    public int totalAmmo() {
        int total = 0;
        for (WeaponState w : weapons) {
            if (w.isOwned()) {
                total = total + w.total();
            }
        }
        return total;
    }

    // =========================== স্বাস্থ্য ===========================
    public boolean takeDamage(int amount) {
        if (damageTimer > 0) {
            return false;
        }
        health = Math.max(0, health - amount);
        damageTimer = Config.PLAYER_DAMAGE_COOLDOWN;
        return true;
    }

    public void knockback(double dirX) {
        vx = dirX * 320;
        vy = -280;
        onGround = false;
    }

    public void heal(int amount) {
        health = Math.min(Config.PLAYER_MAX_HEALTH, health + amount);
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
            gc.setGlobalAlpha(0.4);
        }

        double drawW = 16 * Level.SCALE;
        double drawH = 24 * Level.SCALE;
        double drawX = x + WIDTH / 2 - drawW / 2;
        double drawY = y + HEIGHT - drawH + 3;
        int frame = !onGround ? 5 : (Math.abs(vx) > 20 ? 1 + walkFrame : 0);

        Image sheet = Assets.image("player.png");
        gc.save();
        if (facingRight) {
            gc.drawImage(sheet, frame * 16, 0, 16, 24, drawX, drawY, drawW, drawH);
        } else {
            gc.translate(drawX + drawW, drawY);
            gc.scale(-1, 1);
            gc.drawImage(sheet, frame * 16, 0, 16, 24, 0, 0, drawW, drawH);
        }
        gc.restore();

        drawWeaponArm(gc);
        gc.setGlobalAlpha(1.0);
    }

    // হাত + অস্ত্র কাঁধ থেকে মাউসের দিকে ঘোরানো
    private void drawWeaponArm(GraphicsContext gc) {
        WeaponType type = getWeapon().getType();
        Image arm = Assets.image(type.armSprite);

        double angle = aimAngle;
        if (reloading) {
            angle = angle + (facingRight ? 0.9 : -0.9); // reload এর সময় নিচের দিকে নামানো
        }

        gc.save();
        gc.translate(getShoulderX(), getShoulderY());
        gc.rotate(Math.toDegrees(angle));
        if (!facingRight) {
            gc.scale(1, -1); // বামে তাকালে অস্ত্র উল্টো না হয়ে সোজা থাকে
        }
        gc.drawImage(arm, 0, -2.5 * Level.SCALE, arm.getWidth() * Level.SCALE, arm.getHeight() * Level.SCALE);
        gc.restore();
    }
}
