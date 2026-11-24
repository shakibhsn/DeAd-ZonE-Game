package com.deadzone;

import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;

import java.util.HashSet;
import java.util.Set;

/**
 * Input = কিবোর্ড ও মাউসের অবস্থা। বাকি ক্লাস শুধু প্রশ্ন করে ("বামে যাচ্ছে?", "গুলি চাপা হলো?")।
 * "consume..." মানে একবারই পাওয়া যায় (নতুন চাপা হলে true, তারপর মুছে যায়)।
 */
public class Input {

    private final Set<KeyCode> pressed = new HashSet<>();

    private boolean jumpPress;
    private boolean shotPress;
    private boolean meleePress;
    private boolean reloadPress;
    private boolean interactPress;
    private boolean cyclePress;
    private int slotPress = -1;

    private double mouseX = Config.WIDTH / 2.0;
    private double mouseY = Config.HEIGHT / 2.0;

    public void attach(Scene scene) {
        scene.setOnKeyPressed(event -> press(event.getCode()));
        scene.setOnKeyReleased(event -> release(event.getCode()));

        scene.setOnMouseMoved(event -> moveMouse(event.getX(), event.getY()));
        scene.setOnMouseDragged(event -> moveMouse(event.getX(), event.getY()));
        scene.setOnMousePressed(event -> {
            moveMouse(event.getX(), event.getY());
            if (event.getButton() == MouseButton.PRIMARY) {
                shotPress = true;
            } else if (event.getButton() == MouseButton.SECONDARY) {
                meleePress = true;
            }
        });
        // মাউস চাকা ঘোরালে অস্ত্র বদল
        scene.setOnScroll(event -> {
            if (event.getDeltaY() != 0) {
                cyclePress = true;
            }
        });
    }

    public void moveMouse(double x, double y) {
        mouseX = x;
        mouseY = y;
    }

    // Main এর জন্য: ESC / P / M এর মতো একবারের কী (পজ, মিউট) ধরতে
    private java.util.function.Consumer<KeyCode> keyListener;

    public void setKeyListener(java.util.function.Consumer<KeyCode> listener) {
        this.keyListener = listener;
    }

    public void press(KeyCode code) {
        if (!pressed.add(code)) {
            return; // ধরে রাখলে বারবার আসা ইভেন্ট বাদ
        }
        if (keyListener != null) {
            keyListener.accept(code);
        }
        switch (code) {
            case SPACE, W, UP -> jumpPress = true;
            case R -> reloadPress = true;
            case E -> interactPress = true;
            case F -> meleePress = true;
            case Q -> cyclePress = true;
            case DIGIT1 -> slotPress = 0;
            case DIGIT2 -> slotPress = 1;
            default -> { }
        }
    }

    public void release(KeyCode code) {
        pressed.remove(code);
    }

    public void clear() {
        pressed.clear();
        jumpPress = false;
        shotPress = false;
        meleePress = false;
        reloadPress = false;
        interactPress = false;
        cyclePress = false;
        slotPress = -1;
    }

    public double getMouseX() {
        return mouseX;
    }

    public double getMouseY() {
        return mouseY;
    }

    public boolean left() {
        return pressed.contains(KeyCode.A) || pressed.contains(KeyCode.LEFT);
    }

    public boolean right() {
        return pressed.contains(KeyCode.D) || pressed.contains(KeyCode.RIGHT);
    }

    public boolean run() {
        return pressed.contains(KeyCode.SHIFT);
    }

    public boolean jumpHeld() {
        return pressed.contains(KeyCode.SPACE) || pressed.contains(KeyCode.W) || pressed.contains(KeyCode.UP);
    }

    public boolean consumeJumpPress() {
        boolean r = jumpPress;
        jumpPress = false;
        return r;
    }

    public boolean consumeShot() {
        boolean r = shotPress;
        shotPress = false;
        return r;
    }

    public boolean consumeMelee() {
        boolean r = meleePress;
        meleePress = false;
        return r;
    }

    public boolean consumeReload() {
        boolean r = reloadPress;
        reloadPress = false;
        return r;
    }

    public boolean consumeInteract() {
        boolean r = interactPress;
        interactPress = false;
        return r;
    }

    public boolean consumeCycle() {
        boolean r = cyclePress;
        cyclePress = false;
        return r;
    }

    /** 1/2 চাপলে 0/1, নাহলে -1 */
    public int consumeSlot() {
        int r = slotPress;
        slotPress = -1;
        return r;
    }
}
