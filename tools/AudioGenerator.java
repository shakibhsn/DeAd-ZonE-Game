import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.Random;

/**
 * AudioGenerator = গেমের নতুন সাউন্ড ও মিউজিক কোড দিয়ে বানানো (synthesized)।
 *
 * কেন: কোনো বাইরের রেকর্ডিং/লাইব্রেরি ব্যবহার হয়নি, তাই সব শব্দ মৌলিক এবং কোনো লাইসেন্স-সমস্যা নেই
 * (এই ফাইল ও এর তৈরি শব্দ CC0 / public domain হিসেবে ছাড়া হলো)।
 *
 * চালাতে:  java tools/AudioGenerator.java src/main/resources/sounds
 * (Java 21+ এ সরাসরি সোর্স ফাইল চালানো যায়, আলাদা compile লাগে না)
 */
public class AudioGenerator {

    static final float SR = 44100f;          // সাধারণ শব্দের sample rate
    static final float MUSIC_SR = 22050f;    // মিউজিকের জন্য কম (ফাইল ছোট থাকে)

    static final Random RNG = new Random(12345);

    // ------------------------------------------------------------------ helpers
    static double noise() {
        return RNG.nextDouble() * 2 - 1;
    }

    static double saw(double phase) {
        return 2 * (phase - Math.floor(phase + 0.5));
    }

    static double square(double phase) {
        return (phase - Math.floor(phase)) < 0.5 ? 1 : -1;
    }

    static double sine(double phase) {
        return Math.sin(2 * Math.PI * phase);
    }

    /** one-pole low-pass: a যত ছোট তত বেশি ঝাপসা */
    static final class Lp {
        double y;
        double a;

        Lp(double a) {
            this.a = a;
        }

        double f(double x) {
            y += (x - y) * a;
            return y;
        }
    }

    static double cutoffToA(double hz, double sr) {
        return 1 - Math.exp(-2 * Math.PI * hz / sr);
    }

    static float[] buf(double seconds, float sr) {
        return new float[(int) (seconds * sr)];
    }

    static double adsr(double t, double len, double attack, double release) {
        double a = Math.min(1, t / Math.max(1e-4, attack));
        double r = Math.min(1, (len - t) / Math.max(1e-4, release));
        return Math.max(0, Math.min(a, r));
    }

    static double midi(double note) {
        return 440 * Math.pow(2, (note - 69) / 12.0);
    }

