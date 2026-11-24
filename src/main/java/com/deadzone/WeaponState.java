package com.deadzone;

/**
 * WeaponState = প্লেয়ারের হাতের একটি অস্ত্রের বর্তমান অবস্থা:
 * ম্যাগাজিনে কত গুলি, রিজার্ভে কত, অস্ত্রটা আছে কিনা।
 * Ammo সীমিত: ম্যাগাজিন খালি হলে reload করতে রিজার্ভ লাগে, রিজার্ভও শেষ হলে গুলি চলে না।
 */
public class WeaponState {

    private final WeaponType type;
    private int mag;
    private int reserve;
    private boolean owned;

    public WeaponState(WeaponType type, boolean owned, int mag, int reserve) {
        this.type = type;
        this.owned = owned;
        this.mag = mag;
        this.reserve = reserve;
    }

    public WeaponType getType() {
        return type;
    }

    public int getMag() {
        return mag;
    }

    public int getReserve() {
        return reserve;
    }

    public boolean isOwned() {
        return owned;
    }

    public int total() {
        return mag + reserve;
    }

    /** একটি গুলি খরচ */
    public void consumeOne() {
        if (mag > 0) {
            mag = mag - 1;
        }
    }

    /** reload দরকার এবং সম্ভব কিনা (ম্যাগাজিন পূর্ণ নয় এবং রিজার্ভে গুলি আছে) */
    public boolean canReload() {
        return owned && mag < type.magazine && reserve > 0;
    }

    /** reload শেষ: রিজার্ভ থেকে ম্যাগাজিনে গুলি সরানো (যা আছে ততটুকুই) */
    public void finishReload() {
        int needed = type.magazine - mag;
        int moved = Math.min(needed, reserve);
        mag = mag + moved;
        reserve = reserve - moved;
    }

    /** পাওয়া ammo রিজার্ভে যোগ (সীমা পর্যন্ত)। আসলে কত যোগ হলো তা ফেরত দেয়। */
    public int addReserve(int amount) {
        int space = type.ammoType.maxReserve() - reserve;
        int added = Math.max(0, Math.min(space, amount));
        reserve = reserve + added;
        return added;
    }

    /** অস্ত্র পাওয়া: ম্যাগাজিন ভরা অবস্থায় হাতে আসে */
    public void give(int extraReserve) {
        owned = true;
        mag = type.magazine;
        addReserve(extraReserve);
    }
}
