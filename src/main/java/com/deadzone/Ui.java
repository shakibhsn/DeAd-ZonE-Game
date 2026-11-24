package com.deadzone;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Ui = JavaFX এর Label, Button, Slider, TextField দিয়ে বানানো সব স্ক্রিন:
 * মেইন মেনু, নির্দেশনা, সেটিংস, লিডারবোর্ড, পজ ও গেম ওভার। গেমের নিয়ম এখানে নেই।
 */
public class Ui {

    /** বোতাম চাপলে Main এ কী হবে */
    public interface Actions {
        void start();

        void resume();

        void toMenu();

        void quit();

        void saveScore(String name);
    }

    private final Actions actions;
    private final SoundManager sound;
    private Scene scene;

    private VBox menuPane;
    private VBox instructionsPane;
    private VBox settingsPane;
    private VBox leaderboardPane;
    private VBox pausePane;
    private VBox gameOverPane;

    private Label menuBest;
    private GridPane leaderboardGrid;

    private Label overStats;
    private Label overBest;
    private Label overSaved;
    private HBox nameBox;
    private TextField nameField;
    private Button saveButton;

    // "পিছনে" বোতাম কোথায় ফিরবে (মেনু, পজ বা গেম ওভার)
    private Runnable settingsReturn;
    private Runnable leaderboardReturn;

    public Ui(Actions actions, SoundManager sound) {
        this.actions = actions;
        this.sound = sound;
        buildMenu();
        buildInstructions();
        buildSettings();
        buildLeaderboard();
        buildPause();
        buildGameOver();
    }

    public List<Node> panes() {
        return List.of(menuPane, instructionsPane, settingsPane, leaderboardPane, pausePane, gameOverPane);
    }

    public void setScene(Scene scene) {
        this.scene = scene;
    }

    // =========================== দেখানো/লুকানো ===========================
    private void show(VBox visible) {
        for (Node pane : panes()) {
            pane.setVisible(pane == visible);
        }
        if (scene != null) {
            // খেলার সময় (কোনো স্ক্রিন নেই) কার্সর লুকানো, ক্রসহেয়ার আছে
            scene.setCursor(visible == null ? Cursor.NONE : Cursor.DEFAULT);
            if (visible == null) {
                scene.getRoot().requestFocus(); // TextField থেকে ফোকাস সরানো, যেন WASD ঠিক কাজ করে
            }
        }
    }

    public void hideAll() {
        show(null);
    }

    public void showMenu() {
        menuBest.setText("BEST SCORE: " + Leaderboard.bestScore());
        show(menuPane);
    }

    public void showPause() {
        show(pausePane);
    }

    public void showGameOver(Game game, boolean qualifies) {
        overStats.setText("Score " + game.getScore() + "     Survived " + Hud.formatTime(game.getTime())
                + "     Zombies " + game.getKills() + "     Wave " + game.getWave());
        overBest.setText(qualifies && game.getScore() >= Leaderboard.bestScore() ? "NEW HIGH SCORE!"
                : "Best: " + Math.max(Leaderboard.bestScore(), 0));
        overSaved.setText("");
        nameBox.setVisible(qualifies);
        nameBox.setManaged(qualifies);
        saveButton.setDisable(false);
        nameField.setDisable(false);
        nameField.setText(Leaderboard.getLastName());
        show(gameOverPane);
        if (qualifies) {
            nameField.requestFocus();
        }
    }

    // =========================== মেইন মেনু ===========================
    private void buildMenu() {
        menuBest = label("", "highscore-label");
        Button start = button("START GAME", actions::start);
        VBox.setMargin(start, new Insets(18, 0, 0, 0));

        menuPane = pane(
                label("DEAD ZONE", "menu-title"),
                label("SIDE-SCROLLING ZOMBIE SURVIVAL", "sub-title"),
                menuBest,
                start,
                button("INSTRUCTIONS", () -> show(instructionsPane)),
                button("LEADERBOARD", () -> openLeaderboard(this::showMenu)),
                button("SETTINGS", () -> openSettings(this::showMenu)),
                button("QUIT", actions::quit));
        menuPane.setStyle("-fx-background-color: rgba(8, 8, 10, 0.6);");
    }

    // =========================== নির্দেশনা ===========================
    private void buildInstructions() {
        GridPane grid = new GridPane();
        grid.setHgap(24);
        grid.setVgap(6);
        grid.setAlignment(Pos.CENTER);
        String[][] rows = {
                {"A / D  or  ← →", "Move (hold Shift to run)"},
                {"Space / W", "Jump (hold = higher)"},
                {"Mouse", "Aim"},
                {"Left click", "Shoot"},
                {"R", "Reload (needs reserve ammo)"},
                {"F  or  Right click", "Melee attack (no ammo needed)"},
                {"1 / 2 / Q / Wheel", "Switch weapon"},
                {"E", "Open ammo crates & supply boxes"},
                {"ESC / P", "Pause"},
                {"M", "Mute"}
        };
        for (int i = 0; i < rows.length; i++) {
            Label key = label(rows[i][0], "help-key");
            Label text = label(rows[i][1], "help-text");
            grid.add(key, 0, i);
            grid.add(text, 1, i);
        }

        Label tip1 = label("Ammo is LIMITED. Search crates, find hidden supply boxes, pick up zombie drops.", "hint-label");
        Label tip2 = label("Walkers, Runners and tough Brutes get stronger every wave. Score = kills + survival time.", "hint-label");

        instructionsPane = pane(
                label("HOW TO PLAY", "panel-title"),
                grid, tip1, tip2,
                button("BACK", this::showMenu));
    }

