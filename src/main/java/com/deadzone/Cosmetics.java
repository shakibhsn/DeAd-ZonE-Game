package com.deadzone;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;

import java.util.HashMap;
import java.util.Map;

/**
 * Cosmetics = প্লেয়ারের বিদ্যমান পিক্সেল স্প্রাইটে রং বদল (palette swap) ও ছোট পিক্সেল সাজ (টুপি/মুখ/ব্যাকপ্যাক)।
 * নতুন ছবির ফাইল নেই; আসল player.png/arm_*.png পড়ে একবার একটি নতুন Image বানায় (loadout অনুযায়ী cache)।
 * ডিফল্ট loadout হলে আসল Image-ই ফেরে, তাই ডিফল্টে আঁকা আগের মতো হুবহু। কখনো ফাইল বদলায় না।
 * ফ্রেম ১৬x২৪, ৬ ফ্রেমের শিট (৯৬x২৪); মাথার উচ্চতা ফ্রেমভেদে ±১ বদলায় (skin এর প্রথম সারি দেখে মেলানো হয়)।
 */
public final class Cosmetics {

    /** palette: index 0..7 (CharacterProfile.COLOR_COUNT) — jacket/pants/accent এ একই তালিকা */
    public static final int[] COLORS = {0x4a6a4a, 0x3b4a6b, 0x3a3d44, 0x6b4a2e, 0xbe2828, 0xd07a20, 0x2e7a7a, 0x6a3f8a};
    public static final String[] COLOR_NAMES = {"Olive", "Navy", "Charcoal", "Brown", "Crimson", "Orange", "Teal", "Purple"};

    // আসল স্প্রাইটের রং
    private static final int JACKET = 0x4a6a4a, JACKET_DARK = 0x344e37, PANTS = 0x3b4a6b, PANTS_DARK = 0x28324e;
    private static final int ACCENT = 0xbe2828, SKIN = 0xe0ac80, SLEEVE = 0x60845c;
    private static final int GLOVE = 0x2e2a28;

    private static final Map<String, Image> CACHE = new HashMap<>();

    private Cosmetics() {
    }

    /** outfit-এর ডিফল্ট জ্যাকেট/প্যান্ট (রং আলাদা করে বাছা না থাকলে) */
    static int outfitJacket(String outfit) {
        return switch (outfit) {
            case "military" -> 0x5a6b3a;
            case "tactical" -> 0x2f343b;
            case "survivor" -> 0x6b5232;
            default -> JACKET;
        };
    }

    static int outfitPants(String outfit) {
        return switch (outfit) {
            case "military" -> 0x4a4a32;
            case "tactical" -> 0x23272c;
            case "survivor" -> 0x4a4a4a;
            default -> PANTS;
        };
    }

    public static boolean isDefault(CharacterProfile.Loadout l) {
        return l == null || (l.outfit().equals("default") && l.head().equals("none") && l.face().equals("none")
                && !l.backpack() && !l.gloves() && l.jacket() < 0 && l.pants() < 0 && l.accent() < 0);
    }

    static String key(CharacterProfile.Loadout l) {
        return l.outfit() + "|" + l.head() + "|" + l.face() + "|" + l.backpack() + "|" + l.gloves() + "|" + l.jacket() + "|" + l.pants() + "|" + l.accent();
    }

    private static int jacketOf(CharacterProfile.Loadout l) {
        return l.jacket() >= 0 ? COLORS[l.jacket()] : outfitJacket(l.outfit());
    }

    private static int pantsOf(CharacterProfile.Loadout l) {
        return l.pants() >= 0 ? COLORS[l.pants()] : outfitPants(l.outfit());
    }

    private static int accentOf(CharacterProfile.Loadout l) {
        return l.accent() >= 0 ? COLORS[l.accent()] : ACCENT;
    }

    /** loadout-এর শরীরের শিট (৯৬x২৪); ডিফল্টে আসল Image */
    public static Image sheet(CharacterProfile.Loadout l) {
        Image base = Assets.image("player.png");
        if (isDefault(l)) {
            return base;
        }
        return CACHE.computeIfAbsent("S|" + key(l), k -> bakeSheet(base, l));
    }

    /** অস্ত্রের হাতের ছবি: জ্যাকেটের হাতা ও (গ্লাভস থাকলে) হাতের রং; ডিফল্টে আসল */
    public static Image arm(String name, CharacterProfile.Loadout l) {
        Image base = Assets.image(name);
        if (isDefault(l) || (l.jacket() < 0 && l.outfit().equals("default") && !l.gloves())) {
            return base;
        }
        return CACHE.computeIfAbsent("A|" + name + "|" + l.outfit() + "|" + l.jacket() + "|" + l.gloves(), k -> bakeArm(base, l));
    }

    private static int shade(int rgb, double f) {
        int r = Math.min(255, (int) Math.round(((rgb >> 16) & 255) * f));
        int g = Math.min(255, (int) Math.round(((rgb >> 8) & 255) * f));
        int b = Math.min(255, (int) Math.round((rgb & 255) * f));
        return (r << 16) | (g << 8) | b;
    }

