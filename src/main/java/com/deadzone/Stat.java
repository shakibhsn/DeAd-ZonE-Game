package com.deadzone;

/**
 * Stat = খেলায় মাপা যায় এমন একটি সংখ্যা। মিশন ও অ্যাচিভমেন্ট দুটোই এই সংখ্যাগুলো দেখে ঠিক করে সম্পন্ন হলো কিনা।
 *
 * cumulative = true  : যোগ হতে থাকে এবং সব খেলা মিলিয়ে মোট (lifetime) জমে — যেমন মারা জম্বি।
 * cumulative = false : শুধু এই খেলার বর্তমান মান — যেমন কতক্ষণ বেঁচে আছি, ম্যাপের কত % দেখা হলো।
 */
public enum Stat {
    KILLS(true),       // মারা জম্বি
    SURVIVAL(false),   // বেঁচে থাকার সময় (সেকেন্ড)
    AMMO(true),        // তোলা ammo (গুলি সংখ্যা)
    BOSSES(true),      // হারানো বস
    MAP(false),        // ম্যাপের কত % ঘুরে দেখা হলো (০–১০০)
    CRATES(true),      // খোলা বাক্স
    WAVE(false),       // পৌঁছানো ওয়েভ
    WEAPONS(false),    // হাতে থাকা অস্ত্রের সংখ্যা
    TANKS(true),       // মারা ভারী ট্যাংক জম্বি
    STREAK(false),     // ৫ সেকেন্ডে সর্বোচ্চ কত জম্বি মারা হলো
    CLEAN(false);      // শেষ আঘাতের পর কতক্ষণ কেটেছে (সেকেন্ড)

    final boolean cumulative;

    Stat(boolean cumulative) {
        this.cumulative = cumulative;
    }
}
