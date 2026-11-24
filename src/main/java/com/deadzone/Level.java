package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Level = পুরো জগৎ: লম্বা মাটি, তার উপর দেয়াল, বাক্স, গাড়ি, ভাসমান প্ল্যাটফর্ম এবং সাজসজ্জা (গাছ, বাতি)।
 * শক্ত জিনিস = Block এর তালিকা (সংঘর্ষ হয়)। সাজসজ্জা = Decor (শুধু দেখার জন্য)।
 */
public class Level {

    public static final int SCALE = 3;
    public static final int TILE = 16 * SCALE;   // 48px
    public static final int SCREEN_HEIGHT = Config.HEIGHT;
    public static final double GROUND_Y = SCREEN_HEIGHT - 2 * TILE;  // 444

    /** শুধু দেখার জন্য সাজসজ্জা */
    private record Decor(double x, double y, String image, int pixelW, int pixelH, boolean glow) {
    }

    private final double width;
    private final List<Block> blocks = new ArrayList<>();
    private final List<Decor> decor = new ArrayList<>();

    public Level(double width) {
        this.width = width;
        build();
    }

    public double getWidth() {
        return width;
    }

    public List<Block> getBlocks() {
        return blocks;
    }

    private void build() {
        blocks.add(new Block(0, GROUND_Y, width, 2 * TILE, Block.Type.GROUND));

        Random r = new Random(5);
        double x = 600;
        while (x < width - 600) {
            int kind = r.nextInt(4);

            if (kind == 0) {
                int floors = 1 + r.nextInt(2);
                for (int i = 0; i < floors; i++) {
                    blocks.add(new Block(x, GROUND_Y - TILE * (i + 1), TILE, TILE, Block.Type.CRATE));
                }
                x += 500 + r.nextInt(300);

            } else if (kind == 1) {
                int w = 2 + r.nextInt(3);
                int h = 1 + r.nextInt(2);
                blocks.add(new Block(x, GROUND_Y - TILE * h, TILE * w, TILE * h, Block.Type.BRICK));
                x += TILE * w + 400 + r.nextInt(300);

            } else if (kind == 2) {
                int w = 3 + r.nextInt(3);
                blocks.add(new Block(x, GROUND_Y - 2 * TILE, TILE * w, TILE / 2, Block.Type.METAL));
                blocks.add(new Block(x + TILE, GROUND_Y - 4 * TILE, TILE * (w - 1), TILE / 2, Block.Type.METAL));
                x += TILE * w + 400 + r.nextInt(300);

            } else {
                // গাড়ির ধ্বংসাবশেষ: ৪০×১৬ ছবি ×৩ = ১২০×৪৮
                String car = r.nextBoolean() ? "car_red.png" : "car_blue.png";
                blocks.add(new Block(x, GROUND_Y - 48, 120, 48, Block.Type.CAR, car));
                x += 120 + 450 + r.nextInt(300);
            }
        }

        // সাজসজ্জা: গাছ, ভাঙা বাতি, ঝোপ, ধ্বংসস্তূপ (মাটির উপর এলোমেলো)
        Random d = new Random(21);
        for (double dx = 150; dx < width - 100; dx += 120 + d.nextInt(260)) {
            int pick = d.nextInt(5);
            if (pick == 0) {
                decor.add(new Decor(dx, GROUND_Y - 40 * SCALE, "tree.png", 24, 40, false));
            } else if (pick == 1) {
                decor.add(new Decor(dx, GROUND_Y - 36 * SCALE, "lamp.png", 8, 36, true));
            } else if (pick == 2) {
                decor.add(new Decor(dx, GROUND_Y - 8 * SCALE, "bush.png", 16, 8, false));
            } else if (pick == 3) {
                decor.add(new Decor(dx, GROUND_Y - 8 * SCALE, "rubble.png", 20, 8, false));
            }
        }
    }

    /**
     * লুট বা অন্য জিনিস বসানোর জায়গা খোঁজা: {x, উপরের তলের y}।
     * preferHigh = true হলে উঁচু প্ল্যাটফর্ম/ব্লকের উপর পছন্দ করে (লুকানো সাপ্লাইয়ের জন্য)।
     */
    public double[] randomSurfacePoint(Random r, double objectWidth, boolean preferHigh) {
        for (int tries = 0; tries < 30; tries++) {
            boolean onBlock = preferHigh ? r.nextInt(10) < 8 : r.nextInt(10) < 3;

            if (onBlock) {
                Block b = blocks.get(r.nextInt(blocks.size()));
                if (b.type != Block.Type.GROUND && b.width >= objectWidth) {
                    return new double[]{b.x + r.nextDouble() * (b.width - objectWidth), b.y};
                }
            } else {
                double x = 300 + r.nextDouble() * (width - 600);
                boolean free = true;
                for (Block b : blocks) {
                    // মাটি ছুঁয়ে থাকা কোনো ব্লকের সাথে মিললে বাদ
                    if (b.type != Block.Type.GROUND && b.y + b.height > GROUND_Y - 10
                            && x < b.x + b.width + 10 && x + objectWidth > b.x - 10) {
                        free = false;
                        break;
                    }
                }
                if (free) {
                    return new double[]{x, GROUND_Y};
                }
            }
        }
        return new double[]{400, GROUND_Y};
    }

    // =========================== আঁকা ===========================
    /** শুধু পর্দায় দেখা যায় এমন অংশ আঁকা (cameraX = ক্যামেরার বাম কিনারা) */
    public void draw(GraphicsContext gc, double cameraX, double screenWidth) {
        // সাজসজ্জা আগে (ব্লকের পেছনে)
        for (Decor d : decor) {
            double w = d.pixelW * SCALE;
            if (d.x + w < cameraX || d.x > cameraX + screenWidth) {
                continue;
            }
            if (d.glow) {
                // বাতির আলো: ম্লান হলুদ বৃত্ত
                gc.setFill(Color.rgb(255, 210, 120, 0.10));
                gc.fillOval(d.x - 60, d.y - 10, 130, 130);
                gc.setFill(Color.rgb(255, 210, 120, 0.12));
                gc.fillOval(d.x - 25, d.y + 5, 60, 60);
            }
            gc.drawImage(Assets.image(d.image), d.x, d.y, w, d.pixelH * SCALE);
        }

        for (Block block : blocks) {
            if (block.x + block.width < cameraX || block.x > cameraX + screenWidth) {
                continue;
            }
            if (block.sprite != null) {
                gc.drawImage(Assets.image(block.sprite), block.x, block.y, block.width, block.height);
            } else {
                drawBlock(gc, block, cameraX, screenWidth);
            }
        }
    }

    private void drawBlock(GraphicsContext gc, Block block, double cameraX, double screenWidth) {
        Image top = Assets.image(block.type.topTile);
        Image body = Assets.image(block.type.bodyTile);

        for (double ty = block.y; ty < block.y + block.height; ty += TILE) {
            double th = Math.min(TILE, block.y + block.height - ty);
            Image tile = (ty == block.y) ? top : body;

            for (double tx = block.x; tx < block.x + block.width; tx += TILE) {
                if (tx + TILE < cameraX || tx > cameraX + screenWidth) {
                    continue;
                }
                double tw = Math.min(TILE, block.x + block.width - tx);
                gc.drawImage(tile, 0, 0, tw / SCALE, th / SCALE, tx, ty, tw, th);
            }
        }
    }
}
