package com.deadzone;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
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

/** Phase 4: cosmetics (palette swap + pixel overlays), selectLoadout save, customize screen, restart. */
public class CosmeticsTest {

    static int pass = 0, fail = 0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static CharacterProfile.Loadout L(String ch, String o, String h, String f, boolean b, boolean g, int j, int p, int a) {
        return new CharacterProfile.Loadout(ch, o, h, f, b, g, j, p, a);
    }

    static final CharacterProfile.Loadout FANCY = L("MEDIC", "tactical", "helmet", "glasses", true, true, 4, 6, 5);

    static void deleteTree(Path p) throws Exception {
        if (!Files.exists(p)) return;
        try (var s = Files.walk(p)) { s.sorted(Comparator.reverseOrder()).forEach(x -> x.toFile().delete()); }
    }

    public static void main(String[] a) throws Exception {
        String out = a.length > 0 ? a[0] : "build/test-output";
        String mode = a.length > 1 ? a[1] : "all";
        if (System.getProperty("deadzone.test") == null) { System.out.println("FAIL  run with -Ddeadzone.test=1"); System.exit(2); }
        SaveBackup.setDirectoryForTests(Path.of(out, "cosmetics-backup-" + mode));
        if (mode.equals("write")) {
            deleteTree(Path.of(out, "cosmetics-backup-write"));
            CharacterProfile.resetForTests();
            System.out.println("WRITE selected=" + CharacterProfile.selectLoadout(FANCY));
            return;
        }
        if (mode.equals("read")) {
            boolean ok = CharacterProfile.load().equals(FANCY) && new Player(0, 0).getLook().equals(FANCY)
                    && new Player(0, 0).getStats().equals(CharacterType.MEDIC.stats());
            System.out.println((ok ? "PASS" : "FAIL") + "  after restart: the whole look and the character are restored and given to a new Player");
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

    static boolean samePixels(Image x, Image y, int rowFrom, int rowTo) {
        PixelReader a = x.getPixelReader(), b = y.getPixelReader();
        for (int yy = rowFrom; yy <= rowTo; yy++)
            for (int xx = 0; xx < (int) x.getWidth(); xx++)
                if (a.getArgb(xx, yy) != b.getArgb(xx, yy)) return false;
        return true;
    }

    static List<Button> buttons(Node n) {
        List<Button> l = new ArrayList<>();
        collectButtons(n, l);
        return l;
    }
    static void collectButtons(Node n, List<Button> out) {
        if (n instanceof Button b) out.add(b);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collectButtons(c, out);
    }
    static Button find(Node pane, String starts) {
        if (starts.equals("BACK ")) { for (Button b : buttons(pane)) if ("BACK".equals(b.getText())) return b; }
        for (Button b : buttons(pane)) if (b.getText() != null && b.getText().startsWith(starts)) return b;
        return null;
    }
    static int visible(Ui ui) {
        int n = 0;
        for (Node p : ui.panes()) if (p.isVisible()) n++;
        return n;
    }
    static void saveScene(Scene scene, String file) throws Exception {
        WritableImage img = scene.snapshot(null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage((int) img.getWidth(), (int) img.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < bi.getHeight(); y++) for (int x = 0; x < bi.getWidth(); x++) bi.setRGB(x, y, img.getPixelReader().getArgb(x, y));
        javax.imageio.ImageIO.write(bi, "png", new File(file));
    }

    static void run(String out) throws Exception {
        Ui.animations = false;
        new File(out).mkdirs();
        deleteTree(Path.of(out, "cosmetics-backup-all"));
        CharacterProfile.resetForTests();
        SoundManager sound = new SoundManager();
        sound.toggleMute();
        CharacterProfile.Loadout def = CharacterProfile.Loadout.defaults();
        Image base = Assets.image("player.png");
        PixelReader br = base.getPixelReader();

        // ===== 1. default look is the untouched original =====
        check("default loadout: Cosmetics.sheet() IS the original player.png (identical object)", Cosmetics.sheet(def) == base && Cosmetics.isDefault(def));
        check("default loadout: arm sprites are the original objects", Cosmetics.arm("arm_pistol.png", def) == Assets.image("arm_pistol.png")
                && Cosmetics.arm("arm_rifle.png", def) == Assets.image("arm_rifle.png"));
        check("null loadout is treated as default", Cosmetics.sheet(null) == base);

        // ===== 2. palette swap only =====
        CharacterProfile.Loadout colors = L("SOLDIER", "default", "none", "none", false, false, 4, 6, 5);
        Image cs = Cosmetics.sheet(colors);
        PixelReader cr = cs.getPixelReader();
        check("baked sheet keeps the size 96x24 (6 frames of 16x24)", cs.getWidth() == 96 && cs.getHeight() == 24);
        int jacketPx = 0, pantsPx = 0, accentPx = 0, wrongSwap = 0, alphaDiff = 0, otherDiff = 0;
        for (int y = 0; y < 24; y++) for (int x = 0; x < 96; x++) {
            int o = br.getArgb(x, y), c = cr.getArgb(x, y);
            if ((o >>> 24) != (c >>> 24)) alphaDiff++;
            int rgb = o & 0xffffff;
            if ((o >>> 24) == 0) continue;
            if (rgb == 0x4a6a4a) { if ((c & 0xffffff) == Cosmetics.COLORS[4]) jacketPx++; else wrongSwap++; }
            else if (rgb == 0x3b4a6b) { if ((c & 0xffffff) == Cosmetics.COLORS[6]) pantsPx++; else wrongSwap++; }
            else if (rgb == 0xbe2828) { if ((c & 0xffffff) == Cosmetics.COLORS[5]) accentPx++; else wrongSwap++; }
            else if (rgb != 0x344e37 && rgb != 0x28324e && o != c) otherDiff++;
        }
        check("colours: jacket, pants and accent pixels were recoloured (" + jacketPx + "/" + pantsPx + "/" + accentPx + ")", jacketPx > 0 && pantsPx > 0 && accentPx > 0 && wrongSwap == 0);
        check("colours: transparency (silhouette/hitbox look) identical, skin/outline/hair untouched", alphaDiff == 0 && otherDiff == 0);

        // ===== 3. overlays stay on their rows; head items fit every frame =====
        Image capSheet = Cosmetics.sheet(L("SOLDIER", "default", "cap", "none", false, false, -1, -1, -1));
        check("head item changes only the head rows (rows 10-23 identical to the original)", samePixels(base, capSheet, 10, 23) && !samePixels(base, capSheet, 0, 6));
        Image maskSheet = Cosmetics.sheet(L("SOLDIER", "default", "none", "mask", false, false, -1, -1, -1));
        check("face item changes only the face rows", samePixels(base, maskSheet, 10, 23) && !samePixels(base, maskSheet, 5, 9));
        Image glasses = Cosmetics.sheet(L("SOLDIER", "default", "none", "glasses", false, false, -1, -1, -1));
        boolean allFrames = true;
        PixelReader gr = glasses.getPixelReader();
        for (int f = 0; f < 6; f++) {
            int dy = 99;
            for (int y = 0; y < 24 && dy == 99; y++) for (int x = 0; x < 16; x++)
                if ((br.getArgb(f * 16 + x, y) & 0xffffff) == 0xe0ac80 && (br.getArgb(f * 16 + x, y) >>> 24) != 0) { dy = y - 4; break; }
            if ((gr.getArgb(f * 16 + 9, 5 + dy) & 0xffffff) != 0x6fb0d0) allFrames = false;
        }
        check("glasses land on the eyes in all 6 frames (head bob compensated)", allFrames);
        Image pack = Cosmetics.sheet(L("SOLDIER", "default", "none", "none", true, false, -1, -1, -1));
        boolean packOnlyEmpty = true;
        for (int y = 0; y < 24; y++) for (int x = 0; x < 96; x++)
            if ((br.getArgb(x, y) >>> 24) != 0 && br.getArgb(x, y) != pack.getPixelReader().getArgb(x, y)) packOnlyEmpty = false;
        check("backpack only fills empty pixels behind the body (never overwrites the sprite)", packOnlyEmpty && !samePixels(base, pack, 8, 16));

        // ===== 4. every combination bakes; cache works =====
        int combos = 0;
        boolean fine = true;
        try {
            for (String o : CharacterProfile.OUTFITS) for (String h : CharacterProfile.HEADWEAR) for (String f : CharacterProfile.FACE)
                for (boolean b : new boolean[]{false, true}) for (boolean g : new boolean[]{false, true}) {
                    Image im = Cosmetics.sheet(L("SOLDIER", o, h, f, b, g, combos % 9 - 1, (combos + 3) % 9 - 1, (combos + 5) % 9 - 1));
                    if (im.getWidth() != 96 || im.getHeight() != 24) fine = false;
                    combos++;
                }
        } catch (Throwable t) { t.printStackTrace(); fine = false; }
        check("all " + combos + " outfit/head/face/backpack/gloves combinations bake to valid 96x24 sheets", fine && combos == 256);
        check("same loadout returns the cached image", Cosmetics.sheet(FANCY) == Cosmetics.sheet(FANCY));
        check("outfit presets differ from each other and from the default",
                Cosmetics.outfitJacket("military") != Cosmetics.outfitJacket("tactical") && Cosmetics.outfitJacket("survivor") != 0x4a6a4a);

        // ===== 5. arms =====
        Image gArm = Cosmetics.arm("arm_pistol.png", L("SOLDIER", "default", "none", "none", false, true, -1, -1, -1));
        Image oArm = Assets.image("arm_pistol.png");
        int skinLeft = 0, gloveCount = 0;
        for (int y = 0; y < 5; y++) for (int x = 0; x < 14; x++) {
            int o2 = oArm.getPixelReader().getArgb(x, y), g2 = gArm.getPixelReader().getArgb(x, y);
            if ((o2 >>> 24) != 0 && (o2 & 0xffffff) == 0xe0ac80) { if ((g2 & 0xffffff) == 0x2e2a28) gloveCount++; else skinLeft++; }
        }
        check("gloves: the hand pixels of the weapon arm turn dark, nothing else", gloveCount == 3 && skinLeft == 0);
        Image jArm = Cosmetics.arm("arm_pistol.png", L("SOLDIER", "default", "none", "none", false, false, 4, -1, -1));
        check("jacket colour also recolours the sleeve of the weapon arm", jArm != oArm && !samePixels(oArm, jArm, 0, 4));

        // ===== 6. selectLoadout: save safety =====
        Settings.PREFS.put("profile.name", "Rafi");
        Settings.PREFS.putInt("campaign.unlocked", 3);
        Map<String, String> oldKeys = new TreeMap<>();
        for (String k : Settings.PREFS.keys()) if (!CharacterProfile.OWN_KEYS.contains(k)) oldKeys.put(k, Settings.PREFS.get(k, ""));
        check("selecting the default look on an untouched save writes nothing", CharacterProfile.selectLoadout(def) && !CharacterProfile.isMigrated());
        check("selectLoadout(FANCY): no unlock needed, saved", CharacterProfile.selectLoadout(FANCY) && CharacterProfile.load().equals(FANCY));
        check("the items/character were added to the unlocked lists", CharacterProfile.unlockedItems().containsAll(List.of("tactical", "helmet", "glasses", "backpack", "gloves"))
                && CharacterProfile.unlockedCharacters().contains("MEDIC"));
        Map<String, String> now = new TreeMap<>();
        for (String k : Settings.PREFS.keys()) if (!CharacterProfile.OWN_KEYS.contains(k)) now.put(k, Settings.PREFS.get(k, ""));
        check("no old key changed (profile, campaign)", now.equals(oldKeys));
        check("a backup of the old save was made once", Files.list(Path.of(out, "cosmetics-backup-all")).filter(p -> p.toString().endsWith(".xml")).count() == 1);
        check("saving the same look again writes nothing", CharacterProfile.selectLoadout(FANCY));
        Map<String, String> before = new TreeMap<>();
        for (String k : Settings.PREFS.keys()) before.put(k, Settings.PREFS.get(k, ""));
        for (CharacterProfile.Loadout bad : new CharacterProfile.Loadout[]{null, L("BOSS", "default", "none", "none", false, false, -1, -1, -1),
                L("SOLDIER", "pirate", "none", "none", false, false, -1, -1, -1), L("SOLDIER", "default", "crown", "none", false, false, -1, -1, -1),
                L("SOLDIER", "default", "none", "visor", false, false, -1, -1, -1), L("SOLDIER", "default", "none", "none", false, false, 8, -1, -1),
                L("SOLDIER", "default", "none", "none", false, false, -1, -2, -1), L("SOLDIER", "default", "none", "none", false, false, -1, -1, 99)}) {
            CharacterProfile.selectLoadout(bad);
        }
        Map<String, String> after = new TreeMap<>();
        for (String k : Settings.PREFS.keys()) after.put(k, Settings.PREFS.get(k, ""));
        check("8 invalid loadouts refused, nothing written", after.equals(before) && CharacterProfile.load().equals(FANCY));
        Settings.PREFS.put("cos.unlocked", "tactical,FUTURE_HAT");
        CharacterProfile.selectLoadout(L("MEDIC", "tactical", "cap", "none", false, false, -1, -1, -1));
        check("unknown future item ids stay in the unlocked list", Settings.PREFS.get("cos.unlocked", "").contains("FUTURE_HAT") && Settings.PREFS.get("cos.unlocked", "").contains("cap"));
        Settings.PREFS.put("cos.head", "crown");
        Settings.PREFS.putInt("cos.jacket", 77);
        check("corrupt saved cosmetic values load as the defaults", CharacterProfile.load().head().equals("none") && CharacterProfile.load().jacket() == -1);

        CharacterProfile.resetForTests();
        Settings.PREFS.remove("schema.version");
        Path blocker = Path.of(out, "cosmetics-blocker.txt");
        Files.writeString(blocker, "file");
        SaveBackup.setDirectoryForTests(blocker.resolve("b"));
        check("backup impossible -> look not saved, still default", !CharacterProfile.selectLoadout(FANCY) && CharacterProfile.load().equals(def));
        SaveBackup.setDirectoryForTests(Path.of(out, "cosmetics-backup-all"));

        // ===== 7. Player: look is visual only =====
        CharacterProfile.resetForTests();
        CharacterProfile.selectLoadout(L("SOLDIER", "military", "helmet", "mask", true, true, 1, 2, 3));
        Player p = new Player(0, 0);
        check("new Player gets the saved look", p.getLook().head().equals("helmet") && p.getLook().backpack());
        check("cosmetics do not change stats or hitbox (Soldier = identity, 30x66)", p.getStats().equals(CharacterStats.IDENTITY) && Player.WIDTH == 30 && Player.HEIGHT == 66);
        Canvas canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        boolean drew = true;
        try { for (int i = 0; i < 20; i++) p.draw(canvas.getGraphicsContext2D()); } catch (Throwable t) { t.printStackTrace(); drew = false; }
        check("Player draws with a full look without error", drew);
        p.setLook(null);
        check("setLook(null) -> default look", Cosmetics.isDefault(p.getLook()));

        // ===== 8. customize screen =====
        CharacterProfile.resetForTests();
        Ui ui = new Ui(new Ui.Actions() {
            public void start() { }
            public void resume() { }
            public void toMenu() { }
            public void quit() { }
            public void saveScore(String name) { }
        }, sound);
        StackPane root = new StackPane(new Canvas(Config.WIDTH, Config.HEIGHT));
        root.getChildren().addAll(ui.panes());
        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);
        Node profile = ui.panes().get(7), charPane = ui.panes().get(12), custom = ui.panes().get(13);
        ui.showMenu();
        find(ui.panes().get(0), "PLAYER PROFILE").fire();
        find(profile, "CHARACTER").fire();
        Button open = find(charPane, "CUSTOMIZE");
        check("CHARACTER screen has a CUSTOMIZE button", open != null);
        open.fire();
        root.applyCss();
        root.layout();
        check("CUSTOMIZE opens, only that screen is visible", custom.isVisible() && visible(ui) == 1);
        check("screen shows 8 option buttons with the default texts", find(custom, "OUTFIT: DEFAULT") != null && find(custom, "HEAD: NONE") != null
                && find(custom, "BACKPACK: OFF") != null && find(custom, "JACKET: DEFAULT") != null && find(custom, "APPLY") != null && find(custom, "RESET LOOK") != null);
        double h = ((Parent) custom).getChildrenUnmodifiable().get(0).getLayoutBounds().getHeight();
        check("screen fits the 540 px window (height " + (int) h + ")", h <= Config.HEIGHT);
        find(custom, "OUTFIT").fire();
        find(custom, "HEAD").fire();
        find(custom, "FACE").fire();
        find(custom, "BACKPACK").fire();
        find(custom, "GLOVES").fire();
        find(custom, "JACKET").fire();
        check("each click cycles its option (military / cap / mask / on / on / Olive)", find(custom, "OUTFIT: MILITARY") != null && find(custom, "HEAD: CAP") != null
                && find(custom, "FACE: MASK") != null && find(custom, "BACKPACK: ON") != null && find(custom, "GLOVES: ON") != null && find(custom, "JACKET: OLIVE") != null);
        List<ImageView> views = new ArrayList<>();
        collectViews(custom, views);
        check("preview shows the baked sheet, not the original", views.size() == 1 && views.get(0).getImage() != base);
        check("nothing is saved until APPLY", CharacterProfile.load().equals(def));
        saveScene(scene, out + "/p9_customize.png");
        find(custom, "APPLY").fire();
        CharacterProfile.Loadout saved = CharacterProfile.load();
        check("APPLY saves the look through CharacterProfile", saved.outfit().equals("military") && saved.head().equals("cap") && saved.face().equals("mask")
                && saved.backpack() && saved.gloves() && saved.jacket() == 0 && saved.character().equals("SOLDIER"));
        check("APPLY keeps the selected character (Soldier)", CharacterType.selected() == CharacterType.SOLDIER);
        for (int i = 0; i < 9; i++) find(custom, "PANTS").fire();
        check("colour option wraps around to DEFAULT after 9 clicks", find(custom, "PANTS: DEFAULT") != null);
        find(custom, "RESET LOOK").fire();
        check("RESET LOOK puts the draft back to default (not saved until APPLY)", find(custom, "OUTFIT: DEFAULT") != null && CharacterProfile.load().head().equals("cap"));
        find(custom, "BACK ").fire();
        check("BACK returns to the CHARACTER screen without saving the draft", charPane.isVisible() && visible(ui) == 1 && CharacterProfile.load().head().equals("cap"));
        find(charPane, "CUSTOMIZE").fire();
        check("reopening starts from the saved look", find(custom, "HEAD: CAP") != null && find(custom, "OUTFIT: MILITARY") != null);
        List<ImageView> cardViews = new ArrayList<>();
        collectViews(charPane, cardViews);
        check("the four character cards show the saved look", cardViews.size() == 4 && cardViews.stream().allMatch(v -> v.getImage() == Cosmetics.sheet(CharacterProfile.load())));

        CharacterProfile.resetForTests();
        for (String k : new String[]{"profile.name", "campaign.unlocked"}) Settings.PREFS.remove(k);
    }

    static void collectViews(Node n, List<ImageView> out) {
        if (n instanceof ImageView v) out.add(v);
        if (n instanceof Parent p) for (Node c : p.getChildrenUnmodifiable()) collectViews(c, out);
    }
}