    private static Image bakeArm(Image base, CharacterProfile.Loadout l) {
        int w = (int) base.getWidth(), h = (int) base.getHeight();
        WritableImage out = new WritableImage(w, h);
        PixelReader in = base.getPixelReader();
        PixelWriter pw = out.getPixelWriter();
        int sleeve = shade(jacketOf(l), 1.25);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = in.getArgb(x, y);
                int rgb = argb & 0xffffff;
                if ((argb >>> 24) != 0) {
                    if (rgb == SLEEVE && (l.jacket() >= 0 || !l.outfit().equals("default"))) {
                        argb = (argb & 0xff000000) | sleeve;
                    } else if (rgb == SKIN && l.gloves()) {
                        argb = (argb & 0xff000000) | GLOVE;
                    }
                }
                pw.setArgb(x, y, argb);
            }
        }
        return out;
    }

    private static Image bakeSheet(Image base, CharacterProfile.Loadout l) {
        int w = (int) base.getWidth(), h = (int) base.getHeight();
        WritableImage out = new WritableImage(w, h);
        PixelReader in = base.getPixelReader();
        PixelWriter pw = out.getPixelWriter();
        int jacket = jacketOf(l), pants = pantsOf(l), accent = accentOf(l);
        // ১) palette swap
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = in.getArgb(x, y);
                if ((argb >>> 24) != 0) {
                    int a = argb & 0xff000000;
                    switch (argb & 0xffffff) {
                        case JACKET -> argb = jacket == JACKET ? argb : (a | jacket);
                        case JACKET_DARK -> argb = jacket == JACKET ? argb : (a | shade(jacket, 0.72));
                        case PANTS -> argb = pants == PANTS ? argb : (a | pants);
                        case PANTS_DARK -> argb = pants == PANTS ? argb : (a | shade(pants, 0.72));
                        case ACCENT -> argb = accent == ACCENT ? argb : (a | accent);
                        default -> { }
                    }
                }
                pw.setArgb(x, y, argb);
            }
        }
        // ২) প্রতি ফ্রেমে ছোট পিক্সেল সাজ (মাথার সারি ফ্রেমভেদে মেলানো)
        int frames = w / 16;
        for (int f = 0; f < frames; f++) {
            int dy = firstSkinRow(in, f) - 4;
            int ox = f * 16;
            switch (l.head()) {
                case "cap" -> {
                    rect(pw, ox, dy, 5, 0, 9, 0, accent == ACCENT ? 0x2f4f6f : accent);
                    rect(pw, ox, dy, 4, 1, 10, 2, accent == ACCENT ? 0x2f4f6f : accent);
                    rect(pw, ox, dy, 11, 3, 12, 3, 0x1e1a16);
                }
                case "helmet" -> {
                    rect(pw, ox, dy, 4, 0, 10, 0, 0x6b7c4a);
                    rect(pw, ox, dy, 3, 1, 11, 2, 0x5a6b3a);
                    rect(pw, ox, dy, 4, 3, 10, 3, 0x3d4a28);
                }
                case "beanie" -> {
                    rect(pw, ox, dy, 5, 0, 9, 0, 0x5a5f7a);
                    rect(pw, ox, dy, 4, 1, 10, 2, 0x5a5f7a);
                    rect(pw, ox, dy, 4, 3, 10, 3, 0x7a809a);
                }
                default -> { }
            }
            switch (l.face()) {
                case "mask" -> rect(pw, ox, dy, 5, 6, 10, 7, 0x2a2a2e);
                case "bandana" -> {
                    rect(pw, ox, dy, 5, 6, 10, 7, accent);
                    rect(pw, ox, dy, 4, 7, 4, 7, shade(accent, 0.7));
                }
                case "glasses" -> {
                    rect(pw, ox, dy, 8, 5, 10, 5, 0x111111);
                    rect(pw, ox, dy, 9, 5, 9, 5, 0x6fb0d0);
                }
                default -> { }
            }
            if (l.backpack()) {
                for (int y = 8; y <= 16; y++) {                       // শরীরের পিছনে: শুধু ফাঁকা পিক্সেলে বসে
                    for (int x = 1; x <= 3; x++) {
                        int px = ox + x, py = y + dy;
                        if (py >= 0 && py < h && (in.getArgb(px, py) >>> 24) == 0) {
                            pw.setArgb(px, py, 0xff000000 | (x == 1 ? 0x3a2f1f : 0x5a4a32));
                        }
                    }
                }
            }
        }
        return out;
    }

    private static int firstSkinRow(PixelReader in, int frame) {
        for (int y = 0; y < 24; y++) {
            for (int x = 0; x < 16; x++) {
                if ((in.getArgb(frame * 16 + x, y) & 0xffffff) == SKIN && (in.getArgb(frame * 16 + x, y) >>> 24) != 0) {
                    return y;
                }
            }
        }
        return 4;
    }

    private static void rect(PixelWriter pw, int ox, int dy, int x0, int y0, int x1, int y1, int rgb) {
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                int py = y + dy;
                if (py >= 0 && py < 24) {
                    pw.setArgb(ox + x, py, 0xff000000 | rgb);
                }
            }
        }
    }
}
