package com.sack.rpgroll.structures.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Ajustes de {@code categories.yml}. El nombre visible sale del lang: {@code category.<id>}. */
public record CategorySettings(List<Category> categories) {

    /**
     * {@code icon} es un id de material vanilla (también el respaldo sin pack); {@code order} ordena el menú (menor
     * primero); {@code model} es el modelo de ítem del icono ({@code icon-model}), "" = sin modelo.
     */
    public record Category(String id, String icon, int order, String model) {}

    /** Modelo de fábrica del icono de una categoría de fábrica (va en el resourcepack/ del jar). */
    public static String defaultModel(String id) {
        return "rpgroll_structures:category/" + id;
    }

    private static final String FALLBACK_ICON = "minecraft:stone";
    private static final List<Category> DEFAULTS = List.of(
            new Category("casas", "minecraft:oak_door", 1, defaultModel("casas")),
            new Category("granjas_mobs", "minecraft:spawner", 2, defaultModel("granjas_mobs")),
            new Category("granjas_auto", "minecraft:wheat", 3, defaultModel("granjas_auto")),
            new Category("parcelas", "minecraft:oak_fence", 4, defaultModel("parcelas")),
            new Category("decoracion", "minecraft:flower_pot", 5, defaultModel("decoracion")),
            new Category("infraestructura", "minecraft:rail", 6, defaultModel("infraestructura")),
            new Category("redstone", "minecraft:redstone", 7, defaultModel("redstone")),
            new Category("especiales", "minecraft:nether_star", 8, defaultModel("especiales")));

    public static CategorySettings from(ConfigurationSection root, Consumer<String> warn) {
        ConfigurationSection s = root.getConfigurationSection("categories");
        if (s == null || s.getKeys(false).isEmpty()) {
            return new CategorySettings(DEFAULTS);
        }
        Map<String, Category> out = new LinkedHashMap<>();
        int next = 1;
        for (String key : s.getKeys(false)) {
            String id = key.toLowerCase(Locale.ROOT);
            ConfigurationSection c = s.getConfigurationSection(key);
            // Sin icon-model: el modelo de fábrica solo para las 8 de fábrica (un modelo que no existe saldría
            // como el cubo morado); con icon-model: "" no lleva modelo.
            String model = c != null && c.contains("icon-model") ? c.getString("icon-model", "").trim()
                    : isDefault(id) ? defaultModel(id) : "";
            Category cat = new Category(id, c == null ? FALLBACK_ICON : c.getString("icon", FALLBACK_ICON),
                    c == null ? next : c.getInt("order", next), model);
            next++;
            if (out.putIfAbsent(id, cat) != null) {
                warn.accept("categories." + key + ": id repetido '" + id + "'; me quedo con la primera.");
            }
        }
        List<Category> list = new ArrayList<>(out.values());
        list.sort(Comparator.comparingInt(Category::order)); // estable: a igual orden, el del archivo
        return new CategorySettings(List.copyOf(list));
    }

    private static boolean isDefault(String id) {
        return DEFAULTS.stream().anyMatch(d -> d.id().equals(id));
    }

    public Optional<Category> byId(String id) {
        return categories.stream().filter(c -> c.id().equalsIgnoreCase(id)).findFirst();
    }
}
