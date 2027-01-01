package ru.tapefeeder;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Simple properties-based config: config/tapefeeder.properties
 * The file is created automatically on first launch and is rewritten by commands
 * like /TapeFeeder delay or /TapeFeeder threshold.
 */
final class Config {

    private static final String FILE_NAME = "tapefeeder.properties";
    private static Path path;

    int attackDelayTicks = 0;        // 0 = click as soon as the weapon cooldown is full (sword = 1.6 hits/sec)
    int eatThresholdShanks = 7;      // hunger icons out of 10 (7 = 14 food points)
    boolean autoSwitchFood = true;
    boolean swordOnly = false;       // auto click only while holding a sword
    int eatCooldownTicks = 8;
    boolean disablePauseOnLostFocus = true;
    boolean debug = false;

    static Path path() {
        return path;
    }

    static Config load() {
        Config c = new Config();
        path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);

        Properties p = new Properties();
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                p.load(in);
            } catch (IOException e) {
                System.err.println("[TapeFeeder] Could not read config: " + e);
            }
        }

        c.attackDelayTicks = clamp(intVal(p, "attack-delay-ticks", c.attackDelayTicks), 0, 200);
        c.eatThresholdShanks = clamp(intVal(p, "eat-threshold-shanks", c.eatThresholdShanks), 1, 9);
        c.autoSwitchFood = bool(p, "auto-switch-food", c.autoSwitchFood);
        c.swordOnly = bool(p, "sword-only", c.swordOnly);
        c.eatCooldownTicks = clamp(intVal(p, "eat-cooldown-ticks", c.eatCooldownTicks), 0, 100);
        c.disablePauseOnLostFocus = bool(p, "disable-pause-on-lost-focus", c.disablePauseOnLostFocus);
        c.debug = bool(p, "debug", c.debug);

        save(c);
        return c;
    }

    /** Writes the config with every known option (drops obsolete keys). */
    static void save(Config c) {
        try {
            if (path == null) {
                path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
            }
            Properties p = new Properties();
            p.setProperty("attack-delay-ticks", Integer.toString(c.attackDelayTicks));
            p.setProperty("eat-threshold-shanks", Integer.toString(c.eatThresholdShanks));
            p.setProperty("auto-switch-food", Boolean.toString(c.autoSwitchFood));
            p.setProperty("sword-only", Boolean.toString(c.swordOnly));
            p.setProperty("eat-cooldown-ticks", Integer.toString(c.eatCooldownTicks));
            p.setProperty("disable-pause-on-lost-focus", Boolean.toString(c.disablePauseOnLostFocus));
            p.setProperty("debug", Boolean.toString(c.debug));
            Files.createDirectories(path.getParent());
            try (OutputStream out = Files.newOutputStream(path)) {
                p.store(out, "TapeFeeder config. attack-delay-ticks: 0 = weapon attack speed (sword ~1.6 hits/sec). /TapeFeeder help in game.");
            }
        } catch (IOException e) {
            System.err.println("[TapeFeeder] Could not write config: " + e);
        }
    }

    private static boolean bool(Properties p, String key, boolean def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        v = v.trim();
        if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("on") || v.equals("1")) return true;
        if (v.equalsIgnoreCase("false") || v.equalsIgnoreCase("off") || v.equals("0")) return false;
        return def;
    }

    private static int intVal(Properties p, String key, int def) {
        String v = p.getProperty(key);
        if (v == null) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
