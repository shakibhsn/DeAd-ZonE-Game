package com.deadzone;

/**
 * Entity = জগতে থাকা যেকোনো নড়াচড়া-করা জিনিসের সাধারণ অংশ
 * (প্লেয়ার, জম্বি, পড়ে-থাকা আইটেম): অবস্থান, মাপ, বেগ, মাধ্যাকর্ষণ ও ব্লকের সাথে সংঘর্ষ।
 * (x, y) হলো হিটবক্সের উপরের-বাম কোণ।
 */
public abstract class Entity {

    protected static final double GRAVITY = 1900;
    protected static final double MAX_FALL_SPEED = 1100;

    protected double x;
    protected double y;
    protected final double width;
    protected final double height;
    protected double vx = 0;
    protected double vy = 0;
    protected boolean onGround = false;

    protected Entity(double x, double y, double width, double height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getWidth() {
        return width;
    }

    public double getHeight() {
        return height;
    }

    public double getCenterX() {
        return x + width / 2;
    }

    public double getCenterY() {
        return y + height / 2;
    }

    public boolean isOnGround() {
        return onGround;
    }

    /** x এ সরানো; দেয়ালে ঠেকলে ঠেলে বের করে true ফেরত দেয় */
    protected boolean moveX(double dt, Level level) {
        x = x + vx * dt;
        boolean blocked = false;

        for (Block block : level.getBlocks()) {
            if (block.isOneWay() || !overlaps(block)) {
                continue;
            }
            if (vx > 0) {
                x = block.x - width;
            } else if (vx < 0) {
                x = block.x + block.width;
            }
            vx = 0;
            blocked = true;
        }
        return blocked;
    }

    /** y তে সরানো: নামার সময় মাটিতে, ওঠার সময় ছাদে ঠেকে */
    protected void moveY(double dt, Level level) {
        double previousBottom = y + height;
        y = y + vy * dt;
        onGround = false;

        for (Block block : level.getBlocks()) {
            if (!overlaps(block)) {
                continue;
            }
            if (vy >= 0) {
                if (!block.isOneWay() || previousBottom <= block.y + 1) {
                    y = block.y - height;
                    vy = 0;
                    onGround = true;
                }
            } else if (!block.isOneWay()) {
                y = block.y + block.height;
                vy = 0;
            }
        }
    }

    protected void applyGravity(double dt, double multiplier) {
        vy = Math.min(MAX_FALL_SPEED, vy + GRAVITY * multiplier * dt);
    }

    protected void clampToLevel(Level level) {
        if (x < 0) {
            x = 0;
            vx = 0;
        }
        if (x > level.getWidth() - width) {
            x = level.getWidth() - width;
            vx = 0;
        }
    }

    protected boolean overlaps(Block block) {
        return x < block.x + block.width && x + width > block.x
                && y < block.y + block.height && y + height > block.y;
    }

    public boolean overlapsEntity(Entity other) {
        return x < other.x + other.width && x + width > other.x
                && y < other.y + other.height && y + height > other.y;
    }
}
