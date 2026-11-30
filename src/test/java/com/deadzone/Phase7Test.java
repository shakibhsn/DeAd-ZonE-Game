package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.prefs.Preferences;

public class Phase7Test {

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

    static Profile.GameRecord rec(String name, int score, int secs, int kills, int wave, long when) {
        return new Profile.GameRecord(name, score, secs, kills, wave, when, "Normal");
    }

    public static void main(String[] a) throws Exception {
        String mode = a.length > 1 ? a[1] : "all";
        if (mode.equals("write")) { persistWrite(); return; }
        if (mode.equals("read")) { persistRead(); return; }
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

    // ---- two separate JVM processes: write, then read after "restart" ----
    static void persistWrite() throws Exception {
        Profile.resetForTests();
        Profile.setName("Rafi");
        Profile.recordGame(rec("Rafi", 1200, 95, 31, 3, 1_700_000_000_000L));
        Profile.recordGame(rec("Rafi", 4800, 301, 88, 8, 1_700_000_100_000L));
        Profile.recordGame(rec("Rafi", 900, 70, 12, 2, 1_700_000_200_000L));
        Leaderboard.add(new Leaderboard.Entry("Rafi", 4800, 301, 88, 8, 1_700_000_100_000L));
        Leaderboard.add(new Leaderboard.Entry("Mina", 5200, 280, 70, 7, 1_700_000_300_000L));
        Leaderboard.add(new Leaderboard.Entry("Rafi", 1200, 95, 31, 3, 1_700_000_000_000L));
        System.out.println("WRITE done");
    }

    static void persistRead() throws Exception {
        List<Leaderboard.Entry> lb = Leaderboard.load();
        List<Profile.GameRecord> hist = Profile.history();
        boolean ok = Profile.getName().equals("Rafi")
                && Profile.getBestScore() == 4800 && Profile.getBestTime() == 301 && Profile.getBestWave() == 8
                && Profile.getTotalKills() == 131 && Profile.getGamesPlayed() == 3 && Profile.getTotalPlaySeconds() == 466
                && hist.size() == 3 && hist.get(0).score() == 900 && hist.get(2).score() == 1200   // newest first
                && lb.size() == 3 && lb.get(0).name().equals("Mina") && lb.get(0).score() == 5200
                && lb.get(1).score() == 4800 && lb.get(2).score() == 1200 && lb.get(1).when() == 1_700_000_100_000L;
        System.out.println((ok ? "PASS" : "FAIL") + "  after restart: name, bests, totals, history order and sorted leaderboard all intact"
                + " (name=" + Profile.getName() + " best=" + Profile.getBestScore() + " games=" + Profile.getGamesPlayed() + " lb=" + lb.size() + ")");
        Profile.resetForTests();
        try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
        System.exit(ok ? 0 : 1);
    }

    static void buttons(Node n, List<Button> out) {
        if (n instanceof Button b) out.add(b);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) buttons(c, out);
    }
    static Button find(Node pane, String text) {
        List<Button> list = new ArrayList<>();
        buttons(pane, list);
        for (Button b : list) if (b.getText().equals(text)) return b;
        return null;
    }
    static <T extends Node> void collect(Node n, Class<T> type, List<T> out) {
        if (type.isInstance(n)) out.add(type.cast(n));
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collect(c, type, out);
    }
    static boolean hasText(Node pane, String text) {
        List<Label> labs = new ArrayList<>();
        collect(pane, Label.class, labs);
        return labs.stream().anyMatch(l -> l.getText().equals(text));
    }
    static void saveScene(Scene scene, String file) throws Exception {
        WritableImage img = scene.snapshot(null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int yy = 0; yy < bi.getHeight(); yy++) for (int xx = 0; xx < bi.getWidth(); xx++) bi.setRGB(xx, yy, img.getPixelReader().getArgb(xx, yy));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
        System.out.println("saved " + file);
    }

    static String last = "";

