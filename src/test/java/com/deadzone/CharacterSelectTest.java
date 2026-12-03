package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.prefs.Preferences;

/**
 * Phase 3: character selection (data, save, UI state, gameplay hookup, restart).
 * Own harness like the other suites: args = [outDir, mode]; mode "write"/"read" = restart check in two JVMs.
 */
public class CharacterSelectTest {

    static int pass = 0, fail = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    public static void main(String[] a) throws Exception {
        String out = a.length > 0 ? a[0] : "build/test-output";
        String mode = a.length > 1 ? a[1] : "all";
        if (System.getProperty("deadzone.test") == null) {
            System.out.println("FAIL  run with -Ddeadzone.test=1 (never touch the real save)");
            System.exit(2);
        }
        SaveBackup.setDirectoryForTests(Path.of(out, "charselect-backup-" + mode));
        if (mode.equals("write")) {
            deleteTree(Path.of(out, "charselect-backup-write"));
            CharacterProfile.resetForTests();
            System.out.println("WRITE selected=" + CharacterProfile.selectCharacter("ENGINEER"));
            return;
        }
        if (mode.equals("read")) {
            boolean ok = CharacterType.selected() == CharacterType.ENGINEER
                    && new Player(0, 0).getStats().equals(CharacterType.ENGINEER.stats())
                    && CharacterProfile.isMigrated();
            System.out.println((ok ? "PASS" : "FAIL") + "  after restart: Engineer is still selected and a new Player gets the Engineer stats (selected="
                    + CharacterType.selected() + ")");
            CharacterProfile.resetForTests();
            try { Preferences.userRoot().node("deadzone/test-sidescroller").removeNode(); } catch (Exception ignored) { }
            System.exit(ok ? 0 : 1);
        }
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { run(out); } catch (Throwable t) { t.printStackTrace(); fail++; }
            done.countDown();
        });
        done.await();
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }

    // ---------------- helpers ----------------
    static void deleteTree(Path p) throws Exception {
        if (!Files.exists(p)) return;
        try (var s = Files.walk(p)) { s.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); }
    }

    static Map<String, String> snapshot() throws Exception {
        Map<String, String> m = new TreeMap<>();
        for (String k : Settings.PREFS.keys()) m.put(k, Settings.PREFS.get(k, ""));
        return m;
    }

    static Map<String, String> withoutOwn(Map<String, String> all) {
        Map<String, String> m = new TreeMap<>(all);
        m.keySet().removeAll(CharacterProfile.OWN_KEYS);
        return m;
    }

    static void buttons(Node n, List<Button> out) {
        if (n instanceof Button b) out.add(b);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) buttons(c, out);
    }

    static <T extends Node> void collect(Node n, Class<T> type, List<T> out) {
        if (type.isInstance(n)) out.add(type.cast(n));
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collect(c, type, out);
    }

    static Button find(Node pane, String text) {
        List<Button> l = new ArrayList<>();
        buttons(pane, l);
        for (Button b : l) if (text.equals(b.getText())) return b;
        return null;
    }

    static List<Button> cards(Node pane) {
        List<Button> l = new ArrayList<>(), c = new ArrayList<>();
        buttons(pane, l);
        for (Button b : l) if (b.getStyleClass().contains("char-card")) c.add(b);
        return c;
    }

    static boolean hasText(Node pane, String text) {
        List<Label> l = new ArrayList<>();
        collect(pane, Label.class, l);
        return l.stream().anyMatch(x -> text.equals(x.getText()));
    }

    static boolean hasTextContaining(Node pane, String text) {
        List<Label> l = new ArrayList<>();
        collect(pane, Label.class, l);
        return l.stream().anyMatch(x -> x.getText() != null && x.getText().contains(text));
    }

    static int visibleCount(Ui ui) {
        int n = 0;
        for (Node p : ui.panes()) if (p.isVisible()) n++;
        return n;
    }

    static void saveScene(Scene scene, String file) throws Exception {
        WritableImage img = scene.snapshot(null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
        System.out.println("saved " + file);
    }

    static int helpLines(Node pane) {
        List<Label> l = new ArrayList<>();
        collect(pane, Label.class, l);
        return (int) l.stream().filter(x -> x.getStyleClass().contains("help-text")).count();
    }

    static Map<String, String> seeded() {
        Map<String, String> m = new TreeMap<>();
        for (String k : new String[]{"profile.name", "campaign.unlocked", "profile.bestScore"}) m.put(k, Settings.PREFS.get(k, "<none>"));
        return m;
    }

    static boolean clickBack(Node pane, Node menu, Ui ui) {
        find(pane, "BACK").fire();
        return menu.isVisible() && !pane.isVisible() && visibleCount(ui) == 1;
    }

    static String last = "";

    // ---------------- the tests ----------------
    static void run(String out) throws Exception {
        Ui.animations = false;
        new File(out).mkdirs();
        deleteTree(Path.of(out, "charselect-backup-all"));
        CharacterProfile.resetForTests();
        SoundManager sound = new SoundManager();
        sound.toggleMute();

        // ===== 1. data: four characters, all selectable from the start =====
        check("exactly four characters, in the agreed order", java.util.Arrays.toString(CharacterType.values()).equals("[SOLDIER, SCOUT, ENGINEER, MEDIC]")
                && CharacterProfile.CHARACTERS.equals(List.of("SOLDIER", "SCOUT", "ENGINEER", "MEDIC")));
        check("no selection saved: Soldier (existing players keep playing as before)", CharacterType.selected() == CharacterType.SOLDIER);
        check("each character has a label, role, description and at least one ability line", java.util.Arrays.stream(CharacterType.values())
                .allMatch(t -> !t.label().isBlank() && !t.role().isBlank() && !t.description().isBlank() && !t.abilityLines().isEmpty()));
        check("Soldier text says no bonuses", CharacterType.SOLDIER.abilityLines().equals(List.of("No bonuses - the original fighter")));
        check("ability lines come from the stats table (Scout)", CharacterType.SCOUT.abilityLines().equals(List.of("Move speed +8%", "Knockback taken -25%")));
        check("ability lines come from the stats table (Engineer)", CharacterType.ENGINEER.abilityLines().equals(List.of("Reload 20% faster", "Ammo from pickups +15%")));
        check("ability lines come from the stats table (Medic)", CharacterType.MEDIC.abilityLines().equals(
                List.of("Healing from health items +50%", "Regenerates 0.5 HP/s after 4s without damage (up to 60 HP)")));

        // ===== 2. saving a selection =====
        // an "existing player": old-style keys that must never change
        Settings.PREFS.put("profile.name", "Rafi");
        Settings.PREFS.putInt("campaign.unlocked", 3);
        Settings.PREFS.putInt("profile.bestScore", 4800);
        Map<String, String> oldKeys = withoutOwn(snapshot());
        Map<String, String> seed0 = seeded();

        check("confirming Soldier on an untouched save writes nothing (no backup, not migrated)",
                CharacterProfile.selectCharacter("SOLDIER") && !CharacterProfile.isMigrated() && snapshot().equals(oldKeys)
                        && !Files.exists(Path.of(out, "charselect-backup-all")));
        for (String id : CharacterProfile.CHARACTERS) {
            boolean ok = CharacterProfile.selectCharacter(id);
            check("select " + id + " (no unlock needed): saved and read back", ok && CharacterType.selected().name().equals(id)
                    && CharacterProfile.load().character().equals(id));
        }
        check("selecting changed no old key (profile, campaign, scores identical)", withoutOwn(snapshot()).equals(oldKeys));
        check("selecting left every cosmetic at its default", CharacterProfile.load().outfit().equals("default")
                && CharacterProfile.load().head().equals("none") && !CharacterProfile.load().backpack() && CharacterProfile.load().jacket() == -1);
        check("the first write made exactly one verified backup of the old save", Files.exists(Path.of(out, "charselect-backup-all"))
                && Files.list(Path.of(out, "charselect-backup-all")).filter(p -> p.toString().endsWith(".xml")).count() == 1);

        // ===== 3. invalid selections fall back to Soldier =====
        CharacterProfile.selectCharacter("MEDIC");
        Map<String, String> before = snapshot();
        for (String bad : new String[]{null, "", "BOSS", "medic", " MEDIC", "SOLDIER,MEDIC"}) {
            check("selectCharacter(" + (bad == null ? "null" : "'" + bad + "'") + ") refused, nothing written",
                    !CharacterProfile.selectCharacter(bad) && snapshot().equals(before) && CharacterType.selected() == CharacterType.MEDIC);
        }
        for (String corrupt : new String[]{"HACKER", "medic", "", "42", "MEDIC;SCOUT"}) {
            Settings.PREFS.put("char.selected", corrupt);
            check("corrupt saved value '" + corrupt + "' -> Soldier, game still works", CharacterType.selected() == CharacterType.SOLDIER
                    && new Player(0, 0).getStats().equals(CharacterStats.IDENTITY));
        }
        Settings.PREFS.put("char.selected", "ENGINEER");
        Settings.PREFS.remove("char.unlocked");                       // selected but not in the unlocked list (hand-edited / old build)
        check("selected but not unlocked -> safe fallback to Soldier", CharacterType.selected() == CharacterType.SOLDIER);
        check("selecting it again repairs the save (unlocked + selected)", CharacterProfile.selectCharacter("ENGINEER")
                && CharacterType.selected() == CharacterType.ENGINEER && CharacterProfile.unlockedCharacters().contains("ENGINEER"));
        Settings.PREFS.put("char.unlocked", "SOLDIER,FUTURE_HERO");
        check("selecting keeps unknown (future) unlocked ids", CharacterProfile.selectCharacter("SCOUT")
                && Settings.PREFS.get("char.unlocked", "").equals("SOLDIER,FUTURE_HERO,SCOUT"));

        // ===== 4. save failure: the choice is not applied, nothing is damaged =====
        CharacterProfile.resetForTests();
        Settings.PREFS.remove("schema.version");
        Path blocker = Path.of(out, "charselect-blocker.txt");
        Files.writeString(blocker, "a file, not a folder");
        SaveBackup.setDirectoryForTests(blocker.resolve("backups"));
        Map<String, String> beforeFail = snapshot();
        check("backup impossible -> selectCharacter returns false and writes nothing",
                !CharacterProfile.selectCharacter("MEDIC") && snapshot().equals(beforeFail) && CharacterType.selected() == CharacterType.SOLDIER);
        SaveBackup.setDirectoryForTests(Path.of(out, "charselect-backup-all"));

        // ===== 5. gameplay hookup: the saved character reaches Player / Game =====
        CharacterProfile.resetForTests();
        Game game = new Game(sound);
        check("new Game with no selection: Soldier stats = identity (original player)", game.getPlayer().getStats().equals(CharacterStats.IDENTITY));
        for (CharacterType t : CharacterType.values()) {
            CharacterProfile.selectCharacter(t.name());
            game.reset(Settings.Difficulty.NORMAL, 0);
            check(t + ": Game.reset() gives the player exactly the table's stats", game.getPlayer().getStats().equals(t.stats()));
            check(t + ": a brand-new Player gets them too", new Player(0, 0).getStats().equals(t.stats()));
        }
        CharacterProfile.selectCharacter("SOLDIER");
        game.reset(Settings.Difficulty.NORMAL, 0);
        Player soldier = game.getPlayer();
        check("Soldier baseline: heal 20, ammo 14, reload scale 1.0, no regen",
                soldier.scaledHeal(20) == 20 && soldier.scaledAmmo(14) == 14 && !soldier.getStats().hasRegen() && soldier.getStats().reloadTimeMult() == 1.0);
        CharacterProfile.selectCharacter("SCOUT");
        game.reset(Settings.Difficulty.NORMAL, 0);
        check("Scout: speed 1.08, knockback 0.75, nothing else changed",
                game.getPlayer().getStats().speedMult() == 1.08 && game.getPlayer().getStats().knockbackMult() == 0.75
                        && game.getPlayer().scaledHeal(20) == 20 && game.getPlayer().scaledAmmo(14) == 14);
        CharacterProfile.selectCharacter("ENGINEER");
        game.reset(Settings.Difficulty.NORMAL, 0);
        check("Engineer: reload x0.80, ammo pickups +15% (14 -> 16)", game.getPlayer().getStats().reloadTimeMult() == 0.80 && game.getPlayer().scaledAmmo(14) == 16
                && game.getPlayer().scaledHeal(20) == 20);
        CharacterProfile.selectCharacter("MEDIC");
        game.reset(Settings.Difficulty.NORMAL, 0);
        check("Medic: heal +50% (20 -> 30), regen 0.5 HP/s after 4 s up to 60", game.getPlayer().scaledHeal(20) == 30
                && game.getPlayer().getStats().regenPerSecond() == 0.5 && game.getPlayer().getStats().regenDelaySeconds() == 4.0
                && game.getPlayer().getStats().regenCapHp() == 60);
        check("changing character did not touch old saves", seeded().equals(seed0));

        // ===== 6. the screen =====
        CharacterProfile.resetForTests();
        Ui ui = new Ui(new Ui.Actions() {
            public void start() { last = "start"; }
            public void resume() { last = "resume"; }
            public void toMenu() { last = "toMenu"; }
            public void quit() { last = "quit"; }
            public void saveScore(String name) { last = "save:" + name; }
        }, sound);
        StackPane root = new StackPane(new Canvas(Config.WIDTH, Config.HEIGHT));
        root.getChildren().addAll(ui.panes());
        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);

        ui.showMenu();
        Node menu = ui.panes().get(0);
        Node charPane = ui.panes().get(12);
        Node profile = ui.panes().get(7);
        List<Button> mb = new ArrayList<>();
        buttons(menu, mb);
        check("main menu is NOT changed: still the same 8 buttons, no CHARACTER button", mb.size() == 8 && find(menu, "CHARACTER") == null);
        find(menu, "PLAYER PROFILE").fire();
        Button open = find(profile, "CHARACTER");
        check("PLAYER PROFILE has a CHARACTER button (the only navigation entry)", profile.isVisible() && open != null);
        root.applyCss();
        root.layout();
        Node menuCard = ((Parent) menu).getChildrenUnmodifiable().get(0);
        check("profile screen with the extra button fits the 540 px window", ((Parent) profile).getChildrenUnmodifiable().get(0).getLayoutBounds().getHeight() <= Config.HEIGHT && menuCard != null);
        saveScene(scene, out + "/p8_profile.png");

        open.fire();
        root.applyCss();
        root.layout();
        check("CHARACTER opens the selection screen, only that screen is visible", charPane.isVisible() && !profile.isVisible() && visibleCount(ui) == 1);
        List<Button> cs = cards(charPane);
        check("four character cards, in order", cs.size() == 4);
        List<ImageView> portraits = new ArrayList<>();
        collect(charPane, ImageView.class, portraits);
        check("every card shows the existing 16x24 player sprite frame, unsmoothed, 48x72",
                portraits.size() == 4 && portraits.stream().allMatch(p -> p.getViewport().getWidth() == 16 && p.getViewport().getHeight() == 24
                        && !p.isSmooth() && p.getFitWidth() == 48 && p.getFitHeight() == 72 && p.getImage().getWidth() == 96 && p.getImage().getHeight() == 24));
        check("no save yet: Soldier card is the active one and is previewed", cs.get(0).getStyleClass().contains("char-active")
                && cs.get(0).getStyleClass().contains("char-preview") && hasText(charPane, "SOLDIER  (SELECTED)"));
        check("confirm button shows SELECTED (disabled) for the active character", find(charPane, "SELECTED") != null && find(charPane, "SELECTED").isDisable());
        check("Soldier description shown", hasText(charPane, CharacterType.SOLDIER.description()) && hasText(charPane, "No bonuses - the original fighter"));
        double cardsH = ((Parent) charPane).getChildrenUnmodifiable().get(0).getLayoutBounds().getHeight();
        check("selection screen fits the 540 px window (height " + (int) cardsH + ")", cardsH <= Config.HEIGHT);
        saveScene(scene, out + "/p8_character_soldier.png");

        cs.get(3).fire();                                              // click Medic = preview only
        check("clicking a card only previews: name, description and abilities change", hasText(charPane, "MEDIC")
                && hasText(charPane, CharacterType.MEDIC.description()) && hasText(charPane, "Healing from health items +50%"));
        check("preview did not save anything", CharacterType.selected() == CharacterType.SOLDIER && !CharacterProfile.isMigrated());
        check("Medic card highlighted as preview, Soldier still marked active", cs.get(3).getStyleClass().contains("char-preview")
                && !cs.get(0).getStyleClass().contains("char-preview") && cs.get(0).getStyleClass().contains("char-active"));
        Button select = find(charPane, "SELECT");
        check("SELECT is enabled for a different character", select != null && !select.isDisable());
        saveScene(scene, out + "/p8_character_medic_preview.png");

        select.fire();
        check("SELECT saves Medic through CharacterProfile", CharacterType.selected() == CharacterType.MEDIC
                && CharacterProfile.load().character().equals("MEDIC"));
        check("screen confirms it and marks Medic active", hasTextContaining(charPane, "MEDIC will be used in your next game")
                && cs.get(3).getStyleClass().contains("char-active") && !cs.get(0).getStyleClass().contains("char-active")
                && find(charPane, "SELECTED") != null && find(charPane, "SELECTED").isDisable());
        check("old saves unchanged by the screen too", seeded().equals(seed0));
        saveScene(scene, out + "/p8_character_medic_selected.png");

        cs.get(1).fire();                                              // preview Scout, then leave without confirming
        find(charPane, "BACK").fire();
        check("BACK returns to the profile screen (one screen visible); its BACK reaches the menu", profile.isVisible() && !charPane.isVisible() && visibleCount(ui) == 1 && clickBack(profile, menu, ui));
        open.fire();
        check("leaving without SELECT keeps the saved Medic", CharacterType.selected() == CharacterType.MEDIC);

        check("reopening starts from the saved character (Medic previewed and active)", cs.get(3).getStyleClass().contains("char-preview")
                && cs.get(3).getStyleClass().contains("char-active") && !cs.get(1).getStyleClass().contains("char-preview"));
        check("no duplicated cards or ability lines after reopening", cards(charPane).size() == 4
                && helpLines(charPane) == CharacterType.MEDIC.abilityLines().size());
        Map<String, String> s0 = snapshot();
        find(charPane, "SELECTED").fire();                             // disabled button: nothing happens
        check("a disabled SELECTED button cannot re-save", snapshot().equals(s0));
        // each real click handled once: Scout via card then SELECT, exactly one change
        cs.get(1).fire();
        find(charPane, "SELECT").fire();
        check("Scout selected once and applied", CharacterType.selected() == CharacterType.SCOUT);
        find(charPane, "BACK").fire();

        // the choice reaches a game started from the menu
        game.reset(Settings.Difficulty.NORMAL, 0);
        check("a game started afterwards uses the chosen character", game.getPlayer().getStats().equals(CharacterType.SCOUT.stats()));
        check("other screens unaffected: instructions & profile still reachable", find(menu, "PLAYER PROFILE") != null && find(menu, "INSTRUCTIONS") != null
                && find(menu, "START GAME") != null && find(menu, "CAMPAIGN") != null);
        find(menu, "START GAME").fire();
        check("START GAME still starts as before", last.equals("start"));

        // ===== 7. source guard: no duplicate ability maths in the screen / Player =====
        String ui_src = Files.readString(Path.of("src/main/java/com/deadzone/Ui.java"));
        check("Ui has no hard-coded ability numbers for characters", !ui_src.contains("1.08") && !ui_src.contains("Move speed") && !ui_src.contains("Healing from"));

        CharacterProfile.resetForTests();
        for (String k : new String[]{"profile.name", "campaign.unlocked", "profile.bestScore"}) Settings.PREFS.remove(k);
    }
}
