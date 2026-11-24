package com.deadzone;

import javafx.scene.media.AudioClip;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;

import java.util.HashMap;
import java.util.Map;

/**
 * SoundManager = সব সাউন্ড ও মিউজিক এক জায়গায় (resources/sounds/ থেকে)।
 * সাউন্ডে সমস্যা হলে গেম ক্র্যাশ করে না, শুধু চুপ থাকে।
 */
public class SoundManager {

    private static final String[] EFFECTS = {
            "shoot_pistol", "shoot_shotgun", "reload", "empty", "hit", "death", "hurt",
            "pickup", "click", "groan", "melee", "crate", "wave"
    };

    private final Map<String, AudioClip> clips = new HashMap<>();
    private MediaPlayer music;
    private boolean muted = false;
    private double sfxVolume = Settings.getSfxVolume();

    public SoundManager() {
        for (String name : EFFECTS) {
            try {
                String url = SoundManager.class.getResource("/sounds/" + name + ".wav").toExternalForm();
                clips.put(name, new AudioClip(url));
            } catch (Exception e) {
                System.out.println("Sound load failed: " + name);
            }
        }
        try {
            String url = SoundManager.class.getResource("/sounds/music.wav").toExternalForm();
            music = new MediaPlayer(new Media(url));
            music.setCycleCount(MediaPlayer.INDEFINITE);
            setMusicVolume(Settings.getMusicVolume());
        } catch (Exception e) {
            System.out.println("Music load failed");
        }
    }

    public void play(String name, double volume) {
        AudioClip clip = clips.get(name);
        if (clip != null && !muted) {
            clip.play(volume * sfxVolume);
        }
    }

    public void setSfxVolume(double value) {
        sfxVolume = value;
        Settings.setSfxVolume(value);
    }

    public void setMusicVolume(double value) {
        if (music != null) {
            music.setVolume(value * 0.7);
        }
        Settings.setMusicVolume(value);
    }

    public void playMusic() {
        if (music != null && !muted) {
            music.play();
        }
    }

    public void pauseMusic() {
        if (music != null) {
            music.pause();
        }
    }

    public void stopMusic() {
        if (music != null) {
            music.stop();
        }
    }

    /** M চাপলে চালু/বন্ধ */
    public boolean toggleMute() {
        muted = !muted;
        if (music != null) {
            if (muted) {
                music.pause();
            } else {
                music.play();
            }
        }
        return muted;
    }

    public boolean isMuted() {
        return muted;
    }
}
