package com.deadzone;

import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.EnumMap;
import java.util.List;
import java.util.concurrent.CountDownLatch;

public class Phase3Test {

    static int pass = 0, fail = 0;
    static final double DT = 1 / 60.0;

    static void check(String name, boolean ok) {
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
        if (ok) pass++; else fail++;
    }

    static Field field(Object o, String f) throws Exception {
        Class<?> k = o.getClass();
        while (true) {
            try { Field x = k.getDeclaredField(f); x.setAccessible(true); return x; }
            catch (NoSuchFieldException e) { k = k.getSuperclass(); }
        }
    }
    static Object get(Object o, String f) throws Exception { return field(o, f).get(o); }
    static void set(Object o, String f, Object v) throws Exception { field(o, f).set(o, v); }

    @SuppressWarnings("unchecked") static List<Zombie> zombies(Game g) throws Exception { return (List<Zombie>) get(g, "zombies"); }
    @SuppressWarnings("unchecked") static List<Bullet> bullets(Game g) throws Exception { return (List<Bullet>) get(g, "bullets"); }
    @SuppressWarnings("unchecked") static List<Pickup> pickups(Game g) throws Exception { return (List<Pickup>) get(g, "pickups"); }
    @SuppressWarnings("unchecked") static List<LootBox> boxes(Game g) throws Exception { return (List<LootBox>) get(g, "boxes"); }

    static Object call(Object o, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = o.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(o, args);
    }

