package com.deadzone;

/**
 * WeaponState = প্লেয়ারের একটি অস্ত্রের বর্তমান অবস্থা: ম্যাগাজিনে কত গুলি, অস্ত্রটা আছে কিনা।
 * রিজার্ভ ammo এখানে নয়, শেয়ার করা AmmoPool এ (একই ধরনের ammo এর সব অস্ত্র একই রিজার্ভ ব্যবহার করে)।
 *
 * Ammo সীমিত: ম্যাগাজিন খালি হলে reload করতে রিজার্ভ লাগে; রিজার্ভ শেষ হলে গুলি চলে না।
 * Reload শুধু রিজার্ভ থেকে ম্যাগাজিনে সরায় — কোনো গুলি বিনামূল্যে আসে না।
 */
public class WeaponState {

    private final WeaponType type;
    private final AmmoPool pool;
    private int mag;
    private boolean owned;
    private int level = 0;          // আপগ্রেডের স্তর (০–৩); শুধু এই খেলায়

    public WeaponState(WeaponType type, AmmoPool pool, boolean owned, int mag) {
        this.type = type;
        this.pool = pool;
        this.owned = owned;
        this.mag = mag;
    }

    public WeaponType getType() {
        return type;
    }

    public int getMag() {
        return mag;
    }

    /** এই অস্ত্রের ammo ধরনের রিজার্ভ (শেয়ার করা) */
    public int getReserve() {
        return pool.get(type.ammoType);
    }

    public boolean isOwned() {
        return owned;
    }

    // =========================== আপগ্রেড (Upgrade Kit দিয়ে, U চেপে) ===========================
    public static final int MAX_LEVEL = 3;

    public int getLevel() {
        return level;
    }

    public boolean canUpgrade() {
        return owned && level < MAX_LEVEL;
    }

    /** স্তর ১: ম্যাগাজিন +৩০% ও reload ১৫% দ্রুত · ২: গুলির বিরতি ১৫% কম · ৩: প্রতি গুলির ক্ষতি +১ */
    public boolean upgrade() {
        if (!canUpgrade()) {
            return false;
        }
        level++;
        return true;
    }

    public int magazine() {
        return level >= 1 ? (int) Math.ceil(type.magazine * 1.3) : type.magazine;
    }

    public double reloadTime() {
        return level >= 1 ? type.reloadTime * 0.85 : type.reloadTime;
    }

    public double cooldown() {
        return level >= 2 ? type.cooldown * 0.85 : type.cooldown;
    }

    public int damage() {
        return level >= 3 ? type.damage + 1 : type.damage;
    }

    public int total() {
        return mag + getReserve();
    }

    /** একটি গুলি খরচ */
    public void consumeOne() {
        if (mag > 0) {
            mag = mag - 1;
        }
    }

    /** reload দরকার এবং সম্ভব কিনা (ম্যাগাজিন পূর্ণ নয় এবং রিজার্ভে গুলি আছে) */
    public boolean canReload() {
        return owned && mag < magazine() && getReserve() > 0;
    }

    /** reload শেষ: রিজার্ভ থেকে ম্যাগাজিনে গুলি সরানো (যা আছে ততটুকুই) */
    public void finishReload() {
        int moved = pool.take(type.ammoType, magazine() - mag);
        mag = mag + moved;
    }

    /** পাওয়া ammo রিজার্ভে যোগ (সীমা পর্যন্ত)। আসলে কত যোগ হলো তা ফেরত দেয়। */
    public int addReserve(int amount) {
        return pool.add(type.ammoType, amount);
    }

    /** অস্ত্র পাওয়া: ম্যাগাজিন ভরা অবস্থায় হাতে আসে, সাথে কিছু রিজার্ভ */
    public void give(int extraReserve) {
        owned = true;
        mag = magazine();
        addReserve(extraReserve);
    }
}
