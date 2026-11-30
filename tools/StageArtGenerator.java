import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * StageArtGenerator = কাম্পেইনের স্টেজ-পরিবেশের পিক্সেল-আর্ট কোড দিয়ে বানানো (পেছনের দৃশ্য, মাটির টাইল, সাজসজ্জা)।
 * আগের ছবির মতোই ৩২০×১৮০ ব্যাকগ্রাউন্ড, ১৬×১৬ টাইল; নতুন ছবি ছাড়া অন্য কোনো বাইরের অ্যাসেট নেই (CC0)।
 *
 * চালাতে:  java tools/StageArtGenerator.java src/main/resources/images
 */
public class StageArtGenerator {

    static final int W = 320, H = 180;

    // ---------------------------------------------------------------- helpers
    static int rgb(int r, int g, int b) { return 0xff000000 | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b); }
    static int rgba(int r, int g, int b, int a) { return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b); }
    static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    static BufferedImage img(int w, int h) { return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); }
    static void px(BufferedImage b, int x, int y, int c) { if (x >= 0 && y >= 0 && x < b.getWidth() && y < b.getHeight()) b.setRGB(x, y, c); }
    static void rect(BufferedImage b, int x, int y, int w, int h, int c) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) px(b, x + i, y + j, c); }
    static void save(BufferedImage b, File dir, String name) throws Exception { ImageIO.write(b, "png", new File(dir, name + ".png")); System.out.println("wrote " + name + ".png"); }

    static int mix(int a, int b, double t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return rgb((int) (ar + (br - ar) * t), (int) (ag + (bg - ag) * t), (int) (ab + (bb - ab) * t));
    }

    /** উপর-নিচ ঢালু রং, ৪×৪ ডিথারিং ছাড়া স্তর-স্তর (পিক্সেল-আর্টের মতো ধাপে ধাপে) */
    static void sky(BufferedImage b, int top, int bottom, int bands) {
        for (int y = 0; y < H; y++) {
            double t = Math.floor((double) y / H * bands) / (bands - 1);
            rect(b, 0, y, W, 1, mix(top, bottom, Math.min(1, t)));
        }
    }

    static void stars(BufferedImage b, Random r, int n, int ymax, int c) {
        for (int i = 0; i < n; i++) px(b, r.nextInt(W), r.nextInt(ymax), c);
    }

    static void disc(BufferedImage b, int cx, int cy, int rad, int c) {
        for (int y = -rad; y <= rad; y++) for (int x = -rad; x <= rad; x++) if (x * x + y * y <= rad * rad) px(b, cx + x, cy + y, c);
    }

    /** পাইন গাছের সিলুয়েট (ত্রিভুজ স্তর) */
    static void pine(BufferedImage b, int cx, int baseY, int h, int c) {
        int layers = Math.max(3, h / 8);
        rect(b, cx - 1, baseY - h / 6, 3, h / 6, c);
        for (int l = 0; l < layers; l++) {
            int top = baseY - h + l * (h * 5 / 6) / layers;
            int wHalf = 3 + l * (h / 9 + 1) / 1;
            int rows = (h * 5 / 6) / layers + 3;
            for (int y = 0; y < rows; y++) {
                int half = (int) (wHalf * (y + 1.0) / rows);
                rect(b, cx - half, top + y, half * 2 + 1, 1, c);
            }
        }
    }

    static void building(BufferedImage b, int x, int baseY, int w, int h, int c, int win, Random r) {
        rect(b, x, baseY - h, w, h, c);
        for (int wy = baseY - h + 4; wy < baseY - 5; wy += 7) {
            for (int wx = x + 3; wx < x + w - 4; wx += 6) {
                if (r.nextInt(5) == 0) rect(b, wx, wy, 3, 4, win);
            }
        }
    }

    // ---------------------------------------------------------------- backgrounds
    static void forest(File d) throws Exception {
        Random r = new Random(11);
        BufferedImage sky = img(W, H);
        sky(sky, rgb(5, 12, 22), rgb(22, 46, 52), 9);
        stars(sky, r, 60, 80, rgb(190, 215, 220));
        disc(sky, 245, 38, 13, rgb(205, 225, 215));
        disc(sky, 249, 35, 11, rgb(175, 200, 195));
        save(sky, d, "bg_forest_sky");

        BufferedImage far = img(W, H);
        for (int x = 0; x < W; x += 9 + r.nextInt(7)) pine(far, x, 150, 52 + r.nextInt(26), rgb(12, 34, 38));
        rect(far, 0, 150, W, 30, rgb(12, 34, 38));
        save(far, d, "bg_forest_far");

        BufferedImage mid = img(W, H);
        for (int x = 8; x < W; x += 20 + r.nextInt(16)) pine(mid, x, 172, 86 + r.nextInt(34), rgb(5, 20, 22));
        rect(mid, 0, 170, W, 10, rgb(5, 20, 22));
        save(mid, d, "bg_forest_mid");
    }

    static void hospital(File d) throws Exception {
        Random r = new Random(12);
        BufferedImage sky = img(W, H);                       // করিডোরের দেয়াল
        rect(sky, 0, 0, W, H, rgb(44, 60, 58));
        rect(sky, 0, 0, W, 22, rgb(30, 40, 40));              // ছাদ
        for (int x = 0; x < W; x += 40) {                    // দেয়ালের প্যানেল
            rect(sky, x, 22, 1, 130, rgb(36, 50, 48));
            rect(sky, x + 20, 70, 20, 4, rgb(52, 70, 66));
        }
        rect(sky, 0, 22, W, 3, rgb(58, 78, 74));
        rect(sky, 0, 118, W, 3, rgb(30, 42, 42));             // dado রেখা
        rect(sky, 0, 121, W, 59, rgb(34, 46, 46));            // নিচের অংশ
        for (int x = 20; x < W; x += 80) {                    // জানালা (চাঁদের আলো)
            rect(sky, x, 38, 26, 40, rgb(24, 32, 34));
            rect(sky, x + 2, 40, 22, 36, rgb(40, 66, 76));
            rect(sky, x + 12, 40, 2, 36, rgb(24, 32, 34));
            rect(sky, x + 2, 56, 22, 2, rgb(24, 32, 34));
        }
        save(sky, d, "bg_hospital_sky");

        BufferedImage far = img(W, H);
        for (int x = 30; x < W; x += 95 + r.nextInt(20)) {   // দরজা ও বের-হওয়ার সবুজ চিহ্ন
            rect(far, x, 70, 26, 56, rgb(20, 28, 28));
            rect(far, x + 3, 74, 20, 52, rgb(28, 40, 40));
            rect(far, x + 8, 62, 10, 5, rgb(30, 140, 70));
        }
        save(far, d, "bg_hospital_far");

        BufferedImage mid = img(W, H);
        for (int x = 14; x < W; x += 64) {                    // থাম ও ঝুলন্ত বাতি
            rect(mid, x, 0, 8, H, rgb(22, 30, 30));
            rect(mid, x + 1, 0, 2, H, rgb(30, 42, 42));
            rect(mid, x + 30, 0, 1, 26, rgb(18, 22, 22));
            rect(mid, x + 26, 26, 9, 4, rgb(150, 170, 150));
        }
        save(mid, d, "bg_hospital_mid");
    }

    static void underground(File d) throws Exception {
        Random r = new Random(13);
        BufferedImage sky = img(W, H);
        rect(sky, 0, 0, W, H, rgb(26, 24, 30));
        for (int y = 0; y < H; y += 8) {                     // ইটের সারি
            rect(sky, 0, y, W, 1, rgb(14, 13, 17));
            for (int x = ((y / 8) % 2) * 8; x < W; x += 16) rect(sky, x, y, 1, 8, rgb(14, 13, 17));
        }
        for (int i = 0; i < 400; i++) px(sky, r.nextInt(W), r.nextInt(H), rgb(34 + r.nextInt(8), 30 + r.nextInt(8), 38));
        save(sky, d, "bg_underground_sky");

        BufferedImage far = img(W, H);
        for (int x = 0; x < W; x += 80) {                    // খিলান
            for (int y = 50; y < 160; y++) {
                int half = (int) Math.sqrt(Math.max(0, 34 * 34 - Math.pow(Math.max(0, 110 - y) * 0.9, 2)));
                if (y < 110) { rect(far, x + 40 - half, y, 1, 1, rgb(10, 10, 14)); rect(far, x + 40 + half, y, 1, 1, rgb(10, 10, 14)); }
            }
            rect(far, x + 6, 110, 6, 70, rgb(10, 10, 14));
            rect(far, x + 68, 110, 6, 70, rgb(10, 10, 14));
            rect(far, x, 30, 80, 6, rgb(14, 13, 17));
        }
        rect(far, 0, 14, W, 5, rgb(60, 40, 30));              // মরচে-ধরা পাইপ
        rect(far, 0, 15, W, 1, rgb(90, 60, 40));
        save(far, d, "bg_underground_far");

        BufferedImage mid = img(W, H);
        for (int x = 24; x < W; x += 96) {                    // থাম ও ফোঁটা-পড়া পাইপ
            rect(mid, x, 0, 10, H, rgb(12, 11, 15));
            rect(mid, x + 1, 0, 2, H, rgb(22, 20, 26));
            rect(mid, x + 40, 0, 4, 60, rgb(60, 40, 30));
            rect(mid, x + 41, 60, 2, 4, rgb(40, 90, 110));
        }
        save(mid, d, "bg_underground_mid");
    }

    static void factory(File d) throws Exception {
        Random r = new Random(14);
        BufferedImage sky = img(W, H);
        sky(sky, rgb(24, 14, 16), rgb(92, 44, 22), 8);
        disc(sky, 80, 150, 28, rgb(150, 70, 30));
        stars(sky, r, 25, 60, rgb(120, 90, 80));
        save(sky, d, "bg_factory_sky");

        BufferedImage far = img(W, H);
        int c = rgb(26, 16, 16);
        for (int x = 0; x < W; x += 40 + r.nextInt(30)) {
            int w = 28 + r.nextInt(20), h = 40 + r.nextInt(40);
            rect(far, x, 150 - h, w, h, c);
            rect(far, x + 4, 150 - h - 26, 6, 26, c);       // চিমনি
            for (int s = 0; s < 6; s++) disc(far, x + 7 + s * 2, 150 - h - 30 - s * 7, 4 + s, rgba(60, 40, 36, 150 - s * 18));
        }
        rect(far, 0, 150, W, 30, c);
        save(far, d, "bg_factory_far");

        BufferedImage mid = img(W, H);
        int g = rgb(14, 9, 10);
        rect(mid, 0, 40, W, 6, g);                            // ক্যাটওয়াক
        for (int x = 0; x < W; x += 20) rect(mid, x, 40, 2, 70, g);
        for (int x = 30; x < W; x += 110) {                  // গিয়ার
            disc(mid, x, 90, 17, g);
            for (int a = 0; a < 12; a++) { double an = a * Math.PI / 6; rect(mid, x + (int) (Math.cos(an) * 20) - 2, 90 + (int) (Math.sin(an) * 20) - 2, 5, 5, g); }
            disc(mid, x, 90, 6, rgb(36, 20, 16));
        }
        rect(mid, 0, 168, W, 12, g);
        save(mid, d, "bg_factory_mid");
    }

    static void lastStand(File d) throws Exception {
        Random r = new Random(15);
        BufferedImage sky = img(W, H);
        sky(sky, rgb(18, 4, 10), rgb(110, 20, 16), 10);
        disc(sky, 230, 60, 30, rgb(60, 8, 10));
        disc(sky, 230, 60, 26, rgb(28, 4, 8));
        for (int i = 0; i < 70; i++) px(sky, r.nextInt(W), r.nextInt(H), rgb(210, 90, 40));   // ছাই/স্ফুলিঙ্গ
        save(sky, d, "bg_laststand_sky");

        BufferedImage far = img(W, H);
        int c = rgb(20, 6, 10);
        for (int x = 0; x < W; x += 24 + r.nextInt(22)) {
            int w = 20 + r.nextInt(18), h = 30 + r.nextInt(70);
            building(far, x, 150, w, h, c, rgb(230, 120, 30), r);
            for (int f = 0; f < 4; f++) px(far, x + r.nextInt(w), 150 - h - 1 - f, rgb(240, 120 + f * 20, 30));   // আগুন
        }
        rect(far, 0, 150, W, 30, c);
        save(far, d, "bg_laststand_far");

        BufferedImage mid = img(W, H);
        int g = rgb(10, 3, 6);
        for (int x = 10; x < W; x += 52 + r.nextInt(30)) {   // ভাঙা দেয়াল ও কাঁটাতার
            int h = 30 + r.nextInt(40);
            rect(mid, x, 170 - h, 10, h, g);
            for (int k = 0; k < 4; k++) rect(mid, x + 10 + k * 3, 168 - (k % 2) * 4, 2, 2, g);
        }
        rect(mid, 0, 170, W, 10, g);
        save(mid, d, "bg_laststand_mid");
    }

    // ---------------------------------------------------------------- tiles (16x16)
    static BufferedImage tile(int base, int detail, int hi, long seed, boolean topEdge, int edge) {
        BufferedImage t = img(16, 16);
        Random r = new Random(seed);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) px(t, x, y, mix(base, detail, r.nextInt(4) == 0 ? 0.8 : r.nextDouble() * 0.25));
        for (int i = 0; i < 10; i++) px(t, r.nextInt(16), r.nextInt(16), hi);
        if (topEdge) { rect(t, 0, 0, 16, 3, edge); for (int x = 0; x < 16; x += 2 + r.nextInt(2)) rect(t, x, 3, 1, 1 + r.nextInt(2), edge); }
        return t;
    }

    static BufferedImage bricks(int base, int mortar, long seed) {
        BufferedImage t = img(16, 16);
        Random r = new Random(seed);
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) px(t, x, y, mix(base, mortar, r.nextDouble() * 0.2));
        for (int y = 0; y < 16; y += 4) {
            rect(t, 0, y, 16, 1, mortar);
            for (int x = ((y / 4) % 2) * 4; x < 16; x += 8) rect(t, x, y, 1, 4, mortar);
        }
        return t;
    }

    static BufferedImage plates(int base, int dark, int rivet) {
        BufferedImage t = img(16, 16);
        rect(t, 0, 0, 16, 16, base);
        rect(t, 0, 0, 16, 1, dark); rect(t, 0, 15, 16, 1, dark); rect(t, 0, 0, 1, 16, dark); rect(t, 15, 0, 1, 16, dark);
        rect(t, 7, 0, 2, 16, mix(base, dark, 0.5));
        for (int i : new int[]{2, 13}) for (int j : new int[]{2, 13}) px(t, i, j, rivet);
        return t;
    }

    static BufferedImage sandbag(int base, int dark) {
        BufferedImage t = img(16, 16);
        for (int row = 0; row < 4; row++) {
            for (int x = (row % 2) * 4; x < 16 + 4; x += 8) {
                rect(t, x, row * 4 + 1, 8, 3, base);
                rect(t, x, row * 4 + 3, 8, 1, dark);
                px(t, x, row * 4 + 1, dark); px(t, x + 7, row * 4 + 1, dark);
            }
        }
        return t;
    }

    // ---------------------------------------------------------------- decor
    static BufferedImage pineDecor() {
        BufferedImage b = img(24, 40);
        pine(b, 12, 40, 40, rgb(20, 58, 40));
        pine(b, 12, 38, 34, rgb(30, 80, 52));
        rect(b, 11, 34, 3, 6, rgb(70, 44, 28));
        return b;
    }

    static BufferedImage log() {
        BufferedImage b = img(20, 8);
        rect(b, 0, 1, 20, 6, rgb(90, 58, 34));
        rect(b, 0, 1, 20, 1, rgb(120, 80, 48));
        rect(b, 0, 6, 20, 1, rgb(60, 38, 24));
        rect(b, 0, 1, 2, 6, rgb(150, 110, 70));
        for (int x = 4; x < 18; x += 5) px(b, x, 3, rgb(70, 44, 28));
        return b;
    }

    static BufferedImage ivStand() {
        BufferedImage b = img(8, 24);
        rect(b, 3, 2, 1, 21, rgb(150, 160, 160));
        rect(b, 0, 2, 7, 1, rgb(150, 160, 160));
        rect(b, 1, 3, 3, 7, rgb(190, 210, 220));
        rect(b, 2, 4, 1, 4, rgb(190, 60, 60));
        rect(b, 1, 22, 5, 2, rgb(90, 96, 96));
        return b;
    }

    static BufferedImage bed() {
        BufferedImage b = img(28, 12);
        rect(b, 0, 4, 28, 3, rgb(150, 160, 160));
        rect(b, 1, 2, 26, 3, rgb(200, 205, 200));
        rect(b, 1, 2, 7, 3, rgb(225, 225, 215));
        rect(b, 0, 7, 2, 5, rgb(90, 96, 96));
        rect(b, 26, 7, 2, 5, rgb(90, 96, 96));
        rect(b, 9, 3, 12, 2, rgb(120, 40, 44));
        return b;
    }

    static BufferedImage barrel(boolean fire) {
        BufferedImage b = img(12, 18);
        rect(b, 1, 5, 10, 13, rgb(120, 60, 34));
        rect(b, 1, 8, 10, 1, rgb(70, 36, 22));
        rect(b, 1, 14, 10, 1, rgb(70, 36, 22));
        rect(b, 2, 5, 2, 13, rgb(150, 84, 50));
        if (fire) {
            rect(b, 3, 3, 6, 3, rgb(240, 120, 30));
            rect(b, 4, 1, 4, 3, rgb(250, 190, 50));
            rect(b, 5, 0, 2, 2, rgb(255, 240, 150));
        }
        return b;
    }

    static BufferedImage pipePost() {
        BufferedImage b = img(10, 32);
        rect(b, 3, 0, 4, 32, rgb(90, 62, 48));
        rect(b, 4, 0, 1, 32, rgb(130, 90, 66));
        rect(b, 1, 10, 8, 3, rgb(60, 42, 34));
        rect(b, 1, 22, 8, 3, rgb(60, 42, 34));
        rect(b, 8, 12, 2, 6, rgb(130, 130, 130));
        return b;
    }

    static BufferedImage gear() {
        BufferedImage b = img(20, 20);
        disc(b, 10, 10, 7, rgb(86, 76, 70));
        for (int a = 0; a < 8; a++) { double an = a * Math.PI / 4; rect(b, 10 + (int) (Math.cos(an) * 8) - 1, 10 + (int) (Math.sin(an) * 8) - 1, 3, 3, rgb(86, 76, 70)); }
        disc(b, 10, 10, 3, rgb(30, 26, 26));
        return b;
    }

    static BufferedImage sandbagPile() {
        BufferedImage b = img(24, 10);
        for (int row = 0; row < 3; row++) {
            for (int x = row * 3; x < 24; x += 8) {
                rect(b, x, 10 - (row + 1) * 3 - 1, 7, 3, rgb(150, 132, 90));
                rect(b, x, 10 - (row + 1) * 3 + 1, 7, 1, rgb(100, 86, 58));
            }
        }
        return b;
    }

    static BufferedImage wire() {
        BufferedImage b = img(20, 8);
        for (int x = 0; x < 20; x++) px(b, x, 4 + (x % 4 < 2 ? 0 : 1), rgb(120, 120, 126));
        for (int x = 2; x < 20; x += 5) { px(b, x, 2, rgb(150, 150, 156)); px(b, x + 1, 6, rgb(150, 150, 156)); }
        rect(b, 0, 1, 2, 7, rgb(70, 50, 40)); rect(b, 18, 1, 2, 7, rgb(70, 50, 40));
        return b;
    }

    static BufferedImage wallLamp() {
        BufferedImage b = img(8, 10);
        rect(b, 3, 0, 2, 4, rgb(70, 70, 76));
        rect(b, 1, 4, 6, 4, rgb(240, 220, 150));
        rect(b, 2, 8, 4, 1, rgb(120, 110, 80));
        return b;
    }

    static BufferedImage exitDoor() {
        BufferedImage b = img(24, 34);
        rect(b, 0, 0, 24, 34, rgb(40, 44, 48));
        rect(b, 2, 2, 20, 32, rgb(24, 130, 70));
        rect(b, 4, 4, 16, 30, rgb(30, 170, 90));
        rect(b, 11, 4, 2, 30, rgb(24, 130, 70));
        rect(b, 15, 18, 2, 3, rgb(240, 230, 150));
        rect(b, 5, 0, 14, 3, rgb(20, 230, 120));             // "EXIT" আলো
        return b;
    }

    // ---------------------------------------------------------------- objective items & new loot (Phase 6/7)
    static BufferedImage supplyCache() {
        BufferedImage b = img(16, 14);
        rect(b, 1, 3, 14, 11, rgb(70, 96, 60));
        rect(b, 1, 3, 14, 2, rgb(104, 140, 84));
        rect(b, 1, 8, 14, 1, rgb(40, 60, 36));
        rect(b, 6, 6, 4, 4, rgb(230, 200, 70));
        rect(b, 7, 7, 2, 2, rgb(120, 90, 30));
        rect(b, 0, 12, 16, 2, rgb(40, 56, 36));
        rect(b, 3, 0, 10, 3, rgb(180, 60, 50));               // লাল ক্রস-ঢাকনা
        rect(b, 7, 0, 2, 3, rgb(240, 240, 240));
        return b;
    }

    static BufferedImage keyItem() {
        BufferedImage b = img(12, 12);
        disc(b, 3, 3, 3, rgb(240, 200, 60));
        disc(b, 3, 3, 1, rgb(60, 44, 10));
        rect(b, 5, 3, 6, 2, rgb(240, 200, 60));
        rect(b, 8, 5, 1, 3, rgb(240, 200, 60));
        rect(b, 10, 5, 1, 2, rgb(240, 200, 60));
        rect(b, 5, 3, 6, 1, rgb(255, 236, 140));
        return b;
    }

    static BufferedImage generator(boolean on) {
        BufferedImage b = img(24, 28);
        rect(b, 1, 6, 22, 20, rgb(78, 84, 90));
        rect(b, 1, 6, 22, 3, rgb(112, 120, 128));
        rect(b, 1, 22, 22, 4, rgb(48, 52, 58));
        rect(b, 4, 2, 4, 5, rgb(60, 62, 66));                // নল
        rect(b, 3, 26, 4, 2, rgb(30, 30, 34)); rect(b, 17, 26, 4, 2, rgb(30, 30, 34));
        rect(b, 4, 11, 16, 8, rgb(30, 34, 38));              // প্যানেল
        int lamp = on ? rgb(70, 255, 130) : rgb(200, 50, 50);
        rect(b, 6, 13, 4, 4, lamp);
        rect(b, 12, 13, 6, 2, on ? rgb(250, 230, 120) : rgb(60, 60, 64));
        rect(b, 12, 16, 6, 2, on ? rgb(250, 230, 120) : rgb(60, 60, 64));
        return b;
    }

    static BufferedImage armorItem() {
        BufferedImage b = img(16, 16);
        int c = rgb(90, 140, 220), d = rgb(40, 70, 130), l = rgb(170, 210, 255);
        rect(b, 2, 2, 12, 9, c);
        for (int i = 0; i < 5; i++) rect(b, 2 + i, 11 + i, 12 - i * 2, 1, c);
        rect(b, 2, 2, 12, 1, l);
        rect(b, 7, 3, 2, 9, d);
        rect(b, 4, 6, 8, 2, d);
        return b;
    }

    static BufferedImage adrenalineItem() {
        BufferedImage b = img(16, 16);
        rect(b, 7, 1, 2, 3, rgb(200, 200, 210));
        rect(b, 5, 4, 6, 9, rgb(210, 230, 240));
        rect(b, 6, 7, 4, 5, rgb(250, 90, 140));
        rect(b, 7, 13, 2, 3, rgb(150, 150, 160));
        rect(b, 4, 4, 8, 1, rgb(110, 120, 130));
        return b;
    }

    static BufferedImage upgradeItem() {
        BufferedImage b = img(16, 16);
        disc(b, 8, 8, 7, rgb(60, 50, 20));
        disc(b, 8, 8, 6, rgb(240, 190, 40));
        rect(b, 7, 3, 2, 8, rgb(70, 50, 10));
        rect(b, 5, 5, 6, 2, rgb(70, 50, 10));
        rect(b, 5, 5, 1, 1, rgb(255, 240, 160));
        rect(b, 6, 11, 4, 2, rgb(70, 50, 10));
        return b;
    }

    // ---------------------------------------------------------------- main
    public static void main(String[] args) throws Exception {
        File d = new File(args.length > 0 ? args[0] : "src/main/resources/images");
        d.mkdirs();
        forest(d); hospital(d); underground(d); factory(d); lastStand(d);

        save(tile(rgb(40, 28, 20), rgb(24, 16, 12), rgb(70, 50, 36), 1, false, 0), d, "tile_forest_dirt");
        save(tile(rgb(34, 70, 40), rgb(22, 44, 28), rgb(70, 120, 60), 2, true, rgb(50, 104, 52)), d, "tile_forest_grass");
        save(tile(rgb(86, 58, 34), rgb(56, 36, 22), rgb(130, 90, 56), 3, true, rgb(120, 80, 48)), d, "tile_log");
        save(tile(rgb(150, 162, 158), rgb(110, 122, 120), rgb(200, 210, 206), 4, true, rgb(190, 204, 198)), d, "tile_hospital_floor");
        save(bricks(rgb(104, 124, 118), rgb(70, 86, 82), 5), d, "tile_hospital_wall");
        save(plates(rgb(92, 100, 104), rgb(50, 56, 60), rgb(140, 150, 154)), d, "tile_hospital_shelf");
        save(tile(rgb(44, 40, 46), rgb(28, 26, 32), rgb(70, 66, 76), 6, true, rgb(70, 66, 76)), d, "tile_tunnel_floor");
        save(bricks(rgb(70, 60, 66), rgb(36, 32, 38), 7), d, "tile_tunnel_brick");
        save(plates(rgb(100, 70, 46), rgb(56, 38, 28), rgb(170, 130, 80)), d, "tile_tunnel_scaffold");
        save(tile(rgb(92, 60, 40), rgb(60, 40, 30), rgb(150, 100, 60), 8, true, rgb(150, 96, 52)), d, "tile_factory_floor");
        save(plates(rgb(120, 80, 50), rgb(66, 44, 32), rgb(200, 150, 90)), d, "tile_factory_plate");
        save(plates(rgb(70, 74, 80), rgb(38, 40, 46), rgb(130, 134, 140)), d, "tile_factory_girder");
        save(tile(rgb(50, 36, 34), rgb(30, 22, 22), rgb(110, 60, 40), 9, true, rgb(90, 50, 40)), d, "tile_ash_ground");
        save(sandbag(rgb(150, 132, 90), rgb(96, 82, 56)), d, "tile_sandbag");
        save(bricks(rgb(96, 50, 46), rgb(50, 26, 26), 10), d, "tile_ruin_brick");

        save(pineDecor(), d, "decor_pine");
        save(log(), d, "decor_log");
        save(ivStand(), d, "decor_iv");
        save(bed(), d, "decor_bed");
        save(barrel(false), d, "decor_barrel");
        save(barrel(true), d, "decor_firebarrel");
        save(pipePost(), d, "decor_pipe");
        save(gear(), d, "decor_gear");
        save(sandbagPile(), d, "decor_sandbags");
        save(wire(), d, "decor_wire");
        save(wallLamp(), d, "decor_walllamp");
        save(exitDoor(), d, "exit_door");
        save(supplyCache(), d, "obj_cache");
        save(keyItem(), d, "obj_key");
        save(generator(false), d, "obj_generator_off");
        save(generator(true), d, "obj_generator_on");
        save(armorItem(), d, "item_armor");
        save(adrenalineItem(), d, "item_adrenaline");
        save(upgradeItem(), d, "item_upgrade");
    }
}