    static void write(File dir, String name, float[] data, float sr, double gain) throws Exception {
        float peak = 0.0001f;
        for (float v : data) {
            peak = Math.max(peak, Math.abs(v));
        }
        double norm = gain / peak;
        if (sr == SR) {                                   // শুরু ও শেষে ছোট fade: "ক্লিক" শব্দ ঠেকাতে
            int fin = (int) (0.003 * sr);
            int fout = (int) (0.012 * sr);
            for (int i = 0; i < Math.min(fin, data.length); i++) {
                data[i] *= (float) i / fin;
            }
            for (int i = 0; i < Math.min(fout, data.length); i++) {
                data[data.length - 1 - i] *= (float) i / fout;
            }
        }
        byte[] bytes = new byte[data.length * 2];
        for (int i = 0; i < data.length; i++) {
            short s = (short) Math.max(-32767, Math.min(32767, data[i] * norm * 32767));
            bytes[2 * i] = (byte) (s & 0xff);
            bytes[2 * i + 1] = (byte) ((s >> 8) & 0xff);
        }
        AudioFormat f = new AudioFormat(sr, 16, 1, true, false);
        AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(bytes), f, data.length),
                AudioFileFormat.Type.WAVE, new File(dir, name + ".wav"));
        System.out.printf("wrote %-18s %.2fs%n", name + ".wav", data.length / sr);
    }

    /** শেষের অংশ শুরুর সাথে মিশিয়ে "ফাঁক ছাড়া লুপ" বানানো */
    static float[] loopable(float[] raw, int overlap) {
        int n = raw.length - overlap;
        float[] out = new float[n];
        System.arraycopy(raw, 0, out, 0, n);
        for (int i = 0; i < overlap; i++) {
            double k = (double) i / overlap;                // 0 → 1
            out[i] = (float) (raw[i] * k + raw[n + i] * (1 - k));
        }
        return out;
    }

    // ------------------------------------------------------------------ effects
    static float[] spit() {
        double len = 0.38;
        float[] d = buf(len, SR);
        Lp lp = new Lp(0.3);
        double ph = 0;
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double env = Math.exp(-t * 7) * adsr(t, len, 0.004, 0.05);
            double freq = 900 * Math.exp(-t * 5) + 120;          // নিচে নামা বুদবুদ
            ph += freq / SR;
            double bubble = sine(ph + 0.4 * sine(t * 38));
            d[i] = (float) ((lp.f(noise()) * 0.8 + bubble * 0.7) * env);
        }
        return d;
    }

    static float[] bossRoar() {
        double len = 1.5;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(900, SR));
        Lp rumble = new Lp(cutoffToA(160, SR));
        double ph = 0;
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double swell = Math.sin(Math.PI * Math.min(1, t / len)) ;
            double env = Math.pow(swell, 0.6) * adsr(t, len, 0.06, 0.4);
            double freq = 62 + 14 * Math.sin(t * 9) - 14 * t;
            ph += freq / SR;
            double growl = saw(ph) * (0.6 + 0.4 * sine(t * 28));    // কাঁপুনিসহ খসখসে গর্জন
            d[i] = (float) ((lp.f(growl) * 0.9 + rumble.f(noise()) * 1.2 + lp.f(noise()) * 0.25) * env);
        }
        return d;
    }

    static float[] bossStomp() {
        double len = 0.7;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(500, SR));
        double ph = 0;
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double env = Math.exp(-t * 6.5);
            ph += (28 + 70 * Math.exp(-t * 18)) / SR;
            d[i] = (float) ((sine(ph) * 1.0 + lp.f(noise()) * 0.8 * Math.exp(-t * 14)) * env);
        }
        return d;
    }

    static float[] zombieAttack() {
        double len = 0.26;
        float[] d = buf(len, SR);
        Lp hp = new Lp(cutoffToA(900, SR));
        double ph = 0;
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double sweep = Math.sin(Math.PI * t / len);                 // সোঁ শব্দ: উঠে, নামে
            double n = noise();
            double hi = n - hp.f(n);
            ph += (140 - 60 * t / len) / SR;
            d[i] = (float) ((hi * 0.7 * sweep + sine(ph) * 0.45 * Math.exp(-t * 14)) * adsr(t, len, 0.01, 0.08));
        }
        return d;
    }

    static float[] pickupAmmo() {
        double len = 0.26;
        float[] d = buf(len, SR);
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double click1 = Math.exp(-t * 90) * noise() * 0.6;
            double t2 = Math.max(0, t - 0.07);
            double click2 = t > 0.07 ? Math.exp(-t2 * 90) * noise() * 0.6 : 0;
            double chirp = t > 0.1 ? square(900 * (t - 0.1) + 40 * (t - 0.1) * (t - 0.1) * 1000) * 0.18 * Math.exp(-(t - 0.1) * 16) : 0;
            d[i] = (float) (click1 + click2 + chirp);
        }
        return d;
    }

    static float[] pickupHealth() {
        double len = 0.5;
        float[] d = buf(len, SR);
        double[] notes = {72, 76, 79};                                  // C E G — উষ্ণ উঠতি স্বর
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double v = 0;
            for (int n = 0; n < notes.length; n++) {
                double st = t - n * 0.09;
                if (st > 0) {
                    v += sine(midi(notes[n]) * st) * Math.exp(-st * 7) * 0.5
                            + sine(midi(notes[n]) * 2 * st) * Math.exp(-st * 10) * 0.12;
                }
            }
            d[i] = (float) v;
        }
        return d;
    }

    static float[] pickupWeapon() {
        double len = 0.6;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(2500, SR));
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double clack = (Math.exp(-t * 120) + (t > 0.09 ? Math.exp(-(t - 0.09) * 100) : 0)) * lp.f(noise()) * 0.9;
            double chord = 0;
            if (t > 0.16) {
                double st = t - 0.16;
                for (double n : new double[]{57, 64, 69}) {
                    chord += saw(midi(n) * st) * 0.12 * Math.exp(-st * 5);
                }
            }
            d[i] = (float) (clack + lp.f(chord) * 1.5);
        }
        return d;
    }

    static float[] reloadDone() {
        double len = 0.2;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(3000, SR));
        double ph = 0;
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            ph += 160 / SR;
            d[i] = (float) ((lp.f(noise()) * Math.exp(-t * 80) * 0.9 + sine(ph) * Math.exp(-t * 40) * 0.5)
                    + (t > 0.06 ? lp.f(noise()) * Math.exp(-(t - 0.06) * 110) * 0.7 : 0));
        }
        return d;
    }

    static float[] chime(double[] notes, double spacing, double decay, double len, boolean bright) {
        float[] d = buf(len, SR);
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double v = 0;
            for (int n = 0; n < notes.length; n++) {
                double st = t - n * spacing;
                if (st > 0) {
                    double f = midi(notes[n]);
                    v += (sine(f * st) * 0.55 + sine(f * 2 * st) * (bright ? 0.2 : 0.08)
                            + sine(f * 3.01 * st) * (bright ? 0.1 : 0.03)) * Math.exp(-st * decay) * Math.min(1, st / 0.004);
                }
            }
            d[i] = (float) v;
        }
        return d;
    }

    static float[] achievement() {
        double len = 1.5;
        float[] d = chime(new double[]{72, 76, 79, 84}, 0.11, 3.2, len, true);
        // নিচে একটা উষ্ণ স্বর যোগ
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            if (t > 0.33) {
                d[i] += (float) (saw(midi(60) * t) * 0.07 * Math.exp(-(t - 0.33) * 2.2));
            }
        }
        return d;
    }

    static float[] uiHover() {
        float[] d = buf(0.06, SR);
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            d[i] = (float) (sine(1800 * t) * Math.exp(-t * 70) * 0.5 + noise() * Math.exp(-t * 200) * 0.15);
        }
        return d;
    }

    static float[] uiBack() {
        float[] d = buf(0.14, SR);
        Lp lp = new Lp(cutoffToA(2000, SR));
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            d[i] = (float) (sine((700 - 2200 * t) * t) * Math.exp(-t * 30) * 0.6 + lp.f(noise()) * Math.exp(-t * 90) * 0.4);
        }
        return d;
    }

    static float[] whoosh() {
        double len = 0.34;
        float[] d = buf(len, SR);
        Lp lp = new Lp(0.1);
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            lp.a = cutoffToA(300 + 3200 * Math.sin(Math.PI * t / len), SR);
            d[i] = (float) (lp.f(noise()) * Math.sin(Math.PI * t / len) * 0.9);
        }
        return d;
    }

    static float[] heartbeat() {
        double len = 0.75;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(220, SR));
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double lub = Math.exp(-t * 22) * sine((58 - 18 * t) * t);
            double t2 = t - 0.24;
            double dub = t2 > 0 ? Math.exp(-t2 * 26) * sine((50 - 14 * t2) * t2) * 0.75 : 0;
            d[i] = (float) lp.f(lub + dub + noise() * 0.02 * (Math.exp(-t * 40) + (t2 > 0 ? Math.exp(-t2 * 40) : 0)));
        }
        return d;
    }

    static float[] gameOver() {
        double len = 2.4;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(1400, SR));
        double[] notes = {57, 56, 53, 48};                              // নিচে নামা বিষণ্ণ স্বর
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double v = 0;
            for (int n = 0; n < notes.length; n++) {
                double st = t - n * 0.38;
                if (st > 0) {
                    v += (saw(midi(notes[n]) * st) * 0.5 + saw(midi(notes[n]) * 1.005 * st) * 0.4)
                            * Math.exp(-st * 1.6) * Math.min(1, st / 0.03);
                }
            }
            double drone = sine(midi(33) * t) * 0.35 * adsr(t, len, 0.3, 1.0);
            d[i] = (float) (lp.f(v) * 0.7 + drone);
        }
        return d;
    }

    // ------------------------------------------------------------------ music
    /** মেনুর মিউজিক: অন্ধকার পরিবেশ — গভীর drone, ধীর pad, দূরের ঘণ্টা, বাতাস */
    static float[] musicMenu() {
        double bar = 4.0;                                    // এক chord = ৪ সেকেন্ড
        double[][] chords = {{45, 52, 57, 60}, {41, 48, 53, 57}, {38, 45, 50, 53}, {40, 47, 52, 56}};   // Am F Dm E
        int bars = 8;
        double loopLen = bars * bar;                         // ৩২ সেকেন্ড
        double overlap = 2.0;
        float[] d = buf(loopLen + overlap, MUSIC_SR);
        Lp padLp = new Lp(cutoffToA(900, MUSIC_SR));
        Lp wind = new Lp(cutoffToA(400, MUSIC_SR));
        Lp wind2 = new Lp(cutoffToA(1500, MUSIC_SR));
        Random r = new Random(7);

        // দূরের ঘণ্টার স্বর আগে থেকেই ঠিক করা
        double[] bellTimes = {3.0, 7.5, 11.0, 15.5, 19.0, 23.5, 27.0, 30.0};
        double[] bellNotes = {81, 76, 79, 84, 76, 81, 72, 79};

        for (int i = 0; i < d.length; i++) {
            double t = i / MUSIC_SR;
            int b = (int) ((t % loopLen) / bar) % chords.length;
            double[] ch = chords[b];
            double inBar = (t % bar) / bar;
            double padEnv = Math.sin(Math.PI * Math.min(1, inBar * 1.1)) * 0.5 + 0.5;

            double pad = 0;
            for (double n : ch) {
                double f = midi(n);
                pad += saw(f * t) * 0.07 + saw(f * 1.004 * t) * 0.07 + sine(f * 0.5 * t) * 0.1;
            }
            double v = padLp.f(pad) * padEnv * (0.7 + 0.3 * sine(t / 16));

            double drone = sine(midi(33) * t) * 0.3 + sine(midi(40) * t) * 0.1;
            v += drone * 0.8;

            double w = wind.f(noise()) * (0.5 + 0.5 * sine(t / 9.0)) * 0.9 + (wind2.f(noise()) - wind.y) * 0.05;
            v += w * 0.8;

            for (int k = 0; k < bellTimes.length; k++) {
                double st = t - bellTimes[k];
                if (st > 0 && st < 5) {
                    double f = midi(bellNotes[k]);
                    v += (sine(f * st) + 0.4 * sine(f * 2.76 * st)) * Math.exp(-st * 1.4) * 0.07;
                }
            }
            d[i] = (float) v;
        }
        return loopable(d, (int) (overlap * MUSIC_SR));
    }

    /** বস লড়াইয়ের মিউজিক: দ্রুত স্পন্দন, কম বেস, টিক-টিক ও বেসুরো pad */
    static float[] musicBoss() {
        double bpm = 120;
        double beat = 60 / bpm;
        int beats = 48;                                       // ২৪ সেকেন্ড
        double loopLen = beats * beat;
        double overlap = 1.0;
        float[] d = buf(loopLen + overlap, MUSIC_SR);
        Lp bassLp = new Lp(cutoffToA(260, MUSIC_SR));
        Lp hat = new Lp(cutoffToA(5000, MUSIC_SR));
        Lp padLp = new Lp(cutoffToA(1100, MUSIC_SR));
        double[] riff = {28, 28, 40, 28, 31, 28, 40, 29};     // E1 E1 E2 E1 G1 E1 E2 F1 (৮ম-নোট ধরন)
        for (int i = 0; i < d.length; i++) {
            double t = i / MUSIC_SR;
            double tt = t % loopLen;
            double eighth = beat / 2;
            int step = (int) (tt / eighth);
            double inStep = tt - step * eighth;
            int section = (int) (tt / (16 * beat));            // ০,১,২ — তিনটি অংশ, প্রতিবার আরও তীব্র

            // বেস লাইন
            double bn = riff[step % riff.length] + (section == 2 && (step / 8) % 2 == 1 ? 1 : 0);
            double bass = square(midi(bn) * tt) * 0.5 + saw(midi(bn) * tt) * 0.5;
            double bEnv = Math.exp(-inStep * 5) * 0.8 + 0.2;
            double v = bassLp.f(bass) * bEnv * 1.1;

            // কিক (প্রতি বিট)
            double inBeat = tt % beat;
            double kick = sine((90 * Math.exp(-inBeat * 30) + 38) * inBeat) * Math.exp(-inBeat * 12);
            v += kick * 0.9;

            // টিক-টিক hi-hat (১৬তম নোট)
            double inSix = tt % (beat / 4);
            double hh = (hat.f(noise()) - 0.0) * Math.exp(-inSix * 70);
            double accent = ((int) (tt / (beat / 4))) % 4 == 2 ? 1.0 : 0.5;
            v += (noise() - hat.y) * Math.exp(-inSix * 90) * 0.18 * accent;

            // স্ন্যার (২য় ও ৪র্থ বিট) দ্বিতীয় অংশ থেকে
            if (section >= 1) {
                int bt = (int) (tt / beat) % 4;
                if (bt == 1 || bt == 3) {
                    v += noise() * Math.exp(-inBeat * 22) * 0.35;
                }
            }

            // বেসুরো pad (তৃতীয় অংশে জোরালো): E আর F পাশাপাশি — অস্বস্তি
            double padAmp = section == 0 ? 0.04 : (section == 1 ? 0.07 : 0.11);
            double pad = saw(midi(52) * tt) + saw(midi(53) * tt) + saw(midi(59) * 1.003 * tt);
            v += padLp.f(pad) * padAmp * (0.6 + 0.4 * sine(tt / 3));

            d[i] = (float) v;
        }
        return loopable(d, (int) (overlap * MUSIC_SR));
    }

    // ------------------------------------------------------------------ Phase 6/7/8 additions
    static float[] generatorOn() {
        double len = 1.2;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(600, SR));
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double clunk = Math.exp(-t * 30) * sine((90 - 40 * t) * t) * 1.0;
            double rise = Math.min(1, t / 0.9);
            double hum = (saw((50 + 70 * rise) * t) * 0.5 + sine(100 * t) * 0.3) * rise * adsr(t, len, 0.2, 0.25);
            d[i] = (float) (clunk + lp.f(hum) * 0.9 + (t > 0.85 ? sine(880 * t) * 0.12 * Math.exp(-(t - 0.85) * 12) : 0));
        }
        return d;
    }

    static float[] doorOpen() {
        double len = 0.8;
        float[] d = buf(len, SR);
        Lp lp = new Lp(cutoffToA(1800, SR));
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            double slide = lp.f(noise()) * Math.sin(Math.PI * Math.min(1, t / 0.6)) * 0.6;
            double beep = (t < 0.12 ? sine(1200 * t) : t > 0.14 && t < 0.26 ? sine(1600 * t) : 0) * 0.35;
            d[i] = (float) ((slide + beep) * adsr(t, len, 0.01, 0.15));
        }
        return d;
    }

    static float[] upgradeSound() {
        float[] d = chime(new double[]{67, 71, 74, 79}, 0.07, 6, 0.7, true);
        for (int i = 0; i < d.length; i++) {
            double t = i / SR;
            d[i] += (float) (Math.exp(-t * 90) * noise() * 0.25);   // শুরুতে যান্ত্রিক ক্লিক
        }
        return d;
    }

    /** গাঢ়, ধীর স্পন্দনের পরিবেশ — ভূগর্ভ ও কারখানার স্টেজের জন্য */
    static float[] musicDark() {
        double loopLen = 28;
        double overlap = 2.0;
        float[] d = buf(loopLen + overlap, MUSIC_SR);
        Lp padLp = new Lp(cutoffToA(500, MUSIC_SR));
        Lp noiseLp = new Lp(cutoffToA(300, MUSIC_SR));
        double[] roots = {38, 36, 41, 34};
        for (int i = 0; i < d.length; i++) {
            double t = i / MUSIC_SR;
            double tt = t % loopLen;
            double root = roots[(int) (tt / 7) % roots.length];
            double beat = tt % 1.75;                                   // ধীর হৃদস্পন্দনের মতো স্পন্দন
            double thump = Math.exp(-beat * 9) * sine((60 - 20 * Math.min(beat, 0.3)) * beat) * 0.55;
            double pad = saw(midi(root) * t) * 0.14 + saw(midi(root + 7) * 1.003 * t) * 0.1 + sine(midi(root - 12) * t) * 0.25;
            double drone = padLp.f(pad) * (0.65 + 0.35 * sine(t / 14));
            double rumble = noiseLp.f(noise()) * (0.35 + 0.35 * sine(t / 9));
            double metal = (tt % 7 > 5.4 && tt % 7 < 5.9) ? sine(midi(root + 31) * t) * Math.exp(-((tt % 7) - 5.4) * 6) * 0.08 : 0;
            d[i] = (float) (thump + drone + rumble * 0.6 + metal);
        }
        return loopable(d, (int) (overlap * MUSIC_SR));
    }

    // ------------------------------------------------------------------ main
    public static void main(String[] args) throws Exception {
        File dir = new File(args.length > 0 ? args[0] : "src/main/resources/sounds");
        dir.mkdirs();
        write(dir, "spit", spit(), SR, 0.8);
        write(dir, "boss_roar", bossRoar(), SR, 0.95);
        write(dir, "boss_stomp", bossStomp(), SR, 0.95);
        write(dir, "zombie_attack", zombieAttack(), SR, 0.7);
        write(dir, "pickup_ammo", pickupAmmo(), SR, 0.7);
        write(dir, "pickup_health", pickupHealth(), SR, 0.7);
        write(dir, "pickup_weapon", pickupWeapon(), SR, 0.8);
        write(dir, "reload_done", reloadDone(), SR, 0.7);
        write(dir, "mission", chime(new double[]{76, 81}, 0.13, 5, 0.7, false), SR, 0.7);
        write(dir, "achievement", achievement(), SR, 0.8);
        write(dir, "ui_hover", uiHover(), SR, 0.5);
        write(dir, "ui_back", uiBack(), SR, 0.6);
        write(dir, "whoosh", whoosh(), SR, 0.5);
        write(dir, "heartbeat", heartbeat(), SR, 0.8);
        write(dir, "gameover", gameOver(), SR, 0.85);
        write(dir, "music_menu", musicMenu(), MUSIC_SR, 0.5);
        write(dir, "music_boss", musicBoss(), MUSIC_SR, 0.55);
        write(dir, "key", chime(new double[]{84, 88, 91}, 0.09, 6, 0.8, true), SR, 0.7);
        write(dir, "generator_on", generatorOn(), SR, 0.85);
        write(dir, "door_open", doorOpen(), SR, 0.7);
        write(dir, "upgrade", upgradeSound(), SR, 0.75);
        write(dir, "music_dark", musicDark(), MUSIC_SR, 0.8);
    }
}
