package com.deadzone;

import javafx.scene.image.Image;

import java.util.HashMap;
import java.util.Map;

/** ছবি একবারই লোড করে মনে রাখে (resources/images/ থেকে)। */
public final class Assets {

    private static final Map<String, Image> CACHE = new HashMap<>();

    private Assets() {
    }

    public static Image image(String name) {
        return CACHE.computeIfAbsent(name,
                n -> new Image(Assets.class.getResourceAsStream("/images/" + n)));
    }
}
