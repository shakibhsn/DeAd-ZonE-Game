package com.deadzone;

/**
 * CharacterStats = একটি চরিত্রের সব বোনাসের একটিমাত্র তালিকা (শুধু সংখ্যা)। সবগুলো গুণক; ১.০ মানে "আগের মতোই"।
 * ভারসাম্য বদলাতে শুধু CharacterType এর টেবিলে সংখ্যা বদলালেই চলে; গেমের অন্য কোড চরিত্রের নাম দেখে না, শুধু এই সংখ্যা পড়ে।
 *
 * @param speedMult        হাঁটা/দৌড়ের সর্বোচ্চ গতির গুণক
 * @param knockbackMult    আঘাত খেলে পিছনে ছিটকে যাওয়ার (আনুভূমিক) গুণক; কম = কম ছিটকায়
 * @param reloadTimeMult   reload এর সময়ের গুণক; কম = দ্রুত
 * @param ammoPickupMult   মাটি/বাক্স থেকে তোলা ammo এর পরিমাণের গুণক (শুরুর ammo নয়)
 * @param healMult         স্বাস্থ্য-আইটেমের কার্যকারিতার গুণক
 * @param regenDelaySeconds আঘাত না পেয়ে কতক্ষণ পর পুনরুদ্ধার শুরু
 * @param regenPerSecond   প্রতি সেকেন্ডে কত স্বাস্থ্য ফেরে (০ = পুনরুদ্ধার নেই)
 * @param regenCapHp       পুনরুদ্ধার এই স্বাস্থ্যের উপরে যায় না (আইটেম দিয়ে এর উপরে যাওয়া যায়)
 */
public record CharacterStats(double speedMult, double knockbackMult, double reloadTimeMult, double ammoPickupMult,
                             double healMult, double regenDelaySeconds, double regenPerSecond, int regenCapHp) {

    /** কোনো বোনাস নেই: Player এর আগের আচরণ হুবহু (Soldier) */
    public static final CharacterStats IDENTITY = new CharacterStats(1, 1, 1, 1, 1, 4.0, 0, 0);

    public CharacterStats {
        if (!(speedMult > 0) || !(knockbackMult > 0) || !(reloadTimeMult > 0) || !(ammoPickupMult > 0) || !(healMult > 0)
                || Double.isInfinite(speedMult + knockbackMult + reloadTimeMult + ammoPickupMult + healMult)) {
            throw new IllegalArgumentException("multipliers must be positive and finite");
        }
        if (regenDelaySeconds < 0 || regenPerSecond < 0 || regenCapHp < 0) {
            throw new IllegalArgumentException("regeneration values must not be negative");
        }
    }

    public boolean hasRegen() {
        return regenPerSecond > 0 && regenCapHp > 0;
    }

    /** পরিমাণ × গুণক, পূর্ণসংখ্যায় (কাছের মানে); গুণক ১.০ হলে হুবহু আগের পরিমাণ; ধনাত্মক পরিমাণ কখনো ০ হয় না */
    public static int scale(int amount, double mult) {
        if (mult == 1.0 || amount <= 0) {
            return amount;
        }
        return Math.max(1, (int) Math.round(amount * mult));
    }
}
