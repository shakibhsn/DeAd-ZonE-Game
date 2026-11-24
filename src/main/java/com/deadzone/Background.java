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
 */
public class Background {

    private final double screenWidth;
    private final double screenHeight;

    // fog ও vignette একবারই বানাই, প্রতি ফ্রেমে নয়
    private final LinearGradient fog;
    private final RadialGradient vignette;

    public Background(double screenWidth, double screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;

        fog = new LinearGradient(0, screenHeight * 0.45, 0, screenHeight, false, CycleMethod.NO_CYCLE,
                new Stop(0, Color.rgb(110, 60, 90, 0)),
                new Stop(1, Color.rgb(110, 60, 90, 0.35)));

        vignette = new RadialGradient(0, 0, screenWidth / 2, screenHeight / 2, screenWidth * 0.65, false,
                CycleMethod.NO_CYCLE,
                new Stop(0.55, Color.rgb(0, 0, 0, 0)),
                new Stop(1, Color.rgb(0, 0, 0, 0.6)));
    }

    /** আকাশ + দূরের শহর + কাছের ধ্বংসস্তূপ + কুয়াশা (জগতের আগে আঁকতে হয়) */
    public void drawBack(GraphicsContext gc, double cameraX) {
        gc.drawImage(Assets.image("bg_sky.png"), 0, 0, screenWidth, screenHeight);
        drawLayer(gc, Assets.image("bg_far.png"), cameraX * 0.15);
        drawLayer(gc, Assets.image("bg_mid.png"), cameraX * 0.4);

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
