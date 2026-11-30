package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.media.MediaPlayer;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/** Tests for the audit fixes: emergency crates, pause/mute audio, per-difficulty leaderboards. */
public class FixesTest {

    static int pass = 0, fail = 0, skipped = 0;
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
    @SuppressWarnings("unchecked") static List<LootBox> boxes(Game g) throws Exception { return (List<LootBox>) get(g, "boxes"); }
    @SuppressWarnings("unchecked") static List<Zombie> zombies(Game g) throws Exception { return (List<Zombie>) get(g, "zombies"); }
    @SuppressWarnings("unchecked") static List<Pickup> pickups(Game g) throws Exception { return (List<Pickup>) get(g, "pickups"); }

    static void fx(Runnable r) throws Exception {
        CountDownLatch l = new CountDownLatch(1);
        Platform.runLater(() -> { try { r.run(); } finally { l.countDown(); } });
        l.await();
    }

    public static void main(String[] a) throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        try { run(); } catch (Throwable t) { t.printStackTrace(); fail++; }
        System.out.println("RESULT pass=" + pass + " fail=" + fail + (skipped > 0 ? " skipped=" + skipped : ""));
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }

    static long emergencyCount(Game g) throws Exception {
        return boxes(g).stream().filter(b -> b.isEmergency() && !b.isOpened()).count();
    }

    static void run() throws Exception {
        final Object[] holder = new Object[1];
        fx(() -> {
            try {
                emergency();
                leaderboard();
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        audio();
        Profile.resetForTests();
        Achievements.resetForTests();
        try { java.util.prefs.Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
    }

    // ================================================== Task 1
    static Game freshGame(SoundManager s) throws Exception {
        Game g = new Game(s);
        Input in = new Input();
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 1e9);
        return g;
    }

    static void drain(Game g) throws Exception {
        Player p = g.getPlayer();
        while (p.getWeapon().getMag() > 0) p.getWeapon().consumeOne();
        ((AmmoPool) get(p, "ammo")).clear();
        pickups(g).clear();
    }

    static void emergency() throws Exception {
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Input in = new Input();
        Game g = freshGame(sound);
        Player p = g.getPlayer();
        boxes(g).clear();
        drain(g);

        for (int i = 0; i < (int) (21 * 60); i++) { g.update(DT, in); }
        check("no emergency crate before the 22 s timer (21 s)", emergencyCount(g) == 0);
        for (int i = 0; i < 2 * 60; i++) { g.update(DT, in); }
        check("emergency crate appears after ~22 s without ammo", emergencyCount(g) == 1);
        for (int i = 0; i < 100 * 60; i++) { g.update(DT, in); }
        check("100 more seconds, crate unopened: still exactly ONE emergency crate (no duplicates)", emergencyCount(g) == 1 && boxes(g).stream().filter(LootBox::isEmergency).count() == 1);

        // open it -> ammo pickups drop and the player recovers
        LootBox crate = boxes(g).get(0);
        p.reset(crate.getCenterX() - 15, Level.GROUND_Y - Player.HEIGHT);
        drain(g);
        for (int i = 0; i < 10; i++) g.update(DT, in);
        in.press(javafx.scene.input.KeyCode.E);
        g.update(DT, in);
        in.release(javafx.scene.input.KeyCode.E);
        check("crate can be opened and drops ammo", crate.isOpened() && pickups(g).stream().anyMatch(k -> k.getKind().isAmmo()));
        for (int i = 0; i < 120 && p.totalAmmo() == 0; i++) {
            for (Pickup k : new ArrayList<>(pickups(g))) { k.update(DT, null == null ? (Level) get(g, "level") : null); }
            g.update(DT, in);
        }
        check("player recovered ammo after the emergency crate", p.totalAmmo() > 0);

        // exhaust again -> after the opened crate, a NEW one can appear
        drain(g);
        for (int i = 0; i < 23 * 60; i++) g.update(DT, in);
        check("after opening, running dry again spawns a fresh emergency crate", emergencyCount(g) == 1 && boxes(g).stream().filter(LootBox::isEmergency).count() <= 2);

        // regular unopened boxes don't block recovery; cap respected
        Game g2 = freshGame(sound);
        boxes(g2).clear();
        for (int i = 0; i < Config.MAX_BOXES; i++) boxes(g2).add(new LootBox(LootBox.Kind.AMMO_CRATE, 300 + i * 600, Level.GROUND_Y));
        drain(g2);
        for (int i = 0; i < 23 * 60; i++) g2.update(DT, in);
        check("at the MAX_BOXES cap an emergency crate still appears", emergencyCount(g2) == 1);
        check("loot box count never exceeds MAX_BOXES (" + boxes(g2).size() + ")", boxes(g2).size() <= Config.MAX_BOXES);
        for (int i = 0; i < 80 * 60; i++) g2.update(DT, in);
        check("cap + long wait: still one emergency crate, still within the cap", emergencyCount(g2) == 1 && boxes(g2).size() <= Config.MAX_BOXES);

        // opened boxes at the cap are cleared to make room
        Game g3 = freshGame(sound);
        boxes(g3).clear();
        for (int i = 0; i < Config.MAX_BOXES; i++) {
            LootBox b = new LootBox(LootBox.Kind.AMMO_CRATE, 300 + i * 600, Level.GROUND_Y);
            b.open();
            boxes(g3).add(b);
        }
        drain(g3);
        for (int i = 0; i < 23 * 60; i++) g3.update(DT, in);
        check("full list of opened boxes: emergency crate fits and total stays <= cap", emergencyCount(g3) == 1 && boxes(g3).size() <= Config.MAX_BOXES);

        // ammo on the field or in hand: no emergency crate
        Game g4 = freshGame(sound);
        boxes(g4).clear();
        for (int i = 0; i < 40 * 60; i++) g4.update(DT, in);
        check("player has ammo: no emergency crate", emergencyCount(g4) == 0);
    }

    // ================================================== Task 3
    static void leaderboard() throws Exception {
        Profile.resetForTests();
        Settings.Difficulty keep = Settings.getDifficulty();
        for (Settings.Difficulty d : Settings.Difficulty.values()) {
            Settings.PREFS.remove("leaderboard." + d.name().toLowerCase());
        }
        Settings.PREFS.remove("leaderboard");

        Leaderboard.add(Settings.Difficulty.EASY, new Leaderboard.Entry("E1", 500, 60, 5, 2, 1));
        Leaderboard.add(Settings.Difficulty.HARD, new Leaderboard.Entry("H1", 900, 60, 5, 2, 2));
        Leaderboard.add(Settings.Difficulty.NORMAL, new Leaderboard.Entry("N1", 700, 60, 5, 2, 3));
        check("each difficulty keeps its own board",
                Leaderboard.load(Settings.Difficulty.EASY).size() == 1 && Leaderboard.load(Settings.Difficulty.EASY).get(0).name().equals("E1")
                        && Leaderboard.load(Settings.Difficulty.NORMAL).get(0).name().equals("N1")
                        && Leaderboard.load(Settings.Difficulty.HARD).get(0).name().equals("H1"));
        check("a score on Hard doesn't appear on Easy/Normal", Leaderboard.bestScore(Settings.Difficulty.EASY) == 500 && Leaderboard.bestScore(Settings.Difficulty.NORMAL) == 700);
        check("qualification is per board (400 is #2 on Easy, #2 on Normal)",
                Leaderboard.rankFor(Settings.Difficulty.EASY, 400) == 2 && Leaderboard.rankFor(Settings.Difficulty.HARD, 1000) == 1);

        for (Settings.Difficulty d : Settings.Difficulty.values()) {
            for (int i = 0; i < 14; i++) Leaderboard.add(d, new Leaderboard.Entry(d.name() + i, 1000 + i * 10, 60, 5, 2, 100 + i));
        }
        boolean ten = true, sorted = true;
        for (Settings.Difficulty d : Settings.Difficulty.values()) {
            List<Leaderboard.Entry> l = Leaderboard.load(d);
            if (l.size() != 10) ten = false;
            for (int i = 1; i < l.size(); i++) if (l.get(i - 1).score() < l.get(i).score()) sorted = false;
        }
        check("every board keeps exactly the top 10", ten);
        check("every board is sorted highest score first", sorted);

        // legacy data migration
        for (Settings.Difficulty d : Settings.Difficulty.values()) Settings.PREFS.remove("leaderboard." + d.name().toLowerCase());
        Settings.PREFS.put("leaderboard", "OldA;3000;120;40;5\nbroken line\nOldB;2000;90;20;3;777\nbad;x;1;1;1\n");
        List<Leaderboard.Entry> normal = Leaderboard.load(Settings.Difficulty.NORMAL);
        check("legacy single leaderboard is kept: moved into Normal", normal.size() == 2 && normal.get(0).name().equals("OldA") && normal.get(1).name().equals("OldB") && normal.get(1).when() == 777);
        check("legacy data not duplicated into Easy/Hard", Leaderboard.load(Settings.Difficulty.EASY).isEmpty() && Leaderboard.load(Settings.Difficulty.HARD).isEmpty());
        check("legacy key removed after migration (runs only once)", Settings.PREFS.get("leaderboard", null) == null);
        Leaderboard.load(Settings.Difficulty.NORMAL);
        check("loading again doesn't duplicate migrated scores", Leaderboard.load(Settings.Difficulty.NORMAL).size() == 2);

        // legacy + existing normal entries merge, capped at 10
        for (int i = 0; i < 9; i++) Leaderboard.add(Settings.Difficulty.NORMAL, new Leaderboard.Entry("X" + i, 100 + i, 60, 1, 1, 50 + i));
        Settings.PREFS.put("leaderboard", "Late;5000;10;1;1\nLate2;50;10;1;1\n");
        List<Leaderboard.Entry> merged = Leaderboard.load(Settings.Difficulty.NORMAL);
        check("migration merges with an existing Normal board and keeps the top 10", merged.size() == 10 && merged.get(0).name().equals("Late"));

        Leaderboard.add(Settings.Difficulty.HARD, new Leaderboard.Entry("HH", 4321, 60, 1, 1, 1));
        // default (no-arg) API follows the selected difficulty
        Settings.setDifficulty(Settings.Difficulty.HARD);
        check("no-arg API uses the currently selected difficulty", Leaderboard.load().get(0).score() == 4321 && Leaderboard.load(Settings.Difficulty.NORMAL).get(0).score() != 4321);

        // game flow: score saved to the difficulty the game was PLAYED on
        for (Settings.Difficulty d : Settings.Difficulty.values()) Settings.PREFS.remove("leaderboard." + d.name().toLowerCase());
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        Game g = new Game(sound);
        g.reset(Settings.Difficulty.EASY, 0);
        check("game remembers the difficulty it was started with", g.getDifficulty() == Settings.Difficulty.EASY);
        Settings.setDifficulty(Settings.Difficulty.HARD);          // setting changed after the game started
        Leaderboard.add(g.getDifficulty(), new Leaderboard.Entry("Ez", 123, 30, 3, 2));
        check("score goes to the board of the game's difficulty, not the current setting",
                Leaderboard.load(Settings.Difficulty.EASY).size() == 1 && Leaderboard.load(Settings.Difficulty.HARD).isEmpty());
        check("Profile rank uses the record's difficulty",
                Profile.recordGame(new Profile.GameRecord("Ez", 999, 30, 3, 2, 5, "Easy")).leaderboardRank() == 1
                        && Profile.recordGame(new Profile.GameRecord("Ez", 999, 30, 3, 2, 6, "Hard")).leaderboardRank() == 1);

        // UI: tabs
        Ui.animations = false;
        Ui ui = new Ui(new Ui.Actions() {
            public void start() { }
            public void resume() { }
            public void toMenu() { }
            public void quit() { }
            public void saveScore(String n) { }
        }, sound);
        StackPane root = new StackPane();
        root.getChildren().addAll(ui.panes());
        new Scene(root, Config.WIDTH, Config.HEIGHT).getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        Leaderboard.add(Settings.Difficulty.NORMAL, new Leaderboard.Entry("NormalGuy", 800, 60, 5, 2, 9));
        Leaderboard.add(Settings.Difficulty.HARD, new Leaderboard.Entry("HardGuy", 1500, 60, 5, 2, 10));
        Settings.setDifficulty(Settings.Difficulty.NORMAL);
        List<Button> menuBtns = new ArrayList<>();
        buttons(ui.panes().get(0), menuBtns);
        find(menuBtns, "LEADERBOARD").fire();
        Node lb = ui.panes().get(3);
        check("leaderboard opens on the selected difficulty (Normal)", hasText(lb, "NormalGuy") && !hasText(lb, "HardGuy") && !hasText(lb, "Ez"));
        List<Button> tabs = new ArrayList<>();
        buttons(lb, tabs);
        check("three difficulty tabs present", find(tabs, "EASY") != null && find(tabs, "NORMAL") != null && find(tabs, "HARD") != null);
        check("selected tab is highlighted", find(tabs, "NORMAL").getStyleClass().contains("tab-selected") && !find(tabs, "HARD").getStyleClass().contains("tab-selected"));
        find(tabs, "HARD").fire();
        check("HARD tab shows only the Hard board", hasText(lb, "HardGuy") && !hasText(lb, "NormalGuy") && find(tabs, "HARD").getStyleClass().contains("tab-selected"));
        find(tabs, "EASY").fire();
        check("EASY tab shows only the Easy board", hasText(lb, "Ez") && !hasText(lb, "HardGuy"));
        Settings.PREFS.remove("leaderboard.hard");
        find(tabs, "HARD").fire();
        check("empty board shows the 'no scores' message", hasText(lb, "No scores yet. Survive to be the first!"));
        find(tabs, "NORMAL").fire();
        List<Button> back = new ArrayList<>();
        buttons(lb, back);
        find(back, "BACK").fire();
        check("BACK still returns to the menu", ui.panes().get(0).isVisible());

        Settings.setDifficulty(keep);
        for (Settings.Difficulty d : Settings.Difficulty.values()) Settings.PREFS.remove("leaderboard." + d.name().toLowerCase());
    }

    // ================================================== Task 2 (needs real MediaPlayers; runs off the FX thread so statuses update)
    static void audio() throws Exception {
        SoundManager[] sm = new SoundManager[1];
        fx(() -> sm[0] = new SoundManager());
        SoundManager s = sm[0];
        @SuppressWarnings("unchecked")
        Map<SoundManager.Track, MediaPlayer> players = (Map<SoundManager.Track, MediaPlayer>) get(s, "players");

        fx(() -> s.playTrack(SoundManager.Track.GAME, 0.05));
        Thread.sleep(1500);
        if (status(players, SoundManager.Track.GAME) != MediaPlayer.Status.PLAYING) {
            System.out.println("SKIP  audio tests: no usable audio device (status=" + status(players, SoundManager.Track.GAME) + ")");
            skipped++;
            return;
        }
        check("game music is playing", playing(players, SoundManager.Track.GAME));

        fx(s::pauseMusic);
        Thread.sleep(400);
        check("pause: music is paused (nothing playing)", nonePlaying(players));

        fx(s::toggleMute);                     // mute while paused
        Thread.sleep(300);
        check("mute while paused: still nothing playing", nonePlaying(players) && s.isMuted());
        fx(s::toggleMute);                     // unmute while paused
        Thread.sleep(500);
        check("unmute while paused: music must NOT start", nonePlaying(players) && !s.isMuted());

        fx(s::playMusic);                      // resume gameplay
        Thread.sleep(800);
        check("resume: the same track plays again", playing(players, SoundManager.Track.GAME) && s.getCurrentTrack() == SoundManager.Track.GAME);

        // pause in the middle of a crossfade (game -> boss): the fading-out track must also stop
        fx(() -> s.playTrack(SoundManager.Track.BOSS, 1.5));
        Thread.sleep(300);
        fx(s::pauseMusic);
        Thread.sleep(400);
        check("pause during a crossfade: BOTH tracks are paused", nonePlaying(players));
        Thread.sleep(2000);
        check("...and the old track does not restart by itself", nonePlaying(players));
        fx(s::playMusic);
        Thread.sleep(800);
        check("resume after crossfade-pause: only the new (boss) track plays",
                playing(players, SoundManager.Track.BOSS) && !playing(players, SoundManager.Track.GAME));

        // mute during a crossfade
        fx(() -> s.playTrack(SoundManager.Track.GAME, 1.5));
        Thread.sleep(300);
        fx(s::toggleMute);
        Thread.sleep(400);
        check("mute during a crossfade silences every track", nonePlaying(players));
        fx(s::toggleMute);
        Thread.sleep(800);
        check("unmute (not paused) resumes only the current track", playing(players, SoundManager.Track.GAME) && !playing(players, SoundManager.Track.BOSS));

        // volume untouched by pause/mute
        fx(() -> s.setMusicVolume(0.35));
        fx(s::pauseMusic);
        fx(s::toggleMute);
        fx(s::toggleMute);
        fx(s::playMusic);
        check("music volume setting survives pause / mute / resume", Math.abs(s.getMusicVolume() - 0.35) < 1e-9 && Math.abs(Settings.getMusicVolume() - 0.35) < 1e-9);

        // back to the main menu: game music stops, menu music plays
        fx(() -> {
            s.stopMusic();
            s.playTrack(SoundManager.Track.MENU, 0.05);
        });
        Thread.sleep(1200);
        check("main menu: game/boss music stopped, only menu music plays",
                playing(players, SoundManager.Track.MENU) && !playing(players, SoundManager.Track.GAME) && !playing(players, SoundManager.Track.BOSS));
        fx(s::stopMusic);
        Thread.sleep(300);
        check("stopMusic stops everything", nonePlaying(players));
    }

    static MediaPlayer.Status status(Map<SoundManager.Track, MediaPlayer> players, SoundManager.Track t) throws Exception {
        MediaPlayer.Status[] r = new MediaPlayer.Status[1];
        fx(() -> r[0] = players.get(t).getStatus());
        return r[0];
    }

    static boolean playing(Map<SoundManager.Track, MediaPlayer> players, SoundManager.Track t) throws Exception {
        return status(players, t) == MediaPlayer.Status.PLAYING;
    }

    static boolean nonePlaying(Map<SoundManager.Track, MediaPlayer> players) throws Exception {
        for (SoundManager.Track t : SoundManager.Track.values()) {
            if (playing(players, t)) return false;
        }
        return true;
    }

    // ---------------- UI helpers
    static void buttons(Node n, List<Button> out) {
        if (n instanceof Button b) out.add(b);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) buttons(c, out);
    }
    static Button find(List<Button> list, String text) {
        for (Button b : list) if (b.getText().equals(text)) return b;
        return null;
    }
    static boolean hasText(Node root, String text) {
        List<Label> labs = new ArrayList<>();
        collect(root, labs);
        return labs.stream().anyMatch(l -> l.getText().equals(text));
    }
    static void collect(Node n, List<Label> out) {
        if (n instanceof Label l) out.add(l);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collect(c, out);
    }
}
