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

    /** বাতির আভা: কেন্দ্রে উষ্ণ হলুদ, কিনারায় স্বচ্ছ (একবারই বানানো, প্রতি ফ্রেমে নয়) */
    private static final javafx.scene.paint.RadialGradient GLOW = new javafx.scene.paint.RadialGradient(0, 0, 0, 0, 95, false,
            javafx.scene.paint.CycleMethod.NO_CYCLE,
            new javafx.scene.paint.Stop(0, Color.rgb(255, 215, 130, 0.38)),
            new javafx.scene.paint.Stop(0.45, Color.rgb(255, 190, 90, 0.14)),
            new javafx.scene.paint.Stop(1, Color.rgb(255, 170, 60, 0)));

    private final double width;
    private final List<Block> blocks = new ArrayList<>();
    private final List<Decor> decor = new ArrayList<>();
    private final StageTheme theme;        // null = Endless (আগের পরিবেশ)
    private double exitX = -1;
    private boolean exitOpen = false;      // সব উদ্দেশ্য শেষ হলে দরজা খোলে (সবুজ); আগে বন্ধ (লাল)

    public Level(double width) {
        this(width, null);
    }

    public Level(double width, StageTheme theme) {
        this.theme = theme;
        this.width = width;
        build();
    }

    public double getWidth() {
        return width;
    }

    public List<Block> getBlocks() {
        return blocks;
    }

    private void buildDefault() {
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
                int w = 120;
                int h = 48;
                if (r.nextInt(3) == 0) {                      // পরিত্যক্ত ভ্যান (৩৬×১৬ ছবি ×৩)
                    car = "decor_wreck_van.png";
                    w = 108;
                }
                blocks.add(new Block(x, GROUND_Y - h, w, h, Block.Type.CAR, car));
                x += w + 450 + r.nextInt(300);
            }
        }

        // সাজসজ্জা: গাছ, ভাঙা বাতি, ঝোপ, ধ্বংসস্তূপ (মাটির উপর এলোমেলো)
        Random d = new Random(21);
        for (double dx = 150; dx < width - 100; dx += 120 + d.nextInt(260)) {
            int pick = d.nextInt(9);
            if (pick == 5) {
                decor.add(new Decor(dx, GROUND_Y - 34 * SCALE, "decor_ruined_house.png", 40, 34, false));
            } else if (pick == 6) {
                decor.add(new Decor(dx, GROUND_Y - 44 * SCALE, "decor_streetlight.png", 10, 44, true));
            } else if (pick == 7) {
                decor.add(new Decor(dx, GROUND_Y - 10 * SCALE, "decor_fence.png", 24, 10, false));
            } else if (pick == 8) {
                decor.add(new Decor(dx, GROUND_Y - 30 * SCALE, "decor_streetsign.png", 8, 30, false));
            } else if (pick == 0) {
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

    // =========================== স্টেজ-পরিবেশ (কাম্পেইন) ===========================
    private void build() {
        if (theme == null) {
            buildDefault();                       // Endless: আগের মতোই
            return;
        }
        if (theme.layout() == StageTheme.Layout.CITY) {
            buildDefault();                       // স্টেজ ১: শহরের আগের নকশাই, শুধু ছোট ও দরজাসহ
        } else {
            buildStage(theme.layout());
        }
        exitX = width - 260;                      // সব স্টেজে শেষে দরজা (সব উদ্দেশ্য শেষ হলে খোলে)
    }

    private void addBlock(double x, double y, double w, double h, Block.Type t) {
        blocks.add(new Block(x, y, w, h, t));
    }

    /** প্রতিটি স্টেজের নিজস্ব বাধা ও প্ল্যাটফর্মের নকশা। শুরু (x<650) ও শেষ (দরজার কাছে) ফাঁকা থাকে। */
    private void buildStage(StageTheme.Layout layout) {
        addBlock(0, GROUND_Y, width, 2 * TILE, Block.Type.GROUND);
        Random r = new Random(100L + layout.ordinal() * 17);
        double x = 650;
        while (x < width - 700) {
            switch (layout) {
                case FOREST -> {
                    int k = r.nextInt(4);
                    if (k == 0) {                                   // পড়ে-থাকা গাছের গুঁড়ি
                        addBlock(x, GROUND_Y - TILE, TILE * (2 + r.nextInt(2)), TILE, Block.Type.CRATE);
                        x += 520 + r.nextInt(300);
                    } else if (k == 1) {                            // মাটির ঢিবি (ঘাসে ঢাকা)
                        int w = 3 + r.nextInt(2);
                        addBlock(x, GROUND_Y - TILE * (1 + r.nextInt(2)), TILE * w, TILE * 2, Block.Type.BRICK);
                        x += TILE * w + 380 + r.nextInt(250);
                    } else {                                        // গাছের ডালের প্ল্যাটফর্ম
                        int w = 3 + r.nextInt(3);
                        addBlock(x, GROUND_Y - 2 * TILE, TILE * w, TILE / 2, Block.Type.METAL);
                        if (k == 3) {
                            addBlock(x + TILE, GROUND_Y - 4 * TILE, TILE * (w - 1), TILE / 2, Block.Type.METAL);
                        }
                        x += TILE * w + 420 + r.nextInt(300);
                    }
                }
                case HOSPITAL -> {
                    int k = r.nextInt(4);
                    if (k == 0) {                                   // হাসপাতালের খাট (ছবিসহ ব্লক)
                        blocks.add(new Block(x, GROUND_Y - 36, 84, 36, Block.Type.CAR, "decor_bed.png"));
                        x += 84 + 380 + r.nextInt(260);
                    } else if (k == 1) {                            // ঘরের দেয়ালের খণ্ড
                        addBlock(x, GROUND_Y - TILE * 2, TILE, TILE * 2, Block.Type.BRICK);
                        addBlock(x + TILE * 3, GROUND_Y - TILE * 2, TILE, TILE * 2, Block.Type.BRICK);
                        x += TILE * 4 + 380 + r.nextInt(240);
                    } else {                                        // তাক/ট্রলির প্ল্যাটফর্ম
                        int w = 3 + r.nextInt(3);
                        addBlock(x, GROUND_Y - 2 * TILE, TILE * w, TILE / 2, Block.Type.METAL);
                        if (k == 3) {
                            addBlock(x + TILE, GROUND_Y - 4 * TILE, TILE * (w - 1), TILE / 2, Block.Type.METAL);
                        }
                        x += TILE * w + 400 + r.nextInt(260);
                    }
                }
                case TUNNEL -> {
                    int k = r.nextInt(4);
                    if (k == 0) {                                   // ইটের থাম
                        addBlock(x, GROUND_Y - TILE * 2, TILE, TILE * 2, Block.Type.BRICK);
                        x += 420 + r.nextInt(300);
                    } else if (k == 1) {                            // কাঠের বাক্স/মালপত্র
                        int floors = 1 + r.nextInt(2);
                        for (int i = 0; i < floors; i++) {
                            addBlock(x, GROUND_Y - TILE * (i + 1), TILE, TILE, Block.Type.CRATE);
                        }
                        x += 500 + r.nextInt(300);
                    } else {                                        // ভারা (scaffold), দুই তলা
                        int w = 4 + r.nextInt(3);
                        addBlock(x, GROUND_Y - 2 * TILE, TILE * w, TILE / 2, Block.Type.METAL);
                        addBlock(x + TILE, GROUND_Y - 4 * TILE, TILE * (w - 1), TILE / 2, Block.Type.METAL);
                        x += TILE * w + 420 + r.nextInt(260);
                    }
                }
                case FACTORY -> {
                    int k = r.nextInt(4);
                    if (k == 0) {                                   // যন্ত্রের বাক্স (১–২ তলা)
                        int floors = 1 + r.nextInt(2);
                        for (int i = 0; i < floors; i++) {
                            addBlock(x, GROUND_Y - TILE * (i + 1), TILE * 2, TILE, Block.Type.CRATE);
                        }
                        x += TILE * 2 + 380 + r.nextInt(260);
                    } else if (k == 1) {                            // ধাতব দেয়াল
                        addBlock(x, GROUND_Y - TILE * 2, TILE * 2, TILE * 2, Block.Type.BRICK);
                        x += TILE * 2 + 400 + r.nextInt(260);
                    } else {                                        // লম্বা girder, দুই উচ্চতায় (conveyor-এর মতো)
                        int w = 5 + r.nextInt(4);
                        addBlock(x, GROUND_Y - 2 * TILE, TILE * w, TILE / 2, Block.Type.METAL);
                        if (k == 3) {
                            addBlock(x + TILE * 2, GROUND_Y - 4 * TILE, TILE * (w - 2), TILE / 2, Block.Type.METAL);
                        }
                        x += TILE * w + 360 + r.nextInt(240);
                    }
                }
                default -> {                                        // ARENA: বালির বস্তার বেষ্টনী ও ভাঙা প্ল্যাটফর্ম
                    int k = r.nextInt(3);
                    if (k == 0) {
                        addBlock(x, GROUND_Y - TILE * 2, TILE * 2, TILE * 2, Block.Type.BRICK);
                        x += TILE * 2 + 300 + r.nextInt(200);
                    } else if (k == 1) {
                        addBlock(x, GROUND_Y - TILE, TILE * 2, TILE, Block.Type.CRATE);
                        x += TILE * 2 + 260 + r.nextInt(200);
                    } else {
                        int w = 3 + r.nextInt(2);
                        addBlock(x, GROUND_Y - 2 * TILE, TILE * w, TILE / 2, Block.Type.METAL);
                        x += TILE * w + 300 + r.nextInt(200);
                    }
                }
            }
        }

        // সাজসজ্জা: theme এর তালিকা থেকে এলোমেলো (মাটিতে বা উঁচুতে)
        Random d = new Random(300L + layout.ordinal());
        List<StageTheme.Deco> kinds = theme.decor();
        for (double dx = 150; dx < width - 100; dx += 110 + d.nextInt(240)) {
            StageTheme.Deco k = kinds.get(d.nextInt(kinds.size()));
            decor.add(new Decor(dx, GROUND_Y - k.ph() * SCALE - k.lift(), k.image(), k.pw(), k.ph(), k.glow()));
        }
    }

    public void setExitOpen(boolean open) {
        this.exitOpen = open;
    }

    public boolean isExitOpen() {
        return exitOpen;
    }

    /** স্টেজ শেষের দরজার x (Endless এ -১) */
    public double getExitX() {
        return exitX;
    }

    /** [xmin, xmax] এর মধ্যে লুটের জায়গা (না পেলে মাটিতে মাঝখানে) — স্টেজের লুট-পরিকল্পনার জন্য */
    public double[] randomSurfacePointIn(Random r, double objectWidth, boolean preferHigh, double xmin, double xmax) {
        for (int tries = 0; tries < 80; tries++) {
            double[] p = randomSurfacePoint(r, objectWidth, preferHigh);
            if (p[0] >= xmin && p[0] <= xmax) {
                return p;
            }
        }
        return new double[]{(xmin + xmax) / 2, GROUND_Y};
    }

    private String tileName(Block.Type type, boolean top) {
        if (theme == null) {
            return top ? type.topTile : type.bodyTile;
        }
        return switch (type) {
            case GROUND -> top ? theme.groundTop() : theme.groundBody();
            case BRICK -> top ? theme.brickTop() : theme.brickBody();
            case CRATE -> theme.crate();
            case METAL, CAR -> theme.metal();
        };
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
        // স্টেজ শেষের দরজা: সবুজ আভা ও স্পন্দিত তীর (শুধু কাম্পেইনে)
        if (exitX >= 0 && exitX + 120 > cameraX && exitX < cameraX + screenWidth) {
            double pulse = 0.18 + 0.08 * Math.sin(System.nanoTime() / 2.5e8);
            double dh = 34 * SCALE;
            Color glowColor = exitOpen ? Color.rgb(40, 255, 140, pulse) : Color.rgb(255, 50, 50, pulse * 0.8);
            gc.setFill(glowColor);
            gc.fillOval(exitX - 70, GROUND_Y - dh - 40, 24 * SCALE + 140, dh + 90);
            gc.drawImage(Assets.image("exit_door.png"), exitX, GROUND_Y - dh, 24 * SCALE, dh);
            if (!exitOpen) {                                   // বন্ধ দরজা: লাল ঢাকনা
                gc.setFill(Color.rgb(200, 30, 30, 0.6));
                gc.fillRect(exitX, GROUND_Y - dh, 24 * SCALE, dh);
            }
            gc.setFill(exitOpen ? Color.rgb(60, 255, 150, 0.85) : Color.rgb(255, 90, 80, 0.85));
            double ax = exitX + 24 * SCALE / 2.0;
            double ay = GROUND_Y - dh - 22 + Math.sin(System.nanoTime() / 2.0e8) * 4;
            gc.fillPolygon(new double[]{ax - 12, ax + 12, ax}, new double[]{ay, ay, ay + 14}, 3);
        }

        // সাজসজ্জা আগে (ব্লকের পেছনে)
        for (Decor d : decor) {
            double w = d.pixelW * SCALE;
            if (d.x + w < cameraX || d.x > cameraX + screenWidth) {
                continue;
            }
            if (d.glow) {
                // বাতির আলো: ম্লান হলুদ বৃত্ত
                // নরম গ্রেডিয়েন্ট আভা (একবার বানানো, বাতি অনুযায়ী সরানো) + ধীর ঝিকিমিকি
                double flick = 0.85 + 0.15 * Math.sin(System.nanoTime() / 1e9 * 5 + d.x) * Math.sin(System.nanoTime() / 1e9 * 1.7 + d.x * 0.3);
                double cx = d.x + w / 2;
                double cy = d.y + 12;
                gc.save();
                gc.translate(cx, cy);
                gc.setGlobalAlpha(flick);
                gc.setFill(GLOW);
                gc.fillOval(-95, -95, 190, 190);
                gc.restore();
                gc.save();                                         // মাটিতে আলোর বৃত্ত
                gc.translate(cx, GROUND_Y);
                gc.scale(1, 0.18);
                gc.setGlobalAlpha(0.7 * flick);
                gc.setFill(GLOW);
                gc.fillOval(-95, -95, 190, 190);
                gc.restore();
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
        Image top = Assets.image(tileName(block.type, true));
        Image body = Assets.image(tileName(block.type, false));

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