    // =========================== সেটিংস ===========================
    private void buildSettings() {
        Slider music = new Slider(0, 1, Settings.getMusicVolume());
        Slider sfx = new Slider(0, 1, Settings.getSfxVolume());
        music.setMaxWidth(270);
        sfx.setMaxWidth(270);
        music.valueProperty().addListener((obs, oldV, newV) -> sound.setMusicVolume(newV.doubleValue()));
        sfx.valueProperty().addListener((obs, oldV, newV) -> sound.setSfxVolume(newV.doubleValue()));

        Button difficulty = new Button();
        difficulty.getStyleClass().add("menu-button");
        difficulty.setFocusTraversable(false);
        difficulty.setText("Difficulty: " + Settings.getDifficulty().getLabel());
        difficulty.setOnAction(e -> {
            sound.play("click", 0.5);
            Settings.Difficulty next = Settings.getDifficulty().next();
            Settings.setDifficulty(next);
            difficulty.setText("Difficulty: " + next.getLabel());
        });

        settingsPane = pane(
                label("SETTINGS", "panel-title"),
                label("Music Volume", "info-label"), music,
                label("Sound Effects Volume", "info-label"), sfx,
                difficulty,
                label("Difficulty applies from the next game.", "hint-label"),
                button("BACK", () -> settingsReturn.run()));
    }

    private void openSettings(Runnable back) {
        settingsReturn = back;
        show(settingsPane);
    }

    // =========================== লিডারবোর্ড ===========================
    private void buildLeaderboard() {
        leaderboardGrid = new GridPane();
        leaderboardGrid.setHgap(26);
        leaderboardGrid.setVgap(5);
        leaderboardGrid.setAlignment(Pos.CENTER);

        leaderboardPane = pane(
                label("LEADERBOARD", "panel-title"),
                leaderboardGrid,
                button("BACK", () -> leaderboardReturn.run()));
    }

    private void openLeaderboard(Runnable back) {
        leaderboardReturn = back;
        leaderboardGrid.getChildren().clear();

        String[] head = {"#", "NAME", "SCORE", "TIME", "KILLS", "WAVE"};
        for (int c = 0; c < head.length; c++) {
            leaderboardGrid.add(label(head[c], "table-head"), c, 0);
        }

        List<Leaderboard.Entry> entries = Leaderboard.load();
        if (entries.isEmpty()) {
            leaderboardGrid.add(label("No scores yet. Survive to be the first!", "hint-label"), 0, 1, 6, 1);
        }
        for (int i = 0; i < entries.size(); i++) {
            Leaderboard.Entry e = entries.get(i);
            String[] cells = {String.valueOf(i + 1), e.name(), String.valueOf(e.score()),
                    Hud.formatTime(e.seconds()), String.valueOf(e.kills()), String.valueOf(e.wave())};
            for (int c = 0; c < cells.length; c++) {
                leaderboardGrid.add(label(cells[c], "table-cell"), c, i + 1);
            }
        }
        show(leaderboardPane);
    }

    // =========================== পজ ===========================
    private void buildPause() {
        pausePane = pane(
                label("PAUSED", "panel-title"),
                button("RESUME", actions::resume),
                button("RESTART", actions::start),
                button("SETTINGS", () -> openSettings(this::showPause)),
                button("MAIN MENU", actions::toMenu));
    }

    // =========================== গেম ওভার ===========================
    private void buildGameOver() {
        overStats = label("", "info-label");
        overBest = label("", "highscore-label");
        overSaved = label("", "hint-label");

        nameField = new TextField();
        nameField.setPromptText("Enter your name");
        nameField.getStyleClass().add("name-field");
        nameField.setOnAction(e -> saveScore());

        saveButton = new Button("SAVE SCORE");
        saveButton.getStyleClass().add("menu-button");
        saveButton.setFocusTraversable(false);
        saveButton.setPrefWidth(160);
        saveButton.setOnAction(e -> {
            sound.play("click", 0.5);
            saveScore();
        });

        nameBox = new HBox(10, nameField, saveButton);
        nameBox.setAlignment(Pos.CENTER);

        gameOverPane = pane(
                label("GAME OVER", "panel-title"),
                overStats,
                overBest,
                nameBox,
                overSaved,
                button("RESTART", actions::start),
                button("LEADERBOARD", () -> openLeaderboard(() -> show(gameOverPane))),
                button("MAIN MENU", actions::toMenu));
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
    private VBox pane(Node... children) {
        VBox box = new VBox(12, children);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("overlay");
        box.setVisible(false);
        return box;
    }

    private Label label(String text, String styleClass) {
        Label l = new Label(text);
        l.getStyleClass().add(styleClass);
        return l;
    }

    private Button button(String text, Runnable action) {
        Button b = new Button(text);
        b.getStyleClass().add("menu-button");
        b.setFocusTraversable(false);   // কিবোর্ডের Space/তীর যেন বোতামে না লাগে
        b.setOnAction(e -> {
            sound.play("click", 0.5);
            action.run();
        });
        return b;
    }
}
