package dev.prarambha.fuseitems.logic;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class FusionConfig {
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("fuseitems.properties");

    public static double damageCap = 20.0;
    public static int xpCost = 3;
    public static boolean allowAnyItems = true;

    private FusionConfig() {
    }

    public static void load() {
        Properties properties = new Properties();
        if (Files.exists(PATH)) {
            try (Reader reader = Files.newBufferedReader(PATH)) {
                properties.load(reader);
            } catch (IOException exception) {
                throw new IllegalStateException("Could not read " + PATH, exception);
            }
        }

        damageCap = boundedDouble(properties, "damageCap", 20.0, 0.0, 1000.0);
        xpCost = boundedInt(properties, "xpCost", 3, 0, 100);
        String allowAny = properties.getProperty("allowAnyItems", "true");
        if (!allowAny.equalsIgnoreCase("true") && !allowAny.equalsIgnoreCase("false")) {
            throw new IllegalStateException("allowAnyItems must be true or false in " + PATH);
        }
        allowAnyItems = Boolean.parseBoolean(allowAny);

        properties.setProperty("damageCap", Double.toString(damageCap));
        properties.setProperty("xpCost", Integer.toString(xpCost));
        properties.setProperty("allowAnyItems", Boolean.toString(allowAnyItems));
        try {
            Files.createDirectories(PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(PATH)) {
                properties.store(writer, "Fuse Items balance settings");
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not write " + PATH, exception);
        }
    }

    private static int boundedInt(Properties values, String key, int fallback, int min, int max) {
        try {
            return Math.clamp(Integer.parseInt(values.getProperty(key, Integer.toString(fallback))), min, max);
        } catch (NumberFormatException exception) {
            throw new IllegalStateException(key + " must be an integer in " + PATH, exception);
        }
    }

    private static double boundedDouble(Properties values, String key, double fallback, double min, double max) {
        try {
            double value = Double.parseDouble(values.getProperty(key, Double.toString(fallback)));
            if (!Double.isFinite(value)) {
                throw new IllegalStateException(key + " must be finite in " + PATH);
            }
            return Math.clamp(value, min, max);
        } catch (NumberFormatException exception) {
            throw new IllegalStateException(key + " must be a number in " + PATH, exception);
        }
    }
}
