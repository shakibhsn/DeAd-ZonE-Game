package com.deadzone;

/**
 * Launcher = জার/exe থেকে চালানোর প্রবেশ-দরজা।
 *
 * কেন আলাদা ক্লাস: JavaFX Application ক্লাস (Main) সরাসরি "java -jar" দিয়ে চালালে, JavaFX মডিউল-পথে না থাকলে
 * "JavaFX runtime components are missing" ত্রুটি আসে। এই সাধারণ ক্লাস থেকে Main কে ডাকলে সেই সমস্যা হয় না,
 * তাই fat-jar ও jpackage বিল্ড দুটোতেই এটাই Main-Class।
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Main.main(args);
    }
}
