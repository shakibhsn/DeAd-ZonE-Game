package com.deadzone;

/**
 * WeaponType = অস্ত্রের স্থির তথ্য (ম্যাগাজিন, ক্ষতি, গতি...)। সব সংখ্যা বদলানো যায়।
 */
public enum WeaponType {
    //        নাম       ammo            ম্যাগাজিন ক্ষতি বিরতি reload ছররা ছড়ানো গতি  পাল্লা  হাতের ছবি              দৈর্ঘ্য শব্দ
    PISTOL("Pistol", AmmoType.PISTOL, 12, 1, 0.26, 1.1, 1, 0.02, 950, 0.85, "arm_pistol.png", 14, "shoot_pistol"),
    SHOTGUN("Shotgun", AmmoType.SHELL, 6, 1, 0.80, 2.0, 7, 0.17, 820, 0.30, "arm_shotgun.png", 24, "shoot_shotgun");

    final String label;
    final AmmoType ammoType;
    final int magazine;        // ম্যাগাজিনে কয়টি গুলি ধরে
    final int damage;          // প্রতিটি গুলি/ছররার ক্ষতি
    final double cooldown;     // দুই গুলির মাঝের বিরতি (সেকেন্ড)
    final double reloadTime;
    final int pellets;         // এক টানে কয়টি গুলি বের হয়
    final double spread;       // ছড়ানো (রেডিয়ান)
    final double bulletSpeed;
    final double range;        // গুলি কতক্ষণ উড়বে (সেকেন্ড)
    final String armSprite;
    final int armLength;       // ছবির দৈর্ঘ্য (১৬px একক)
    final String shootSound;

    WeaponType(String label, AmmoType ammoType, int magazine, int damage, double cooldown,
               double reloadTime, int pellets, double spread, double bulletSpeed, double range,
               String armSprite, int armLength, String shootSound) {
        this.label = label;
        this.ammoType = ammoType;
        this.magazine = magazine;
        this.damage = damage;
        this.cooldown = cooldown;
        this.reloadTime = reloadTime;
        this.pellets = pellets;
        this.spread = spread;
        this.bulletSpeed = bulletSpeed;
        this.range = range;
        this.armSprite = armSprite;
        this.armLength = armLength;
        this.shootSound = shootSound;
    }
}
