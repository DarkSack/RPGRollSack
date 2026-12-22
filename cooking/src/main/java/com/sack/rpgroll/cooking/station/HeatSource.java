package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.model.Heat;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** El calor que da un bloque, según {@code stations/_heat.yml}, y el combustible de {@code stations/_fuel.yml}. */
public final class HeatSource {

    private final Map<Material, Heat> table;

    private HeatSource(Map<Material, Heat> table) {
        this.table = table;
    }

    public static HeatSource load(ConfigurationSection yaml) {
        Map<Material, Heat> table = new EnumMap<>(Material.class);
        for (Heat heat : Heat.values()) {
            for (String name : yaml.getStringList(heat.name().toLowerCase(Locale.ROOT))) {
                Material type = material(name);
                if (type != null) {
                    table.put(type, heat);
                }
            }
        }
        return new HeatSource(table);
    }

    /** Un bloque que se apaga, solo si está encendido. */
    public Heat at(Block block) {
        Heat heat = table.getOrDefault(block.getType(), Heat.NONE);
        return heat != Heat.NONE && block.getBlockData() instanceof Lightable l && !l.isLit() ? Heat.NONE : heat;
    }

    /** @param tag los materiales de una lista de Minecraft; lo escrito con su nombre manda sobre las listas */
    public static Map<Material, Integer> fuel(ConfigurationSection yaml, Function<String, Collection<Material>> tag) {
        Map<Material, Integer> out = new HashMap<>();
        for (String key : yaml.getKeys(false)) {
            if (key.startsWith("#") && yaml.getInt(key) > 0) {
                tag.apply(key.substring(1)).forEach(type -> out.put(type, yaml.getInt(key)));
            }
        }
        for (String key : yaml.getKeys(false)) {
            Material type = key.startsWith("#") ? null : material(key);
            if (type != null && yaml.getInt(key) > 0) {
                out.put(type, yaml.getInt(key));
            }
        }
        return out;
    }

    private static Material material(String name) {
        return Material.getMaterial(name.toUpperCase(Locale.ROOT));
    }
}
