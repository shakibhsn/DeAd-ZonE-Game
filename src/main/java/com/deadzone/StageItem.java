package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * StageItem = কাম্পেইন স্টেজের উদ্দেশ্যের সাথে জড়িত জিনিস, ম্যাপে বসানো:
 *   CACHE     = রসদের ক্যাশ (গায়ে লাগলেই তোলা হয়)
 *   KEY       = লুকানো চাবি (গায়ে লাগলেই তোলা হয়)
 *   GENERATOR = জেনারেটর (কাছে গিয়ে E চাপলে চালু হয়)
 */
public final class StageItem {

    public enum Kind {
        CACHE("obj_cache.png", 16, 14),
        KEY("obj_key.png", 12, 12),
        GENERATOR("obj_generator_off.png", 24, 28);

        final String sprite;
        final int pw;
        final int ph;

        Kind(String sprite, int pw, int ph) {
            this.sprite = sprite;
            this.pw = pw;
            this.ph = ph;
        }
    }

    public static final double ACTIVATE_RANGE = 95;

    private final Kind kind;
    private final double x;       // বাম কিনারা
    private final double y;       // উপরের কিনারা
    private final double width;
    private final double height;
    private boolean done;         // তোলা হয়েছে / চালু হয়েছে
    private double age;

    public StageItem(Kind kind, double centerX, double surfaceY) {
        this.kind = kind;
        this.width = kind.pw * Level.SCALE;
        this.height = kind.ph * Level.SCALE;
        this.x = centerX - width / 2;
        this.y = surfaceY - height;
    }

    public Kind getKind() {
        return kind;
    }

    public boolean isDone() {
        return done;
    }

    public void setDone() {
        done = true;
    }

    public double getCenterX() {
        return x + width / 2;
    }

    public double getY() {
        return y;
    }

    public boolean touches(Entity e) {
        return e.getX() < x + width && e.getX() + e.getWidth() > x && e.getY() < y + height && e.getY() + e.getHeight() > y;
    }

    public boolean inReach(Entity e) {
        return Math.abs(e.getCenterX() - getCenterX()) < ACTIVATE_RANGE && Math.abs(e.getCenterY() - (y + height / 2)) < 90;
    }

    public void update(double dt) {
        age = age + dt;
    }

    public void draw(GraphicsContext gc) {
        if (kind != Kind.GENERATOR && done) {
            return;                                   // তোলা জিনিস আর দেখা যায় না
        }
        double bob = kind == Kind.KEY ? Math.sin(age * 3) * 4 : 0;
        double pulse = 0.18 + 0.1 * Math.sin(age * 4);

        // আভা: ক্যাশ হলুদ, চাবি সোনালি, জেনারেটর লাল (বন্ধ) / সবুজ (চালু)
        Color glow = kind == Kind.GENERATOR ? (done ? Color.rgb(70, 255, 130, pulse) : Color.rgb(255, 70, 60, pulse))
                : kind == Kind.KEY ? Color.rgb(255, 220, 80, pulse + 0.1) : Color.rgb(255, 230, 120, pulse);
        gc.setFill(glow);
        gc.fillOval(x - 14, y - 14 + bob, width + 28, height + 28);

        Image img = Assets.image(kind == Kind.GENERATOR && done ? "obj_generator_on.png" : kind.sprite);
        gc.drawImage(img, x, y + bob, width, height);
    }
}
