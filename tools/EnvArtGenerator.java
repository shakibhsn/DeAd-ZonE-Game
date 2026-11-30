import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * EnvArtGenerator = পরিবেশের নতুন পিক্সেল-আর্ট (ভাঙা জানালার বাড়ি, রাস্তার বাতি, পরিত্যক্ত ভ্যান, ভাঙা বেড়া,
 * সাইনপোস্ট, কাছের parallax স্তর)। আগের কোনো ছবি বদলায় না: সব নতুন নামে লেখে। কোড দিয়ে আঁকা, বাইরের অ্যাসেট নেই (CC0)।
 *
 * চালাতে:  java tools/EnvArtGenerator.java src/main/resources/images
 */
public class EnvArtGenerator {

    static int rgb(int r, int g, int b) { return 0xff000000 | (c(r) << 16) | (c(g) << 8) | c(b); }
    static int c(int v) { return Math.max(0, Math.min(255, v)); }
    static BufferedImage img(int w, int h) { return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); }
    static void px(BufferedImage b, int x, int y, int col) { if (x >= 0 && y >= 0 && x < b.getWidth() && y < b.getHeight()) b.setRGB(x, y, col); }
    static void rect(BufferedImage b, int x, int y, int w, int h, int col) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) px(b, x + i, y + j, col); }
    static void save(BufferedImage b, File dir, String name) throws Exception { ImageIO.write(b, "png", new File(dir, name + ".png")); System.out.println("wrote " + name + ".png"); }

    /** ভাঙা জানালার দোতলা বাড়ি (৪০×৩৪): ইট, ফাটা জানালা, ভাঙা ছাদ, ঝুলন্ত তার */
    static void house(File d) throws Exception {
        BufferedImage b = img(40, 34);
        Random r = new Random(11);
        int brick = rgb(92, 58, 52), dark = rgb(60, 38, 36), light = rgb(118, 78, 68);
        rect(b, 1, 8, 38, 26, brick);
        for (int y = 8; y < 34; y += 3) for (int x = 1; x < 39; x++) if (r.nextInt(5) > 0) px(b, x, y, r.nextBoolean() ? dark : light);
        for (int x = 1; x < 39; x++) px(b, x, 8, light);
        // ভাঙা ছাদের কিনারা (এবড়োখেবড়ো)
        for (int x = 1; x < 39; x++) { int h = 6 + (x * 7 % 5); for (int y = h; y < 8; y++) px(b, x, y, (x % 7 < 3) ? dark : brick); }
        // জানালা: কালো ফাঁক, ভাঙা কাচের টুকরো, ভাঙা কাঠের তক্তা
        int[][] win = {{5, 12}, {17, 12}, {29, 12}, {5, 23}, {29, 23}};
        for (int[] w : win) {
            rect(b, w[0], w[1], 7, 7, rgb(14, 12, 18));
            rect(b, w[0] - 1, w[1] - 1, 9, 1, light);
            px(b, w[0] + 1, w[1] + 1, rgb(120, 150, 170)); px(b, w[0] + 5, w[1] + 2, rgb(120, 150, 170)); px(b, w[0] + 3, w[1] + 6, rgb(90, 120, 140));
            if (w[0] == 17 || w[1] == 23) for (int i = 0; i < 7; i++) { px(b, w[0] + i, w[1] + 2 + i / 3, rgb(110, 80, 50)); px(b, w[0] + i, w[1] + 3 + i / 3, rgb(80, 56, 36)); }
        }
        // দরজা
        rect(b, 16, 24, 8, 10, rgb(34, 26, 24)); rect(b, 17, 25, 6, 9, rgb(20, 16, 16)); px(b, 22, 29, rgb(190, 160, 70));
        // ফাটল ও কালি
        for (int i = 0; i < 10; i++) { px(b, 12 + i / 2, 10 + i, dark); }
        save(b, d, "decor_ruined_house");
    }

    /** রাস্তার বাতি (১০×৪৪): বাঁকা খুঁটি, ঝুলে থাকা বাতি। আভা কোডে আঁকা হয় (glow=true) */
    static void streetlight(File d) throws Exception {
        BufferedImage b = img(10, 44);
        int pole = rgb(52, 56, 62), hi = rgb(90, 96, 104);
        rect(b, 3, 6, 2, 38, pole); for (int y = 6; y < 44; y++) px(b, 3, y, hi);
        rect(b, 2, 40, 4, 4, pole); rect(b, 1, 42, 6, 2, rgb(36, 38, 42));
        rect(b, 3, 4, 6, 2, pole); rect(b, 7, 5, 2, 2, rgb(255, 224, 140)); rect(b, 6, 6, 4, 1, rgb(255, 200, 100));
        px(b, 9, 4, hi);
        save(b, d, "decor_streetlight");
    }

    /** পরিত্যক্ত ভ্যান (৩৬×১৬): জং, ফাটা কাচ, চাকা নেই */
    static void van(File d) throws Exception {
        BufferedImage b = img(36, 16);
        Random r = new Random(5);
        int body = rgb(120, 126, 112), rust = rgb(110, 70, 40), dk = rgb(60, 64, 58);
        rect(b, 1, 3, 34, 9, body); rect(b, 24, 0, 11, 4, body);
        rect(b, 26, 1, 8, 3, rgb(40, 58, 70)); px(b, 28, 2, rgb(150, 180, 195)); px(b, 31, 1, rgb(150, 180, 195));
        for (int i = 0; i < 60; i++) px(b, 1 + r.nextInt(34), 3 + r.nextInt(9), r.nextInt(3) == 0 ? rust : dk);
        rect(b, 1, 11, 34, 1, dk); rect(b, 4, 12, 6, 3, rgb(24, 24, 26)); rect(b, 25, 12, 6, 3, rgb(24, 24, 26));
        rect(b, 7, 5, 12, 4, rgb(78, 84, 74)); px(b, 12, 6, rgb(170, 60, 50));
        save(b, d, "decor_wreck_van");
    }

    /** ভাঙা কাঠের বেড়া (২৪×১০) */
    static void fence(File d) throws Exception {
        BufferedImage b = img(24, 10);
        int w1 = rgb(112, 84, 52), w2 = rgb(78, 58, 38);
        for (int i = 0; i < 6; i++) { int h = (i == 2 || i == 4) ? 5 : 9; rect(b, i * 4, 10 - h, 3, h, i % 2 == 0 ? w1 : w2); px(b, i * 4 + 1, 10 - h, rgb(150, 120, 80)); }
        rect(b, 0, 4, 24, 1, w2); rect(b, 0, 7, 13, 1, w2);
        save(b, d, "decor_fence");
    }

    /** বাঁকা রাস্তার সাইন (৮×৩০) */
    static void sign(File d) throws Exception {
        BufferedImage b = img(8, 30);
        rect(b, 3, 6, 1, 24, rgb(70, 74, 80)); rect(b, 0, 2, 8, 6, rgb(150, 40, 36)); rect(b, 1, 4, 6, 1, rgb(230, 230, 230)); px(b, 6, 7, rgb(40, 20, 20));
        save(b, d, "decor_streetsign");
    }

    /** কাছের স্তর (৩২০×১৮০, স্বচ্ছ): নিচের দিকে গাঢ় ছায়া-মূর্তি: বিদ্যুতের খুঁটি, তার, ভাঙা দেয়াল */
    static void near(File d) throws Exception {
        BufferedImage b = img(320, 180);
        Random r = new Random(77);
        int sil = rgb(18, 14, 22);
        for (int x = 20; x < 320; x += 70 + r.nextInt(50)) {
            int top = 92 + r.nextInt(25);
            rect(b, x, top, 3, 180 - top, sil); rect(b, x - 7, top + 6, 17, 2, sil); rect(b, x - 5, top + 13, 13, 1, sil);
        }
        for (int x = 0; x < 320; x++) { int sag = (int) (Math.sin(x / 320.0 * Math.PI * 4) * 4); px(b, x, 104 + sag + 6, sil); }
        for (int x = 0; x < 320; x += 40 + r.nextInt(40)) {
            int w = 18 + r.nextInt(22), h = 24 + r.nextInt(26);
            for (int i = 0; i < w; i++) { int hh = h - (i % 6 < 2 ? 5 + r.nextInt(7) : 0); rect(b, x + i, 180 - hh, 1, hh, sil); }
        }
        save(b, d, "bg_near");
    }

    // ====================== বাকি পাঁচ স্টেজের নতুন পরিবেশ ======================
    static int shade(int col, int d) { return rgb(((col >> 16) & 255) + d, ((col >> 8) & 255) + d, (col & 255) + d); }
    static void box(BufferedImage b, int x, int y, int w, int h, int col) {      // হাইলাইট + ছায়াসহ বাক্স
        rect(b, x, y, w, h, col); rect(b, x, y, w, 1, shade(col, 28)); rect(b, x, y + h - 1, w, 1, shade(col, -30)); rect(b, x + w - 1, y, 1, h, shade(col, -20));
    }

    /** স্টেজ অনুযায়ী কাছের ছায়া-স্তর (৩২০×১৮০, স্বচ্ছ) */
    static void nearLayer(File d, String name, int kind, int sil) throws Exception {
        BufferedImage b = img(320, 180);
        Random r = new Random(100 + kind);
        for (int x = 0; x < 320; x += 24 + r.nextInt(34)) {
            switch (kind) {
                case 0 -> { // বন: কাছের কালো গাছের কাণ্ড ও ঝুলন্ত ডালপালা
                    int w = 5 + r.nextInt(5); rect(b, x, 20 + r.nextInt(40), w, 180, sil);
                    for (int k = 0; k < 4; k++) rect(b, x - 6 + r.nextInt(4), 40 + k * 24 + r.nextInt(8), w + 10, 2, sil);
                }
                case 1 -> { // হাসপাতাল: বারান্দার থাম, ঝুলন্ত পর্দার ছায়া
                    rect(b, x, 0, 6, 180, sil); rect(b, x - 3, 0, 12, 4, sil);
                    if (r.nextInt(2) == 0) for (int i = 0; i < 14; i++) rect(b, x + 8 + i, 0, 1, 20 + (i % 4) * 5 + r.nextInt(6), sil);
                }
                case 2 -> { // সুড়ঙ্গ: কড়িকাঠ, ঝুলন্ত তার ও পাইপ
                    rect(b, x, 0, 8, 180, sil); rect(b, x - 4, 0, 16, 6, sil);
                    for (int i = 0; i < 40; i++) px(b, x + 8 + i, 18 + (int) (Math.sin(i / 40.0 * Math.PI) * 9), sil);
                }
                case 3 -> { // কারখানা: চিমনি, গ্যান্ট্রি, ক্রেন-বাহু
                    rect(b, x, 60 + r.nextInt(30), 10, 180, sil); rect(b, x - 6, 56, 22, 5, sil);
                    rect(b, x + 10, 40 + r.nextInt(10), 30, 3, sil); rect(b, x + 38, 43, 2, 24, sil);
                }
                default -> { // শেষ লড়াই: ভাঙা কাঁটাতার-খুঁটি, বিধ্বস্ত দেয়াল ও পতাকাদণ্ড
                    rect(b, x, 100 + r.nextInt(30), 3, 180, sil);
                    for (int i = 0; i < 26; i++) px(b, x + i, 112 + (i % 4 == 0 ? 3 : 0) + (int) (Math.sin(i) * 2), sil);
                    if (r.nextInt(3) == 0) rect(b, x + 3, 104, 10, 7, sil);
                }
            }
        }
        save(b, d, name);
    }

    static void deadTree(File d) throws Exception {          // ২৪×৪৪
        BufferedImage b = img(24, 44); int bark = rgb(48, 38, 34), hi = rgb(78, 62, 50);
        rect(b, 10, 14, 4, 30, bark); rect(b, 10, 14, 1, 30, hi); rect(b, 8, 40, 8, 4, bark);
        for (int i = 0; i < 9; i++) { px(b, 9 - i / 2 - 1, 22 - i, bark); px(b, 14 + i / 2 + 1, 18 - i, bark); px(b, 9 - i / 2, 30 - i / 2, hi); }
        for (int i = 0; i < 6; i++) { px(b, 5 - i / 3, 14 - i, bark); px(b, 18 + i / 3, 10 - i, bark); }
        save(b, d, "decor_dead_tree");
    }
    static void mushrooms(File d) throws Exception {          // ১২×৮
        BufferedImage b = img(12, 8);
        for (int[] m : new int[][]{{2, 4, 5}, {7, 2, 4}}) { rect(b, m[0] + m[2] / 2 - 0, m[1] + 2, 1, 8 - m[1] - 2, rgb(190, 190, 170)); rect(b, m[0], m[1], m[2], 2, rgb(70, 190, 150)); px(b, m[0] + 1, m[1], rgb(190, 255, 230)); }
        save(b, d, "decor_mushrooms");
    }
    static void tent(File d) throws Exception {               // ২৮×১৪
        BufferedImage b = img(28, 14); int cv = rgb(84, 98, 62);
        for (int i = 0; i < 14; i++) { rect(b, 14 - i, 13 - i, i * 2 + 1, 1, i % 4 == 0 ? shade(cv, -18) : cv); }
        rect(b, 11, 6, 6, 8, rgb(14, 16, 12)); px(b, 3, 10, rgb(30, 36, 24)); px(b, 22, 9, rgb(30, 36, 24));
        for (int i = 0; i < 5; i++) px(b, 13 + i, 4 + i * 2, rgb(120, 60, 40));   // ছেঁড়া অংশ
        save(b, d, "decor_wrecked_tent");
    }
    static void lantern(File d) throws Exception {            // ৬×২০ (glow)
        BufferedImage b = img(6, 20); rect(b, 2, 0, 1, 12, rgb(70, 60, 50)); rect(b, 1, 12, 4, 5, rgb(255, 190, 80)); rect(b, 1, 11, 4, 1, rgb(60, 50, 40)); rect(b, 1, 17, 4, 1, rgb(60, 50, 40)); px(b, 2, 14, rgb(255, 245, 190));
        save(b, d, "decor_lantern");
    }
    static void gurney(File d) throws Exception {             // ২৮×১২
        BufferedImage b = img(28, 12); rect(b, 1, 4, 26, 3, rgb(200, 206, 208)); rect(b, 1, 6, 26, 1, rgb(140, 150, 154)); rect(b, 18, 2, 8, 3, rgb(176, 184, 188));
        rect(b, 4, 7, 1, 4, rgb(90, 96, 100)); rect(b, 23, 7, 1, 4, rgb(90, 96, 100)); rect(b, 3, 11, 3, 1, rgb(40, 40, 44)); rect(b, 22, 11, 3, 1, rgb(40, 40, 44));
        for (int i = 0; i < 6; i++) px(b, 8 + i, 5, rgb(150, 30, 30));
        save(b, d, "decor_gurney");
    }
    static void wheelchair(File d) throws Exception {         // १४×১৪
        BufferedImage b = img(14, 14); int dk = rgb(40, 44, 50);
        for (int i = 0; i < 24; i++) { double a = i / 24.0 * 6.283; px(b, 7 + (int) Math.round(Math.cos(a) * 5), 8 + (int) Math.round(Math.sin(a) * 5), dk); }
        rect(b, 6, 4, 6, 1, dk); rect(b, 11, 0, 1, 5, dk); rect(b, 3, 5, 6, 2, rgb(70, 80, 110)); rect(b, 10, 12, 3, 2, dk);
        save(b, d, "decor_wheelchair");
    }
    static void medCabinet(File d) throws Exception {         // १४×২৬
        BufferedImage b = img(14, 26); box(b, 0, 0, 14, 26, rgb(150, 160, 162)); rect(b, 6, 1, 1, 24, rgb(90, 98, 100)); rect(b, 2, 3, 3, 8, rgb(100, 150, 140)); px(b, 3, 5, rgb(220, 240, 235));
        rect(b, 9, 14, 3, 8, rgb(60, 70, 72)); rect(b, 11, 10, 1, 6, rgb(150, 30, 30)); px(b, 4, 17, rgb(150, 30, 30));
        save(b, d, "decor_med_cabinet");
    }
    static void hospSign(File d) throws Exception {           // １６×１０ (glow, ঝুলন্ত)
        BufferedImage b = img(16, 10); box(b, 0, 2, 16, 8, rgb(40, 110, 90)); rect(b, 7, 3, 2, 6, rgb(240, 250, 245)); rect(b, 5, 5, 6, 2, rgb(240, 250, 245)); rect(b, 3, 0, 1, 2, rgb(60, 60, 60)); rect(b, 12, 0, 1, 2, rgb(60, 60, 60));
        save(b, d, "decor_hospital_sign");
    }
    static void minecart(File d) throws Exception {          // ২৪×১২
        BufferedImage b = img(24, 12); box(b, 1, 2, 22, 7, rgb(98, 72, 52)); rect(b, 2, 1, 20, 1, rgb(60, 60, 64));
        for (int i = 0; i < 6; i++) px(b, 4 + i * 3, 3 + (i % 2), rgb(120, 118, 112));
        rect(b, 4, 9, 4, 3, rgb(30, 30, 34)); rect(b, 16, 9, 4, 3, rgb(30, 30, 34));
        save(b, d, "decor_minecart");
    }
    static void puddle(File d) throws Exception {            // ২০×৩ (জল)
        BufferedImage b = img(20, 3); for (int x = 1; x < 19; x++) { px(b, x, 1, rgb(40, 70, 90)); if (x > 3 && x < 16) px(b, x, 2, rgb(30, 54, 72)); } px(b, 6, 1, rgb(150, 190, 210)); px(b, 12, 1, rgb(150, 190, 210));
        save(b, d, "decor_puddle");
    }
    static void subwaySign(File d) throws Exception {        // １６×৮ (glow)
        BufferedImage b = img(16, 8); box(b, 0, 0, 16, 8, rgb(24, 60, 120)); rect(b, 2, 2, 12, 1, rgb(230, 235, 245)); rect(b, 4, 4, 8, 1, rgb(200, 210, 230)); px(b, 1, 6, rgb(255, 210, 60));
        save(b, d, "decor_subway_sign");
    }
    static void beam(File d) throws Exception {              // ८×४०
        BufferedImage b = img(8, 40); box(b, 2, 4, 4, 36, rgb(88, 64, 44)); box(b, 0, 0, 8, 5, rgb(100, 74, 52)); for (int y = 8; y < 38; y += 7) px(b, 3, y, rgb(40, 30, 22));
        save(b, d, "decor_support_beam");
    }
    static void conveyor(File d) throws Exception {          // ৩২×১০
        BufferedImage b = img(32, 10); box(b, 0, 3, 32, 4, rgb(60, 62, 68)); for (int x = 1; x < 31; x += 3) px(b, x, 4, rgb(110, 112, 118));
        for (int x : new int[]{3, 15, 27}) { box(b, x, 7, 2, 3, rgb(70, 72, 78)); } box(b, 6, 0, 6, 3, rgb(150, 100, 40)); box(b, 20, 1, 5, 2, rgb(130, 90, 40));
        save(b, d, "decor_conveyor");
    }
    static void vat(File d) throws Exception {               // １４×২৪
        BufferedImage b = img(14, 24); box(b, 1, 4, 12, 20, rgb(78, 84, 80)); rect(b, 2, 10, 10, 8, rgb(70, 170, 70)); rect(b, 3, 11, 3, 1, rgb(190, 255, 170)); rect(b, 5, 0, 4, 4, rgb(60, 64, 62)); px(b, 6, 18, rgb(30, 120, 40));
        for (int y = 5; y < 23; y += 6) rect(b, 1, y, 12, 1, rgb(50, 54, 52));
        save(b, d, "decor_toxic_vat");
    }
    static void machine(File d) throws Exception {           // ২৪×২০
        BufferedImage b = img(24, 20); box(b, 0, 6, 24, 14, rgb(86, 90, 98)); box(b, 3, 0, 10, 7, rgb(70, 74, 82)); rect(b, 15, 9, 6, 4, rgb(30, 34, 40)); px(b, 17, 10, rgb(255, 80, 60)); px(b, 19, 10, rgb(80, 255, 90));
        rect(b, 2, 14, 20, 2, rgb(255, 190, 40)); for (int x = 2; x < 22; x += 4) rect(b, x, 14, 2, 2, rgb(30, 30, 30));
        save(b, d, "decor_machine");
    }
    static void tankTrap(File d) throws Exception {          // ২০×১০ (steel hedgehog)
        BufferedImage b = img(20, 10); int st = rgb(96, 100, 108);
        for (int i = 0; i < 9; i++) { px(b, 2 + i, 9 - i, st); px(b, 17 - i, 9 - i, st); px(b, 2 + i, 9 - i, st); px(b, 10, i, i % 2 == 0 ? shade(st, 20) : st); }
        rect(b, 1, 9, 18, 1, shade(st, -30));
        save(b, d, "decor_tank_trap");
    }
    static void burnedCar(File d) throws Exception {         // ३६×१४
        BufferedImage b = img(36, 14); box(b, 1, 5, 34, 7, rgb(32, 30, 34)); box(b, 9, 1, 17, 5, rgb(26, 24, 28)); rect(b, 11, 2, 5, 3, rgb(10, 10, 12)); rect(b, 18, 2, 6, 3, rgb(10, 10, 12));
        rect(b, 4, 11, 6, 3, rgb(18, 18, 20)); rect(b, 25, 11, 6, 3, rgb(18, 18, 20));
        for (int i = 0; i < 20; i++) px(b, 2 + i * 2 % 32, 6 + i % 5, rgb(110, 60, 30));
        save(b, d, "decor_burned_car");
    }
    static void flag(File d) throws Exception {              // ８×৩৪
        BufferedImage b = img(8, 34); rect(b, 0, 0, 1, 34, rgb(90, 90, 96));
        for (int y = 1; y < 12; y++) { int w = 7 - (y % 4 == 0 ? 2 : 0) - (y > 9 ? 2 : 0); rect(b, 1, y, w, 1, y % 3 == 0 ? rgb(130, 24, 24) : rgb(160, 32, 32)); }
        save(b, d, "decor_tattered_flag");
    }
    static void pallets(File d) throws Exception {           // ২৪×১২ (ব্যারিকেড)
        BufferedImage b = img(24, 12); int w1 = rgb(120, 92, 58), w2 = rgb(82, 62, 40);
        for (int row = 0; row < 3; row++) { for (int i = 0; i < 6; i++) rect(b, i * 4, row * 4, 3, 3, (i + row) % 2 == 0 ? w1 : w2); rect(b, 0, row * 4 + 3, 24, 1, shade(w2, -20)); }
        for (int i = 0; i < 8; i++) px(b, 2 + i * 3, 2 + i % 4, rgb(20, 20, 20));
        save(b, d, "decor_pallet_barricade");
    }

    public static void main(String[] a) throws Exception {
        File d = new File(a.length > 0 ? a[0] : "src/main/resources/images");
        house(d); streetlight(d); van(d); fence(d); sign(d); near(d);
        nearLayer(d, "bg_near_forest", 0, rgb(10, 18, 18)); nearLayer(d, "bg_near_hospital", 1, rgb(14, 22, 22));
        nearLayer(d, "bg_near_tunnel", 2, rgb(10, 8, 14)); nearLayer(d, "bg_near_factory", 3, rgb(22, 12, 10));
        nearLayer(d, "bg_near_arena", 4, rgb(24, 8, 8));
        deadTree(d); mushrooms(d); tent(d); lantern(d); gurney(d); wheelchair(d); medCabinet(d); hospSign(d);
        minecart(d); puddle(d); subwaySign(d); beam(d); conveyor(d); vat(d); machine(d);
        tankTrap(d); burnedCar(d); flag(d); pallets(d);
    }
}
