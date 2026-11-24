package com.deadzone;

/** Ammo এর ধরন। প্রতিটি অস্ত্র নির্দিষ্ট এক ধরনের ammo ব্যবহার করে। */
public enum AmmoType {
    PISTOL("9mm"),
    SHELL("Shells");

    final String label;

    AmmoType(String label) {
        this.label = label;
    }

    int maxReserve() {
        return this == PISTOL ? Config.MAX_RESERVE_PISTOL : Config.MAX_RESERVE_SHELL;
    }
}
