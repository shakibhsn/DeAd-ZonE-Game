package com.deadzone;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.media.AudioClip;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.util.Duration;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * SoundManager = সব সাউন্ড ও মিউজিক এক জায়গায় (resources/sounds/ থেকে)।
 * সাউন্ডে সমস্যা হলে গেম ক্র্যাশ করে না, শুধু চুপ থাকে।
 *
 * মিউজিক: তিনটি ট্র্যাক — মেনু (অন্ধকার পরিবেশ), খেলা, বস-লড়াই। ট্র্যাক বদলালে আগেরটা ধীরে মিলিয়ে যায়
 * আর নতুনটা ধীরে ফুটে ওঠে (crossfade)। সব শব্দ ও মিউজিক এই প্রজেক্টে কোড দিয়ে বানানো
 * (tools/AudioGenerator.java), তাই লাইসেন্স-সমস্যা নেই।
 */
public class SoundManager {

    /** মিউজিক ট্র্যাক */
    public enum Track {
        MENU("music_menu"),
        DARK("music_dark"),
        GAME("music"),
        BOSS("music_boss");

        final String file;

        Track(String file) {
            this.file = file;
        }
    }

    private static final String[] EFFECTS = {
            // অস্ত্র
            "shoot_pistol", "shoot_shotgun", "shoot_smg", "shoot_rifle", "reload", "reload_done", "empty",
            // জম্বি
            "hit", "death", "groan", "zombie_attack", "spit", "boss_roar", "boss_stomp",
            // প্লেয়ার
            "hurt", "melee", "heartbeat", "gameover",
            // পিকআপ ও লুট
            "pickup", "pickup_ammo", "pickup_health", "pickup_weapon", "crate",
            // মিশন ও ওয়েভ
            "wave", "mission", "achievement",
            // মেনু
            "click", "ui_hover", "ui_back", "whoosh",
            // কাম্পেইন উদ্দেশ্য ও আপগ্রেড
            "key", "generator_on", "door_open", "upgrade"
    };

    private static final double MUSIC_GAIN = 0.7;   // মিউজিক স্লাইডারের সর্বোচ্চ মান আসল আওয়াজের কত অংশ

    private final Map<String, AudioClip> clips = new HashMap<>();
    private final Map<Track, MediaPlayer> players = new EnumMap<>(Track.class);
    private final Map<Track, DoubleProperty> fades = new EnumMap<>(Track.class);
    private final Map<Track, Timeline> fadeLines = new EnumMap<>(Track.class);
    private final Random random = new Random();

    private Track current;               // যে ট্র্যাক এখন বাজছে (বা পজ হয়ে আছে)
    private boolean paused;
    private boolean muted = false;
    private double sfxVolume = Settings.getSfxVolume();
    private double musicVolume = Settings.getMusicVolume();

    public SoundManager() {
        for (String name : EFFECTS) {
            try {
                String url = SoundManager.class.getResource("/sounds/" + name + ".wav").toExternalForm();
                clips.put(name, new AudioClip(url));
            } catch (Exception e) {
                System.out.println("Sound load failed: " + name);
            }
        }
        for (Track track : Track.values()) {
            try {
                String url = SoundManager.class.getResource("/sounds/" + track.file + ".wav").toExternalForm();
                MediaPlayer player = new MediaPlayer(new Media(url));
                player.setCycleCount(MediaPlayer.INDEFINITE);
                DoubleProperty fade = new SimpleDoubleProperty(0);
                fade.addListener((obs, o, n) -> applyVolume(track));
                players.put(track, player);
                fades.put(track, fade);
                applyVolume(track);
            } catch (Exception e) {
                System.out.println("Music load failed: " + track);
            }
        }
    }

    // =========================== সাউন্ড ইফেক্ট ===========================
    public void play(String name, double volume) {
        AudioClip clip = clips.get(name);
        if (clip != null && !muted) {
            clip.play(volume * sfxVolume);
        }
    }

    /** একই শব্দ বারবার বাজলে একঘেয়ে লাগে, তাই গতি (pitch) সামান্য এলোমেলো করে বাজানো */
    public void playVaried(String name, double volume) {
        AudioClip clip = clips.get(name);
        if (clip != null && !muted) {
            double rate = 0.93 + random.nextDouble() * 0.14;
            clip.play(volume * sfxVolume, 0, rate, 0, 0);
        }
    }

    public void setSfxVolume(double value) {
        sfxVolume = value;
        Settings.setSfxVolume(value);
    }

    public double getSfxVolume() {
        return sfxVolume;
    }

