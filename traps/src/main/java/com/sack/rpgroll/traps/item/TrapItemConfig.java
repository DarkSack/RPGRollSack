package com.sack.rpgroll.traps.item;

import org.bukkit.Material;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sección {@code item:} de una trampa: si los jugadores pueden colocarla, con qué bloque y receta, y el ajuste del
 * modelo de detalle. Va en un registro lateral por id (mismo patrón que {@link ItemModels}) para no tocar a todos
 * los que construyen {@code TrapDefinition}.
 */
public record TrapItemConfig(boolean playerPlaceable, Material block, List<String> recipeShape,
                             Map<Character, Material> recipeKeys, double detailScale, double detailYOffset,
                             boolean detailFull) {

    private static final Map<String, TrapItemConfig> REGISTRY = new ConcurrentHashMap<>();

    public TrapItemConfig {
        recipeShape = List.copyOf(recipeShape);
        recipeKeys = Map.copyOf(recipeKeys);
    }

    public static TrapItemConfig none() {
        return new TrapItemConfig(false, Material.SMOOTH_STONE, List.of(), Map.of(), 0.5, 0.0, false);
    }

    public static void register(String trapId, TrapItemConfig config) {
        REGISTRY.put(trapId, config);
    }

    public static Optional<TrapItemConfig> of(String trapId) {
        return Optional.ofNullable(REGISTRY.get(trapId));
    }

    /** Ids de las trampas colocables por jugadores. */
    public static Set<String> placeableIds() {
        return REGISTRY.entrySet().stream().filter(e -> e.getValue().playerPlaceable())
                .map(Map.Entry::getKey).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }
}
