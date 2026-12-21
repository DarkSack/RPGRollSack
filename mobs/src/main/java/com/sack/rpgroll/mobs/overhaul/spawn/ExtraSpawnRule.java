package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.common.content.RPGContent;

import java.util.List;
import java.util.Locale;

/**
 * Aparición adicional ({@code spawn-rules/*.yml}) para sitios donde la
 * familia no sale sola (creeper en el End o en el Nether). Se «cuelga» de
 * los spawns naturales que ya ocurren cerca: cada uno tira {@code chance}
 * de crear además la variante a ≤ {@code radius} bloques. Sin tarea propia.
 *
 * @param place             dónde nace; {@code null}, al lado del spawn del que cuelga y en su mismo bioma
 * @param groupMin          cuántas nacen juntas, como poco
 * @param minPlayerDistance a menos bloques de un jugador no nace
 */
public record ExtraSpawnRule(String id, String world, String environment, List<String> biomes, double chance,
        String variant, int radius, boolean enabled, SpawnPlace place, int groupMin, int groupMax,
        int minPlayerDistance) implements RPGContent {

    public ExtraSpawnRule {
        biomes = biomes == null ? List.of() : List.copyOf(biomes);
        chance = Math.max(0, Math.min(1, chance));
        radius = radius <= 0 ? 16 : radius;
    }

    public ExtraSpawnRule(String id, String world, String environment, List<String> biomes, double chance,
            String variant, int radius, boolean enabled) {
        this(id, world, environment, biomes, chance, variant, radius, enabled, null, 1, 1, 0);
    }

    /** ¿Puede colgar de un spawn de ahí? Con {@code place}, el bioma se mira después, donde vaya a nacer. */
    boolean hangsFrom(String worldName, String worldEnvironment, String biome) {
        return place == null ? matches(worldName, worldEnvironment, biome)
                : enabled && inWorld(worldName, worldEnvironment);
    }

    public boolean matches(String worldName, String worldEnvironment, String biome) {

        return enabled && inWorld(worldName, worldEnvironment)
                && (biomes.isEmpty() || biomes.contains(biome.toLowerCase(Locale.ROOT)));
    }

    private boolean inWorld(String worldName, String worldEnvironment) {
        if (world != null && !world.isBlank() && !world.equalsIgnoreCase(worldName)) {
            return false;
        }
        return environment == null || environment.isBlank() || environment.equalsIgnoreCase(worldEnvironment);
    }

}