    // =========================== মিউজিক ===========================
    public void setMusicVolume(double value) {
        musicVolume = value;
        for (Track t : players.keySet()) {
            applyVolume(t);
        }
        Settings.setMusicVolume(value);
    }

    public double getMusicVolume() {
        return musicVolume;
    }

    private void applyVolume(Track track) {
        MediaPlayer p = players.get(track);
        DoubleProperty fade = fades.get(track);
        if (p != null && fade != null) {
            p.setVolume(musicVolume * MUSIC_GAIN * fade.get());
        }
    }

    private void fadeTo(Track track, double target, double seconds, Runnable after) {
        DoubleProperty fade = fades.get(track);
        if (fade == null) {
            return;
        }
        Timeline old = fadeLines.get(track);
        if (old != null) {
            old.stop();
        }
        Timeline line = new Timeline(new KeyFrame(Duration.seconds(seconds), new KeyValue(fade, target)));
        line.setOnFinished(e -> {
            if (after != null) {
                after.run();
            }
        });
        fadeLines.put(track, line);
        line.play();
    }

    /**
     * ট্র্যাক বদলে বাজানো: আগেরটা ধীরে মিলিয়ে যায়, নতুনটা ধীরে ফুটে ওঠে।
     * একই ট্র্যাক আগে থেকেই বাজলে কিছু করে না। পজের পর ফিরলে একই জায়গা থেকে চলে।
     */
    public void playTrack(Track track, double fadeSeconds) {
        if (!players.containsKey(track)) {
            return;
        }
        if (track == current && !paused) {
            return;
        }
        if (current != null && current != track) {
            Track old = current;
            MediaPlayer oldPlayer = players.get(old);
            fadeTo(old, 0, fadeSeconds, () -> {
                if (old != current) {
                    oldPlayer.pause();
                }
            });
        }
        boolean resume = track == current;
        current = track;
        paused = false;
        if (!muted) {
            MediaPlayer p = players.get(track);
            if (!resume && fades.get(track).get() <= 0.01) {
                p.seek(Duration.ZERO);
            }
            p.play();
        }
        fadeTo(track, 1, fadeSeconds, null);
    }

    public Track getCurrentTrack() {
        return current;
    }

    /** খেলা চলাকালীন ট্র্যাক (আগের নাম বজায় রাখা হলো) */
    public void playMusic() {
        playTrack(current == null ? Track.GAME : current, 0.6);
    }

    /**
     * সব ট্র্যাক থামানো — শুধু current নয়। ট্র্যাক বদলের সময় আগের ট্র্যাকটা ধীরে মিলিয়ে যাচ্ছে থাকলে সেটাও
     * বাজতে থাকত (পজ/মিউটের পরেও শোনা যেত); তাই বাকিগুলোর fade সাথে সাথে শেষ করে থামাই।
     */
    private void pauseAllPlayers() {
        for (Map.Entry<Track, MediaPlayer> e : players.entrySet()) {
            if (e.getKey() != current) {
                Timeline line = fadeLines.get(e.getKey());
                if (line != null) {
                    line.stop();
                }
                fades.get(e.getKey()).set(0);
            }
            e.getValue().pause();
        }
    }

    public void pauseMusic() {
        paused = true;
        pauseAllPlayers();
    }

    public void stopMusic() {
        paused = false;
        for (Map.Entry<Track, MediaPlayer> e : players.entrySet()) {
            Timeline line = fadeLines.get(e.getKey());
            if (line != null) {
                line.stop();
            }
            fades.get(e.getKey()).set(0);
            e.getValue().stop();
        }
        current = null;
    }

    /** মিউজিক ধীরে মিলিয়ে থামানো (গেম ওভারে) */
    public void fadeOutMusic(double seconds) {
        if (current == null) {
            return;
        }
        Track t = current;
        MediaPlayer p = players.get(t);
        current = null;
        paused = false;
        fadeTo(t, 0, seconds, () -> {
            if (current != t) {
                p.pause();
            }
        });
    }

    /** M চাপলে চালু/বন্ধ */
    public boolean toggleMute() {
        muted = !muted;
        if (muted) {
            pauseAllPlayers();
        } else if (current != null && !paused) {
            players.get(current).play();      // পজ অবস্থায় আনমিউট করলে মিউজিক বাজে না; resume এ বাজবে
        }
        return muted;
    }

    public void setMuted(boolean value) {
        if (muted != value) {
            toggleMute();
        }
    }

    public boolean isMuted() {
        return muted;
    }
}
