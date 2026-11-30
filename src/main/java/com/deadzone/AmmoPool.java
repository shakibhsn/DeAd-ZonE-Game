package com.deadzone;

import java.util.EnumMap;
import java.util.Map;

/**
 * AmmoPool = প্লেয়ারের রিজার্ভ ammo, ধরন অনুযায়ী (9mm, Shells, 7.62mm)।
 * প্রতিটি ধরনের একটি সর্বোচ্চ সীমা আছে (AmmoType.maxReserve) — তাই ammo সবসময় সীমিত।
 */
public class AmmoPool {

    private final Map<AmmoType, Integer> amounts = new EnumMap<>(AmmoType.class);

    public AmmoPool() {
        clear();
    }

    public void clear() {
        for (AmmoType t : AmmoType.values()) {
            amounts.put(t, 0);
        }
    }

    public int get(AmmoType type) {
        return amounts.get(type);
    }

    /** যোগ করে (সীমা পর্যন্ত); আসলে কত যোগ হলো তা ফেরত দেয় (পূর্ণ থাকলে ০) */
    public int add(AmmoType type, int amount) {
        int space = type.maxReserve() - get(type);
        int added = Math.max(0, Math.min(space, amount));
        amounts.put(type, get(type) + added);
        return added;
    }

    /** সর্বোচ্চ amount টি বের করে নেয়; আসলে কত পাওয়া গেল তা ফেরত দেয় */
    public int take(AmmoType type, int amount) {
        int taken = Math.max(0, Math.min(get(type), amount));
        amounts.put(type, get(type) - taken);
        return taken;
    }
}
