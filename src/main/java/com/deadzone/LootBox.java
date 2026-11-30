package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

/**
 * LootBox = খুঁজে পাওয়া বাক্স। কাছে গিয়ে E চাপলে খোলে এবং ভেতরের জিনিস ছিটকে পড়ে।
 *  - AMMO_CRATE: সামরিক ammo বাক্স (সাধারণত মাটিতে)
 *  - SUPPLY_BOX: লুকানো সাপ্লাই (উঁচু প্ল্যাটফর্মে বেশি থাকে); ভেতরে ভালো জিনিস, মাঝে মাঝে শটগান
 */
public class LootBox {

    public enum Kind {
        AMMO_CRATE("box_ammo.png"),
        SUPPLY_BOX("box_supply.png");

        final String sprite;

        Kind(String sprite) {
            this.sprite = sprite;
        }
    }

    public static final double WIDTH = 48;
    public static final double HEIGHT = 42;

    private final Kind kind;
    private final double x;
    private final double y;       // উপরের-বাম কোণ
    private boolean opened = false;
    private boolean emergency = false;   // জরুরি ammo বাক্স (একসাথে একটাই থাকতে পারে)
    private double age = 0;

    public LootBox(Kind kind, double x, double surfaceY) {
        this.kind = kind;
        this.x = x;
        this.y = surfaceY - HEIGHT;
    }

    public Kind getKind() {
        return kind;
    }

    public boolean isEmergency() {
        return emergency;
    }

    public void markEmergency() {
        emergency = true;
    }

    public boolean isOpened() {
        return opened;
    }

    public void open() {
        opened = true;
    }

    public double getCenterX() {
        return x + WIDTH / 2;
    }

    public double getCenterY() {
        return y + HEIGHT / 2;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public void update(double dt) {
        age = age + dt;
    }

    public void draw(GraphicsContext gc, boolean highlighted) {
        // বন্ধ থাকলে আলতো আভা (খুঁজে পাওয়া সহজ করতে); কাছে গেলে উজ্জ্বল
        if (!opened) {
            double pulse = 0.18 + 0.08 * Math.sin(age * 3) + (highlighted ? 0.25 : 0);
            gc.setFill(kind == Kind.AMMO_CRATE ? Color.rgb(255, 220, 90, pulse) : Color.rgb(255, 140, 60, pulse));
            gc.fillOval(x - 12, y - 8, WIDTH + 24, HEIGHT + 16);
        }

        Image sheet = Assets.image(kind.sprite);
        gc.drawImage(sheet, opened ? 16 : 0, 0, 16, 14, x, y, WIDTH, HEIGHT);
    }
}
