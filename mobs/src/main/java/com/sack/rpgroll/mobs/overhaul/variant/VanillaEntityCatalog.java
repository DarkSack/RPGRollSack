package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registro de tipos vanilla leído de {@code vanilla-entities.yml}. Un tipo
 * que no está en el archivo (uno nuevo de una versión futura) cuenta como
 * {@link EntitySupport#EXCLUDED} y sale «sin clasificar» en el validador.
 */
public final class VanillaEntityCatalog {

    private record Entry(EntitySupport support, String reason) {
    }

    private final Map<String, Entry> entries;

    private VanillaEntityCatalog(Map<String, Entry> entries) {
        this.entries = Map.copyOf(entries);
    }

    public static VanillaEntityCatalog empty() {
        return new VanillaEntityCatalog(Map.of());
    }

    public static VanillaEntityCatalog parse(YamlConfiguration config) {

        Map<String, Entry> entries = new HashMap<>();

        for (String key : config.getKeys(false)) {

            ConfigurationSection section = config.getConfigurationSection(key);
            String rawSupport = section != null ? section.getString("support", "excluded") : config.getString(key);
            String reason = section != null ? section.getString("reason", "") : "";

            EntitySupport support;
            try {
                support = EntitySupport.valueOf(rawSupport.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException | NullPointerException e) {
                support = EntitySupport.EXCLUDED;
            }

            entries.put(normalize(key), new Entry(support, reason));
        }

        return new VanillaEntityCatalog(entries);
    }

    public EntitySupport support(String type) {
        Entry entry = entries.get(normalize(type));
        return entry == null ? EntitySupport.EXCLUDED : entry.support();
    }

    public String reason(String type) {
        Entry entry = entries.get(normalize(type));
        return entry == null ? "Sin clasificar" : entry.reason();
    }

    /** Tipos del servidor que no figuran en el archivo, en el orden recibido. */
    public List<String> unclassified(Collection<String> serverTypes) {

        List<String> missing = new ArrayList<>();

        for (String type : serverTypes) {
            if (!entries.containsKey(normalize(type))) {
                missing.add(type);
            }
        }

        return missing;
    }

    public int size() {
        return entries.size();
    }

    private static String normalize(String type) {
        String value = type.trim().toUpperCase(Locale.ROOT);
        return value.startsWith("MINECRAFT:") ? value.substring("MINECRAFT:".length()) : value;
    }

}
