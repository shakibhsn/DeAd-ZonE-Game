package com.deadzone;

/**
 * WeaponType = অস্ত্রের স্থির তথ্য। সব সংখ্যা এক জায়গায়, তাই ভারসাম্য বদলানো সহজ।
 *
 * ===== নতুন অস্ত্র যোগ করার নিয়ম =====
 *  ১. নিচে এক লাইন যোগ করুন (প্রধান সংখ্যাগুলো + দরকার হলে Traits)।
 *  ২. resources/images এ হাতের ছবি (armSprite) ও মাটির আইকন (pickupIcon) রাখুন।
 *  ৩. resources/sounds এ শব্দ রাখুন এবং SoundManager এর EFFECTS তালিকায় নাম যোগ করুন।
 *  ৪. Pickup.Kind এ WEAPON_xxx(weaponType) যোগ করুন।
 *  এইটুকুই — স্লট নম্বর (১,২,৩...), HUD, তোলা/বদলানো, ড্রপ সব নিজে থেকে কাজ করবে।
 *  অস্ত্রের স্লট = এই তালিকার ক্রম (PISTOL = ১, SHOTGUN = ২ ...)।
 */
public enum WeaponType {
    //         নাম       ammo             ম্যাগ ক্ষতি বিরতি  reload ছররা ছড়ানো  গতি   পাল্লা  হাতের ছবি       দৈর্ঘ্য শব্দ             বিশেষ বৈশিষ্ট্য
    PISTOL("Pistol", AmmoType.PISTOL, 12, 1, 0.26, 1.1, 1, 0.020, 950, 0.85, "arm_pistol.png", 14, "shoot_pistol",
            Traits.none().kick(0.65).shake(0.08).flash(1.0)),

    SHOTGUN("Shotgun", AmmoType.SHELL, 6, 1, 0.80, 2.0, 7, 0.170, 820, 0.30, "arm_shotgun.png", 24, "shoot_shotgun",
            Traits.none().kick(1.0).shake(0.28).flash(1.5).pickup("item_shotgun.png", 8, 1, 3)),

    // SMG: ধরে রাখলে অটো, প্রতি গুলি দুর্বল ও ঝুঁকে যায় (bloom), 9mm জোরে খায় — রিজার্ভ সীমিত তাই সাবধানে
    SMG("SMG", AmmoType.PISTOL, 30, 1, 0.085, 1.7, 1, 0.045, 1050, 0.60, "arm_smg.png", 18, "shoot_smg",
            Traits.none().automatic().bloom(2.4).kick(0.35).shake(0.04).flash(0.8).pickup("item_smg.png", 30, 2, 2)),

    // Rifle: ধীর কিন্তু ৩ গুণ ক্ষতি, নিখুঁত লক্ষ্য, একটি গুলি ২ জম্বি ভেদ করে। ম্যাগাজিন ছোট, ammo দুর্লভ
    RIFLE("Rifle", AmmoType.RIFLE, 5, 3, 0.70, 2.4, 1, 0.004, 1500, 1.00, "arm_rifle.png", 28, "shoot_rifle",
            Traits.none().pierce(2).kick(0.9).shake(0.20).flash(1.3).pickup("item_rifle.png", 10, 3, 1));

    /** অস্ত্রের বিশেষ বৈশিষ্ট্য: যা দরকার শুধু সেটুকু লিখলেই হয়, বাকি সব ডিফল্ট। */
    public static final class Traits {
        boolean automatic = false;     // বাম-ক্লিক ধরে রাখলে লাগাতার গুলি
        int pierce = 0;                // গুলি আরও কতজন জম্বি ভেদ করবে
        double bloom = 0;              // লাগাতার গুলিতে ছড়ানো কতগুণ পর্যন্ত বাড়বে (০ = বাড়ে না)
        double kick = 0.65;            // হাতের ধাক্কা (০..১)
        double shake = 0.08;           // পর্দার কাঁপুনি
        double flash = 1.0;            // মুখের আলোর আকার
        String pickupIcon = null;      // মাটির আইকন (null = মাটিতে পড়ে পাওয়া যায় না)
        int pickupReserve = 0;         // তুললে সাথে কত গুলি রিজার্ভে আসে
        int minWave = 1;               // কোন ওয়েভ থেকে বাক্স/ড্রপে আসতে পারে
        int dropWeight = 0;            // ড্রপ-সম্ভাবনার ওজন (০ = ড্রপে আসে না, শুধু শুরুতে থাকে)

        private Traits() {
        }

        static Traits none() {
            return new Traits();
        }

        Traits automatic() {
            this.automatic = true;
            return this;
        }

        Traits pierce(int n) {
            this.pierce = n;
            return this;
        }

        Traits bloom(double max) {
            this.bloom = max;
            return this;
        }

        Traits kick(double v) {
            this.kick = v;
            return this;
        }

        Traits shake(double v) {
            this.shake = v;
            return this;
        }

        Traits flash(double v) {
            this.flash = v;
            return this;
        }

        /** মাটিতে পাওয়া যাবে: আইকন, সাথের রিজার্ভ, কোন ওয়েভ থেকে, ড্রপ-ওজন */
        Traits pickup(String icon, int reserve, int minWave, int dropWeight) {
            this.pickupIcon = icon;
            this.pickupReserve = reserve;
            this.minWave = Math.max(1, minWave);
            this.dropWeight = dropWeight;
            return this;
        }
    }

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
    final int armLength;       // ছবির দৈর্ঘ্য (px একক)
    final String shootSound;
    final Traits traits;

    WeaponType(String label, AmmoType ammoType, int magazine, int damage, double cooldown,
               double reloadTime, int pellets, double spread, double bulletSpeed, double range,
               String armSprite, int armLength, String shootSound, Traits traits) {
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
        this.traits = traits;
    }

    /** কিবোর্ডের স্লট নম্বর (১ থেকে) */
    public int slot() {
        return ordinal();
    }

    public boolean isAutomatic() {
        return traits.automatic;
    }

    /** মাটিতে অস্ত্র হিসেবে পড়ে পাওয়া যায়? (শুরুর পিস্তল নয়) */
    public boolean isFindable() {
        return traits.pickupIcon != null;
    }
}
