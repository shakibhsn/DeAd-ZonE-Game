import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;

/**
 * CartoonPrototype = নতুন 2D কার্টুন আর্ট-স্টাইলের শুধু প্রোটোটাইপ (গেমে যুক্ত নয়)।
 * বের হয় docs/prototype/ এ, নতুন নামে; src/main/resources এর কোনো ফাইল ছোঁয় না।
 *
 * চালাতে:  java tools/CartoonPrototype.java docs/prototype
 */
public class CartoonPrototype {

    static final Color OUT = new Color(24, 18, 28);

    static BufferedImage img(int w, int h) { return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB); }
    static Graphics2D g2(BufferedImage b) {
        Graphics2D g = b.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }
    static Color c(int r, int g, int b) { return new Color(r, g, b); }
    static Color a(Color k, int al) { return new Color(k.getRed(), k.getGreen(), k.getBlue(), al); }
    static Color sh(Color k, double f) { return new Color(clamp(k.getRed() * f), clamp(k.getGreen() * f), clamp(k.getBlue() * f)); }
    static int clamp(double v) { return (int) Math.max(0, Math.min(255, v)); }

    /** রঙ + উপর-নিচ ছায়া + কালো রেখা: কার্টুনের মূল ধরন */
    static void part(Graphics2D g, Shape s, Color base) {
        Rectangle2D r = s.getBounds2D();
        g.setPaint(new GradientPaint(0, (float) r.getMinY(), sh(base, 1.2), 0, (float) r.getMaxY(), sh(base, 0.72)));
        g.fill(s);
        g.setColor(OUT); g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(s);
    }
    static RoundRectangle2D rr(double x, double y, double w, double h, double r) { return new RoundRectangle2D.Double(x, y, w, h, r, r); }

    // ============================== প্লেয়ার (৯৬×১৪৪) ==============================
    static BufferedImage player() {
        BufferedImage b = img(96, 144); Graphics2D g = g2(b);
        g.setColor(new Color(0, 0, 0, 70)); g.fill(new Ellipse2D.Double(18, 132, 60, 10));      // মাটির ছায়া
        Color skin = c(240, 190, 150), jacket = c(70, 110, 70), pants = c(52, 56, 80), boot = c(60, 44, 36);
        part(g, rr(33, 84, 14, 44, 8), pants); part(g, rr(50, 84, 14, 44, 8), sh(pants, 0.9));   // পা
        part(g, rr(30, 122, 20, 12, 6), boot); part(g, rr(48, 122, 22, 12, 6), boot);            // বুট
        part(g, rr(26, 50, 44, 46, 14), jacket);                                               // জ্যাকেট
        g.setColor(a(c(30, 60, 30), 200)); g.fill(rr(34, 66, 28, 6, 4));                         // ভাঁজ
        part(g, rr(28, 88, 40, 8, 4), c(110, 78, 40));                                          // বেল্ট
        g.setColor(c(230, 190, 70)); g.fill(new Rectangle2D.Double(44, 89, 8, 6));
        part(g, rr(54, 56, 14, 36, 8), sh(jacket, 0.85));                                      // পেছনের হাত
        part(g, rr(40, 26, 18, 14, 5), skin);                                                  // গলা
        part(g, new Ellipse2D.Double(26, 4, 44, 44), skin);                                    // মাথা
        part(g, new Arc2D.Double(24, 0, 48, 40, 0, 180, Arc2D.CHORD), c(80, 50, 34));          // চুল
        part(g, rr(24, 18, 48, 8, 4), c(190, 40, 40));                                         // লাল হেডব্যান্ড
        part(g, rr(12, 20, 16, 7, 3), c(190, 40, 40));                                         // ব্যান্ডের ফিতা
        g.setColor(OUT); g.fill(new Ellipse2D.Double(52, 30, 6, 8)); g.fill(new Ellipse2D.Double(40, 30, 6, 8)); // চোখ
        g.setColor(Color.WHITE); g.fill(new Ellipse2D.Double(54, 31, 2.5, 2.5)); g.fill(new Ellipse2D.Double(42, 31, 2.5, 2.5));
        g.setColor(OUT); g.setStroke(new BasicStroke(2.5f)); g.draw(new Arc2D.Double(44, 38, 12, 6, 200, 140, Arc2D.OPEN)); // মুখ
        part(g, rr(52, 62, 34, 12, 6), jacket);                                                // সামনের হাত (বন্দুক ধরা)
        part(g, rr(78, 58, 14, 8, 3), c(70, 74, 82)); part(g, rr(70, 60, 10, 14, 3), c(50, 54, 60));   // পিস্তল
        part(g, new Ellipse2D.Double(80, 62, 10, 10), skin);
        g.dispose(); return b;
    }

    // ============================== সাধারণ জম্বি (৯৬×১৪৪) ==============================
    static BufferedImage zombie() {
        BufferedImage b = img(96, 144); Graphics2D g = g2(b);
        g.setColor(new Color(0, 0, 0, 70)); g.fill(new Ellipse2D.Double(18, 132, 60, 10));
        Color skin = c(130, 160, 110), shirt = c(120, 90, 80), pants = c(62, 64, 74);
        part(g, rr(32, 86, 15, 44, 8), pants); part(g, rr(52, 88, 14, 42, 8), sh(pants, 0.88));
        part(g, rr(28, 124, 20, 10, 5), c(46, 40, 38)); part(g, rr(52, 124, 22, 10, 5), c(46, 40, 38));
        AffineTransform t = g.getTransform(); g.rotate(Math.toRadians(8), 48, 96);              // কুঁজো শরীর
        part(g, rr(26, 52, 46, 46, 14), shirt);
        g.setColor(a(c(150, 30, 30), 190)); g.fill(new Ellipse2D.Double(34, 66, 14, 20));       // রক্তের দাগ
        g.setColor(OUT); g.setStroke(new BasicStroke(2f));
        g.draw(new Line2D.Double(30, 94, 36, 100)); g.draw(new Line2D.Double(60, 94, 54, 102));   // ছেঁড়া কিনারা
        part(g, rr(52, 62, 40, 13, 7), skin); part(g, rr(48, 74, 38, 12, 7), sh(skin, 0.9));    // সামনে বাড়ানো হাত
        part(g, new Ellipse2D.Double(84, 60, 11, 13), skin); part(g, new Ellipse2D.Double(80, 72, 11, 13), skin);
        part(g, new Ellipse2D.Double(28, 8, 44, 46), skin);                                      // মাথা
        g.setColor(OUT); g.setStroke(new BasicStroke(2f));
        g.draw(new Line2D.Double(34, 14, 44, 10)); g.draw(new Line2D.Double(40, 14, 38, 22));  // কাটা দাগ
        g.setColor(c(140, 30, 30)); g.fill(new Rectangle2D.Double(32, 12, 10, 3));
        g.setColor(Color.WHITE); g.fill(new Ellipse2D.Double(36, 26, 14, 14)); g.fill(new Ellipse2D.Double(52, 28, 14, 14));
        g.setColor(c(210, 40, 40)); g.fill(new Ellipse2D.Double(41, 30, 7, 8)); g.fill(new Ellipse2D.Double(57, 32, 7, 8)); // লাল চোখ
        g.setColor(OUT); g.fill(new Ellipse2D.Double(43, 32, 3, 4)); g.fill(new Ellipse2D.Double(59, 34, 3, 4));
        g.setStroke(new BasicStroke(2.5f)); g.draw(new Line2D.Double(34, 24, 50, 29));          // রাগী ভুরু
        part(g, new Arc2D.Double(38, 42, 26, 12, 180, 180, Arc2D.CHORD), c(60, 20, 24));        // হাঁ করা মুখ
        g.setColor(Color.WHITE); for (int i = 0; i < 4; i++) g.fill(new Rectangle2D.Double(42 + i * 5, 48, 3, 3));
        g.setTransform(t);
        g.dispose(); return b;
    }

    // ============================== শহরের একটি অংশ (৯৬০×৫৪০) ==============================
    static void window(Graphics2D g, int x, int y, int w, int h, boolean lit, Random r) {
        g.setColor(OUT); g.fillRect(x - 3, y - 3, w + 6, h + 6);
        g.setPaint(new GradientPaint(0, y, lit ? c(255, 205, 110) : c(26, 30, 48), 0, y + h, lit ? c(210, 120, 50) : c(10, 12, 22)));
        g.fillRect(x, y, w, h);
        g.setColor(OUT); g.setStroke(new BasicStroke(2)); g.drawLine(x + w / 2, y, x + w / 2, y + h);   // ফ্রেম
        g.setColor(a(Color.WHITE, 70)); g.fillPolygon(new int[]{x, x + w / 3, x}, new int[]{y, y, y + h / 2}, 3); // ভাঙা কাচের ঝলক
        g.setColor(c(110, 80, 52)); g.fillRect(x - 2, y + h / 3, w + 4, 5);                       // ভাঙা তক্তা
    }

    static BufferedImage city() {
        int W = 960, H = 540;
        BufferedImage b = img(W, H); Graphics2D g = g2(b); Random r = new Random(9);
        g.setPaint(new GradientPaint(0, 0, c(42, 30, 68), 0, 330, c(220, 120, 90)));       // সন্ধ্যার আকাশ
        g.fillRect(0, 0, W, H);
        g.setColor(c(255, 226, 180)); g.fill(new Ellipse2D.Double(730, 70, 90, 90));                // চাঁদ/সূর্য
        g.setColor(a(c(255, 200, 150), 60)); g.fill(new Ellipse2D.Double(690, 30, 170, 170));
        for (int layer = 0; layer < 2; layer++) {                                                    // দূরের শহরের দুই স্তর
            g.setColor(layer == 0 ? c(84, 58, 92) : c(58, 40, 70));
            for (int x = -20; x < W; x += 50 + r.nextInt(40)) { int h = 120 + r.nextInt(160) - layer * 40; g.fillRect(x, 400 - h, 46 + r.nextInt(30), h); }
        }
        // মূল ভবন: বাইরে ও ভেতরের ঘর (cutaway)
        int bx = 70, by = 120, bw = 440, bh = 340;
        g.setPaint(new GradientPaint(0, by, c(130, 84, 70), 0, by + bh, c(86, 54, 52))); g.fillRect(bx, by, bw, bh);
        g.setColor(OUT); g.setStroke(new BasicStroke(4)); g.drawRect(bx, by, bw, bh);
        g.setColor(a(OUT, 90)); for (int y = by + 14; y < by + bh; y += 14) g.drawLine(bx, y, bx + bw, y);   // ইটের সারি
        g.setPaint(new GradientPaint(0, by - 24, c(70, 46, 46), 0, by, c(40, 28, 32)));
        g.fill(new Polygon(new int[]{bx - 10, bx + 90, bx + 130, bx + 260, bx + 300, bx + bw + 10, bx + bw + 10, bx - 10}, new int[]{by, by, by - 22, by - 8, by - 30, by - 6, by + 8, by + 8}, 8)); // ভাঙা ছাদ
        // ভেতরের ঘর (কাটা অংশ): ঘরে আসবাব
        g.setColor(c(82, 60, 66)); g.fillRect(bx + 30, by + 40, 190, 120);
        g.setColor(c(120, 96, 80)); g.fillRect(bx + 30, by + 150, 190, 10);
        g.setColor(OUT); g.drawRect(bx + 30, by + 40, 190, 120);
        part(g, rr(bx + 48, by + 112, 70, 38, 6), c(150, 60, 60));                                  // সোফা
        part(g, rr(bx + 130, by + 100, 54, 50, 4), c(120, 88, 56));                                 // আলমারি
        part(g, rr(bx + 140, by + 58, 36, 28, 3), c(70, 100, 130));                                  // ছবি/আয়না
        g.setColor(c(255, 220, 140)); g.fill(new Ellipse2D.Double(bx + 120, by + 40, 8, 8));          // ঝুলন্ত বাতি
        window(g, bx + 260, by + 40, 60, 80, true, r); window(g, bx + 350, by + 40, 60, 80, false, r);
        window(g, bx + 40, by + 200, 60, 80, false, r); window(g, bx + 140, by + 200, 60, 80, true, r);
        window(g, bx + 260, by + 200, 60, 80, false, r);
        part(g, rr(bx + 350, by + 220, 64, 120, 4), c(46, 34, 34));                                  // দরজা
        // ডানের ছোট দোকান
        part(g, rr(560, 280, 260, 180, 4), c(96, 70, 100));
        g.setColor(c(190, 60, 60)); for (int i = 0; i < 8; i++) if (i % 2 == 0) g.fillPolygon(new int[]{560 + i * 33, 593 + i * 33, 584 + i * 33, 566 + i * 33}, new int[]{300, 300, 322, 322}, 4);
        g.setColor(OUT); g.setStroke(new BasicStroke(3)); g.drawRect(560, 280, 260, 180);
        window(g, 590, 340, 80, 60, false, r); window(g, 700, 340, 80, 60, true, r);
        // রাস্তা: ভাঙা, ফাটল, গর্ত
        g.setPaint(new GradientPaint(0, 456, c(94, 90, 98), 0, H, c(44, 42, 50))); g.fillRect(0, 456, W, H - 456);
        g.setColor(c(120, 116, 118)); g.fillRect(0, 450, W, 12); g.setColor(OUT); g.setStroke(new BasicStroke(3)); g.drawLine(0, 450, W, 450);
        for (int x = 20; x < W; x += 110) { g.setColor(c(214, 196, 96)); g.fillRect(x, 498, 56, 8); }       // রাস্তার দাগ
        g.setColor(OUT); g.setStroke(new BasicStroke(3));
        g.draw(new Path2D.Double() {{ moveTo(300, 470); lineTo(330, 490); lineTo(318, 512); lineTo(352, 530); }});
        g.fill(new Ellipse2D.Double(620, 500, 90, 18));                                              // গর্ত
        // পরিত্যক্ত গাড়ি
        part(g, rr(440, 410, 150, 44, 16), c(70, 130, 170)); part(g, rr(470, 380, 80, 34, 12), c(54, 104, 140));
        g.setColor(c(30, 40, 56)); g.fill(rr(478, 386, 30, 22, 4)); g.fill(rr(514, 386, 30, 22, 4));
        part(g, new Ellipse2D.Double(456, 438, 34, 34), c(30, 30, 34)); part(g, new Ellipse2D.Double(540, 438, 34, 34), c(30, 30, 34));
        // রাস্তার বাতি
        g.setColor(OUT); g.fillRect(868, 230, 8, 226); g.fillRect(848, 226, 30, 8); g.setColor(c(255, 230, 150)); g.fill(new Ellipse2D.Double(842, 232, 20, 12));
        // সামনের স্তর: ঝুলন্ত তার, আবর্জনা
        g.setColor(a(OUT, 220)); g.setStroke(new BasicStroke(2)); g.draw(new QuadCurve2D.Double(0, 60, 400, 130, 960, 50));
        g.dispose(); return b;
    }

    /** একই দৃশ্যে নতুন আলোর ধরন: উষ্ণ রাস্তার বাতি, ঠান্ডা ছায়া, ছায়া-মাটি, ভিনিয়েট, ধুলোর আভা */
    static BufferedImage lit(BufferedImage scene, BufferedImage pl, BufferedImage zb) {
        int W = scene.getWidth(), H = scene.getHeight();
        BufferedImage b = img(W, H); Graphics2D g = g2(b); g.drawImage(scene, 0, 0, null);
        g.drawImage(zb, 640, 366, null); g.drawImage(pl, 150, 366, null);
        g.setColor(new Color(20, 14, 50, 105)); g.fillRect(0, 0, W, H);                             // ঠান্ডা নীল ছায়া
        g.setComposite(AlphaComposite.SrcOver);
        for (double[] L : new double[][]{{853, 238, 230}, {240, 220, 190}, {760, 380, 110}}) {       // উষ্ণ আলোর বৃত্ত
            g.setPaint(new RadialGradientPaint(new Point2D.Double(L[0], L[1]), (float) L[2], new float[]{0f, 0.5f, 1f},
                    new Color[]{new Color(255, 214, 140, 150), new Color(255, 160, 80, 55), new Color(255, 140, 60, 0)}));
            g.fill(new Ellipse2D.Double(L[0] - L[2], L[1] - L[2], L[2] * 2, L[2] * 2));
        }
        g.setPaint(new GradientPaint(0, 456, new Color(255, 200, 120, 50), 0, H, new Color(0, 0, 0, 0)));  // মাটিতে আলো
        g.fill(new Ellipse2D.Double(600, 452, 520, 70));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(W / 2.0, H / 2.0), W * 0.62f, new float[]{0.5f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 175)}));                       // কিনারা অন্ধকার
        g.fillRect(0, 0, W, H);
        g.dispose(); return b;
    }

    static void save(BufferedImage b, File d, String n) throws Exception { ImageIO.write(b, "png", new File(d, n + ".png")); System.out.println("wrote " + n + ".png " + b.getWidth() + "x" + b.getHeight()); }

    public static void main(String[] args) throws Exception {
        File d = new File(args.length > 0 ? args[0] : "docs/prototype"); d.mkdirs();
        BufferedImage pl = player(), zb = zombie(), city = city();
        save(pl, d, "proto_player_idle"); save(zb, d, "proto_zombie_walker_idle");
        save(city, d, "proto_city_section"); save(lit(city, pl, zb), d, "proto_lighting_demo");
    }
}
