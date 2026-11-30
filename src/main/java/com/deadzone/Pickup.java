package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * Pickup = মাটিতে পড়ে-থাকা আইটেম (ammo, হেলথ প্যাক, অস্ত্র)। প্লেয়ার ছুঁলেই তুলে নেয়।
 * কিছুক্ষণ না তুললে মিলিয়ে যায়।
 */
public class Pickup extends Entity {

    public enum Kind {
        //     আইকন                 ammo ধরন          অস্ত্র
        HEALTH("item_health.png", null, null),
        AMMO_PISTOL("item_ammo.png", AmmoType.PISTOL, null),
        AMMO_SHELL("item_shells.png", AmmoType.SHELL, null),
        AMMO_RIFLE("item_ammo_rifle.png", AmmoType.RIFLE, null),
        WEAPON_SHOTGUN("item_shotgun.png", null, WeaponType.SHOTGUN),
        WEAPON_SMG("item_smg.png", null, WeaponType.SMG),
        WEAPON_RIFLE("item_rifle.png", null, WeaponType.RIFLE),
        ARMOR("item_armor.png", null, null),            // বর্ম: পরের কিছু ক্ষতি শুষে নেয়
        ADRENALINE("item_adrenaline.png", null, null),  // ১০ সেকেন্ড দ্রুত দৌড়
        UPGRADE_KIT("item_upgrade.png", null, null);    // U চেপে বর্তমান অস্ত্র আপগ্রেড

        final String icon;
        final AmmoType ammo;       // ammo পিকআপ হলে কোন ধরনের
        final WeaponType weapon;   // অস্ত্র পিকআপ হলে কোন অস্ত্র

        Kind(String icon, AmmoType ammo, WeaponType weapon) {
            this.icon = icon;
            this.ammo = ammo;
            this.weapon = weapon;
        }

        public boolean isAmmo() {
            return ammo != null;
        }

        public boolean isWeapon() {
            return weapon != null;
        }

        /** ammo ধরন থেকে পিকআপের ধরন */
        public static Kind ofAmmo(AmmoType type) {
            for (Kind k : values()) {
                if (k.ammo == type) {
                    return k;
                }
            }
            throw new IllegalArgumentException("No pickup kind for ammo " + type);
        }

        /** অস্ত্র থেকে পিকআপের ধরন (পিস্তলের নেই — সে শুরুতেই থাকে) */
        public static Kind ofWeapon(WeaponType type) {
            for (Kind k : values()) {
                if (k.weapon == type) {
                    return k;
                }
            }
            throw new IllegalArgumentException("No pickup kind for weapon " + type);
        }
    }

    private static final double SIZE = 32;

    private final Kind kind;
    private final int amount;
    private double life;
    private double age = 0;

    public Pickup(Kind kind, int amount, double x, double y, double vx, double vy) {
        super(x - SIZE / 2, y - SIZE / 2, SIZE, SIZE);
        this.kind = kind;
        this.amount = amount;
        this.vx = vx;
        this.vy = vy;
        this.life = kind.isWeapon() ? 90 : 28;
    }

    public Kind getKind() {
        return kind;
    }

    public int getAmount() {
        return amount;
    }

    public boolean isExpired() {
        return life <= 0;
    }

    public void update(double dt, Level level) {
        life = life - dt;
        age = age + dt;

        applyGravity(dt, 1.0);
        moveX(dt, level);
        moveY(dt, level);
        clampToLevel(level);

        // মাটিতে পড়লে পিছলে থামে
        if (onGround) {
            vx = vx * Math.max(0, 1 - 6 * dt);
        }
    }

    public void draw(GraphicsContext gc) {
        // শেষ ৪ সেকেন্ডে মিটমিট
        if (life < 4 && ((int) (life * 6)) % 2 == 0) {
            return;
        }
        double bob = onGround ? Math.sin(age * 5) * 2 : 0;

        // আইটেমের চারপাশে ম্লান আভা
        Color glow = kind == Kind.HEALTH ? Color.rgb(80, 220, 110, 0.28)
                : kind == Kind.ARMOR ? Color.rgb(90, 150, 255, 0.3) : kind == Kind.ADRENALINE ? Color.rgb(255, 90, 150, 0.3)
                : kind == Kind.UPGRADE_KIT ? Color.rgb(255, 215, 60, 0.35)
                : kind.isWeapon() ? Color.rgb(255, 180, 60, 0.3)
                : Color.rgb(255, 230, 120, 0.25);
        gc.setFill(glow);
        gc.fillOval(x - 8, y - 8 + bob, SIZE + 16, SIZE + 16);

        Image icon = Assets.image(kind.icon);
        gc.drawImage(icon, x, y + bob, SIZE, SIZE);
    }
}
