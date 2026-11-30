package com.deadzone;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Main = উইন্ডো, গেম লুপ ও অবস্থা (state) পরিবর্তন। সব জোড়া লাগানোর জায়গা।
 *  - Game: খেলার নিয়ম
 *  - Ui: মেনু/বোতাম
 *  - Hud: পর্দার তথ্য
 *  - MenuBackdrop: মেনুর পেছনের চলমান দৃশ্য
 *  - SoundManager: শব্দ ও মিউজিক (মেনু / খেলা / বস — ট্র্যাক বদলে ধীরে মিলিয়ে-ফুটে)
 *  - Input: কিবোর্ড/মাউস
 */
public class Main extends Application implements Ui.Actions {

    private enum State { MENU, PLAYING, PAUSED, GAME_OVER }

    private static final double BLUR_RADIUS = 4;   // পজ ও গেম ওভারে খেলার দৃশ্য ঝাপসা

    private State state = State.MENU;

    private final Input input = new Input();
    private final MenuBackdrop backdrop = new MenuBackdrop();
    private Canvas canvas;
    private SoundManager sound;
    private Game game;
    private Ui ui;

    @Override
    public void start(Stage stage) {
        canvas = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setImageSmoothing(false);   // পিক্সেল-আর্ট তীক্ষ্ণ থাকে

        sound = new SoundManager();
        game = new Game(sound);
        ui = new Ui(this, sound);

        StackPane root = new StackPane(canvas);
        root.getChildren().addAll(ui.panes());
        root.setFocusTraversable(true);

        Scene scene = new Scene(root, Config.WIDTH, Config.HEIGHT);
        scene.getStylesheets().add(Main.class.getResource("/style.css").toExternalForm());
        ui.setScene(scene);
        input.attach(scene);
        input.setKeyListener(this::onKey);

        stage.setTitle("Dead Zone - Side Scroller");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();

        toMenu();
        startGameLoop(gc);
    }

    // ESC/P = পজ, H = মিশন তালিকা, M = মিউট (খেলার সময় ও পজে)
    private void onKey(KeyCode code) {
        if (code == KeyCode.ESCAPE || code == KeyCode.P) {
            if (state == State.PLAYING) {
                state = State.PAUSED;
                sound.pauseMusic();
                canvas.setEffect(new GaussianBlur(BLUR_RADIUS));
                ui.showPause(game);
            } else if (state == State.PAUSED) {
                resume();
            }
        } else if (code == KeyCode.H && (state == State.PLAYING || state == State.PAUSED)) {
            game.toggleMissionPanel();      // H = মিশন তালিকা দেখানো/লুকানো
        } else if (code == KeyCode.M && (state == State.PLAYING || state == State.PAUSED)) {
            sound.toggleMute();
        }
    }

    private void startGameLoop(GraphicsContext gc) {
        AnimationTimer timer = new AnimationTimer() {
            private long lastTime = 0;

            @Override
            public void handle(long now) {
                if (lastTime == 0) {
                    lastTime = now;
                    return;
                }
                double dt = (now - lastTime) / 1_000_000_000.0;
                lastTime = now;
                if (dt > 0.05) {
                    dt = 0.05;
                }

                if (state == State.MENU) {
                    backdrop.update(dt);
                } else if (state == State.PLAYING) {
                    game.update(dt, input);
                    // বস থাকলে উত্তেজনার মিউজিক, চলে গেলে স্বাভাবিক মিউজিকে ফেরা
                    sound.playTrack(game.getBoss() != null ? SoundManager.Track.BOSS : SoundManager.Track.GAME, 1.2);
                    if (game.isOver()) {
                        gameOver();
                    }
                }
                render(gc);
            }
        };
        timer.start();
    }

    private void render(GraphicsContext gc) {
        if (state == State.MENU) {
            backdrop.draw(gc);
            return;
        }
        game.draw(gc);
        Hud.draw(gc, game, input, sound.isMuted(), state == State.PLAYING);
    }

    // =========================== Ui.Actions ===========================
    @Override
    public void start() {
        input.clear();
        canvas.setEffect(null);
        game.reset(Settings.getDifficulty(), Math.max(Profile.getBestScore(), Leaderboard.bestScore()));
        state = State.PLAYING;
        ui.hideAll();
        sound.playTrack(SoundManager.Track.GAME, 1.0);
    }

    @Override
    public void resume() {
        input.clear();
        canvas.setEffect(null);
        state = State.PLAYING;
        ui.hideAll();
        sound.playMusic();
    }

    @Override
    public void toMenu() {
        state = State.MENU;
        canvas.setEffect(null);
        game.reset(Settings.getDifficulty(), Math.max(Profile.getBestScore(), Leaderboard.bestScore()));   // আগের খেলার অগ্রগতি জমা হয়ে যায়
        ui.showMenu();
        sound.stopMusic();                       // খেলার মিউজিক পুরোপুরি বন্ধ; মেনুর নিজস্ব মিউজিক ধীরে শুরু
        sound.playTrack(SoundManager.Track.MENU, 1.2);
    }

    @Override
    public void quit() {
        Platform.exit();
    }

    @Override
    public void saveScore(String name) {
        String clean = Leaderboard.cleanName(name);
        Leaderboard.setLastName(clean);
        Leaderboard.add(game.getDifficulty(), new Leaderboard.Entry(clean, game.getScore(), (int) game.getTime(),   // খেলা যে কঠিনতায় হয়েছে, তার তালিকায়
                game.getKills(), game.getWave()));
    }

    private void gameOver() {
        state = State.GAME_OVER;
        sound.fadeOutMusic(1.5);
        input.clear();
        canvas.setEffect(new GaussianBlur(BLUR_RADIUS));
        ui.showGameOver(game, Leaderboard.qualifies(game.getDifficulty(), game.getScore()));
    }

    /** অ্যাপ বন্ধ হওয়ার সময়: চলমান খেলার অগ্রগতি (মোট জম্বি ইত্যাদি) সেভ */
    @Override
    public void stop() {
        if (game != null) {
            game.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
