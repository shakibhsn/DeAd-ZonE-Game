package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.prefs.Preferences;

/** Phase 3: campaign architecture: stages, progress, persistence, Game stage settings, stage select UI, Main flow, Endless unaffected. */
public class CampaignTest {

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
        String mode = a.length > 1 ? a[1] : "all";
        if (mode.equals("write")) {
            Campaign.resetForTests();
            Campaign.complete(0, 500);
            Campaign.complete(1, 900);
            Campaign.complete(0, 300);
            System.out.println("WRITE done");
            return;
        }
        if (mode.equals("read")) {
            boolean ok = Campaign.unlockedCount() == 3 && Campaign.isCompleted(0) && Campaign.isCompleted(1) && !Campaign.isCompleted(2)
                    && Campaign.isUnlocked(2) && !Campaign.isUnlocked(3) && Campaign.bestScore(0) == 500 && Campaign.bestScore(1) == 900;
            System.out.println((ok ? "PASS" : "FAIL") + "  after restart: unlocked=" + Campaign.unlockedCount() + " done=" + Campaign.completedCount()
                    + " best1=" + Campaign.bestScore(0));
            Campaign.resetForTests();
            try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
            System.exit(ok ? 0 : 1);
        }
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { run(a.length > 0 ? a[0] : "."); } catch (Throwable t) { t.printStackTrace(); fail++; }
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
    static Button find(Node pane, String text) {
        List<Button> l = new ArrayList<>();
        buttons(pane, l);
        for (Button b : l) if (b.getText().equals(text)) return b;
        return null;
    }
    static boolean hasLabel(Node pane, String text) {
        List<Label> l = new ArrayList<>();
        labels(pane, l);
        return l.stream().anyMatch(x -> x.getText().contains(text));
    }
    static void labels(Node n, List<Label> out) {
        if (n instanceof Label l) out.add(l);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) labels(c, out);
    }
    static void saveScene(Scene scene, String file) throws Exception {
        WritableImage img = scene.snapshot(null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
    }

    static Game fresh(SoundManager s) throws Exception {
        Game g = new Game(s);
        for (int i = 0; i < 40; i++) g.update(DT, new Input());
        return g;
    }

    static String last = "";

    static void run(String out) throws Exception {
        Ui.animations = false;
        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        SoundManager sound = new SoundManager();
        sound.toggleMute();

        // ---------- definitions ----------
        List<Campaign.Stage> st = Campaign.STAGES;
        check("exactly six stages in the required order", st.size() == 6 && st.get(0).name().equals("The Fallen City") && st.get(1).name().equals("The Dark Forest")
                && st.get(2).name().equals("The Silent Hospital") && st.get(3).name().equals("The Underground")
                && st.get(4).name().equals("The Dead Factory") && st.get(5).name().equals("The Last Stand"));
        boolean harder = true;
        for (int i = 1; i < 6; i++) {
            if (st.get(i).zombieCap() < st.get(i - 1).zombieCap()
                    || st.get(i).waveOffset() < st.get(i - 1).waveOffset()) harder = false;
        }
        check("stage configs get progressively harder (zombie cap, wave offset)", harder);

        // ---------- progress ----------
        check("fresh save: only stage 1 unlocked, nothing completed", Campaign.unlockedCount() == 1 && Campaign.isUnlocked(0) && !Campaign.isUnlocked(1) && Campaign.completedCount() == 0);
        check("out-of-range stages are never unlocked/completed", !Campaign.isUnlocked(-1) && !Campaign.isUnlocked(6) && !Campaign.isCompleted(9));
        check("first completion of stage 1 returns true and unlocks stage 2", Campaign.complete(0, 800) && Campaign.isCompleted(0) && Campaign.isUnlocked(1) && !Campaign.isUnlocked(2));
        check("replaying a completed stage returns false", !Campaign.complete(0, 300));
        check("best score keeps the higher value; unlocks don't shrink", Campaign.bestScore(0) == 800 && Campaign.unlockedCount() == 2);
        Campaign.complete(0, 1200);
        check("a better replay raises the best score", Campaign.bestScore(0) == 1200);
        Campaign.complete(1, 100);
        Campaign.complete(2, 100);
        Campaign.complete(3, 100);
        Campaign.complete(4, 100);
        check("stages unlock one at a time up to 6", Campaign.unlockedCount() == 6 && Campaign.isUnlocked(5) && !Campaign.allCompleted());
        Campaign.complete(5, 5000);
        check("finishing the last stage completes the campaign (no stage 7)", Campaign.allCompleted() && Campaign.unlockedCount() == 6 && Campaign.completedCount() == 6);
        Campaign.complete(99, 1);
        Campaign.complete(-3, 1);
        check("invalid stage numbers are ignored", Campaign.completedCount() == 6);
        Settings.PREFS.putInt("campaign.unlocked", 99);
        check("corrupt/huge saved values are clamped", Campaign.unlockedCount() == 6);
        Settings.PREFS.putInt("campaign.unlocked", -5);
        check("negative saved values are clamped to 1", Campaign.unlockedCount() == 1 && Campaign.isUnlocked(0));
        Campaign.resetForTests();

        // ---------- Game: stage settings ----------
        Game g = fresh(sound);
        check("Endless is the default: no stage", g.getStage() == null && !g.isStageComplete() && g.getStageProgress() == 0);
        Campaign.Stage s3 = st.get(2);
        g.startStage(s3, Settings.Difficulty.NORMAL, 0);
        check("startStage applies the stage and starts at its wave offset", g.getStage() == s3 && g.getWave() == 1 + s3.waveOffset());
        check("stage start places that stage's number of boxes", ((List<?>) get(g, "boxes")).size() >= s3.startBoxes() && ((List<?>) get(g, "boxes")).size() <= Config.MAX_BOXES);
        int maxAlive = 0;
        for (int i = 0; i < 30 * 60; i++) {
            g.update(DT, new Input());
            g.getPlayer().heal(1000);
            maxAlive = Math.max(maxAlive, zombies(g).size());
        }
        check("zombie count respects the stage cap (max " + maxAlive + " <= " + s3.zombieCap() + ")", maxAlive <= s3.zombieCap() && maxAlive > 0);
        check("stage progress is within 0..1 and not complete yet", g.getStageProgress() >= 0 && g.getStageProgress() < 1 && !g.isStageComplete());
        StageTest.finishGoals(g);
        g.getPlayer().reset(g.getExitX() + 30, Level.GROUND_Y - Player.HEIGHT);      // দরজায় পৌঁছানো
        g.update(DT, new Input());
        check("reaching the exit door completes the stage", g.isStageComplete() && !g.isOver() && g.getStageProgress() == 1);
        double t = g.getTime();
        int kills = g.getKills();
        for (int i = 0; i < 120; i++) g.update(DT, new Input());
        check("game is frozen after stage complete (time and kills unchanged)", g.getTime() == t && g.getKills() == kills);
        check("campaign game is recorded as a Campaign entry in history", Profile.history().size() == 1 && Profile.history().get(0).mode().equals("Campaign-3"));
        check("campaign games don't touch Endless personal bests or the leaderboard",
                Profile.getBestScore() == 0 && Profile.getBestWave() == 0 && Profile.getBestTime() == 0
                        && Leaderboard.load(Settings.Difficulty.NORMAL).isEmpty() && Profile.getGamesPlayed() == 1);
        g.reset(Settings.Difficulty.NORMAL, 0);
        check("reset() returns to Endless (stage cleared)", g.getStage() == null && !g.isStageComplete());

        // Endless: boss still arrives on wave 5 after the intermission, cap 28 formula intact
        Game e = fresh(sound);
        zombies(e).clear();
        set(e, "time", 4 * (Config.WAVE_SECONDS + Config.WAVE_GAP_SECONDS) - 0.01);
        set(e, "wave", 4);
        e.update(DT, new Input());
        check("Endless: boss wave 5 spawns correctly after the intermission", e.getWave() == 5 && e.getBoss() != null && e.isBossWave());
        Game c = fresh(sound);
        c.startStage(st.get(0), Settings.Difficulty.NORMAL, 0);
        set(c, "time", 0.0);
        check("campaign has no random boss waves", !c.isBossWave());
        // death in a campaign stage -> game over, not completion
        c.getPlayer().takeDamage(100);
        c.update(DT, new Input());
        check("dying in a stage is a normal game over", c.isOver() && !c.isStageComplete());
        Profile.resetForTests();

        // ---------- UI ----------
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        Ui ui = new Ui(new Ui.Actions() {
            public void start() { last = "start"; }
            public void resume() { last = "resume"; }
            public void toMenu() { last = "toMenu"; }
            public void quit() { last = "quit"; }
            public void saveScore(String n) { last = "save"; }
            public void startCampaign(int i) { last = "campaign:" + i; }
        }, sound);
        StackPane root = new StackPane(canvas);
        root.getChildren().addAll(ui.panes());
        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);
        new MenuBackdrop().draw(canvas.getGraphicsContext2D());
        ui.showMenu();
        Node menu = ui.panes().get(0);
        List<Button> mb = new ArrayList<>();
        buttons(menu, mb);
        check("menu: START GAME (Endless) still present + new CAMPAIGN button", find(menu, "START GAME") != null && find(menu, "CAMPAIGN") != null && mb.size() == 8);
        find(menu, "START GAME").fire();
        check("START GAME still starts Endless via start()", last.equals("start"));
        saveScene(scene, out + "/campaign_menu.png");

        find(menu, "CAMPAIGN").fire();
        Node select = ui.panes().get(9);
        check("CAMPAIGN opens the stage select screen", select.isVisible() && !menu.isVisible());
        List<Button> cards = new ArrayList<>();
        buttons(select, cards);
        cards.removeIf(b -> b.getText().equals("BACK"));
        check("six stage cards", cards.size() == 6);
        check("fresh save: only stage 1 clickable, others LOCKED", !cards.get(0).isDisabled() && cards.get(1).isDisabled() && cards.get(5).isDisabled()
                && cards.get(1).getText().contains("LOCKED") && cards.get(0).getText().contains("THE FALLEN CITY") && cards.get(0).getText().contains("UNLOCKED"));
        cards.get(0).fire();
        check("clicking an unlocked stage calls startCampaign(0)", last.equals("campaign:0"));
        saveScene(scene, out + "/campaign_select_fresh.png");

        Campaign.complete(0, 777);
        Campaign.complete(1, 888);
        ui.showMenu();
        find(menu, "CAMPAIGN").fire();
        check("completed stages show COMPLETED + best score; next stage unlocked",
                cards.get(0).getText().contains("\u2605") && cards.get(0).getText().contains("777") && cards.get(1).getText().contains("888")
                        && !cards.get(2).isDisabled() && cards.get(3).isDisabled() && cards.get(0).getStyleClass().contains("stage-done"));
        check("summary shows 2 / 6", hasLabel(select, "Completed 2 / 6"));
        cards.get(0).fire();
        check("completed stages can be replayed (startCampaign(0))", last.equals("campaign:0"));
        saveScene(scene, out + "/campaign_select_progress.png");
        find(select, "BACK").fire();
        check("stage select BACK returns to the menu", menu.isVisible());

        // stage complete screen
        Game gc = fresh(sound);
        gc.startStage(st.get(1), Settings.Difficulty.NORMAL, 0);
        set(gc, "time", 90.0);
        gc.update(DT, new Input());
        ui.showStageComplete(gc, 1, true);
        Node done2 = ui.panes().get(10);
        check("stage complete screen shows title, stage name, unlock note", done2.isVisible() && hasLabel(done2, "STAGE COMPLETE") && hasLabel(done2, "Next stage unlocked!"));
        saveScene(scene, out + "/campaign_complete.png");
        find(done2, "NEXT STAGE").fire();
        check("NEXT STAGE starts stage index+1", last.equals("campaign:2"));
        find(done2, "REPLAY STAGE").fire();
        check("REPLAY STAGE restarts the same stage", last.equals("campaign:1"));
        find(done2, "STAGE SELECT").fire();
        check("STAGE SELECT opens the selection screen", select.isVisible());
        ui.showStageComplete(gc, 1, true);
        find(done2, "MAIN MENU").fire();
        check("MAIN MENU works", last.equals("toMenu"));
        ui.showVictory(gc, 3);
        check("final stage: VICTORY screen shows", ui.panes().get(11).isVisible() && hasLabel(ui.panes().get(11), "VICTORY!"));
        ui.showStageComplete(gc, 1, false);
        check("replay: no 'unlocked' message, NEXT STAGE visible again", hasLabel(done2, "Stage replayed.") && find(done2, "NEXT STAGE").isVisible());

        // RESTART default -> start() for old callers
        Ui.Actions old = new Ui.Actions() {
            public void start() { last = "old-start"; }
            public void resume() { }
            public void toMenu() { }
            public void quit() { }
            public void saveScore(String n) { }
        };
        old.restart();
        check("Actions.restart() defaults to start() (existing implementers keep working)", last.equals("old-start"));

        // ---------- Main flow (private methods on a real Main instance) ----------
        Campaign.resetForTests();
        Main main = new Main();
        set(main, "canvas", canvas);
        set(main, "sound", sound);
        Game mg = new Game(sound);
        set(main, "game", mg);
        Ui mui = new Ui(main, sound);
        set(main, "ui", mui);
        Method startCampaign = Main.class.getMethod("startCampaign", int.class);
        startCampaign.invoke(main, 1);
        check("Main: locked stage can't be started", get(main, "currentStage").equals(-1) && mg.getStage() == null);
        Campaign.complete(0, 10);
        startCampaign.invoke(main, 1);
        check("Main: unlocked stage starts in PLAYING state with that stage", get(main, "currentStage").equals(1) && mg.getStage() == st.get(1) && get(main, "state").toString().equals("PLAYING"));
        main.restart();
        check("Main: restart() replays the SAME stage", get(main, "currentStage").equals(1) && mg.getStage() == st.get(1));
        main.start();
        check("Main: start() is Endless again", get(main, "currentStage").equals(-1) && mg.getStage() == null);
        startCampaign.invoke(main, 1);
        for (int i = 0; i < 40; i++) mg.update(DT, new Input());
        StageTest.finishGoals(mg);
        mg.getPlayer().reset(mg.getExitX() + 30, Level.GROUND_Y - Player.HEIGHT);
        mg.update(DT, new Input());
        Method sc = Main.class.getDeclaredMethod("stageComplete");
        sc.setAccessible(true);
        set(mg, "time", 50.0);
        sc.invoke(main);
        check("Main: stage completion saves progress and unlocks the next stage", Campaign.isCompleted(1) && Campaign.isUnlocked(2) && Campaign.bestScore(1) > 0);
        check("Main: state becomes STAGE_COMPLETE and the screen shows", get(main, "state").toString().equals("STAGE_COMPLETE") && mui.panes().get(10).isVisible());
        Method toMenu = Main.class.getMethod("toMenu");
        toMenu.invoke(main);
        check("Main: back to menu resets to Endless mode", get(main, "currentStage").equals(-1));

        Campaign.resetForTests();
        Profile.resetForTests();
        Achievements.resetForTests();
        try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
