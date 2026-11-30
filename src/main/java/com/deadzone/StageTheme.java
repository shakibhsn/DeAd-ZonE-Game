package com.deadzone;

import javafx.scene.paint.Color;

import java.util.List;

/**
 * StageTheme = একটি কাম্পেইন স্টেজের পরিবেশ-সংক্রান্ত সব তথ্য (শুধু ডেটা):
 * পেছনের দৃশ্য, মাটি/ব্লকের টাইল, সাজসজ্জা, আলো-কুয়াশা, প্ল্যাটফর্মের নকশা (layout) ও জম্বির ওত-পাতা জায়গা।
 * Level, Background ও Game এটা পড়ে নিজেদের সাজায়; Endless মোডে কোনো theme নেই (null) — আগের মতোই।
 */
public record StageTheme(
        Layout layout,
        String sky, String far, String mid,
        String groundTop, String groundBody,
        String brickTop, String brickBody,
        String crate, String metal,
        List<Deco> decor,
        Color fog, double vignette, Color tint, boolean flicker, double darkness,
        List<Ambush> ambushes) {

    /** প্ল্যাটফর্ম ও বাধার ধরন (Level এর নির্মাণ-পদ্ধতি) */
    public enum Layout { CITY, FOREST, HOSPITAL, TUNNEL, FACTORY, ARENA }

    /** একটি সাজসজ্জা: ছবির নাম, পিক্সেল মাপ, আলো ছড়ায় কিনা, মাটি থেকে কত উঁচুতে (পিক্সেল, ০ = মাটিতে) */
    public record Deco(String image, int pw, int ph, boolean glow, int lift) {
    }

    /** জম্বির ওত-পাতা দল: প্লেয়ার x এর ~৭০০px কাছে এলে পর্দার বাইরে থেকে আসে */
    public record Ambush(double fraction, Zombie.Type type, int count) {
    }

    /** কাছের (চতুর্থ) parallax স্তরের ছবি: স্টেজ অনুযায়ী আলাদা */
    public String near() {
        return switch (layout) {
            case CITY -> "bg_near.png";
            case FOREST -> "bg_near_forest.png";
            case HOSPITAL -> "bg_near_hospital.png";
            case TUNNEL -> "bg_near_tunnel.png";
            case FACTORY -> "bg_near_factory.png";
            case ARENA -> "bg_near_arena.png";
        };
    }

    private static Color c(int r, int g, int b, double a) {
        return Color.rgb(r, g, b, a);
    }

    // ---- ছয়টি স্টেজের পরিবেশ (Campaign.STAGES এর ক্রমে) ----
    public static final StageTheme FALLEN_CITY = new StageTheme(Layout.CITY,
            "bg_sky.png", "bg_far.png", "bg_mid.png",
            "tile_grass.png", "tile_dirt.png", "tile_brick.png", "tile_brick.png", "tile_crate.png", "tile_metal.png",
            List.of(new Deco("tree.png", 24, 40, false, 0), new Deco("lamp.png", 8, 36, true, 0), new Deco("decor_ruined_house.png", 40, 34, false, 0), new Deco("decor_streetlight.png", 10, 44, true, 0), new Deco("decor_fence.png", 24, 10, false, 0),
                    new Deco("bush.png", 16, 8, false, 0), new Deco("rubble.png", 20, 8, false, 0)),
            c(110, 60, 90, 0.35), 0.6, c(0, 0, 0, 0), false, 0,
            List.of(new Ambush(0.45, Zombie.Type.WALKER, 3), new Ambush(0.75, Zombie.Type.RUNNER, 2)));

    public static final StageTheme DARK_FOREST = new StageTheme(Layout.FOREST,
            "bg_forest_sky.png", "bg_forest_far.png", "bg_forest_mid.png",
            "tile_forest_grass.png", "tile_forest_dirt.png", "tile_forest_grass.png", "tile_forest_dirt.png",
            "tile_log.png", "tile_log.png",
            List.of(new Deco("decor_pine.png", 24, 40, false, 0), new Deco("decor_dead_tree.png", 24, 44, false, 0),
                    new Deco("decor_pine.png", 24, 40, false, 0), new Deco("decor_log.png", 20, 8, false, 0),
                    new Deco("decor_lantern.png", 6, 20, true, 36), new Deco("decor_wrecked_tent.png", 28, 14, false, 0),
                    new Deco("decor_mushrooms.png", 12, 8, false, 0), new Deco("bush.png", 16, 8, false, 0)),
            c(20, 60, 70, 0.45), 0.72, c(10, 30, 50, 0.18), false, 0,
            List.of(new Ambush(0.35, Zombie.Type.RUNNER, 3), new Ambush(0.6, Zombie.Type.WALKER, 4),
                    new Ambush(0.82, Zombie.Type.RUNNER, 4)));

    public static final StageTheme SILENT_HOSPITAL = new StageTheme(Layout.HOSPITAL,
            "bg_hospital_sky.png", "bg_hospital_far.png", "bg_hospital_mid.png",
            "tile_hospital_floor.png", "tile_hospital_wall.png", "tile_hospital_wall.png", "tile_hospital_wall.png",
            "tile_hospital_shelf.png", "tile_hospital_shelf.png",
            List.of(new Deco("decor_iv.png", 8, 24, false, 0), new Deco("decor_walllamp.png", 8, 10, true, 105),
                    new Deco("decor_bed.png", 28, 12, false, 0), new Deco("decor_gurney.png", 28, 12, false, 0),
                    new Deco("decor_med_cabinet.png", 14, 26, false, 0), new Deco("decor_wheelchair.png", 14, 14, false, 0),
                    new Deco("decor_hospital_sign.png", 16, 10, false, 85), new Deco("decor_walllamp.png", 8, 10, true, 105)),
            c(80, 120, 110, 0.22), 0.66, c(30, 60, 50, 0.12), true, 0,
            List.of(new Ambush(0.3, Zombie.Type.WALKER, 4), new Ambush(0.55, Zombie.Type.WALKER, 2),
                    new Ambush(0.55, Zombie.Type.SPITTER, 1), new Ambush(0.8, Zombie.Type.BRUTE, 1)));

    public static final StageTheme UNDERGROUND = new StageTheme(Layout.TUNNEL,
            "bg_underground_sky.png", "bg_underground_far.png", "bg_underground_mid.png",
            "tile_tunnel_floor.png", "tile_tunnel_brick.png", "tile_tunnel_brick.png", "tile_tunnel_brick.png",
            "tile_tunnel_scaffold.png", "tile_tunnel_scaffold.png",
            List.of(new Deco("decor_pipe.png", 10, 32, false, 0), new Deco("decor_support_beam.png", 8, 40, false, 0),
                    new Deco("decor_minecart.png", 24, 12, false, 0), new Deco("decor_walllamp.png", 8, 10, true, 110),
                    new Deco("decor_puddle.png", 20, 3, false, 0), new Deco("decor_subway_sign.png", 16, 8, false, 90),
                    new Deco("decor_barrel.png", 12, 18, false, 0), new Deco("rubble.png", 20, 8, false, 0)),
            c(30, 20, 40, 0.5), 0.8, c(0, 0, 0, 0), false, 0.82,
            List.of(new Ambush(0.3, Zombie.Type.SPITTER, 2), new Ambush(0.55, Zombie.Type.RUNNER, 4),
                    new Ambush(0.8, Zombie.Type.BRUTE, 1)));

    public static final StageTheme DEAD_FACTORY = new StageTheme(Layout.FACTORY,
            "bg_factory_sky.png", "bg_factory_far.png", "bg_factory_mid.png",
            "tile_factory_floor.png", "tile_factory_floor.png", "tile_factory_plate.png", "tile_factory_plate.png",
            "tile_factory_plate.png", "tile_factory_girder.png",
            List.of(new Deco("decor_gear.png", 20, 20, false, 0), new Deco("decor_firebarrel.png", 12, 18, true, 0),
                    new Deco("decor_machine.png", 24, 20, false, 0), new Deco("decor_conveyor.png", 32, 10, false, 0),
                    new Deco("decor_toxic_vat.png", 14, 24, false, 0), new Deco("decor_pipe.png", 10, 32, false, 0),
                    new Deco("decor_barrel.png", 12, 18, false, 0)),
            c(150, 70, 30, 0.40), 0.7, c(90, 30, 10, 0.14), true, 0,
            List.of(new Ambush(0.3, Zombie.Type.BRUTE, 1), new Ambush(0.5, Zombie.Type.RUNNER, 4),
                    new Ambush(0.7, Zombie.Type.SPITTER, 2), new Ambush(0.88, Zombie.Type.BRUTE, 2)));

    public static final StageTheme LAST_STAND = new StageTheme(Layout.ARENA,
            "bg_laststand_sky.png", "bg_laststand_far.png", "bg_laststand_mid.png",
            "tile_ash_ground.png", "tile_ash_ground.png", "tile_sandbag.png", "tile_sandbag.png",
            "tile_ruin_brick.png", "tile_hospital_shelf.png",
            List.of(new Deco("decor_firebarrel.png", 12, 18, true, 0), new Deco("decor_sandbags.png", 24, 10, false, 0),
                    new Deco("decor_tank_trap.png", 20, 10, false, 0), new Deco("decor_burned_car.png", 36, 14, false, 0),
                    new Deco("decor_tattered_flag.png", 8, 34, false, 0), new Deco("decor_pallet_barricade.png", 24, 12, false, 0),
                    new Deco("decor_wire.png", 20, 8, false, 0), new Deco("rubble.png", 20, 8, false, 0)),
            c(140, 20, 20, 0.45), 0.85, c(120, 0, 0, 0.15), false, 0,
            List.of(new Ambush(0.45, Zombie.Type.BRUTE, 2), new Ambush(0.7, Zombie.Type.RUNNER, 5)));

    public static final List<StageTheme> ALL = List.of(FALLEN_CITY, DARK_FOREST, SILENT_HOSPITAL, UNDERGROUND,
            DEAD_FACTORY, LAST_STAND);
}
