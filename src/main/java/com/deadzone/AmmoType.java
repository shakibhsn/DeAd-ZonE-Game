package com.deadzone;

/**
 * Ammo এর ধরন। রিজার্ভ ammo এখন ধরন অনুযায়ী ভাগ করা (pool): একই ধরনের ammo ব্যবহারকারী
 * সব অস্ত্র একই রিজার্ভ থেকে নেয় (যেমন পিস্তল ও SMG দুটোই 9mm)।
 *
 * নতুন ammo যোগ করতে: এখানে এক লাইন + Config এ সীমা + (ছবি) item_ammo_xxx.png + Pickup.Kind এ এক লাইন।
 */
public enum AmmoType {
    //        নাম       রিজার্ভের সীমা                 ড্রপ (min,max)  বাক্স (min,max)  ছবি
    PISTOL("9mm", Config.MAX_RESERVE_PISTOL, 8, 12, 12, 18, "item_ammo.png"),
    SHELL("Shells", Config.MAX_RESERVE_SHELL, 4, 6, 5, 8, "item_shells.png"),
    RIFLE("7.62mm", Config.MAX_RESERVE_RIFLE, 4, 6, 4, 6, "item_ammo_rifle.png");

    final String label;
    final int maxReserve;
    final int dropMin;      // ড্রপ বা বাক্সে একবারে সর্বনিম্ন কত
    final int dropMax;
    final int crateMin;     // ammo বাক্সে সর্বনিম্ন/সর্বোচ্চ (বাক্স ড্রপের চেয়ে বেশি দেয়)
    final int crateMax;
    final String icon;

    AmmoType(String label, int maxReserve, int dropMin, int dropMax, int crateMin, int crateMax, String icon) {
        this.label = label;
        this.maxReserve = maxReserve;
        this.dropMin = dropMin;
        this.dropMax = dropMax;
        this.crateMin = crateMin;
        this.crateMax = crateMax;
        this.icon = icon;
    }

    int maxReserve() {
        return maxReserve;
    }
}
