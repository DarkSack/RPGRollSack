package com.sack.rpgroll.vehicles.def;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Una lista de materiales de un YAML: nombres ({@code DIRT}), etiquetas del juego ({@code #logs}) y finales de nombre ({@code *_CONCRETE}). */
public final class Materials {
    public static final Materials NONE = new Materials(List.of());

    private final List<String> names;
    private Set<Material> all;

    /** Los nombres se comprueban ya; las etiquetas, al usarla la primera vez, porque necesitan el servidor. */
    public Materials(List<String> names) {
        for (String n : names) {
            if (n.startsWith("*") ? ending(n).isEmpty() : !n.startsWith("#") && Material.matchMaterial(n) == null) throw new IllegalArgumentException("material desconocido: " + n);
        }
        this.names = List.copyOf(names);
    }

    public boolean empty() {
        return names.isEmpty();
    }

    public boolean has(Material m) {
        if (names.isEmpty()) return false;
        if (all == null) all = resolve();
        return all.contains(m);
    }

    private static List<Material> ending(String n) {
        String end = n.substring(1).toUpperCase(Locale.ROOT);
        return end.isEmpty() ? List.of() : Arrays.stream(Material.values()).filter(m -> !m.isLegacy() && m.name().endsWith(end)).toList();
    }

    private Set<Material> resolve() {
        Set<Material> out = EnumSet.noneOf(Material.class);
        for (String n : names) {
            if (n.startsWith("*")) {
                out.addAll(ending(n));
                continue;
            }
            if (!n.startsWith("#")) {
                out.add(Material.matchMaterial(n));
                continue;
            }
            NamespacedKey key = NamespacedKey.fromString(n.substring(1).toLowerCase(Locale.ROOT));
            Tag<Material> tag = key == null ? null : Bukkit.getTag(Tag.REGISTRY_BLOCKS, key, Material.class);
            if (tag == null) Bukkit.getLogger().warning("[RPGRoll-Vehicles] Etiqueta de bloques desconocida: " + n);
            else out.addAll(tag.getValues());
        }
        return out;
    }
}
