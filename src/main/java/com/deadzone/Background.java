package com.deadzone;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;

/**
 * Background = পেছনের দৃশ্য, কয়েক স্তরে (parallax)।
 * দূরের স্তর ধীরে সরে, কাছের স্তর দ্রুত, তাই গভীরতার অনুভূতি আসে।
 * কাম্পেইন স্টেজে setTheme() দিয়ে ছবি, কুয়াশার রং ও অন্ধকার কিনারা বদলায়; null দিলে আগের (Endless) রূপ।
 */
public class Background {

    private final double screenWidth;
    private final double screenHeight;

    // fog ও vignette একবারই বানাই (theme বদলালে আবার), প্রতি ফ্রেমে নয়
    private LinearGradient fog;
    private RadialGradient vignette;
    private String sky = "bg_sky.png";
    private String far = "bg_far.png";
    private String mid = "bg_mid.png";
    private String near = "bg_near.png";

    public Background(double screenWidth, double screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        setTheme(null);
    }

    public void setTheme(StageTheme theme) {
        Color fogColor = theme == null ? Color.rgb(110, 60, 90, 0.35) : theme.fog();
        double vignetteAlpha = theme == null ? 0.6 : theme.vignette();
        sky = theme == null ? "bg_sky.png" : theme.sky();
        far = theme == null ? "bg_far.png" : theme.far();
        mid = theme == null ? "bg_mid.png" : theme.mid();
        near = theme == null ? "bg_near.png" : theme.near();

        fog = new LinearGradient(0, screenHeight * 0.45, 0, screenHeight, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.color(fogColor.getRed(), fogColor.getGreen(), fogColor.getBlue(), 0)),
                new Stop(1, fogColor));

        vignette = new RadialGradient(0, 0, screenWidth / 2, screenHeight / 2, screenWidth * 0.65, false,
                CycleMethod.NO_CYCLE,
                new Stop(0.55, Color.rgb(0, 0, 0, 0)),
                new Stop(1, Color.rgb(0, 0, 0, vignetteAlpha)));
    }

    /** আকাশ + দূরের শহর + কাছের ধ্বংসস্তূপ + কুয়াশা (জগতের আগে আঁকতে হয়) */
    public void drawBack(GraphicsContext gc, double cameraX) {
        gc.drawImage(Assets.image(sky), 0, 0, screenWidth, screenHeight);
        drawLayer(gc, Assets.image(far), cameraX * 0.15);
        drawLayer(gc, Assets.image(mid), cameraX * 0.4);
        gc.setGlobalAlpha(0.6);                                    // কাছের গাঢ় ছায়া-স্তর: খুঁটি, তার, ভাঙা দেয়াল (৪র্থ parallax)
        drawLayer(gc, Assets.image(near), cameraX * 0.7);
        gc.setGlobalAlpha(1.0);

        gc.setFill(fog);
        gc.fillRect(0, 0, screenWidth, screenHeight);
    }

    /** সবার উপরে অন্ধকার কিনারা (আলোর পরিবেশ) */
    public void drawLighting(GraphicsContext gc) {
        gc.setFill(vignette);
        gc.fillRect(0, 0, screenWidth, screenHeight);
    }

    // একই ছবি পাশাপাশি দুবার বসিয়ে ঘুরিয়ে আঁকা, যাতে অনন্ত লাগে
    private void drawLayer(GraphicsContext gc, Image image, double offset) {
        double start = -(offset % screenWidth);
        gc.drawImage(image, start, 0, screenWidth, screenHeight);
        gc.drawImage(image, start + screenWidth, 0, screenWidth, screenHeight);
    }
}
