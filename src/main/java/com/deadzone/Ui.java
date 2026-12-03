package com.deadzone;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Ui = JavaFX এর Label, Button, Slider, TextField দিয়ে বানানো সব স্ক্রিন:
 * মেইন মেনু, নির্দেশনা, সেটিংস, লিডারবোর্ড, অ্যাচিভমেন্ট, পজ ও গেম ওভার। গেমের নিয়ম এখানে নেই।
 *
 * থিম: গাঢ় পিক্সেল-অ্যাপোক্যালিপ্স (style.css)। প্রতিটি স্ক্রিন একটি ফ্রেমে-বাঁধা "কার্ড"।
 * স্ক্রিন বদলালে ধীরে ফুটে ওঠে ও সামান্য উপরে ওঠে; বোতামে মাউস গেলে সামান্য বড় হয় ও শব্দ হয়।
 */
public class Ui {

    /** বোতাম চাপলে Main এ কী হবে */
    public interface Actions {
        void start();

        void resume();

        void toMenu();

        void quit();

        void saveScore(String name);

        /** কাম্পেইনের index নম্বর (০ থেকে) স্টেজ শুরু */
        default void startCampaign(int stageIndex) {
        }

        /** চলমান মোড (Endless বা বর্তমান স্টেজ) আবার শুরু; ডিফল্টে সাধারণ শুরু */
        default void restart() {
            start();
        }
    }

    /** টেস্টে অ্যানিমেশন বন্ধ রাখার জন্য (স্ক্রিনশটে স্বচ্ছ অবস্থা ধরা না পড়তে) */
    static boolean animations = true;

    private final Actions actions;
    private final SoundManager sound;
    private Scene scene;

    private VBox menuPane;
    private VBox instructionsPane;
    private VBox settingsPane;
    private VBox leaderboardPane;
    private VBox achievementsPane;
    private VBox pausePane;
    private VBox gameOverPane;

    private final List<Node> menuItems = new ArrayList<>();
    private Label menuTitle;
    private Label menuBest;
    private GridPane leaderboardGrid;
    private Settings.Difficulty lbDifficulty = Settings.Difficulty.NORMAL;
    private final List<Button> lbTabButtons = new ArrayList<>();
    private GridPane achievementsGrid;
    private Label achievementsCount;
    private Runnable achievementsReturn;

    private Label pauseStats;

    private Label overTitle;
    private Label overScore;
    private Label overTime;
    private Label overKills;
    private Label overWave;
    private Label overBest;
    private Label overSaved;
    private Label overMissions;
    private HBox nameBox;
    private TextField nameField;
    private Button saveButton;
    private final DoubleProperty countUp = new SimpleDoubleProperty();
    private Timeline countTimeline;

    // সেটিংসের উপাদান (খোলার সময় বর্তমান মানে মেলানো হয়)
    private Slider musicSlider;
    private Slider sfxSlider;
    private Button muteButton;
    private Button shakeButton;
    private Button difficultyButton;

    // "পিছনে" বোতাম কোথায় ফিরবে (মেনু, পজ বা গেম ওভার)
    private Runnable settingsReturn;
    private Runnable leaderboardReturn;

    // প্রোফাইল ও ইতিহাস
    private VBox profilePane;
    private VBox historyPane;
    private TextField profileName;
    private Label profileSaved;
    private Label[] profileStats;
    private Label profileCampaign;
    private GridPane historyGrid;
    private Label overRecords;
    private Button gameOverStageSelect;

    private boolean firstShow = true;

    public Ui(Actions actions, SoundManager sound) {
        this.actions = actions;
        this.sound = sound;
        buildMenu();
        buildInstructions();
        buildSettings();
        buildLeaderboard();
        buildAchievements();
        buildPause();
        buildGameOver();
        buildProfile();
        buildHistory();
        buildCampaign();
        buildStageComplete();
        buildVictory();
        buildCharacter();
        buildCustomize();
    }

    public List<Node> panes() {
        return List.of(menuPane, instructionsPane, settingsPane, leaderboardPane, achievementsPane, pausePane, gameOverPane,
                profilePane, historyPane, campaignPane, stageCompletePane, victoryPane, characterPane, customizePane);
    }

    public void setScene(Scene scene) {
        this.scene = scene;
    }

    // =========================== দেখানো/লুকানো ও ট্রানজিশন ===========================
    private void show(VBox visible) {
        for (Node pane : panes()) {
            pane.setVisible(pane == visible);
        }
        if (visible != null) {
            animateIn(visible);
        }
        if (scene != null) {
            // খেলার সময় (কোনো স্ক্রিন নেই) কার্সর লুকানো, ক্রসহেয়ার আছে
            scene.setCursor(visible == null ? Cursor.NONE : Cursor.DEFAULT);
            if (visible == null) {
                scene.getRoot().requestFocus(); // TextField থেকে ফোকাস সরানো, যেন WASD ঠিক কাজ করে
            }
        }
    }

