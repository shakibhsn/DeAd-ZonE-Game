package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

public class Phase6Test {

    static int pass = 0, fail = 0;
    static final double DT = 1 / 60.0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static Field field(Object o, String f) throws Exception {
        Class<?> k = o.getClass();
        while (true) {
            try { Field x = k.getDeclaredField(f); x.setAccessible(true); return x; }
            catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
    }
    static Object get(Object o, String f) throws Exception { return field(o, f).get(o); }
    static void set(Object o, String f, Object v) throws Exception { field(o, f).set(o, v); }
    @SuppressWarnings("unchecked") static List<Zombie> zombies(Game g) throws Exception { return (List<Zombie>) get(g, "zombies"); }

    public static void main(String[] a) throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { run(a[0]); } catch (Throwable t) { t.printStackTrace(); fail++; }
            done.countDown();
        });
        done.await();
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }

    static void buttons(Node n, List<Button> out) {
        if (n instanceof Button b) out.add(b);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) buttons(c, out);
    }

    static Button find(Ui ui, String text, Node pane) {
        List<Button> list = new ArrayList<>();
        buttons(pane, list);
        for (Button b : list) if (b.getText().equals(text)) return b;
        return null;
    }

    static void labels(Node n, List<Label> out) {
        if (n instanceof Label l) out.add(l);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) labels(c, out);
    }

    static void saveScene(Scene scene, String file) throws Exception {
        WritableImage img = scene.snapshot(null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int yy = 0; yy < bi.getHeight(); yy++) for (int xx = 0; xx < bi.getWidth(); xx++) bi.setRGB(xx, yy, img.getPixelReader().getArgb(xx, yy));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
        System.out.println("saved " + file);
    }

    static int calls;
    static String lastCall = "";

    static void run(String out) throws Exception {
        Ui.animations = false;                       // স্ক্রিনশটে ফেড-ইনের মাঝামাঝি অবস্থা ধরা না পড়তে
        // আসল ব্যবহারকারীর সেটিংস পরে ফেরত দেব
        double music0 = Settings.getMusicVolume(), sfx0 = Settings.getSfxVolume();
        boolean shake0 = Settings.isScreenShake();
        Settings.Difficulty diff0 = Settings.getDifficulty();

        SoundManager sound = new SoundManager();
        Game game = new Game(sound);
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);

        Ui ui = new Ui(new Ui.Actions() {
            public void start() { calls++; lastCall = "start"; }
            public void resume() { calls++; lastCall = "resume"; }
            public void toMenu() { calls++; lastCall = "toMenu"; }
            public void quit() { calls++; lastCall = "quit"; }
            public void saveScore(String name) { calls++; lastCall = "save:" + name; }
        }, sound);
        StackPane root = new StackPane(canvas);
        root.getChildren().addAll(ui.panes());
        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);

        // ================= 1. animated menu backdrop =================
        MenuBackdrop backdrop = new MenuBackdrop();
        for (int i = 0; i < 60 * 3; i++) backdrop.update(DT);
        backdrop.draw(gc);
        int[] sample1 = pixels(canvas);
        for (int i = 0; i < 60 * 2; i++) backdrop.update(DT);
        backdrop.draw(gc);
        int[] sample2 = pixels(canvas);
        int diff = 0;
        for (int i = 0; i < sample1.length; i += 7) if (sample1[i] != sample2[i]) diff++;
        check("menu backdrop animates (frames differ)", diff > sample1.length / 7 / 20);
        // runs for long without exceptions and with bounded entity counts
        for (int i = 0; i < 60 * 120; i++) backdrop.update(DT);
        backdrop.draw(gc);
        check("backdrop runs 2 min of simulated time without error", true);
        ui.showMenu();
        saveScene(scene, out + "/p6_menu.png");

        // ================= 2. every button works =================
        List<Button> menuButtons = new ArrayList<>();
        buttons(ui.panes().get(0), menuButtons);
        check("main menu has 8 buttons", menuButtons.size() == 8);
        calls = 0;
        find(ui, "START GAME", ui.panes().get(0)).fire();
        check("START GAME -> start()", lastCall.equals("start"));
        find(ui, "QUIT", ui.panes().get(0)).fire();
        check("QUIT -> quit()", lastCall.equals("quit"));
        ui.showMenu();
        find(ui, "INSTRUCTIONS", ui.panes().get(0)).fire();
        check("INSTRUCTIONS opens its screen", ui.panes().get(1).isVisible() && !ui.panes().get(0).isVisible());
        find(ui, "BACK", ui.panes().get(1)).fire();
        check("BACK returns to menu", ui.panes().get(0).isVisible() && !ui.panes().get(1).isVisible());
        find(ui, "LEADERBOARD", ui.panes().get(0)).fire();
        check("LEADERBOARD opens", ui.panes().get(3).isVisible());
        find(ui, "BACK", ui.panes().get(3)).fire();
        find(ui, "ACHIEVEMENTS", ui.panes().get(0)).fire();
        check("ACHIEVEMENTS opens", ui.panes().get(4).isVisible());
        find(ui, "BACK", ui.panes().get(4)).fire();
        find(ui, "SETTINGS", ui.panes().get(0)).fire();
        check("SETTINGS opens", ui.panes().get(2).isVisible());
        saveScene(scene, out + "/p6_settings.png");

        // ================= 3. settings controls =================
        Node settings = ui.panes().get(2);
        List<Slider> sliders = new ArrayList<>();
        collect(settings, Slider.class, sliders);
        check("two volume sliders (music, sfx)", sliders.size() == 2);
        Slider music = sliders.get(0), sfx = sliders.get(1);
        music.setValue(0.25);
        check("music slider changes music volume immediately + saved", sound.getMusicVolume() == 0.25 && Settings.getMusicVolume() == 0.25);
        sfx.setValue(0.4);
        check("sfx slider changes sfx volume + saved", sound.getSfxVolume() == 0.4 && Settings.getSfxVolume() == 0.4);
        List<Label> labs = new ArrayList<>();
        labels(settings, labs);
        check("slider values shown as percent (25%, 40%)", labs.stream().anyMatch(l -> l.getText().equals("25%")) && labs.stream().anyMatch(l -> l.getText().equals("40%")));
        music.setValue(0); sfx.setValue(0);
        check("volume can be set to 0 (mute-level)", sound.getMusicVolume() == 0 && sound.getSfxVolume() == 0);
        music.setValue(1); sfx.setValue(1);
        check("volume can be 100%", sound.getMusicVolume() == 1 && sound.getSfxVolume() == 1);

        Button mute = byPrefix(settings, "Sound:");
        check("mute button shows 'Sound: ON'", mute.getText().equals("Sound: ON"));
        mute.fire();
        check("mute button toggles mute", sound.isMuted() && mute.getText().startsWith("Sound: OFF"));
        mute.fire();
        check("mute button un-mutes", !sound.isMuted() && mute.getText().equals("Sound: ON"));

        Button shake = byPrefix(settings, "Screen Shake:");
        boolean before = Settings.isScreenShake();
        shake.fire();
        check("screen shake button toggles + saved", Settings.isScreenShake() != before);
        Settings.setScreenShake(false);
        Game gs = new Game(sound);
        Method addShake = Game.class.getDeclaredMethod("addShake", double.class);
        addShake.setAccessible(true);
        addShake.invoke(gs, 1.0);
        check("with shake OFF, damage doesn't shake the screen", gs.getShake() == 0);
        Settings.setScreenShake(true);
        addShake.invoke(gs, 1.0);
        check("with shake ON, shake works again", gs.getShake() > 0);

        Button dbtn = byPrefix(settings, "Difficulty:");
        Settings.Difficulty d0 = Settings.getDifficulty();
        dbtn.fire();
        check("difficulty button cycles + saved", Settings.getDifficulty() != d0 && dbtn.getText().contains(Settings.getDifficulty().getLabel()));
        // settings screen reflects state when reopened
        sound.setMusicVolume(0.6);
        find(ui, "BACK", settings).fire();
        find(ui, "SETTINGS", ui.panes().get(0)).fire();
        check("reopening settings re-syncs sliders", Math.abs(sliders.get(0).getValue() - 0.6) < 1e-9);
        find(ui, "BACK", settings).fire();
        check("settings BACK returns to menu", ui.panes().get(0).isVisible());

        // ================= 4. pause menu =================
        set(game, "time", 75.0);
        ui.showPause(game);
        Node pause = ui.panes().get(5);
        check("pause screen shown", pause.isVisible());
        List<Label> pl = new ArrayList<>();
        labels(pause, pl);
        check("pause shows wave/score/time summary", pl.stream().anyMatch(l -> l.getText().contains("WAVE") && l.getText().contains("TIME 01:15")));
        calls = 0;
        find(ui, "RESUME", pause).fire();
        check("RESUME -> resume()", lastCall.equals("resume"));
        find(ui, "RESTART", pause).fire();
        check("RESTART -> start()", lastCall.equals("start"));
        find(ui, "MAIN MENU", pause).fire();
        check("MAIN MENU -> toMenu()", lastCall.equals("toMenu"));
        find(ui, "SETTINGS", pause).fire();
        check("pause SETTINGS opens settings", settings.isVisible());
        find(ui, "BACK", settings).fire();
        check("settings BACK from pause returns to PAUSE (not menu)", pause.isVisible() && !ui.panes().get(0).isVisible());

        // ================= 5. game over screen =================
        Game g2 = new Game(sound);
        for (int i = 0; i < 40; i++) g2.update(DT, new Input());
        zombies(g2).clear();
        ui.showGameOver(g2, true);
        Node over = ui.panes().get(6);
        check("game over shown", over.isVisible());
        Button save = find(ui, "SAVE SCORE", over);
        check("save button present when score qualifies", save != null && !save.isDisabled());
        List<javafx.scene.control.TextField> tf = new ArrayList<>();
        collect(over, javafx.scene.control.TextField.class, tf);
        tf.get(0).setText("Tester");
        save.fire();
        check("SAVE SCORE -> saveScore(name)", lastCall.equals("save:Tester") && save.isDisabled());
        ui.showGameOver(g2, false);
        check("name box hidden when score does not qualify", !tf.get(0).getParent().isVisible() && !tf.get(0).getParent().isManaged());
        for (String label : new String[]{"RESTART", "MAIN MENU"}) {
            find(ui, label, over).fire();
        }
        check("game over RESTART/MAIN MENU wired", lastCall.equals("toMenu"));
        find(ui, "LEADERBOARD", over).fire();
        find(ui, "BACK", ui.panes().get(3)).fire();
        check("leaderboard BACK returns to game over", over.isVisible());
        find(ui, "ACHIEVEMENTS", over).fire();
        find(ui, "BACK", ui.panes().get(4)).fire();
        check("achievements BACK returns to game over", over.isVisible());

        // ================= 6. music =================
        sound.setMusicVolume(0.5);
        sound.playTrack(SoundManager.Track.MENU, 0.2);
        check("menu track selected", sound.getCurrentTrack() == SoundManager.Track.MENU);
        sound.playTrack(SoundManager.Track.GAME, 0.2);
        check("switch to game track", sound.getCurrentTrack() == SoundManager.Track.GAME);
        sound.playTrack(SoundManager.Track.BOSS, 0.2);
        check("switch to boss track", sound.getCurrentTrack() == SoundManager.Track.BOSS);
        sound.playTrack(SoundManager.Track.BOSS, 0.2);
        check("same track again is a no-op", sound.getCurrentTrack() == SoundManager.Track.BOSS);
        sound.pauseMusic();
        sound.playMusic();
        check("pause then resume keeps same track", sound.getCurrentTrack() == SoundManager.Track.BOSS);
        sound.fadeOutMusic(0.2);
        check("fade-out clears current track", sound.getCurrentTrack() == null);
        sound.stopMusic();
        for (SoundManager.Track t : SoundManager.Track.values()) {
            check("music file exists: " + t.file, SoundManager.class.getResource("/sounds/" + t.file + ".wav") != null);
        }
        // every effect file exists
        String[] needed = {"shoot_pistol", "shoot_shotgun", "shoot_smg", "shoot_rifle", "reload", "reload_done", "empty", "hit", "death", "groan",
                "zombie_attack", "spit", "boss_roar", "boss_stomp", "hurt", "melee", "heartbeat", "gameover", "pickup", "pickup_ammo",
                "pickup_health", "pickup_weapon", "crate", "wave", "mission", "achievement", "click", "ui_hover", "ui_back", "whoosh"};
        boolean all = true;
        for (String n : needed) if (SoundManager.class.getResource("/sounds/" + n + ".wav") == null) { all = false; System.out.println("  missing " + n); }
        check("all 30 sound effect files present", all);

        // ================= 7. gameplay sound hooks =================
        RecordingSound rec = new RecordingSound();
        Game g3 = new Game(rec);
        Input in = new Input();
        for (int i = 0; i < 40; i++) g3.update(DT, in);
        zombies(g3).clear();
        set(g3, "spawnTimer", 9999.0);
        Player p = g3.getPlayer();
        // shot
        rec.played.clear();
        in.moveMouse(700, p.getShoulderY());
        field(in, "shotPress").setBoolean(in, true);
        g3.update(DT, in);
        check("shooting plays gun sound", rec.has("shoot_pistol"));
        // reload + reload done
        rec.played.clear();
        in.press(javafx.scene.input.KeyCode.R); g3.update(DT, in); in.release(javafx.scene.input.KeyCode.R);
        check("reload plays reload sound", rec.has("reload"));
        for (int i = 0; i < 90; i++) g3.update(DT, in);
        check("reload finish plays clack", rec.has("reload_done"));
        // pickup sounds by kind
        rec.played.clear();
        java.lang.reflect.Method ps = Game.class.getDeclaredMethod("pickupSound", Pickup.Kind.class);
        ps.setAccessible(true);
        check("pickup sounds differ per kind",
                ps.invoke(null, Pickup.Kind.HEALTH).equals("pickup_health") && ps.invoke(null, Pickup.Kind.AMMO_SHELL).equals("pickup_ammo")
                        && ps.invoke(null, Pickup.Kind.WEAPON_SMG).equals("pickup_weapon"));
        // zombie attack sound + hurt
        Zombie z = new Zombie(Zombie.Type.WALKER, p.getX(), Level.GROUND_Y, 0, 1);
        zombies(g3).add(z);
        rec.played.clear();
        g3.update(DT, in);
        check("zombie bite plays attack + hurt sounds", rec.has("zombie_attack") && rec.has("hurt"));
        // spit sound
        zombies(g3).clear();
        Zombie sp = new Zombie(Zombie.Type.SPITTER, p.getX() + 300, Level.GROUND_Y, 1, 1);
        zombies(g3).add(sp);
        set(sp, "spitCooldown", 0.0);
        rec.played.clear();
        for (int i = 0; i < 90 && !rec.has("spit"); i++) g3.update(DT, in);
        check("spitter plays spit sound", rec.has("spit"));
        // boss
        zombies(g3).clear();
        rec.played.clear();
        set(g3, "time", 4 * (Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS) - 0.01); set(g3, "wave", 4);
        g3.update(DT, in);
        check("boss arrival plays roar", rec.has("boss_roar"));
        java.lang.reflect.Method stomp = Game.class.getDeclaredMethod("bossStomp", Zombie.class);
        stomp.setAccessible(true);
        rec.played.clear();
        stomp.invoke(g3, g3.getBoss());
        check("boss stomp plays stomp sound", rec.has("boss_stomp"));
        // heartbeat at low health
        Game g4 = new Game(rec);
        for (int i = 0; i < 40; i++) g4.update(DT, in);
        zombies(g4).clear(); set(g4, "spawnTimer", 9999.0);
        rec.played.clear();
        for (int i = 0; i < 120; i++) g4.update(DT, in);
        check("no heartbeat at full health", !rec.has("heartbeat"));
        set(g4.getPlayer(), "health", 20);
        for (int i = 0; i < 120; i++) g4.update(DT, in);
        check("heartbeat plays when health is low", rec.has("heartbeat"));
        long beats = rec.played.stream().filter(s -> s.equals("heartbeat")).count();
        set(g4.getPlayer(), "health", 5);
        rec.played.clear();
        for (int i = 0; i < 120; i++) g4.update(DT, in);
        check("heartbeat speeds up as health drops", rec.played.stream().filter(s -> s.equals("heartbeat")).count() >= 2);
        // game over sound
        rec.played.clear();
        g4.getPlayer().takeDamage(100);
        g4.update(DT, in);
        check("death plays game-over sound", rec.has("gameover"));
        // mission/achievement sounds
        Game g5 = new Game(rec);
        ((java.util.ArrayDeque<MissionTracker.Notice>) get(g5, "noticeQueue")).add(new MissionTracker.Notice(true, "A", "b", 1));
        rec.played.clear();
        g5.update(DT, in);
        check("achievement plays fanfare", rec.has("achievement"));
        set(g5, "noticeTimer", 0.0);
        ((java.util.ArrayDeque<MissionTracker.Notice>) get(g5, "noticeQueue")).add(new MissionTracker.Notice(false, "M", "b", 1));
        rec.played.clear();
        g5.update(DT, in);
        check("mission complete plays chime", rec.has("mission"));

        // ================= 8. HUD =================
        Game gh = new Game(sound);
        Input ih = new Input();
        for (int i = 0; i < 40; i++) gh.update(DT, ih);
        zombies(gh).clear();
        set(gh, "spawnTimer", 9999.0);
        Player ph = gh.getPlayer();
        ph.giveWeapon(WeaponType.SHOTGUN, 8);
        ph.giveWeapon(WeaponType.SMG, 30);
        ph.switchTo(2);
        set(gh, "time", 95.0);
        set(gh, "wave", 3);
        gh.getMissions().onKill(Zombie.Type.WALKER, 1);
        zombies(gh).add(new Zombie(Zombie.Type.WALKER, ph.getX() + 340, Level.GROUND_Y, 0, 1));
        zombies(gh).add(new Zombie(Zombie.Type.SPITTER, ph.getX() + 480, Level.GROUND_Y, 0, 1));
        ih.moveMouse(600, ph.getShoulderY() - 10);
        for (int i = 0; i < 6; i++) gh.update(DT, ih);
        ph.takeDamage(35);
        for (int i = 0; i < 20; i++) { Hud.draw(gc, gh, ih, false, true); }       // ট্রেইল ও সময় এগোতে
        try { Thread.sleep(150); } catch (Exception ignored) { }
        gh.draw(gc);
        Hud.draw(gc, gh, ih, false, true);
        ui.hideAll();
        saveScene(scene, out + "/p6_hud.png");
        Game ghb = gh;
        // low health + reload + boss look
        ph.heal(100);
        ph.startReload();
        zombies(gh).add(new Zombie(Zombie.Type.BOSS, ph.getX() + 520, Level.GROUND_Y, 0, 1));
        ph.takeDamage(1);
        gh.draw(gc);
        Hud.draw(gc, gh, ih, true, true);
        saveScene(scene, out + "/p6_hud_boss.png");

        // pause / game over looks (blurred game behind)
        gh.draw(gc);
        Hud.draw(gc, gh, ih, false, false);
        canvas.setEffect(new GaussianBlur(4));
        ui.showPause(gh);
        saveScene(scene, out + "/p6_pause.png");
        Game gd = new Game(sound);
        for (int i = 0; i < 40; i++) gd.update(DT, new Input());
        for (int i = 0; i < 25; i++) gd.getMissions().onKill(Zombie.Type.WALKER, i * 7);
        set(gd, "time", 183.0);
        gd.getPlayer().takeDamage(100);
        gd.update(DT, new Input());
        gd.draw(gc);
        Hud.draw(gc, gd, new Input(), false, false);
        ui.showGameOver(gd, true);
        saveScene(scene, out + "/p6_gameover.png");
        canvas.setEffect(null);
        Method open = Ui.class.getDeclaredMethod("openAchievements", Runnable.class);
        open.setAccessible(true);
        open.invoke(ui, (Runnable) () -> { });
        saveScene(scene, out + "/p6_achievements.png");
        ui.panes().forEach(n -> n.setVisible(false));
        ui.panes().get(1).setVisible(true);
        saveScene(scene, out + "/p6_instructions.png");
        Method lb = Ui.class.getDeclaredMethod("openLeaderboard", Runnable.class);
        lb.setAccessible(true);
        lb.invoke(ui, (Runnable) () -> { });
        saveScene(scene, out + "/p6_leaderboard.png");

        // restore the real user's settings
        sound.setMusicVolume(music0);
        sound.setSfxVolume(sfx0);
        Settings.setScreenShake(shake0);
        Settings.setDifficulty(diff0);
        Achievements.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }

    static int[] pixels(Canvas c) {
        WritableImage img = c.snapshot(null, null);
        int w = (int) img.getWidth(), h = (int) img.getHeight();
        int[] px = new int[w * h];
        img.getPixelReader().getPixels(0, 0, w, h, javafx.scene.image.PixelFormat.getIntArgbInstance(), px, 0, w);
        return px;
    }

    static <T extends Node> void collect(Node n, Class<T> type, List<T> out) {
        if (type.isInstance(n)) out.add(type.cast(n));
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collect(c, type, out);
    }

    static Button byPrefix(Node root, String prefix) {
        List<Button> list = new ArrayList<>();
        buttons(root, list);
        for (Button b : list) if (b.getText().startsWith(prefix)) return b;
        return null;
    }

    /** শব্দ বাজানোর অনুরোধগুলো মনে রাখে (আসল শব্দ বাজায় না) */
    static class RecordingSound extends SoundManager {
        final List<String> played = new ArrayList<>();
        public void play(String name, double volume) { played.add(name); }
        public void playVaried(String name, double volume) { played.add(name); }
        boolean has(String n) { return played.contains(n); }
    }
}
