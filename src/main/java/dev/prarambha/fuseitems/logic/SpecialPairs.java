package dev.prarambha.fuseitems.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SpecialPairs {
    private static final Map<String, Holder<MobEffect>> EFFECTS = load();

    private SpecialPairs() {
    }

    public static List<Holder<MobEffect>> effectsFor(String firstItem, String secondItem) {
        List<Holder<MobEffect>> effects = new ArrayList<>(2);
        Holder<MobEffect> firstEffect = EFFECTS.get(firstItem);
        Holder<MobEffect> secondEffect = EFFECTS.get(secondItem);
        if (firstEffect != null) {
            effects.add(firstEffect);
        }
        if (secondEffect != null && !secondEffect.equals(firstEffect)) {
            effects.add(secondEffect);
        }
        return effects;
    }

    private static Map<String, Holder<MobEffect>> load() {
        try (InputStream stream = SpecialPairs.class.getResourceAsStream(
                "/data/fuseitems/special_pairs.json")) {
            if (stream == null) {
                throw new IllegalStateException("Missing data/fuseitems/special_pairs.json");
            }
            JsonArray rows = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonArray();
            Map<String, Holder<MobEffect>> effects = new HashMap<>();
            for (JsonElement row : rows) {
                JsonObject pair = row.getAsJsonObject();
                String item = pair.get("item").getAsString();
                Holder<MobEffect> effect = switch (pair.get("effect").getAsString()) {
                    case "slow_falling" -> MobEffects.SLOW_FALLING;
                    case "night_vision" -> MobEffects.NIGHT_VISION;
                    default -> throw new IllegalStateException("Unknown passive effect in special-pairs table");
                };
                effects.put(item, effect);
            }
            return Map.copyOf(effects);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not load special-pairs table", exception);
        }
    }
}