    public static void main(String[] a) throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try { run(a[0]); } catch (Throwable t) { t.printStackTrace(); fail++; }
            done.countDown();
        });
        done.await();
        System.out.println("RESULT pass=" + pass + " fail=" + fail);
        Platform.exit();
        System.exit(fail == 0 ? 0 : 1);
    }

    static SoundManager sound;

    static Game fresh() throws Exception {
        Game g = new Game(sound);
        Input in = new Input();
        for (int i = 0; i < 40; i++) g.update(DT, in);
        zombies(g).clear();
        set(g, "spawnTimer", 9999.0);
        return g;
    }

    static void click(Input in) throws Exception { field(in, "shotPress").setBoolean(in, true); }
    static void hold(Input in, boolean on) throws Exception { field(in, "shotHeld").setBoolean(in, on); }

    static int countShots(Game g, Input in, double seconds, boolean holdMode) throws Exception {
        int before = bullets(g).size() + 0;
        int mag0 = g.getPlayer().getWeapon().getMag();
        for (int i = 0; i < (int) (seconds * 60); i++) {
            if (holdMode) { if (i == 0) click(in); hold(in, true); } else if (i % 2 == 0) click(in);
            g.update(DT, in);
        }
        hold(in, false);
        return mag0 - g.getPlayer().getWeapon().getMag();
    }

    static void run(String out) throws Exception {
        sound = new SoundManager();
        sound.toggleMute();

        // ============ 1. weapons are distinct ============
        WeaponType[] w = WeaponType.values();
        check("4 weapons defined", w.length == 4);
        check("slots = 1..4 in order", WeaponType.PISTOL.slot() == 0 && WeaponType.SHOTGUN.slot() == 1 && WeaponType.SMG.slot() == 2 && WeaponType.RIFLE.slot() == 3);
        check("SMG fires much faster than pistol", WeaponType.SMG.cooldown < WeaponType.PISTOL.cooldown / 2);
        check("Rifle slow but hits hardest", WeaponType.RIFLE.cooldown > WeaponType.PISTOL.cooldown * 2 && WeaponType.RIFLE.damage >= 3 * WeaponType.PISTOL.damage);
        check("reload times all different", w[0].reloadTime != w[1].reloadTime && w[1].reloadTime != w[2].reloadTime && w[2].reloadTime != w[3].reloadTime && w[0].reloadTime != w[3].reloadTime);
        check("magazine sizes differ (12/6/30/5)", w[0].magazine == 12 && w[1].magazine == 6 && w[2].magazine == 30 && w[3].magazine == 5);
        check("SMG automatic; others semi-auto", WeaponType.SMG.isAutomatic() && !WeaponType.PISTOL.isAutomatic() && !WeaponType.SHOTGUN.isAutomatic() && !WeaponType.RIFLE.isAutomatic());
        check("Rifle is more accurate than SMG and pistol", WeaponType.RIFLE.spread < WeaponType.PISTOL.spread && WeaponType.PISTOL.spread < WeaponType.SMG.spread);
        check("original pistol/shotgun stats unchanged",
                WeaponType.PISTOL.magazine == 12 && WeaponType.PISTOL.cooldown == 0.26 && WeaponType.PISTOL.reloadTime == 1.1
                        && WeaponType.SHOTGUN.magazine == 6 && WeaponType.SHOTGUN.pellets == 7 && WeaponType.SHOTGUN.reloadTime == 2.0 && WeaponType.SHOTGUN.cooldown == 0.80);

        // ============ 2. start state & switching ============
        Game g = fresh();
        Player p = g.getPlayer();
        Input in = new Input();
        check("start: only pistol owned", p.getWeaponSlot(0).isOwned() && !p.getWeaponSlot(1).isOwned() && !p.getWeaponSlot(2).isOwned() && !p.getWeaponSlot(3).isOwned());
        check("start: pistol 12 mag + 24 reserve", p.getWeapon().getMag() == 12 && p.getWeapon().getReserve() == 24);
        check("cannot switch to unowned weapon", !p.switchTo(1) && !p.switchTo(2) && !p.switchTo(3) && p.getCurrentSlot() == 0);
        check("switch with out-of-range slot is safe", !p.switchTo(9) && !p.switchTo(-1));
        in.press(KeyCode.DIGIT3);
        g.update(DT, in);
        check("pressing 3 without SMG does nothing", p.getCurrentSlot() == 0);
        in.release(KeyCode.DIGIT3);

        // ============ 3. pickups give weapons; shared ammo ============
        Method collect = Game.class.getDeclaredMethod("collect", Pickup.class);
        collect.setAccessible(true);
        Pickup smgPk = new Pickup(Pickup.Kind.WEAPON_SMG, 1, p.getCenterX(), p.getCenterY(), 0, 0);
        int reserveBefore = p.getAmmo(AmmoType.PISTOL);
        check("collect SMG pickup", (boolean) collect.invoke(g, smgPk));
        check("SMG owned and auto-equipped (slot 3)", p.getWeaponSlot(2).isOwned() && p.getCurrentSlot() == 2);
        check("SMG arrives with full 30 mag", p.getWeapon().getMag() == 30);
        check("9mm reserve increased by SMG pickup bundle (shared pool, capped)", p.getAmmo(AmmoType.PISTOL) > reserveBefore || p.getAmmo(AmmoType.PISTOL) == AmmoType.PISTOL.maxReserve);
        check("pistol & SMG share the same 9mm reserve", p.getWeaponSlot(0).getReserve() == p.getWeaponSlot(2).getReserve());
        in.press(KeyCode.DIGIT1);
        g.update(DT, in);
        check("key 1 switches back to pistol", p.getCurrentSlot() == 0);
        in.release(KeyCode.DIGIT1);
        in.press(KeyCode.DIGIT3);
        g.update(DT, in);
        check("key 3 switches to SMG", p.getCurrentSlot() == 2);
        in.release(KeyCode.DIGIT3);
        check("cycle skips unowned weapons", p.cycleWeapon() && p.getCurrentSlot() == 0 && p.cycleWeapon() && p.getCurrentSlot() == 2);
        // second SMG pickup = ammo only
        int pistolAmmo = p.getAmmo(AmmoType.PISTOL);
        p.getWeaponSlot(0).addReserve(0);
        p.reset(200, Level.GROUND_Y - Player.HEIGHT);   // fresh player again
        check("reset returns to pistol-only", !p.getWeaponSlot(2).isOwned() && p.getCurrentSlot() == 0 && p.getAmmo(AmmoType.PISTOL) == 24);

        // ============ 4. ammo is limited, reload is not free ============
        g = fresh(); p = g.getPlayer(); in = new Input();
        WeaponState pistol = p.getWeapon();
        int total0 = pistol.total();
        check("pistol total 36 rounds at start", total0 == 36);
        // fire 5 shots, then reload: mag+reserve conserved
        for (int i = 0; i < 5; i++) { click(in); for (int k = 0; k < 20; k++) g.update(DT, in); }
        check("5 shots used 5 rounds", pistol.getMag() == 7 && pistol.total() == total0 - 5);
        in.press(KeyCode.R); g.update(DT, in); in.release(KeyCode.R);
        check("reload started", p.isReloading());
        check("cannot fire during reload", fireDuringReload(g, in, p));
        for (int k = 0; k < 90; k++) g.update(DT, in);   // 1.5 s > 1.1 s
        check("reload finished, mag full again (12)", !p.isReloading() && pistol.getMag() == 12);
        check("reload cost reserve, no free ammo (total unchanged)", pistol.total() == total0 - 5);
        // switching away cancels reload without refund
        click(in); for (int k = 0; k < 20; k++) g.update(DT, in);
        int tot = pistol.total();
        p.startReload();
        p.getWeaponSlot(0);
        // reload when full is refused
        Game gFull = fresh();
        check("cannot reload a full magazine", !gFull.getPlayer().startReload());
        // exhaust everything
        g = fresh(); p = g.getPlayer(); in = new Input();
        int fired = 0;
        for (int i = 0; i < 60 * 40; i++) {
            if (i % 8 == 0) click(in);
            int mBefore = p.getWeapon().total();
            g.update(DT, in);
            if (p.getWeapon().total() < mBefore) fired++;
            if (p.totalAmmo() == 0) break;
        }
        check("fired exactly 36 bullets then ran dry", fired == 36 && p.totalAmmo() == 0);
        int bulletsBefore = bullets(g).size();
        for (int i = 0; i < 120; i++) { click(in); g.update(DT, in); }
        boolean anyNew = bullets(g).size() > bulletsBefore;
        check("no bullets created with zero ammo (no infinite shooting)", p.getWeapon().getMag() == 0 && p.getWeapon().getReserve() == 0 && !anyNew);
        check("reload impossible with empty reserve", !p.startReload());

        // ============ 5. fire rates ============
        // pistol: hold has no effect (not automatic), only one shot
        g = fresh(); p = g.getPlayer(); in = new Input();
        int pistolHold = countShots(g, in, 1.0, true);
        check("holding click with pistol fires once (semi-auto)", pistolHold == 1);
        // SMG auto
        g = fresh(); p = g.getPlayer(); in = new Input();
        p.giveWeapon(WeaponType.SMG, 60);
        int smgShots = countShots(g, in, 1.0, true);
        System.out.println("  SMG shots in 1s hold: " + smgShots + "  (cooldown " + WeaponType.SMG.cooldown + ")");
        check("SMG holds auto-fire ~11 shots/sec", smgShots >= 9 && smgShots <= 13);
        hold(in, false);
        int afterRelease = p.getWeapon().getMag();
        for (int i = 0; i < 30; i++) g.update(DT, in);
        check("SMG stops when click released", p.getWeapon().getMag() == afterRelease);
        // SMG empties its magazine, auto-reloads, drains reserve — still bounded
        int smgTotal = p.getWeapon().total();
        int fired2 = 0;
        for (int i = 0; i < 60 * 30; i++) {
            hold(in, true);
            int m = p.getWeapon().total();
            g.update(DT, in);
            if (p.getWeapon().total() < m) fired2++;
        }
        hold(in, false);
        check("SMG sustained fire bounded by ammo (can't exceed what it had)", fired2 <= smgTotal && p.getWeapon().total() == smgTotal - fired2);
        check("SMG ends up dry after long hold", p.getWeapon().total() == 0);
        // rifle rate
        g = fresh(); p = g.getPlayer(); in = new Input();
        p.giveWeapon(WeaponType.RIFLE, 20);
        int rifleShots = countShots(g, in, 2.0, false);
        System.out.println("  Rifle shots in 2s of click spam: " + rifleShots);
        check("Rifle limited to ~3 shots per 2s", rifleShots >= 2 && rifleShots <= 4);

        // ============ 6. bloom ============
        g = fresh(); p = g.getPlayer(); in = new Input();
        p.giveWeapon(WeaponType.SMG, 60);
        check("heat starts at 0", p.getHeat() == 0);
        countShots(g, in, 0.8, true);
        check("heat rises with sustained SMG fire", p.getHeat() > 0.3);
        for (int i = 0; i < 90; i++) g.update(DT, in);
        check("heat cools down", p.getHeat() == 0);
        g = fresh(); p = g.getPlayer(); in = new Input();
        countShots(g, in, 0.8, false);
        check("pistol never builds heat (no bloom)", p.getHeat() == 0);

        // ============ 7. rifle piercing / damage ============
        g = fresh(); p = g.getPlayer(); in = new Input();
        p.giveWeapon(WeaponType.RIFLE, 20);
        p.switchTo(3);
        Zombie z1 = new Zombie(Zombie.Type.WALKER, p.getX() + 220, Level.GROUND_Y, 0, 1);
        Zombie z2 = new Zombie(Zombie.Type.WALKER, p.getX() + 330, Level.GROUND_Y, 0, 1);
        Zombie z3 = new Zombie(Zombie.Type.WALKER, p.getX() + 440, Level.GROUND_Y, 0, 1);
        zombies(g).add(z1); zombies(g).add(z2); zombies(g).add(z3);
        in.moveMouse(p.getX() + 600 - g.getCameraX(), p.getShoulderY());
        g.update(DT, in);
        click(in);
        for (int i = 0; i < 40; i++) g.update(DT, in);
        int dead = 3 - zombies(g).size();
        System.out.println("  rifle single shot killed " + dead + " walkers in a line");
        check("rifle pierces (kills 3 in line with 1 shot? pierce=2 -> hits 3 total)", dead == 3);
        // pistol does not pierce
        g = fresh(); p = g.getPlayer(); in = new Input();
        Zombie a1 = new Zombie(Zombie.Type.WALKER, p.getX() + 220, Level.GROUND_Y, 0, 1);
        Zombie a2 = new Zombie(Zombie.Type.WALKER, p.getX() + 330, Level.GROUND_Y, 0, 1);
        zombies(g).add(a1); zombies(g).add(a2);
        in.moveMouse(p.getX() + 600 - g.getCameraX(), p.getShoulderY());
        g.update(DT, in);
        click(in);
        for (int i = 0; i < 40; i++) g.update(DT, in);
        check("pistol bullet hits only the first zombie", ((int) get(a2, "health")) == 3 && ((int) get(a1, "health")) == 2);
        // rifle one-shots walker (3 dmg vs 3hp)
        g = fresh(); p = g.getPlayer(); in = new Input();
        p.giveWeapon(WeaponType.RIFLE, 20);
        Zombie one = new Zombie(Zombie.Type.WALKER, p.getX() + 250, Level.GROUND_Y, 0, 1);
        zombies(g).add(one);
        in.moveMouse(p.getX() + 600 - g.getCameraX(), p.getShoulderY());
        g.update(DT, in); click(in);
        for (int i = 0; i < 30; i++) g.update(DT, in);
        check("rifle kills a normal zombie in one shot", !zombies(g).contains(one));
        // wall blocks piercing
        Block wall = null;
        for (Block b : ((Level) get(g, "level")).getBlocks()) {
            if (!b.isOneWay() && b.height > 20 && b.width > 20 && b.y + b.height <= Level.GROUND_Y + 1 && b.y < Level.GROUND_Y - 30) { wall = b; break; }
        }
        if (wall != null) {
            g = fresh(); p = g.getPlayer(); in = new Input();
            p.reset(wall.x - 140, Level.GROUND_Y - Player.HEIGHT);
            p.giveWeapon(WeaponType.RIFLE, 20);
            for (int i = 0; i < 40; i++) g.update(DT, in);
            Zombie behind = new Zombie(Zombie.Type.WALKER, wall.x + wall.width + 40, Level.GROUND_Y, 0, 1);
            zombies(g).add(behind);
            in.moveMouse(behind.getCenterX() - g.getCameraX(), p.getShoulderY());
            g.update(DT, in); click(in);
            for (int i = 0; i < 40; i++) g.update(DT, in);
            check("rifle bullets still stop at walls", ((int) get(behind, "health")) == 3);
        }

        // ============ 8. ammo pickups: caps ============
        g = fresh(); p = g.getPlayer();
        int added = p.addAmmo(AmmoType.PISTOL, 1000);
        check("9mm reserve capped at 90", p.getAmmo(AmmoType.PISTOL) == 90 && added == 66);
        Pickup full = new Pickup(Pickup.Kind.AMMO_PISTOL, 10, p.getCenterX(), p.getCenterY(), 0, 0);
        check("ammo pickup refused when reserve full (stays on ground)", !(boolean) collect.invoke(g, full));
        Pickup rifleAmmo = new Pickup(Pickup.Kind.AMMO_RIFLE, 5, p.getCenterX(), p.getCenterY(), 0, 0);
        check("7.62 ammo collectable and capped at 30", (boolean) collect.invoke(g, rifleAmmo) && p.getAmmo(AmmoType.RIFLE) == 5);
        p.addAmmo(AmmoType.RIFLE, 1000);
        check("rifle reserve cap 30", p.getAmmo(AmmoType.RIFLE) == 30);
        Pickup hp = new Pickup(Pickup.Kind.HEALTH, 20, p.getCenterX(), p.getCenterY(), 0, 0);
        check("health pack refused at full health", !(boolean) collect.invoke(g, hp));
        p.takeDamage(50);
        // wait out invulnerability so health stays at 50
        check("health pack heals when hurt", (boolean) collect.invoke(g, hp) && p.getHealth() == 70);

        // ============ 9. drops: only ammo for owned weapons ============
        g = fresh(); p = g.getPlayer();
        EnumMap<Pickup.Kind, Integer> drops = new EnumMap<>(Pickup.Kind.class);
        Method rollDrops = Game.class.getDeclaredMethod("rollDrops", Zombie.class);
        rollDrops.setAccessible(true);
        Zombie tank = new Zombie(Zombie.Type.BRUTE, 500, Level.GROUND_Y, 1, 1);
        for (int i = 0; i < 3000; i++) {
            pickups(g).clear();
            rollDrops.invoke(g, tank);
            for (Pickup pk : pickups(g)) drops.merge(pk.getKind(), 1, Integer::sum);
        }
        System.out.println("  pistol-only tank drops (wave 1): " + drops);
        check("pistol-only: only 9mm/health drop (no shells/rifle ammo)", drops.containsKey(Pickup.Kind.AMMO_PISTOL) && !drops.containsKey(Pickup.Kind.AMMO_SHELL) && !drops.containsKey(Pickup.Kind.AMMO_RIFLE));
        check("wave1: no weapon drops yet except shotgun", !drops.containsKey(Pickup.Kind.WEAPON_SMG) && !drops.containsKey(Pickup.Kind.WEAPON_RIFLE));
        check("tank can drop weapon (shotgun at wave 1)", drops.containsKey(Pickup.Kind.WEAPON_SHOTGUN));
        check("health packs drop", drops.containsKey(Pickup.Kind.HEALTH));

        set(g, "wave", 6);
        p.giveWeapon(WeaponType.SHOTGUN, 8);
        p.giveWeapon(WeaponType.RIFLE, 10);
        drops.clear();
        for (int i = 0; i < 6000; i++) {
            pickups(g).clear();
            rollDrops.invoke(g, tank);
            for (Pickup pk : pickups(g)) drops.merge(pk.getKind(), 1, Integer::sum);
        }
        System.out.println("  wave6, pistol+shotgun+rifle owned, tank drops: " + drops);
        check("owned weapons' ammo drop (9mm, shells, 7.62)", drops.containsKey(Pickup.Kind.AMMO_PISTOL) && drops.containsKey(Pickup.Kind.AMMO_SHELL) && drops.containsKey(Pickup.Kind.AMMO_RIFLE));
        check("owned weapons never drop as pickups again", !drops.containsKey(Pickup.Kind.WEAPON_SHOTGUN) && !drops.containsKey(Pickup.Kind.WEAPON_RIFLE));
        check("only missing weapon (SMG) can drop", drops.containsKey(Pickup.Kind.WEAPON_SMG));
        int pm = drops.getOrDefault(Pickup.Kind.AMMO_PISTOL, 0), rf = drops.getOrDefault(Pickup.Kind.AMMO_RIFLE, 0);
        check("7.62 ammo is the rarest (scarce)", rf < pm);
        // walker common drop rate unchanged order of magnitude
        Zombie walker = new Zombie(Zombie.Type.WALKER, 500, Level.GROUND_Y, 1, 1);
        int any = 0;
        for (int i = 0; i < 5000; i++) { pickups(g).clear(); rollDrops.invoke(g, walker); if (!pickups(g).isEmpty()) any++; }
        double rate = any / 5000.0;
        System.out.println("  walker any-drop rate: " + rate);
        check("walker drop rate ~ 25% (22% ammo + 5% health)", rate > 0.18 && rate < 0.32);
        // SMG wave gating
        Game gw = fresh();
        set(gw, "wave", 1);
        Method rfw = Game.class.getDeclaredMethod("randomFindableWeapon");
        rfw.setAccessible(true);
        EnumMap<WeaponType, Integer> seen = new EnumMap<>(WeaponType.class);
        for (int i = 0; i < 400; i++) { WeaponType t = (WeaponType) rfw.invoke(gw); if (t != null) seen.merge(t, 1, Integer::sum); }
        check("wave 1: only shotgun available as weapon find", seen.size() == 1 && seen.containsKey(WeaponType.SHOTGUN));
        set(gw, "wave", 2);
        seen.clear();
        for (int i = 0; i < 400; i++) { WeaponType t = (WeaponType) rfw.invoke(gw); if (t != null) seen.merge(t, 1, Integer::sum); }
        check("wave 2: shotgun + SMG, no rifle", seen.containsKey(WeaponType.SMG) && !seen.containsKey(WeaponType.RIFLE));
        set(gw, "wave", 3);
        seen.clear();
        for (int i = 0; i < 1500; i++) { WeaponType t = (WeaponType) rfw.invoke(gw); if (t != null) seen.merge(t, 1, Integer::sum); }
        System.out.println("  wave3 weapon weights: " + seen);
        check("wave 3+: rifle appears but rarest", seen.containsKey(WeaponType.RIFLE) && seen.get(WeaponType.RIFLE) < seen.get(WeaponType.SMG) && seen.get(WeaponType.SMG) < seen.get(WeaponType.SHOTGUN));

        // ============ 10. crates ============
        Method openBox = Game.class.getDeclaredMethod("openBox", LootBox.class);
        openBox.setAccessible(true);
        g = fresh(); p = g.getPlayer();
        EnumMap<Pickup.Kind, Integer> crate = new EnumMap<>(Pickup.Kind.class);
        for (int i = 0; i < 300; i++) {
            pickups(g).clear();
            openBox.invoke(g, new LootBox(LootBox.Kind.AMMO_CRATE, 500, Level.GROUND_Y));
            for (Pickup pk : pickups(g)) crate.merge(pk.getKind(), 1, Integer::sum);
        }
        check("ammo crate (pistol only): 9mm every time, no shells/rifle", crate.get(Pickup.Kind.AMMO_PISTOL) == 300 && !crate.containsKey(Pickup.Kind.AMMO_SHELL) && !crate.containsKey(Pickup.Kind.AMMO_RIFLE));
        p.giveWeapon(WeaponType.SMG, 0);
        p.giveWeapon(WeaponType.RIFLE, 0);
        p.giveWeapon(WeaponType.SHOTGUN, 0);
        crate.clear();
        int dup9 = 0;
        for (int i = 0; i < 300; i++) {
            pickups(g).clear();
            openBox.invoke(g, new LootBox(LootBox.Kind.AMMO_CRATE, 500, Level.GROUND_Y));
            int n9 = 0;
            for (Pickup pk : pickups(g)) { crate.merge(pk.getKind(), 1, Integer::sum); if (pk.getKind() == Pickup.Kind.AMMO_PISTOL) n9++; }
            if (n9 > 1) dup9++;
        }
        check("ammo crate with all weapons: one stack each of 9mm/shells/7.62 (SMG doesn't double 9mm)", crate.get(Pickup.Kind.AMMO_PISTOL) == 300 && crate.get(Pickup.Kind.AMMO_SHELL) == 300 && crate.get(Pickup.Kind.AMMO_RIFLE) == 300 && dup9 == 0);
        // supply box
        g = fresh(); p = g.getPlayer();
        EnumMap<Pickup.Kind, Integer> supply = new EnumMap<>(Pickup.Kind.class);
        set(g, "wave", 4);
        for (int i = 0; i < 600; i++) {
            pickups(g).clear();
            openBox.invoke(g, new LootBox(LootBox.Kind.SUPPLY_BOX, 500, Level.GROUND_Y));
            for (Pickup pk : pickups(g)) supply.merge(pk.getKind(), 1, Integer::sum);
        }
        System.out.println("  supply box results (600 opens, wave 4): " + supply);
        check("supply box always has a health pack", supply.get(Pickup.Kind.HEALTH) == 600);
        int wpns = supply.getOrDefault(Pickup.Kind.WEAPON_SHOTGUN, 0) + supply.getOrDefault(Pickup.Kind.WEAPON_SMG, 0) + supply.getOrDefault(Pickup.Kind.WEAPON_RIFLE, 0);
        check("supply box gives weapons ~35% of the time", wpns > 600 * 0.25 && wpns < 600 * 0.45);
        check("supply box offers all 3 findable weapons", supply.containsKey(Pickup.Kind.WEAPON_SHOTGUN) && supply.containsKey(Pickup.Kind.WEAPON_SMG) && supply.containsKey(Pickup.Kind.WEAPON_RIFLE));
        // boxes exist in a new game (hidden supply)
        check("new game spawns loot boxes incl. supply boxes", boxes(g).size() >= 1);
        boolean hasSupply = false;
        for (int rep = 0; rep < 20 && !hasSupply; rep++) { Game gn = fresh(); for (LootBox b : boxes(gn)) if (b.getKind() == LootBox.Kind.SUPPLY_BOX) hasSupply = true; }
        check("supply (hidden) boxes are generated", hasSupply);

        // ============ 11. total ammo counting & emergency ============
        g = fresh(); p = g.getPlayer();
        p.giveWeapon(WeaponType.SMG, 0);
        int t1 = p.totalAmmo();
        check("totalAmmo doesn't double-count shared 9mm", t1 == 12 + 24 + 30);
        // emergency crate when out of ammo
        g = fresh(); p = g.getPlayer(); in = new Input();
        while (p.getWeapon().getMag() > 0) p.getWeapon().consumeOne();
        ((AmmoPool) get(p, "ammo")).clear();
        pickups(g).clear();
        int boxesBefore = boxes(g).size();
        for (int i = 0; i < 60 * 24; i++) g.update(DT, in);
        check("emergency crate still appears when completely out of ammo", boxes(g).size() > boxesBefore);

        // ============ 12. visuals ============
        g = fresh(); p = g.getPlayer(); in = new Input();
        p.giveWeapon(WeaponType.SHOTGUN, 8); p.giveWeapon(WeaponType.SMG, 30); p.giveWeapon(WeaponType.RIFLE, 10);
        p.switchTo(3);
        double px = p.getX();
        Pickup[] show = {
            new Pickup(Pickup.Kind.WEAPON_SMG, 1, px + 120, Level.GROUND_Y - 20, 0, 0),
            new Pickup(Pickup.Kind.WEAPON_RIFLE, 1, px + 180, Level.GROUND_Y - 20, 0, 0),
            new Pickup(Pickup.Kind.AMMO_RIFLE, 5, px + 240, Level.GROUND_Y - 20, 0, 0),
            new Pickup(Pickup.Kind.AMMO_PISTOL, 5, px + 300, Level.GROUND_Y - 20, 0, 0),
            new Pickup(Pickup.Kind.AMMO_SHELL, 5, px + 360, Level.GROUND_Y - 20, 0, 0),
            new Pickup(Pickup.Kind.HEALTH, 5, px + 420, Level.GROUND_Y - 20, 0, 0),
            new Pickup(Pickup.Kind.WEAPON_SHOTGUN, 1, px + 480, Level.GROUND_Y - 20, 0, 0)};
        for (Pickup s : show) pickups(g).add(s);
        in.moveMouse(px + 400 - g.getCameraX(), p.getShoulderY());
        for (int i = 0; i < 5; i++) g.update(DT, in);
        snap(g, out + "/p3_rifle_items.png");
        p.switchTo(2);
        in.moveMouse(px + 400 - g.getCameraX(), p.getShoulderY() - 20);
        for (int i = 0; i < 20; i++) { hold(in, true); g.update(DT, in); }
        snap(g, out + "/p3_smg_fire.png");
    }

    static void snap(Game game, String file) throws Exception {
        Canvas c = new Canvas(Config.WIDTH, Config.HEIGHT);
        GraphicsContext gc = c.getGraphicsContext2D();
        gc.setImageSmoothing(false);
        game.draw(gc);
        Hud.draw(gc, game, new Input(), true, true);
        WritableImage img = c.snapshot(new SnapshotParameters(), null);
        java.awt.image.BufferedImage bi = new java.awt.image.BufferedImage(Config.WIDTH, Config.HEIGHT, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int yy = 0; yy < Config.HEIGHT; yy++) for (int xx = 0; xx < Config.WIDTH; xx++) bi.setRGB(xx, yy, img.getPixelReader().getArgb(xx, yy));
        javax.imageio.ImageIO.write(bi, "png", new java.io.File(file));
        System.out.println("saved " + file);
    }

    static boolean fireDuringReload(Game g, Input in, Player p) throws Exception {
        int mag = p.getWeapon().getMag();
        click(in);
        for (int i = 0; i < 10; i++) g.update(DT, in);
        return p.isReloading() && p.getWeapon().getMag() == mag;
    }
}