    /** নতুন স্ক্রিন ধীরে ফুটে ওঠে ও ১৬px উপরে ওঠে (২২০ মিলিসেকেন্ড) */
    private void animateIn(VBox pane) {
        if (!animations) {
            pane.setOpacity(1);
            pane.setTranslateY(0);
            return;
        }
        pane.setOpacity(0);
        pane.setTranslateY(16);
        FadeTransition fade = new FadeTransition(Duration.millis(220), pane);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(220), pane);
        slide.setToY(0);
        new ParallelTransition(fade, slide).play();
        if (!firstShow) {
            sound.play("whoosh", 0.18);
        }
        firstShow = false;
    }

    public void hideAll() {
        show(null);
    }

    public void showMenu() {
        menuBest.setText("BEST SCORE  " + Math.max(Profile.getBestScore(), Leaderboard.bestScore()) + "     " + Profile.getName().toUpperCase());
        show(menuPane);
        if (animations) {
            // মেনুর বোতামগুলো একটার পর একটা ভেসে ওঠে
            for (int i = 0; i < menuItems.size(); i++) {
                Node n = menuItems.get(i);
                n.setOpacity(0);
                n.setTranslateX(-24);
                FadeTransition f = new FadeTransition(Duration.millis(260), n);
                f.setToValue(1);
                TranslateTransition t = new TranslateTransition(Duration.millis(260), n);
                t.setToX(0);
                ParallelTransition p = new ParallelTransition(f, t);
                p.setDelay(Duration.millis(90 + i * 70L));
                p.play();
            }
        } else {
            for (Node n : menuItems) {
                n.setOpacity(1);
                n.setTranslateX(0);
            }
        }
    }

    public void showPause(Game game) {
        pauseStats.setText("WAVE " + game.getWave() + "    SCORE " + game.getScore()
                + "    TIME " + Hud.formatTime(game.getTime()));
        show(pausePane);
    }

    public void showGameOver(Game game, boolean qualifies) {
        overTime.setText(Hud.formatTime(game.getTime()));
        overKills.setText(String.valueOf(game.getKills()));
        overWave.setText(String.valueOf(game.getWave()));

        // কোন ব্যক্তিগত রেকর্ড ভাঙল (প্রোফাইল থেকে)
        Profile.Result res = game.getRunResult();
        boolean record = res != null && res.newBestScore();
        overBest.setText(record ? "NEW PERSONAL BEST!" : "BEST  " + Profile.getBestScore());
        overBest.getStyleClass().remove("record-label");
        if (record) {
            overBest.getStyleClass().add("record-label");
        }
        StringBuilder extra = new StringBuilder();
        if (res != null && res.newBestTime()) {
            extra.append("New best time!   ");
        }
        if (res != null && res.newBestWave()) {
            extra.append("New highest wave!   ");
        }
        if (qualifies && res != null && res.leaderboardRank() > 0) {
            extra.append("Leaderboard rank #").append(res.leaderboardRank());
        }
        if (game.getStage() != null) {
            extra.setLength(0);
            extra.append("Stage ").append(game.getStage().number()).append(": ").append(game.getStage().name());
            if (game.getGoals() != null) {
                extra.append("   Objectives ").append(game.getGoals().doneCount()).append(" / ").append(game.getGoals().goals().size());
            }
        }
        gameOverStageSelect.setVisible(game.getStage() != null);
        gameOverStageSelect.setManaged(game.getStage() != null);
        overRecords.setText(extra.toString().trim());
        overRecords.setVisible(extra.length() > 0);
        overRecords.setManaged(extra.length() > 0);

        overSaved.setText("");
        MissionTracker m = game.getMissions();
        overMissions.setText("Missions done " + m.getMissionsDone() + "     Bonus +" + m.getBonusScore()
                + "     New badges " + m.getBadgesThisRun());
        nameBox.setVisible(qualifies);
        nameBox.setManaged(qualifies);
        saveButton.setDisable(false);
        nameField.setDisable(false);
        nameField.setText(Profile.getName());
        show(gameOverPane);
        animateGameOver(game.getScore());
        if (qualifies) {
            nameField.requestFocus();
        }
    }


    // GAME OVER শিরোনাম উপর থেকে নামে, স্কোর ০ থেকে গুনে ওঠে
    private void animateGameOver(int finalScore) {
        if (countTimeline != null) {
            countTimeline.stop();
        }
        if (!animations) {
            overScore.setText(String.valueOf(finalScore));
            overTitle.setTranslateY(0);
            overTitle.setOpacity(1);
            return;
        }
        overTitle.setTranslateY(-46);
        overTitle.setOpacity(0);
        TranslateTransition drop = new TranslateTransition(Duration.millis(420), overTitle);
        drop.setToY(0);
        FadeTransition fade = new FadeTransition(Duration.millis(420), overTitle);
        fade.setToValue(1);
        new ParallelTransition(drop, fade).play();

        countUp.set(0);
        overScore.setText("0");
        countTimeline = new Timeline(
                new KeyFrame(Duration.millis(250)),
                new KeyFrame(Duration.millis(1450), new KeyValue(countUp, finalScore)));
        countTimeline.setOnFinished(e -> overScore.setText(String.valueOf(finalScore)));
        countTimeline.play();
    }

    // =========================== মেইন মেনু ===========================
    private void buildMenu() {
        menuTitle = label("DEAD ZONE", "menu-title");
        DropShadow glow = new DropShadow(26, Color.rgb(255, 30, 20, 0.75));
        glow.setSpread(0.3);
        menuTitle.setEffect(glow);
        if (animations) {
            // লাল আভা ধীরে স্পন্দিত হয়; মাঝে মাঝে নষ্ট নিয়ন-সাইনের মতো ঝিলিক
            Timeline pulse = new Timeline(
                    new KeyFrame(Duration.ZERO, new KeyValue(glow.radiusProperty(), 16)),
                    new KeyFrame(Duration.seconds(1.7), new KeyValue(glow.radiusProperty(), 38)));
            pulse.setAutoReverse(true);
            pulse.setCycleCount(Animation.INDEFINITE);
            pulse.play();

            Timeline flicker = new Timeline(
                    new KeyFrame(Duration.seconds(0), new KeyValue(menuTitle.opacityProperty(), 1)),
                    new KeyFrame(Duration.seconds(4.6), new KeyValue(menuTitle.opacityProperty(), 1)),
                    new KeyFrame(Duration.seconds(4.65), new KeyValue(menuTitle.opacityProperty(), 0.45)),
                    new KeyFrame(Duration.seconds(4.72), new KeyValue(menuTitle.opacityProperty(), 1)),
                    new KeyFrame(Duration.seconds(4.82), new KeyValue(menuTitle.opacityProperty(), 0.6)),
                    new KeyFrame(Duration.seconds(4.9), new KeyValue(menuTitle.opacityProperty(), 1)),
                    new KeyFrame(Duration.seconds(8.0), new KeyValue(menuTitle.opacityProperty(), 1)));
            flicker.setCycleCount(Animation.INDEFINITE);
            flicker.play();
        }

        menuBest = label("", "highscore-label");
        Button start = button("START GAME", actions::start);
        VBox.setMargin(start, new Insets(14, 0, 0, 0));

        Button[] buttons = {
                start,
                button("CAMPAIGN", () -> openStageSelect(this::showMenu)),
                button("LEADERBOARD", () -> openLeaderboard(this::showMenu)),
                button("PLAYER PROFILE", this::openProfile),
                button("ACHIEVEMENTS", () -> openAchievements(this::showMenu)),
                button("INSTRUCTIONS", () -> show(instructionsPane)),
                button("SETTINGS", () -> openSettings(this::showMenu)),
                button("QUIT", actions::quit)};
        menuItems.addAll(List.of(buttons));
        for (Button b : buttons) {
            b.getStyleClass().add("menu-button-tight");   // ৭টি বোতাম পর্দায় ধরানোর জন্য সামান্য ছোট
        }

        Label credit = label("Original music and sound effects, generated in-project (CC0)", "credit-label");

        VBox menu = new VBox(8);
        menu.setAlignment(Pos.CENTER);
        menu.getChildren().addAll(menuTitle, label("SIDE-SCROLLING ZOMBIE SURVIVAL", "sub-title"), menuBest);
        menu.getChildren().addAll(buttons);
        menu.getChildren().add(credit);

        menuPane = new VBox(menu);
        menuPane.setAlignment(Pos.CENTER);
        menuPane.getStyleClass().add("menu-overlay");   // কার্ডহীন, স্বচ্ছ-গাঢ় — পেছনের অ্যানিমেশন দেখা যায়
        menuPane.setVisible(false);
    }

    // =========================== নির্দেশনা ===========================
    private void buildInstructions() {
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(3);
        grid.setAlignment(Pos.CENTER);
        String[][] rows = {
                {"A / D  or  ← →", "Move (hold Shift to run)"},
                {"Space / W", "Jump (hold = higher)"},
                {"Mouse", "Aim"},
                {"Left click", "Shoot (hold = auto fire for SMG)"},
                {"R", "Reload (needs reserve ammo)"},
                {"F  or  Right click", "Melee attack (no ammo needed)"},
                {"1-4 / Q / Wheel", "Switch weapon"},
                {"E", "Open ammo crates & supply boxes"},
                {"ESC / P", "Pause"},
                {"H", "Show / hide mission list"},
                {"M", "Mute"}
        };
        for (int i = 0; i < rows.length; i++) {
            grid.add(label(rows[i][0], "help-key"), 0, i);
            grid.add(label(rows[i][1], "help-text"), 1, i);
        }

        Label tip1 = label("Ammo is LIMITED. Search crates, find hidden supply boxes, pick up zombie drops.", "hint-label");
        Label tip2 = label("Walkers, Runners and tough Brutes get stronger every wave. Score = kills + survival time + mission bonuses.", "hint-label");

        instructionsPane = pane(10,
                label("HOW TO PLAY", "section-title"),
                grid, tip1, tip2,
                backButton(this::showMenu));
    }

    // =========================== সেটিংস ===========================
    private void buildSettings() {
        musicSlider = new Slider(0, 1, Settings.getMusicVolume());
        sfxSlider = new Slider(0, 1, Settings.getSfxVolume());
        musicSlider.setPrefWidth(230);
        sfxSlider.setPrefWidth(230);

        Label musicValue = label(percent(musicSlider.getValue()), "value-label");
        Label sfxValue = label(percent(sfxSlider.getValue()), "value-label");

        // স্লাইডার টানলেই সাথে সাথে আওয়াজ বদলায়; সাউন্ড-ইফেক্ট ছাড়লে একটা নমুনা শব্দ বাজে
        musicSlider.valueProperty().addListener((obs, o, n) -> {
            sound.setMusicVolume(n.doubleValue());
            musicValue.setText(percent(n.doubleValue()));
        });
        sfxSlider.valueProperty().addListener((obs, o, n) -> {
            sound.setSfxVolume(n.doubleValue());
            sfxValue.setText(percent(n.doubleValue()));
        });
        sfxSlider.setOnMouseReleased(e -> sound.play("shoot_pistol", 0.5));   // ছাড়লে নমুনা শব্দ

        HBox musicRow = settingRow("Music", musicSlider, musicValue);
        HBox sfxRow = settingRow("Sound FX", sfxSlider, sfxValue);

        muteButton = button("", () -> {
            sound.toggleMute();
            refreshSettings();
        });
        shakeButton = button("", () -> {
            Settings.setScreenShake(!Settings.isScreenShake());
            refreshSettings();
        });
        difficultyButton = button("", () -> {
            Settings.setDifficulty(Settings.getDifficulty().next());
            refreshSettings();
        });

        settingsPane = pane(10,
                label("SETTINGS", "section-title"),
                musicRow, sfxRow,
                muteButton, shakeButton, difficultyButton,
                label("Difficulty applies from the next game.", "hint-label"),
                backButton(() -> settingsReturn.run()));
    }

    private HBox settingRow(String name, Slider slider, Label value) {
        Label l = label(name, "info-label");
        l.setPrefWidth(120);
        value.setPrefWidth(56);
        HBox row = new HBox(14, l, slider, value);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static String percent(double v) {
        return Math.round(v * 100) + "%";
    }

    // বর্তমান মান অনুযায়ী বোতামের লেখা ও স্লাইডার মেলানো (পজ/মেনু থেকে খোলার সময়)
    private void refreshSettings() {
        musicSlider.setValue(sound.getMusicVolume());
        sfxSlider.setValue(sound.getSfxVolume());
        muteButton.setText("Sound: " + (sound.isMuted() ? "OFF (muted)" : "ON"));
        shakeButton.setText("Screen Shake: " + (Settings.isScreenShake() ? "ON" : "OFF"));
        difficultyButton.setText("Difficulty: " + Settings.getDifficulty().getLabel());
    }

    private void openSettings(Runnable back) {
        settingsReturn = back;
        refreshSettings();
        show(settingsPane);
    }

    // =========================== লিডারবোর্ড ===========================
    private void buildLeaderboard() {
        leaderboardGrid = new GridPane();
        leaderboardGrid.setHgap(26);
        leaderboardGrid.setVgap(5);
        leaderboardGrid.setAlignment(Pos.CENTER);

        // কঠিনতা ট্যাব: প্রতিটির আলাদা টপ-১০
        HBox tabs = new HBox(8);
        tabs.setAlignment(Pos.CENTER);
        for (Settings.Difficulty d : Settings.Difficulty.values()) {
            Button tab = new Button(d.getLabel().toUpperCase());
            styleButton(tab, () -> {
                lbDifficulty = d;
                renderLeaderboard();
            });
            tab.setPrefWidth(110);
            lbTabButtons.add(tab);
            tabs.getChildren().add(tab);
        }

        leaderboardPane = pane(12,
                label("LEADERBOARD", "section-title"), tabs,
                leaderboardGrid,
                backButton(() -> leaderboardReturn.run()));
    }

    private void openLeaderboard(Runnable back) {
        leaderboardReturn = back;
        lbDifficulty = Settings.getDifficulty();   // শুরুতে বর্তমানে নির্বাচিত কঠিনতার তালিকা
        renderLeaderboard();
        show(leaderboardPane);
    }

    // নির্বাচিত কঠিনতার তালিকা আঁকা (EASY / NORMAL / HARD ট্যাব চাপলেও এটাই ডাকা হয়)
    private void renderLeaderboard() {
        for (Button b : lbTabButtons) {
            b.getStyleClass().remove("tab-selected");
            if (b.getText().equalsIgnoreCase(lbDifficulty.getLabel())) {
                b.getStyleClass().add("tab-selected");
            }
        }
        leaderboardGrid.getChildren().clear();

        String[] head = {"#", "NAME", "SCORE", "TIME", "KILLS", "WAVE", "DATE"};
        for (int c = 0; c < head.length; c++) {
            leaderboardGrid.add(label(head[c], "table-head"), c, 0);
        }

        List<Leaderboard.Entry> entries = Leaderboard.load(lbDifficulty);
        if (entries.isEmpty()) {
            leaderboardGrid.add(label("No scores yet. Survive to be the first!", "hint-label"), 0, 1, 7, 1);
        }
        String me = Profile.getName();
        for (int i = 0; i < entries.size(); i++) {
            Leaderboard.Entry e = entries.get(i);
            String[] cells = {String.valueOf(i + 1), e.name(), String.valueOf(e.score()),
                    Hud.formatTime(e.seconds()), String.valueOf(e.kills()), String.valueOf(e.wave()), formatDate(e.when())};
            // প্রথম = সোনালি; নিজের নাম = হালকা সবুজ; বাকিরা সাধারণ
            String style = i == 0 ? "table-first" : e.name().equals(me) ? "table-me" : "table-cell";
            for (int c = 0; c < cells.length; c++) {
                leaderboardGrid.add(label(cells[c], style), c, i + 1);
            }
        }
    }

    /** তারিখ দেখানো: "05-21 14:30" (পুরনো সেভে তারিখ না থাকলে "-") */
    static String formatDate(long millis) {
        if (millis <= 0) {
            return "-";
        }
        return java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm")
                .format(java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), java.time.ZoneId.systemDefault()));
    }

    static String formatPlayTime(long seconds) {
        long h = seconds / 3600;
        long m = (seconds % 3600) / 60;
        return h > 0 ? h + "h " + m + "m" : m + "m " + (seconds % 60) + "s";
    }

    // =========================== প্রোফাইল ===========================
    private void buildProfile() {
        profileName = new TextField();
        profileName.setPromptText("Your name");
        profileName.getStyleClass().add("name-field");
        profileName.setOnAction(e -> saveProfileName());

        Button saveName = new Button("SAVE NAME");
        styleButton(saveName, this::saveProfileName);
        saveName.setPrefWidth(170);
        HBox nameRow = new HBox(10, profileName, saveName);
        nameRow.setAlignment(Pos.CENTER);

        profileSaved = label("", "hint-label");

        profileStats = new Label[6];
        String[] titles = {"BEST SCORE", "BEST TIME", "HIGHEST WAVE", "ZOMBIES KILLED", "GAMES PLAYED", "TOTAL PLAY TIME"};
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < 6; i++) {
            profileStats[i] = label("", "stat-value");
            grid.add(statCard(titles[i], profileStats[i]), i % 3, i / 3);
        }

        HBox buttons = new HBox(10,
                small(button("GAME HISTORY", () -> openHistory())),
                small(button("CHARACTER", this::openCharacter)),
                small(backButton(this::showMenu)));
        buttons.setAlignment(Pos.CENTER);
        for (Node b : buttons.getChildren()) {
            ((Button) b).setPrefWidth(176);          // তিনটি বোতাম কার্ডে সুন্দরভাবে ধরে
        }

        profileCampaign = label("", "highscore-label");
        profilePane = pane(10, label("PLAYER PROFILE", "section-title"), nameRow, profileSaved, grid, profileCampaign, buttons);
    }

    private void saveProfileName() {
        String clean = Profile.setName(profileName.getText());
        profileName.setText(clean);
        profileSaved.setText("Name saved: " + clean);
    }

    /** পরিসংখ্যান ফাইল থেকে পড়ে দেখানো */
    private void openProfile() {
        profileName.setText(Profile.getName());
        profileSaved.setText("");
        profileStats[0].setText(String.valueOf(Profile.getBestScore()));
        profileStats[1].setText(Hud.formatTime(Profile.getBestTime()));
        profileStats[2].setText(String.valueOf(Profile.getBestWave()));
        profileStats[3].setText(String.valueOf(Profile.getTotalKills()));
        profileStats[4].setText(String.valueOf(Profile.getGamesPlayed()));
        profileStats[5].setText(formatPlayTime(Profile.getTotalPlaySeconds()));
        profileCampaign.setText("CAMPAIGN  " + Campaign.completedCount() + " / " + Campaign.stageCount() + " stages    "
                + Campaign.totalStars() + " / " + (Campaign.stageCount() * 3) + " \u2605");
        show(profilePane);
    }

    // =========================== চরিত্র নির্বাচন ===========================
    private VBox characterPane;
    private final List<Button> characterCards = new ArrayList<>();
    private final List<ImageView> charPortraits = new ArrayList<>();
    private Label charName;
    private Label charDesc;
    private VBox charAbilities;
    private Label charStatus;
    private Button charConfirm;
    private CharacterType previewChar = CharacterType.SOLDIER;

    private void buildCharacter() {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER);
        for (CharacterType t : CharacterType.values()) {
            // এখনকার একমাত্র পিক্সেল স্প্রাইট (player.png এর প্রথম 16x24 ফ্রেম, ৩ গুণ, ঝাপসা নয়); কসমেটিক পরের ধাপে
            ImageView portrait = new ImageView(Assets.image("player.png"));
            portrait.setViewport(new Rectangle2D(0, 0, 16, 24));
            portrait.setFitWidth(16 * Level.SCALE);
            portrait.setFitHeight(24 * Level.SCALE);
            portrait.setSmooth(false);
            charPortraits.add(portrait);
            VBox face = new VBox(4, portrait, label(t.label().toUpperCase(), "char-name"), label(t.role(), "char-role"));
            face.setAlignment(Pos.CENTER);
            Button card = new Button();
            styleButton(card, () -> previewCharacter(t));
            card.getStyleClass().remove("menu-button");
            card.getStyleClass().add("char-card");
            card.setGraphic(face);
            characterCards.add(card);
            row.getChildren().add(card);
        }
        charName = label("", "section-title");
        charDesc = label("", "hint-label");
        charDesc.setWrapText(true);
        charDesc.setMaxWidth(560);
        charAbilities = new VBox(2);
        charAbilities.setAlignment(Pos.CENTER);
        charStatus = label("", "highscore-label");
        charConfirm = button("SELECT", this::confirmCharacter);
        HBox buttons = new HBox(10, small(charConfirm), small(button("CUSTOMIZE", this::openCustomize)), small(backButton(this::openProfile)));
        buttons.setAlignment(Pos.CENTER);
        characterPane = pane(8, label("CHARACTER", "section-title"), row, charName, charDesc, charAbilities, charStatus, buttons);
    }

    private void openCharacter() {
        previewChar = CharacterType.selected();
        charStatus.setText("");
        refreshCharacter();
        show(characterPane);
    }

    /** কার্ডে ক্লিক = শুধু দেখা (সেভ হয় না); SELECT চাপলে সেভ */
    private void previewCharacter(CharacterType t) {
        previewChar = t;
        charStatus.setText("");
        refreshCharacter();
    }

    private void confirmCharacter() {
        if (CharacterProfile.selectCharacter(previewChar.name())) {
            charStatus.setText(previewChar.label().toUpperCase() + " will be used in your next game");
        } else {
            charStatus.setText("Could not save the choice - keeping " + CharacterType.selected().label());
            previewChar = CharacterType.selected();
        }
        refreshCharacter();
    }

    private void refreshCharacter() {
        for (ImageView pv : charPortraits) {
            pv.setImage(Cosmetics.sheet(CharacterProfile.load()));      // ক্লিক করা সাজ সব কার্ডেই দেখা যায়
        }
        CharacterType active = CharacterType.selected();
        CharacterType[] all = CharacterType.values();
        for (int i = 0; i < all.length; i++) {
            Button card = characterCards.get(i);
            card.getStyleClass().removeAll("char-active", "char-preview");
            if (all[i] == active) {
                card.getStyleClass().add("char-active");
            }
            if (all[i] == previewChar) {
                card.getStyleClass().add("char-preview");
            }
        }
        charName.setText(previewChar.label().toUpperCase() + (previewChar == active ? "  (SELECTED)" : ""));
        charDesc.setText(previewChar.description());
        charAbilities.getChildren().clear();
        for (String line : previewChar.abilityLines()) {
            charAbilities.getChildren().add(label(line, "help-text"));
        }
        charConfirm.setText(previewChar == active ? "SELECTED" : "SELECT");
        charConfirm.setDisable(previewChar == active);
    }

    // =========================== কাস্টমাইজ (Phase 4) ===========================
    private VBox customizePane;
    private ImageView customPreview;
    private Label customStatus;
    private final Button[] customButtons = new Button[8];
    private CharacterProfile.Loadout draft = CharacterProfile.Loadout.defaults();

    private static String nextOf(List<String> list, String current) {
        int i = list.indexOf(current);
        return list.get((i + 1) % list.size());
    }

    private static int nextColor(int current) {
        return current + 1 >= CharacterProfile.COLOR_COUNT ? -1 : current + 1;
    }

    private static String colorName(int idx) {
        return idx < 0 ? "DEFAULT" : Cosmetics.COLOR_NAMES[idx].toUpperCase();
    }

    private void buildCustomize() {
        customPreview = new ImageView(Assets.image("player.png"));
        customPreview.setViewport(new Rectangle2D(0, 0, 16, 24));
        customPreview.setFitWidth(16 * 5);
        customPreview.setFitHeight(24 * 5);
        customPreview.setSmooth(false);
        String[] names = {"OUTFIT", "HEAD", "FACE", "BACKPACK", "GLOVES", "JACKET", "PANTS", "ACCENT"};
        Runnable[] actions = {
                () -> draft = new CharacterProfile.Loadout(draft.character(), nextOf(CharacterProfile.OUTFITS, draft.outfit()), draft.head(), draft.face(), draft.backpack(), draft.gloves(), draft.jacket(), draft.pants(), draft.accent()),
                () -> draft = new CharacterProfile.Loadout(draft.character(), draft.outfit(), nextOf(CharacterProfile.HEADWEAR, draft.head()), draft.face(), draft.backpack(), draft.gloves(), draft.jacket(), draft.pants(), draft.accent()),
                () -> draft = new CharacterProfile.Loadout(draft.character(), draft.outfit(), draft.head(), nextOf(CharacterProfile.FACE, draft.face()), draft.backpack(), draft.gloves(), draft.jacket(), draft.pants(), draft.accent()),
                () -> draft = new CharacterProfile.Loadout(draft.character(), draft.outfit(), draft.head(), draft.face(), !draft.backpack(), draft.gloves(), draft.jacket(), draft.pants(), draft.accent()),
                () -> draft = new CharacterProfile.Loadout(draft.character(), draft.outfit(), draft.head(), draft.face(), draft.backpack(), !draft.gloves(), draft.jacket(), draft.pants(), draft.accent()),
                () -> draft = new CharacterProfile.Loadout(draft.character(), draft.outfit(), draft.head(), draft.face(), draft.backpack(), draft.gloves(), nextColor(draft.jacket()), draft.pants(), draft.accent()),
                () -> draft = new CharacterProfile.Loadout(draft.character(), draft.outfit(), draft.head(), draft.face(), draft.backpack(), draft.gloves(), draft.jacket(), nextColor(draft.pants()), draft.accent()),
                () -> draft = new CharacterProfile.Loadout(draft.character(), draft.outfit(), draft.head(), draft.face(), draft.backpack(), draft.gloves(), draft.jacket(), draft.pants(), nextColor(draft.accent()))};
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < 8; i++) {
            final int idx = i;
            Button b = button(names[i], () -> {
                actions[idx].run();
                customStatus.setText("");
                refreshCustomize();
            });
            b.setPrefWidth(250);
            customButtons[i] = b;
            grid.add(b, i % 2, i / 2);
        }
        customStatus = label("", "highscore-label");
        HBox row = new HBox(24, customPreview, grid);
        row.setAlignment(Pos.CENTER);
        HBox buttons = new HBox(10,
                small(button("APPLY", this::applyCustomize)),
                small(button("RESET LOOK", () -> {
                    draft = new CharacterProfile.Loadout(draft.character(), "default", "none", "none", false, false, -1, -1, -1);
                    customStatus.setText("");
                    refreshCustomize();
                })),
                small(backButton(this::openCharacter)));
        buttons.setAlignment(Pos.CENTER);
        customizePane = pane(10, label("CUSTOMIZE", "section-title"), row,
                label("Looks only - no effect on stats. Click APPLY to save.", "hint-label"), customStatus, buttons);
    }

    private void openCustomize() {
        draft = CharacterProfile.load();
        customStatus.setText("");
        refreshCustomize();
        show(customizePane);
    }

    private void refreshCustomize() {
        String[] text = {"OUTFIT: " + draft.outfit().toUpperCase(), "HEAD: " + draft.head().toUpperCase(), "FACE: " + draft.face().toUpperCase(),
                "BACKPACK: " + (draft.backpack() ? "ON" : "OFF"), "GLOVES: " + (draft.gloves() ? "ON" : "OFF"),
                "JACKET: " + colorName(draft.jacket()), "PANTS: " + colorName(draft.pants()), "ACCENT: " + colorName(draft.accent())};
        for (int i = 0; i < 8; i++) {
            customButtons[i].setText(text[i]);
        }
        customPreview.setImage(Cosmetics.sheet(draft));
    }

    private void applyCustomize() {
        if (CharacterProfile.selectLoadout(draft)) {
            customStatus.setText("Look saved - used in your next game");
        } else {
            customStatus.setText("Could not save the look - nothing changed");
            draft = CharacterProfile.load();
            refreshCustomize();
        }
    }

    // =========================== আগের খেলার রেকর্ড ===========================
    private void buildHistory() {
        historyGrid = new GridPane();
        historyGrid.setHgap(22);
        historyGrid.setVgap(4);
        historyGrid.setAlignment(Pos.CENTER);

        historyPane = pane(12,
                label("GAME HISTORY", "section-title"),
                label("Your last " + Profile.HISTORY_SIZE + " games (newest first)", "hint-label"),
                historyGrid,
                backButton(this::openProfile));
    }

    private void openHistory() {
        historyGrid.getChildren().clear();
        String[] head = {"#", "DATE", "SCORE", "TIME", "KILLS", "WAVE", "MODE"};
        for (int c = 0; c < head.length; c++) {
            historyGrid.add(label(head[c], "table-head"), c, 0);
        }
        List<Profile.GameRecord> list = Profile.history();
        if (list.isEmpty()) {
            historyGrid.add(label("No games recorded yet.", "hint-label"), 0, 1, 7, 1);
        }
        int best = Profile.getBestScore();
        // 20টির সবগুলো এক পর্দায় ধরে না, তাই সর্বশেষ ১০টি দেখাই (বাকিগুলো প্রোফাইলের মোটে গোনা আছে)
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            Profile.GameRecord r = list.get(i);
            String[] cells = {String.valueOf(i + 1), formatDate(r.when()), String.valueOf(r.score()),
                    Hud.formatTime(r.seconds()), String.valueOf(r.kills()), String.valueOf(r.wave()), r.mode()};
            String style = r.score() >= best && best > 0 ? "table-first" : "table-cell";   // সেরা স্কোরটি সোনালি
            for (int c = 0; c < cells.length; c++) {
                historyGrid.add(label(cells[c], style), c, i + 1);
            }
        }
        show(historyPane);
    }


    // =========================== কাম্পেইন: স্টেজ নির্বাচন ও স্টেজ শেষ ===========================
    private VBox campaignPane;
    private VBox stageCompletePane;
    private final List<Button> stageButtons = new ArrayList<>();
    private Label campaignSummary;
    private Runnable campaignReturn;
    private Label stageTitle;
    private Label stageStats;
    private Label stageNote;
    private Label stageStars;
    private Button nextStageButton;
    private int completedStage = -1;

    private void buildCampaign() {
        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(14);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < Campaign.stageCount(); i++) {
            final int index = i;
            Button card = new Button();
            styleButton(card, () -> actions.startCampaign(index));
            card.getStyleClass().remove("menu-button");
            card.getStyleClass().add("stage-card");
            card.setWrapText(true);
            stageButtons.add(card);
            grid.add(card, i % 3, i / 3);
        }
        campaignSummary = label("", "highscore-label");
        campaignPane = pane(10, label("CAMPAIGN", "section-title"), campaignSummary, grid,
                label("Finish a stage to unlock the next. Completed stages can be replayed.", "hint-label"),
                backButton(() -> campaignReturn.run()));
    }

    /** স্টেজ নির্বাচন: খোলা/বন্ধ/শেষ করা অবস্থা ও সেরা স্কোর ফাইল থেকে পড়ে দেখানো */
    private void openStageSelect(Runnable back) {
        campaignReturn = back;
        for (int i = 0; i < stageButtons.size(); i++) {
            Campaign.Stage s = Campaign.STAGES.get(i);
            boolean unlocked = Campaign.isUnlocked(i);
            String status = !unlocked ? "LOCKED"
                    : Campaign.isCompleted(i) ? starText(Campaign.stars(i)) + "  Best " + Campaign.bestScore(i) : "UNLOCKED";
            Button b = stageButtons.get(i);
            b.setText(s.number() + ". " + s.name().toUpperCase() + "\n" + s.goalText() + "\n" + status);
            b.setDisable(!unlocked);
            b.getStyleClass().remove("stage-done");
            if (Campaign.isCompleted(i)) {
                b.getStyleClass().add("stage-done");
            }
        }
        campaignSummary.setText("Completed " + Campaign.completedCount() + " / " + Campaign.stageCount());
        show(campaignPane);
    }

    private void buildStageComplete() {
        stageTitle = label("STAGE COMPLETE", "section-title");
        stageStats = label("", "info-label");
        stageNote = label("", "hint-label");
        stageStars = label("", "big-score");
        nextStageButton = button("NEXT STAGE", () -> actions.startCampaign(completedStage + 1));
        stageCompletePane = pane(12, stageTitle, stageStars, stageStats, stageNote,
                nextStageButton,
                button("REPLAY STAGE", () -> actions.startCampaign(completedStage)),
                button("STAGE SELECT", () -> openStageSelect(this::showMenu)),
                button("MAIN MENU", actions::toMenu));
    }

    /** ৩ তারার মধ্যে কয়টি পূর্ণ, যেমন "★★☆" */
    static String starText(int stars) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            sb.append(i < stars ? '★' : '☆');
        }
        return sb.toString();
    }

    public void showStageComplete(Game game, int stageIndex, boolean first) {
        showStageComplete(game, stageIndex, first, Math.max(1, Campaign.stars(stageIndex)));
    }

    /** স্টেজ শেষের পর্দা। first = প্রথমবার শেষ করা; stars = এবার কত তারা পেলেন */
    public void showStageComplete(Game game, int stageIndex, boolean first, int stars) {
        completedStage = stageIndex;
        Campaign.Stage s = Campaign.STAGES.get(stageIndex);
        stageTitle.setText("STAGE COMPLETE");
        stageStats.setText(s.name() + "     Score " + game.getScore() + "     Zombies " + game.getKills()
                + "     Time " + Hud.formatTime(game.getTime()));
        stageStars.setText(starText(stars));
        String goals = game.getGoals() == null ? "" : "Objectives " + game.getGoals().doneCount() + " / " + game.getGoals().goals().size() + "     ";
        stageNote.setText(goals + (first ? "Next stage unlocked!" : "Stage replayed.")
                + (stars < 3 ? "     Tip: health 50+ and a fast finish = 3 stars" : "     Perfect!"));
        nextStageButton.setVisible(true);
        nextStageButton.setManaged(true);
        show(stageCompletePane);
    }

    // =========================== বিজয় (শেষ স্টেজ শেষ) ===========================
    private VBox victoryPane;
    private Label victoryStats;
    private Label victoryStars;

    private void buildVictory() {
        Label title = label("VICTORY!", "section-title");
        title.setStyle("-fx-font-size: 64px; -fx-text-fill: #f1c40f;");
        victoryStars = label("", "big-score");
        victoryStats = label("", "info-label");
        victoryPane = pane(12, title,
                label("You held the line. The Dead Zone is behind you.", "highscore-label"),
                victoryStars, victoryStats,
                button("STAGE SELECT", () -> openStageSelect(this::showMenu)),
                button("ACHIEVEMENTS", () -> openAchievements(() -> show(victoryPane))),
                button("MAIN MENU", actions::toMenu));
    }

    public void showVictory(Game game, int stars) {
        victoryStars.setText("Final stage " + starText(stars) + "     Campaign " + Campaign.totalStars() + " / "
                + (Campaign.stageCount() * 3) + " ★");
        victoryStats.setText("Score " + game.getScore() + "     Zombies " + game.getKills() + "     Time "
                + Hud.formatTime(game.getTime()) + "     Stages " + Campaign.completedCount() + " / " + Campaign.stageCount());
        show(victoryPane);
    }

    // =========================== অ্যাচিভমেন্ট (ব্যাজ) ===========================
    private void buildAchievements() {
        achievementsGrid = new GridPane();
        achievementsGrid.setHgap(14);
        achievementsGrid.setVgap(2);
        achievementsGrid.setAlignment(Pos.CENTER);

        achievementsCount = label("", "highscore-label");

        achievementsPane = pane(8,
                label("ACHIEVEMENTS", "section-title"),
                achievementsCount,
                achievementsGrid,
                backButton(() -> achievementsReturn.run()));
    }

    /** পাওয়া ব্যাজ সোনালি ★ দিয়ে; বাকিগুলো ধূসর ○ ও এখন পর্যন্ত অগ্রগতিসহ। ফাইল থেকে পড়া তথ্য। */
    private void openAchievements(Runnable back) {
        achievementsReturn = back;
        achievementsGrid.getChildren().clear();

        int done = 0;
        int row = 0;
        for (Achievements.Def d : Achievements.LIST) {
            boolean got = Achievements.isUnlocked(d.id());
            if (got) {
                done++;
            }
            String style = got ? "ach-unlocked" : "ach-locked";
            achievementsGrid.add(label(got ? "★" : "○", style), 0, row);
            achievementsGrid.add(label(d.title(), style), 1, row);
            achievementsGrid.add(label(d.description(), got ? "ach-desc" : "ach-locked"), 2, row);
            Label right = label(got ? "+" + d.reward() + " pts" : progressText(d), got ? "ach-unlocked" : "ach-locked");
            achievementsGrid.add(right, 3, row);
            row++;
        }
        achievementsCount.setText("Unlocked " + done + " / " + Achievements.LIST.size());
        show(achievementsPane);
    }

    // ব্যাজ পাওয়া না গেলে সারাজীবনের মোট অগ্রগতি দেখানো (যেমন 123 / 500)
    private String progressText(Achievements.Def d) {
        if (d.lifetime()) {
            return Math.min(Achievements.lifetime(d.stat()), d.target()) + " / " + d.target();
        }
        return "in one game";
    }

    // =========================== পজ ===========================
    private void buildPause() {
        pauseStats = label("", "info-label");
        pausePane = pane(12,
                label("PAUSED", "section-title"),
                pauseStats,
                button("RESUME", actions::resume),
                button("RESTART", actions::restart),
                button("SETTINGS", () -> openSettings(() -> show(pausePane))),
                button("MAIN MENU", actions::toMenu),
                label("ESC / P to resume", "hint-label"));
    }

    // =========================== গেম ওভার ===========================
    private void buildGameOver() {
        overTitle = label("GAME OVER", "section-title");
        overTitle.setStyle("-fx-font-size: 56px;");
        overScore = label("0", "big-score");
        overTime = label("", "stat-value");
        overKills = label("", "stat-value");
        overWave = label("", "stat-value");
        overBest = label("", "highscore-label");
        overSaved = label("", "hint-label");
        overMissions = label("", "hint-label");
        overRecords = label("", "record-line");
        countUp.addListener((obs, o, n) -> overScore.setText(String.valueOf((int) n.doubleValue())));

        HBox stats = new HBox(14,
                statCard("SCORE", overScore),
                statCard("SURVIVED", overTime),
                statCard("ZOMBIES", overKills),
                statCard("WAVE", overWave));
        stats.setAlignment(Pos.CENTER);

        nameField = new TextField();
        nameField.setPromptText("Enter your name");
        nameField.getStyleClass().add("name-field");
        nameField.setOnAction(e -> saveScore());

        saveButton = new Button("SAVE SCORE");
        styleButton(saveButton, () -> saveScore());
        saveButton.setPrefWidth(170);

        nameBox = new HBox(10, nameField, saveButton);
        nameBox.setAlignment(Pos.CENTER);

        HBox buttons = new HBox(10,
                small(button("RESTART", actions::restart)),
                small(button("LEADERBOARD", () -> openLeaderboard(() -> show(gameOverPane)))));
        HBox buttons2 = new HBox(10,
                small(button("ACHIEVEMENTS", () -> openAchievements(() -> show(gameOverPane)))),
                small(button("MAIN MENU", actions::toMenu)));
        buttons.setAlignment(Pos.CENTER);
        buttons2.setAlignment(Pos.CENTER);

        gameOverStageSelect = small(button("STAGE SELECT", () -> openStageSelect(() -> show(gameOverPane))));
        gameOverStageSelect.setVisible(false);
        gameOverStageSelect.setManaged(false);
        gameOverPane = pane(8, overTitle, stats, overBest, overRecords, overMissions, nameBox, overSaved, buttons, buttons2, gameOverStageSelect);
    }

    private VBox statCard(String title, Label value) {
        VBox card = new VBox(4, label(title, "stat-title"), value);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("stat-card");
        return card;
    }

    private Button small(Button b) {
        b.setPrefWidth(214);
        return b;
    }

    private void saveScore() {
        if (saveButton.isDisabled()) {
            return;
        }
        actions.saveScore(nameField.getText());
        saveButton.setDisable(true);
        nameField.setDisable(true);
        overSaved.setText("Score saved to the leaderboard!");
    }

    // =========================== ছোট সাহায্যকারী ===========================
    /** স্ক্রিনের কাঠামো: গাঢ় আবরণের মাঝে ফ্রেমে-বাঁধা কার্ড */
    private VBox pane(double spacing, Node... children) {
        VBox card = new VBox(spacing, children);
        card.setAlignment(Pos.CENTER);
        card.getStyleClass().add("card");
        card.setMaxSize(VBox.USE_PREF_SIZE, VBox.USE_PREF_SIZE);

        VBox root = new VBox(card);
        root.setAlignment(Pos.CENTER);
        root.getStyleClass().add("overlay");
        root.setVisible(false);
        return root;
    }

    private Label label(String text, String styleClass) {
        Label l = new Label(text);
        l.getStyleClass().add(styleClass);
        return l;
    }

    private Button button(String text, Runnable action) {
        Button b = new Button(text);
        styleButton(b, action);
        return b;
    }

    /** "BACK" বোতাম: আলাদা শব্দ করে */
    private Button backButton(Runnable action) {
        Button b = new Button("BACK");
        styleButton(b, action);
        b.getProperties().put("back", true);
        return b;
    }

    // সব বোতামে একই আচরণ: ক্লিক-শব্দ, হোভারে শব্দ + সামান্য বড় হওয়া
    private void styleButton(Button b, Runnable action) {
        b.getStyleClass().add("menu-button");
        b.setFocusTraversable(false);   // কিবোর্ডের Space/তীর যেন বোতামে না লাগে
        b.setOnAction(e -> {
            sound.play(b.getProperties().containsKey("back") ? "ui_back" : "click", 0.5);
            action.run();
        });
        b.setOnMouseEntered(e -> {
            if (!b.isDisabled()) {
                sound.play("ui_hover", 0.35);
                grow(b, 1.05);
            }
        });
        b.setOnMouseExited(e -> grow(b, 1.0));
    }

    private void grow(Node n, double to) {
        if (!animations) {
            return;
        }
        ScaleTransition st = new ScaleTransition(Duration.millis(110), n);
        st.setToX(to);
        st.setToY(to);
        st.play();
    }
}
