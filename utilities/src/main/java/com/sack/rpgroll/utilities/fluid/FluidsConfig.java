package com.sack.rpgroll.utilities.fluid;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** fluids.yml: los fluidos que existen. Lo inválido se omite y queda en {@link #problems()} para el log. */
public record FluidsConfig(Map<String, FluidDef> fluids, List<String> problems) {
    /** Sin fluidos. */
    public static final FluidsConfig NONE = new FluidsConfig(Map.of(), List.of());
    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");
    private static final Pattern COLOR = Pattern.compile("#[0-9A-Fa-f]{6}");

    /**
     * @param isItem  {@code Material::isItem}, para el cubo; va aparte porque sin servidor no hay registros
     * @param isBlock {@code Material::isBlock}, para el bloque del mundo
     */
    public static FluidsConfig load(ConfigurationSection y, Predicate<Material> isItem, Predicate<Material> isBlock) {
        return load(y, null, isItem, isBlock);
    }

    /**
     * @param stock el fluids.yml del jar: de él sale la experiencia si el archivo instalado, de antes de que existiera, no la
     *              nombra. Los demás que falten los quitó el dueño
     */
    public static FluidsConfig load(ConfigurationSection y, ConfigurationSection stock, Predicate<Material> isItem,
                                    Predicate<Material> isBlock) {
        List<String> problems = new ArrayList<>();
        Map<String, FluidDef> fluids = new LinkedHashMap<>();
        ConfigurationSection section = y.getConfigurationSection("fluids");
        Map<String, ConfigurationSection> found = new LinkedHashMap<>();
        if (section != null) section.getKeys(false).forEach(id -> found.put(id, section.getConfigurationSection(id)));
        if (stock != null && !found.containsKey(Experience.FLUID)) {
            found.put(Experience.FLUID, stock.getConfigurationSection("fluids." + Experience.FLUID));
        }
        for (String id : found.keySet()) {
            ConfigurationSection f = found.get(id);
            if (!ID.matcher(id).matches() || f == null) { problems.add(id + ": id"); continue; }
            String color = f.getString("color", "");
            if (!COLOR.matcher(color).matches()) { problems.add(id + ": color"); continue; }
            Material bucket = material(f.getString("bucket"));
            if (f.contains("bucket") && (bucket == null || !isItem.test(bucket))) { problems.add(id + ": bucket"); continue; }
            Material block = material(f.getString("block"));
            if (f.contains("block") && (block == null || !isBlock.test(block))) { problems.add(id + ": block"); continue; }
            Map<String, String> names = new LinkedHashMap<>();
            ConfigurationSection n = f.getConfigurationSection("name");
            if (n != null) for (String lang : n.getKeys(false)) names.put(lang, n.getString(lang));
            fluids.put(id, new FluidDef(id, names, Integer.parseInt(color.substring(1), 16), bucket, block));
        }
        return new FluidsConfig(Collections.unmodifiableMap(fluids), List.copyOf(problems));
    }

    /** El fluido con ese id, o null. */
    public FluidDef get(String id) {
        return id == null ? null : fluids.get(id);
    }

    /** Para un botón: el que va {@code step} después de {@code now}, en círculo y con null (cualquiera) antes del primero. */
    public String next(String now, int step) {
        List<String> all = new ArrayList<>(fluids.keySet());
        all.add(0, null);
        return all.get(Math.floorMod(Math.max(0, all.indexOf(now)) + step, all.size()));
    }

    /** El fluido que lleva ese cubo, o null. */
    public FluidDef byBucket(Material bucket) {
        return bucket == null ? null : fluids.values().stream().filter(f -> f.bucket() == bucket).findFirst().orElse(null);
    }

    /** El fluido que es ese bloque del mundo, o null. */
    public FluidDef byBlock(Material block) {
        return block == null ? null : fluids.values().stream().filter(f -> f.block() == block).findFirst().orElse(null);
    }

    private static Material material(String name) {
        return name == null ? null : Material.getMaterial(name.trim().toUpperCase(Locale.ROOT));
    }
}
