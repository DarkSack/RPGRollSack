package com.sack.rpgroll.utilities.materials;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * materials.yml: los materiales técnicos con su nivel y los bloques que se comprimen. Lo inválido se omite y queda
 * en {@link #problems()} para el log.
 */
public record MaterialsConfig(Map<String, Integer> tiers, List<Material> bases, List<String> problems) {
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");

    /**
     * @param isBlock {@code Material::isBlock}; va aparte porque sin servidor no hay registros que lo respondan
     * @param taken   ids de dispositivos ya registrados: un material con el mismo id se tomaría por el dispositivo
     */
    public static MaterialsConfig load(ConfigurationSection y, Predicate<Material> isBlock, Predicate<String> taken) {
        List<String> problems = new ArrayList<>();
        Map<String, Integer> tiers = new LinkedHashMap<>();
        ConfigurationSection section = y.getConfigurationSection("materials");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                Object raw = section.get(id);
                if (ID.matcher(id).matches() && raw instanceof Integer t && t >= 1 && t <= 3 && !taken.test(id)) {
                    tiers.put(id, t);
                } else {
                    problems.add("materials." + id);
                }
            }
        }
        List<Material> bases = new ArrayList<>();
        for (String name : y.getStringList("compression.bases")) {
            Material m = Material.getMaterial(name.trim().toUpperCase(Locale.ROOT));
            if (m != null && isBlock.test(m) && !bases.contains(m) && !anyTaken(m, taken)) {
                bases.add(m);
            } else {
                problems.add("compression.bases." + name);
            }
        }
        return new MaterialsConfig(java.util.Collections.unmodifiableMap(tiers), List.copyOf(bases), List.copyOf(problems));
    }

    private static boolean anyTaken(Material base, Predicate<String> taken) {
        for (int n = 1; n <= CompressionRecipes.LEVELS; n++) {
            if (taken.test(MaterialItems.compressedId(base, n))) return true;
        }
        return false;
    }
}
