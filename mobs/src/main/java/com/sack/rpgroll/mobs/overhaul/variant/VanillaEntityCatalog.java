package com.sack.rpgroll.mobs.overhaul.variant;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Registro de tipos vanilla leído de {@code vanilla-entities.yml}. Un tipo
 * que no está en el archivo (uno nuevo de una versión futura) cuenta como
 * {@link EntitySupport#EXCLUDED} y sale «sin clasificar» en el validador.
 */
public final class VanillaEntityCatalog {

    private record Entry(EntitySupport support, String reason) {
    }

    /** Clave del archivo que no es un tipo: qué criaturas no se tocan nunca. */
    private static final String PROTECT = "protect";
    /** Otra: si los animales de RPGRoll-Ranching se dejan en paz. */
    private static final String RANCHING = "protect-ranching";
    private static final Set<String> PROTECTED_BY_DEFAULT = Set.of("TAMED", "NAMED");

    private final Map<String, Entry> entries;
    private final Set<String> protect;
    private final boolean protectRanching;

    private VanillaEntityCatalog(Map<String, Entry> entries, Set<String> protect, boolean protectRanching) {
        this.entries = Map.copyOf(entries);
        this.protect = Set.copyOf(protect);
        this.protectRanching = protectRanching;
    }

    public static VanillaEntityCatalog empty() {
        return new VanillaEntityCatalog(Map.of(), PROTECTED_BY_DEFAULT, true);
    }

    public static VanillaEntityCatalog parse(YamlConfiguration config) {

        Map<String, Entry> entries = new HashMap<>();

        Set<String> protect = new HashSet<>();
        config.getStringList(PROTECT).forEach(what -> protect.add(normalize(what)));
        for (String key : config.getKeys(false)) {
            if (key.equals(PROTECT) || key.equals(RANCHING)) {
                continue;
            }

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

        return new VanillaEntityCatalog(entries, config.isSet(PROTECT) ? protect : PROTECTED_BY_DEFAULT,
                config.getBoolean(RANCHING, true));
    }

    /** {@code TAMED} (mascotas) y {@code NAMED} (con nombre puesto por un jugador): nunca reciben variante. */
    public boolean protects(String what) {
        return protect.contains(normalize(what));
    }

    /** Los animales de RPGRoll-Ranching no reciben variante, y la pierden si ya la tenían. */
    public boolean protectRanching() {
        return protectRanching;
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
