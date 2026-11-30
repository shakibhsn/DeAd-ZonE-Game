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
        return owned && mag < type.magazine && getReserve() > 0;
    }

    /** reload শেষ: রিজার্ভ থেকে ম্যাগাজিনে গুলি সরানো (যা আছে ততটুকুই) */
    public void finishReload() {
        int moved = pool.take(type.ammoType, type.magazine - mag);
        mag = mag + moved;
    }

    /** পাওয়া ammo রিজার্ভে যোগ (সীমা পর্যন্ত)। আসলে কত যোগ হলো তা ফেরত দেয়। */
    public int addReserve(int amount) {
        return pool.add(type.ammoType, amount);
    }

    /** অস্ত্র পাওয়া: ম্যাগাজিন ভরা অবস্থায় হাতে আসে, সাথে কিছু রিজার্ভ */
    public void give(int extraReserve) {
        owned = true;
        mag = type.magazine;
        addReserve(extraReserve);
    }
}
