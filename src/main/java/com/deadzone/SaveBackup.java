package com.deadzone;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * SaveBackup = নতুন ধরনের সেভ (চরিত্র/কসমেটিক) প্রথমবার লেখার আগে পুরনো সেভের নিরাপদ কপি।
 *
 * Preferences এর পুরো node XML এ export করে একটি ফাইলে রাখে এবং ফাইলটি আসলেই ঠিক আছে কিনা যাচাই করে।
 * যাচাই না হলে false দেয়; তখন CharacterProfile কিছুই লেখে না। এই ক্লাস নিজে কখনো Preferences এ লেখে না,
 * কোনো পুরনো ব্যাকআপ মোছে না এবং কিছু import (পুনঃস্থাপন) করে না।
 *
 * জায়গা: ডিফল্ট ~/.deadzone/backup/ ; টেস্টে (-Ddeadzone.test) কখনোই ইউজারের ফোল্ডারে নয়, temp এ।
 * -Ddeadzone.backupDir=... দিয়ে বদলানো যায়।
 */
public final class SaveBackup {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private static Path directoryOverride;     // শুধু টেস্টের জন্য
    private static Path lastBackup;
    private static String lastError = "";

    private SaveBackup() {
    }

    /** ব্যাকআপের ফোল্ডার (এখনো তৈরি না-ও হতে পারে) */
    public static Path directory() {
        if (directoryOverride != null) {
            return directoryOverride;
        }
        String custom = System.getProperty("deadzone.backupDir");
        if (custom != null && !custom.isBlank()) {
            return Paths.get(custom);
        }
        if (System.getProperty("deadzone.test") != null) {
            return Paths.get(System.getProperty("java.io.tmpdir"), "deadzone-test-backup");
        }
        return Paths.get(System.getProperty("user.home"), ".deadzone", "backup");
    }

    /** টেস্টে ফোল্ডার বদলানো (null দিলে ডিফল্টে ফেরে) */
    static void setDirectoryForTests(Path dir) {
        directoryOverride = dir;
    }

    /** সবশেষ সফল ব্যাকআপ ফাইল (না থাকলে null) */
    public static Path lastBackup() {
        return lastBackup;
    }

    /** সবশেষ ব্যর্থতার কারণ (ফাঁকা = কোনো ব্যর্থতা নেই) */
    public static String lastError() {
        return lastError;
    }

    /**
     * node এর বর্তমান অবস্থার ব্যাকআপ নেয় এবং যাচাই করে। সফল হলেই true।
     * ধাপ: export -> temp ফাইলে লেখা -> ফিরে পড়ে যাচাই (পড়া যায়, node এর প্রতিটি key এর entry আছে) -> চূড়ান্ত নামে সরানো।
     */
    public static boolean backup(Preferences node) {
        lastError = "";
        Path temp = null;
        try {
            Path dir = directory();
            Files.createDirectories(dir);
            if (!Files.isDirectory(dir) || !Files.isWritable(dir)) {
                return fail("backup folder is not writable: " + dir);
            }

            ByteArrayOutputStream xml = new ByteArrayOutputStream();
            node.exportSubtree(xml);
            byte[] bytes = xml.toByteArray();
            if (bytes.length == 0) {
                return fail("export produced no data");
            }

            String stamp = LocalDateTime.now().format(STAMP);
            Path target = dir.resolve("prefs-" + stamp + ".xml");
            int n = 0;
            while (Files.exists(target)) {                                   // কখনো পুরনো ব্যাকআপ ওভাররাইট নয়
                target = dir.resolve("prefs-" + stamp + "-" + (++n) + ".xml");
            }
            temp = dir.resolve(target.getFileName() + ".tmp");
            Files.write(temp, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);

            String why = verify(Files.readAllBytes(temp), node);
            if (why != null) {
                Files.deleteIfExists(temp);
                return fail("backup verification failed: " + why);
            }
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temp, target);                                         // কখনো overwrite নয়
            }
            lastBackup = target;
            return true;
        } catch (IOException | BackingStoreException | RuntimeException e) {
            try {
                if (temp != null) {
                    Files.deleteIfExists(temp);
                }
            } catch (IOException ignored) {
                // temp ফাইল রয়ে গেলে ক্ষতি নেই
            }
            return fail(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /**
     * ফাইলের বাইটস ঠিক আছে কিনা: XML হিসেবে পড়ে সব entry (key + value) এর সাথে node ও তার উপ-node এর আসল
     * Preferences মেলানো হয়। একটিও না মিললে বর্ণনা দেয়, সব মিললে null। (শুধু key গোনা নয়, মানও মেলে।)
     */
    private static String verify(byte[] bytes, Preferences node) throws BackingStoreException {
        List<String> inFile = new ArrayList<>();
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));   // DTD নেটওয়ার্ক থেকে আনে না
            Document doc = builder.parse(new ByteArrayInputStream(bytes));
            if (!"preferences".equals(doc.getDocumentElement().getTagName())) {
                return "not a preferences XML file";
            }
            NodeList entries = doc.getElementsByTagName("entry");
            for (int i = 0; i < entries.getLength(); i++) {
                Element e = (Element) entries.item(i);
                inFile.add(e.getAttribute("key") + "\u0000" + e.getAttribute("value"));
            }
        } catch (Exception e) {
            return "cannot read the backup back: " + e.getMessage();
        }
        List<String> live = new ArrayList<>();
        collect(node, live);
        Collections.sort(inFile);
        Collections.sort(live);
        if (!inFile.equals(live)) {
            return "backup has " + inFile.size() + " entries but the preferences have " + live.size() + " (or values differ)";
        }
        return null;
    }

    /** node ও সব উপ-node এর "key\0value" তালিকা */
    private static void collect(Preferences node, List<String> out) throws BackingStoreException {
        for (String key : node.keys()) {
            out.add(key + "\u0000" + node.get(key, ""));
        }
        for (String child : node.childrenNames()) {
            collect(node.node(child), out);
        }
    }

    private static boolean fail(String reason) {
        lastError = reason;
        System.out.println("Save backup failed: " + reason);
        return false;
    }

}