    static void run(String out) throws Exception {
        Ui.animations = false;
        Profile.resetForTests();
        Achievements.resetForTests();
        SoundManager sound = new SoundManager();
        sound.toggleMute();

        // ================= 1. name & defaults =================
        check("default name is Survivor", Profile.getName().equals("Survivor"));
        check("fresh profile: all stats zero", Profile.getBestScore() == 0 && Profile.getBestTime() == 0 && Profile.getBestWave() == 0
                && Profile.getTotalKills() == 0 && Profile.getGamesPlayed() == 0 && Profile.getTotalPlaySeconds() == 0 && Profile.history().isEmpty());
        check("name cleaned (';' newline, >12 chars)", Profile.setName("Ab;c\nd").equals("Abcd") && Profile.setName("ABCDEFGHIJKLMNOP").equals("ABCDEFGHIJKL"));
        check("blank name becomes Survivor", Profile.setName("   ").equals("Survivor") && Profile.setName(null).equals("Survivor"));
        check("name persists", Profile.setName("Tester") .equals("Tester") && Profile.getName().equals("Tester"));

        // ================= 2. recording games =================
        check("games under 5s are ignored", Profile.recordGame(rec("Tester", 500, 4, 3, 1, 1)) == null && Profile.getGamesPlayed() == 0);
        Profile.Result r1 = Profile.recordGame(rec("Tester", 1000, 120, 25, 3, 1_000));
        check("first game: records every best, 1 game", r1.newBestScore() && r1.newBestTime() && r1.newBestWave() && Profile.getGamesPlayed() == 1);
        check("stats after game 1", Profile.getBestScore() == 1000 && Profile.getBestTime() == 120 && Profile.getBestWave() == 3 && Profile.getTotalKills() == 25 && Profile.getTotalPlaySeconds() == 120);
        Profile.Result r2 = Profile.recordGame(rec("Tester", 600, 200, 10, 2, 2_000));
        check("worse score but longer time: only best time improves", !r2.newBestScore() && r2.newBestTime() && !r2.newBestWave());
        check("best score & wave unchanged by weaker game", Profile.getBestScore() == 1000 && Profile.getBestWave() == 3 && Profile.getBestTime() == 200);
        Profile.Result r3 = Profile.recordGame(rec("Tester", 1000, 100, 5, 5, 3_000));
        check("equal score is not a new record; higher wave is", !r3.newBestScore() && r3.newBestWave());
        check("totals accumulate (kills 40, games 3, time 420)", Profile.getTotalKills() == 40 && Profile.getGamesPlayed() == 3 && Profile.getTotalPlaySeconds() == 420);
        List<Profile.GameRecord> h = Profile.history();
        check("history newest-first with all fields", h.size() == 3 && h.get(0).when() == 3_000 && h.get(2).when() == 1_000 && h.get(0).mode().equals("Normal") && h.get(1).score() == 600);
        for (int i = 0; i < 30; i++) Profile.recordGame(rec("Tester", 10 + i, 10, 1, 1, 10_000 + i));
        check("history keeps only the last 20 games", Profile.history().size() == 20 && Profile.history().get(0).when() == 10_029);
        check("totals still count games trimmed from history", Profile.getGamesPlayed() == 33);
        Settings.PREFS.put("history", "bad line\nx;y;z;1;2;3;Normal\nOk;100;50;5;2;99;Hard\n;;;;;;\n");
        List<Profile.GameRecord> corrupt = Profile.history();
        check("corrupt history lines are skipped, good one kept", corrupt.size() == 1 && corrupt.get(0).score() == 100 && corrupt.get(0).mode().equals("Hard"));
        Profile.resetForTests();
        check("history survives record after reset", Profile.recordGame(rec("T", 1, 10, 1, 1, 1)) != null && Profile.history().size() == 1);
        Profile.resetForTests();

        // ================= 3. leaderboard =================
        check("empty leaderboard", Leaderboard.load().isEmpty() && Leaderboard.bestScore() == 0 && Leaderboard.rankFor(0) == 0);
        int[] scores = {300, 900, 100, 500, 700};
        for (int s : scores) Leaderboard.add(new Leaderboard.Entry("P" + s, s, 60, 5, 2, 100 + s));
        List<Leaderboard.Entry> lb = Leaderboard.load();
        check("sorted by highest score", lb.size() == 5 && lb.get(0).score() == 900 && lb.get(1).score() == 700 && lb.get(4).score() == 100);
        check("rankFor: 1000->#1, 800->#2, 50->#6", Leaderboard.rankFor(1000) == 1 && Leaderboard.rankFor(800) == 2 && Leaderboard.rankFor(50) == 6);
        check("add returns the rank it got (900,700,600 -> #3)", Leaderboard.add(new Leaderboard.Entry("Mid", 600, 60, 5, 2, 999)) == 3);
        check("equal score: earlier entry stays ahead", Leaderboard.add(new Leaderboard.Entry("Late", 600, 60, 5, 2, 5000)) == 4
                && Leaderboard.load().get(2).name().equals("Mid") && Leaderboard.load().get(3).name().equals("Late"));
        for (int i = 0; i < 10; i++) Leaderboard.add(new Leaderboard.Entry("F" + i, 2000 + i, 60, 5, 2, 7000 + i));
        lb = Leaderboard.load();
        check("only top 10 kept, best first", lb.size() == 10 && lb.get(0).score() == 2009 && lb.get(9).score() == 2000);
        check("score below the 10th doesn't qualify; above does", !Leaderboard.qualifies(1999) && Leaderboard.qualifies(2001) && Leaderboard.add(new Leaderboard.Entry("Low", 5, 1, 1, 1, 1)) == 0);
        check("low score not stored", Leaderboard.load().stream().noneMatch(e -> e.name().equals("Low")));
        Leaderboard.add(new Leaderboard.Entry("Ba;d\nName", 99999, 60, 5, 2, 1));
        check("evil name can't corrupt the saved list", Leaderboard.load().size() == 10 && Leaderboard.load().get(0).name().equals("BadName"));
        Settings.PREFS.remove("leaderboard.normal");   // legacy data is now migrated into the Normal board
        Settings.PREFS.put("leaderboard", "OldTimer;777;120;20;4\nbroken\nNew;800;90;10;3;12345\nNaN;abc;1;1;1\n");
        lb = Leaderboard.load();
        check("old 5-field saves still load (date 0), corrupt lines skipped", lb.size() == 2 && lb.get(0).name().equals("New") && lb.get(1).name().equals("OldTimer") && lb.get(1).when() == 0);
        Settings.PREFS.remove("leaderboard"); Settings.PREFS.remove("leaderboard.easy"); Settings.PREFS.remove("leaderboard.normal"); Settings.PREFS.remove("leaderboard.hard");

        // ================= 4. Game integration =================
        Profile.resetForTests();
        Game g = new Game(sound);
        Input in = new Input();
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 9999.0);
        check("game with <5s doesn't count when abandoned", Profile.getGamesPlayed() == 0);
        g.reset(Settings.Difficulty.NORMAL, 0);
        check("abandoning a 0.7s game records nothing", Profile.getGamesPlayed() == 0);
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 9999.0);
        set(g, "time", 100.0);
        set(g, "kills", 12);
        set(g, "wave", 3);
        Player p = g.getPlayer();
        p.takeDamage(100);
        g.update(DT, in);
        check("death records the game once", g.isOver() && Profile.getGamesPlayed() == 1);
        Profile.Result res = g.getRunResult();
        check("result has the new-record flags", res != null && res.newBestScore() && res.newBestTime() && res.newBestWave());
        check("profile reflects the game (kills 12, wave 3, time ~100)", Profile.getTotalKills() == 12 && Profile.getBestWave() == 3 && Profile.getBestTime() >= 100);
        g.shutdown();
        g.reset(Settings.Difficulty.NORMAL, 0);
        check("shutdown/reset after death don't double count", Profile.getGamesPlayed() == 1 && Profile.history().size() == 1);
        check("new game has no result yet", g.getRunResult() == null);
        // abandon a long game via reset
        for (int i = 0; i < 20; i++) g.update(DT, in);
        set(g, "time", 50.0);
        set(g, "kills", 4);
        g.reset(Settings.Difficulty.HARD, 0);
        check("abandoning a long game (restart/menu) records it", Profile.getGamesPlayed() == 2 && Profile.history().get(0).kills() == 4);
        set(g, "time", 30.0);
        g.shutdown();
        check("closing the app mid-game records it", Profile.getGamesPlayed() == 3 && Profile.history().get(0).mode().equals("Hard"));
        g.shutdown();
        check("calling shutdown twice doesn't double count", Profile.getGamesPlayed() == 3);
        check("saved record uses profile name", Profile.history().get(0).name().equals(Profile.getName()));

        // ================= 5. UI =================
        Profile.resetForTests();
        Settings.PREFS.remove("leaderboard"); Settings.PREFS.remove("leaderboard.easy"); Settings.PREFS.remove("leaderboard.normal"); Settings.PREFS.remove("leaderboard.hard");
        Profile.setName("Hero");
        Profile.recordGame(rec("Hero", 2500, 185, 40, 4, System.currentTimeMillis() - 86_400_000L));
        Profile.recordGame(rec("Hero", 1800, 250, 55, 6, System.currentTimeMillis()));
        Leaderboard.add(new Leaderboard.Entry("Hero", 2500, 185, 40, 4, System.currentTimeMillis() - 86_400_000L));
        Leaderboard.add(new Leaderboard.Entry("Ana", 3100, 200, 50, 5, System.currentTimeMillis() - 3_600_000L));
        Leaderboard.add(new Leaderboard.Entry("Old", 700, 90, 9, 2, 0));

        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        Ui ui = new Ui(new Ui.Actions() {
            public void start() { last = "start"; }
            public void resume() { last = "resume"; }
            public void toMenu() { last = "toMenu"; }
            public void quit() { last = "quit"; }
            public void saveScore(String name) { last = "save:" + name; }
        }, sound);
        StackPane root = new StackPane(canvas);
        root.getChildren().addAll(ui.panes());
        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);
        MenuBackdrop bd = new MenuBackdrop();
        for (int i = 0; i < 300; i++) bd.update(DT);
        bd.draw(gc);

        ui.showMenu();
        Node menu = ui.panes().get(0);
        List<Button> mb = new ArrayList<>();
        buttons(menu, mb);
        check("menu has 7 buttons incl. PLAYER PROFILE", mb.size() == 7 && find(menu, "PLAYER PROFILE") != null);
        check("menu shows personal best + player name", hasText(menu, "BEST SCORE  3100     HERO") || hasText(menu, "BEST SCORE  2500     HERO"));
        saveScene(scene, out + "/p7_menu.png");

        find(menu, "PLAYER PROFILE").fire();
        Node profile = ui.panes().get(7);
        check("profile screen opens", profile.isVisible() && !menu.isVisible());
        List<Label> pl = new ArrayList<>();
        collect(profile, Label.class, pl);
        List<String> texts = new ArrayList<>();
        for (Label l : pl) texts.add(l.getText());
        check("profile shows best score 2500, best time 04:10, wave 6", texts.contains("2500") && texts.contains("04:10") && texts.contains("6"));
        check("profile shows kills 95, games 2, play time", texts.contains("95") && texts.contains("2") && texts.contains("7m 15s"));
        List<TextField> tf = new ArrayList<>();
        collect(profile, TextField.class, tf);
        check("name field prefilled with current name", tf.get(0).getText().equals("Hero"));
        saveScene(scene, out + "/p7_profile.png");
        tf.get(0).setText("New;Name 123456789");
        find(profile, "SAVE NAME").fire();
        check("SAVE NAME cleans and saves (12 chars)", Profile.getName().equals("NewName 1234") && tf.get(0).getText().equals("NewName 1234"));
        Profile.setName("Hero");

        find(profile, "GAME HISTORY").fire();
        Node hist = ui.panes().get(8);
        check("history screen opens", hist.isVisible());
        List<Label> hl = new ArrayList<>();
        collect(hist, Label.class, hl);
        List<String> ht = new ArrayList<>();
        for (Label l : hl) ht.add(l.getText());
        check("history lists both games with score/time/kills/wave", ht.contains("2500") && ht.contains("1800") && ht.contains("03:05") && ht.contains("04:10") && ht.contains("Normal"));
        saveScene(scene, out + "/p7_history.png");
        find(hist, "BACK").fire();
        check("history BACK returns to profile", profile.isVisible());
        find(profile, "BACK").fire();
        check("profile BACK returns to menu", menu.isVisible());

        find(menu, "LEADERBOARD").fire();
        Node lbPane = ui.panes().get(3);
        List<Label> ll = new ArrayList<>();
        collect(lbPane, Label.class, ll);
        List<String> lt = new ArrayList<>();
        for (Label l : ll) lt.add(l.getText());
        int ana = lt.indexOf("Ana"), hero = lt.indexOf("Hero"), old = lt.indexOf("Old");
        check("leaderboard sorted: Ana(3100) > Hero(2500) > Old(700)", ana > 0 && hero > ana && old > hero);
        check("leaderboard shows date column; old save shows '-'", lt.contains("DATE") && lt.contains("-"));
        saveScene(scene, out + "/p7_leaderboard.png");
        find(lbPane, "BACK").fire();

        // game over screen with records
        Game gg = new Game(sound);
        for (int i = 0; i < 40; i++) gg.update(DT, new Input());
        zombies(gg).clear();
        set(gg, "time", 1400.0);
        set(gg, "kills", 77);
        set(gg, "wave", 9);
        gg.getPlayer().takeDamage(100);
        gg.update(DT, new Input());
        ui.showGameOver(gg, Leaderboard.qualifies(gg.getScore()));
        Node over = ui.panes().get(6);
        check("game over announces new personal best/time/wave", hasText(over, "NEW PERSONAL BEST!")
                && over.lookupAll(".record-line").size() > 0);
        List<Label> ol = new ArrayList<>();
        collect(over, Label.class, ol);
        check("game over shows 'New best time!' and 'New highest wave!'", ol.stream().anyMatch(l -> l.getText().contains("New best time!") && l.getText().contains("New highest wave!")));
        check("game over name box prefilled with profile name", ((TextField) over.lookupAll(".name-field").iterator().next()).getText().equals("Hero"));
        saveScene(scene, out + "/p7_gameover.png");
        find(over, "SAVE SCORE").fire();
        check("SAVE SCORE passes the name through", last.equals("save:Hero"));

        // weak game: no record banner
        Game g2 = new Game(sound);
        for (int i = 0; i < 40; i++) g2.update(DT, new Input());
        zombies(g2).clear();
        set(g2, "time", 10.0);
        g2.getPlayer().takeDamage(100);
        g2.update(DT, new Input());
        ui.showGameOver(g2, false);
        check("weak game shows 'BEST n' not the new-record banner", !hasText(over, "NEW PERSONAL BEST!"));

        Profile.resetForTests();
        Achievements.resetForTests();
        try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }
}
