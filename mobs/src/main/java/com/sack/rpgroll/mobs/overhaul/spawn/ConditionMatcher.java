package com.sack.rpgroll.mobs.overhaul.spawn;

import com.sack.rpgroll.mobs.overhaul.variant.VariantConditions;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Evalúa las condiciones de una variante de la más barata a la más cara y
 * corta al primer fallo. Estructuras y bloques cercanos solo se miran si
 * todo lo demás ya pasó.
 */
public final class ConditionMatcher {

    private ConditionMatcher() {
    }

    public static boolean matches(VariantConditions c, SpawnContext ctx) {
        return firstFailure(c, ctx).isEmpty();
    }

    /** Nombre de la primera condición que falla ({@code biome}, {@code hour}…), o vacío si todas pasan. */
    public static Optional<String> firstFailure(VariantConditions c, SpawnContext ctx) {

        if (!c.worlds().isEmpty() && c.worlds().stream().noneMatch(w -> w.equalsIgnoreCase(ctx.world()))) {
            return Optional.of("world");
        }
        if (!c.environments().isEmpty() && !c.environments().contains(upper(ctx.environment()))) {
            return Optional.of("environment");
        }
        if (ctx.y() < c.minY() || ctx.y() > c.maxY()) {
            return Optional.of("height");
        }
        if (!c.biomes().isEmpty() && c.biomes().stream().noneMatch(b -> biomeMatches(b, ctx))) {
            return Optional.of("biome");
        }
        if (ctx.temperature() < c.minTemperature() || ctx.temperature() > c.maxTemperature()) {
            return Optional.of("temperature");
        }
        if (c.hasHourRange() && !hourInRange(ctx.hour(), c.hourMin(), c.hourMax())) {
            return Optional.of("hour");
        }
        if (!c.moonPhases().isEmpty() && !c.moonPhases().contains(ctx.moonPhase())) {
            return Optional.of("moon-phase");
        }
        if (!weatherMatches(c.weather(), ctx.weather())) {
            return Optional.of("weather");
        }
        if (!c.difficulties().isEmpty() && !c.difficulties().contains(upper(ctx.difficulty()))) {
            return Optional.of("difficulty");
        }
        if (!c.regions().isEmpty() && c.regions().stream().noneMatch(ctx.regions()::contains)) {
            return Optional.of("regions");
        }
        if (!ctx.tags().containsAll(c.requiredTags())) {
            return Optional.of("tags");
        }
        if (c.forbiddenTags().stream().anyMatch(ctx.tags()::contains)) {
            return Optional.of("not-tags");
        }
        if (c.seesSky() != null && c.seesSky() != ctx.seesSky()) {
            return Optional.of("sees-sky");
        }
        if (c.minPlayerLevel() >= 0 && (ctx.playerLevel() < 0 || ctx.playerLevel() < c.minPlayerLevel())) {
            return Optional.of("min-player-level");
        }
        if (c.maxPlayerLevel() >= 0 && ctx.playerLevel() > c.maxPlayerLevel()) {
            return Optional.of("max-player-level");
        }
        if (!c.structures().isEmpty() && !anyStructure(c.structures(), ctx.structures().get())) {
            return Optional.of("structures");
        }
        if (!c.nearbyBlocks().isEmpty() && !ctx.blocksNearby().test(c.nearbyBlocks())) {
            return Optional.of("nearby-blocks");
        }

        return Optional.empty();
    }

    private static boolean biomeMatches(String wanted, SpawnContext ctx) {
        if (wanted.startsWith("#")) {
            return ctx.biomeTags().contains(namespaced(wanted.substring(1)));
        }
        return namespaced(wanted).equals(namespaced(ctx.biome()));
    }

    static boolean hourInRange(int hour, int min, int max) {
        return min <= max ? hour >= min && hour <= max : hour >= min || hour <= max;
    }

    private static boolean weatherMatches(String wanted, String actual) {
        if (wanted == null || wanted.isBlank() || wanted.equalsIgnoreCase("any")) {
            return true;
        }
        return wanted.trim().equalsIgnoreCase(actual);
    }

    private static boolean anyStructure(List<String> wanted, Set<String> present) {
        return wanted.stream().anyMatch(s -> present.contains(namespaced(s)));
    }

    private static String namespaced(String key) {
        String value = key.trim().toLowerCase(Locale.ROOT);
        return value.contains(":") ? value : "minecraft:" + value;
    }

    private static String upper(String value) {
        return value == null ? "" : value.toUpperCase(Locale.ROOT);
    }

}
