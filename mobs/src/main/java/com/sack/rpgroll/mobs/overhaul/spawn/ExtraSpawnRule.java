package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Locale;

/**
 * Aparición adicional ({@code spawn-rules/*.yml}) para sitios donde la
 * familia no sale sola (creeper en el End o en el Nether). Se «cuelga» de
 * los spawns naturales que ya ocurren cerca: cada uno tira {@code chance}
 * de crear además la variante a ≤ {@code radius} bloques. Sin tarea propia.
 */
public record ExtraSpawnRule(String id, String world, String environment, List<String> biomes, double chance,
        String variant, int radius, boolean enabled) implements RPGContent {

    public ExtraSpawnRule {
        biomes = biomes == null ? List.of() : List.copyOf(biomes);
        chance = Math.max(0, Math.min(1, chance));
        radius = radius <= 0 ? 16 : radius;
    }

    public boolean matches(String worldName, String worldEnvironment, String biome) {

        if (!enabled) {
            return false;
        }
        if (world != null && !world.isBlank() && !world.equalsIgnoreCase(worldName)) {
            return false;
        }
        if (environment != null && !environment.isBlank() && !environment.equalsIgnoreCase(worldEnvironment)) {
            return false;
        }
        return biomes.isEmpty() || biomes.contains(biome.toLowerCase(Locale.ROOT));
    }

}
