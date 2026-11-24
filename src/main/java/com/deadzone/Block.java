package com.deadzone;

/**
 * Block = জগতের একটি শক্ত আয়তক্ষেত্র (মাটি, ইটের দেয়াল, বাক্স, ধাতুর প্ল্যাটফর্ম, গাড়ি)।
 * প্লেয়ার ও জম্বি এগুলোর ভেতর দিয়ে যেতে পারে না; গুলিও আটকে যায় (one-way বাদে)।
 */
public class Block {

    public enum Type {
        GROUND("tile_grass.png", "tile_dirt.png", false),
        BRICK("tile_brick.png", "tile_brick.png", false),
        CRATE("tile_crate.png", "tile_crate.png", false),
        CAR("tile_metal.png", "tile_metal.png", false),
        // one-way: নিচ থেকে লাফিয়ে ভেতর দিয়ে ওঠা যায়, উপরে দাঁড়ানো যায়
        METAL("tile_metal.png", "tile_metal.png", true);

        final String topTile;
        final String bodyTile;
        final boolean oneWay;

        Type(String topTile, String bodyTile, boolean oneWay) {
            this.topTile = topTile;
            this.bodyTile = bodyTile;
            this.oneWay = oneWay;
        }
    }

    public final double x;
    public final double y;
    public final double width;
    public final double height;
    public final Type type;
    public final String sprite;   // থাকলে টাইলের বদলে এই ছবি আঁকা হয় (যেমন গাড়ি)

    public Block(double x, double y, double width, double height, Type type) {
        this(x, y, width, height, type, null);
    }

    public Block(double x, double y, double width, double height, Type type, String sprite) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.type = type;
        this.sprite = sprite;
    }

    public boolean isOneWay() {
        return type.oneWay;
    }
}
