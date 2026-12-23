package com.sack.rpgroll.combat.config;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.weapon.WeaponDef;
import com.sack.rpgroll.common.content.ContentParser;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Lee {@code weapons/<arma>.yml}. */
public final class WeaponParser implements ContentParser<WeaponDef> {

    @Override
    public WeaponDef parse(YamlConfiguration config) {

        String id = id(config, "arma");
        String family = config.getString("family", "").trim().toLowerCase(Locale.ROOT);
        if (family.isEmpty()) {
            throw new IllegalArgumentException("el arma " + id + " no dice su family");
        }

        Set<Material> materials = new LinkedHashSet<>();
        for (String name : config.getStringList("materials")) {
            materials.add(material(id, name));
        }
        Set<String> items = new LinkedHashSet<>(config.getStringList("items"));
        Set<String> catalysts = new LinkedHashSet<>(config.getStringList("catalysts"));
        ConfigurationSection item = config.getConfigurationSection("item");

        if (materials.isEmpty() && items.isEmpty() && catalysts.isEmpty() && item == null) {
            throw new IllegalArgumentException("el arma " + id + " necesita materials, items, catalysts o item");
        }

        return new WeaponDef(id, config.getString("display-name", id), family, items, catalysts, materials,
                factor(id, config, "reach"), factor(id, config, "damage"), factor(id, config, "speed"),
                factor(id, config, "stamina"), item == null ? null : item(id, item),
                attacks(id, config.getConfigurationSection("attacks")));
    }

    /** {@code attacks:} con los especiales que cambia, por su clave de familia ({@code heavy}, {@code technique}…). */
    private static Map<AttackKind, AttackDef> attacks(String id, ConfigurationSection c) {
        Map<AttackKind, AttackDef> out = new EnumMap<>(AttackKind.class);
        if (c == null) {
            return out;
        }
        for (String key : c.getKeys(false)) {
            AttackKind kind;
            try {
                kind = AttackKind.valueOf(key.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                kind = null;
            }
            ConfigurationSection attack = c.getConfigurationSection(key);
            if (kind == null || kind == AttackKind.LIGHT || attack == null) {
                throw new IllegalArgumentException("el arma " + id + ": «" + key + "» no es un ataque especial (heavy, "
                        + "sprint, jump, plunge, counter, throw o technique)");
            }
            out.put(kind, AttackParser.parse(id, attack.getString("id", key), attack));
        }
        return out;
    }

    private static WeaponDef.Item item(String id, ConfigurationSection c) {
        return new WeaponDef.Item(material(id, c.getString("material", "")), c.getString("model"),
                c.getDouble("damage", 6), c.getDouble("speed", 1.6), c.getStringList("lore"),
                craft(id, c.getConfigurationSection("craft")), forge(id, c.getConfigurationSection("forge")));
    }

    private static WeaponDef.Craft craft(String id, ConfigurationSection c) {
        if (c == null) {
            return null;
        }
        List<String> shape = c.getStringList("shape");
        int width = shape.isEmpty() ? 0 : shape.getFirst().length();
        if (shape.isEmpty() || shape.size() > 3 || width < 1 || width > 3
                || shape.stream().anyMatch(row -> row.length() != width)) {
            throw new IllegalArgumentException("el arma " + id + ": craft.shape son de una a tres filas igual de largas, "
                    + "de una a tres casillas");
        }
        Map<Character, Material> keys = new LinkedHashMap<>();
        ConfigurationSection names = c.getConfigurationSection("keys");
        for (String key : names == null ? Set.<String>of() : names.getKeys(false)) {
            keys.put(key.charAt(0), material(id, names.getString(key, "")));
        }
        Set<Character> used = String.join("", shape).chars().filter(ch -> ch != ' ').mapToObj(ch -> (char) ch)
                .collect(Collectors.toSet());
        if (used.isEmpty() || !used.equals(keys.keySet())) {
            throw new IllegalArgumentException("el arma " + id + ": craft.keys tiene que decir qué es cada letra de "
                    + "craft.shape, y ninguna más");
        }
        return new WeaponDef.Craft(shape, keys);
    }

    private static WeaponDef.Forge forge(String id, ConfigurationSection c) {
        if (c == null) {
            return null;
        }
        String base = c.getString("base", "").trim().toLowerCase(Locale.ROOT);
        if (base.isEmpty()) {
            throw new IllegalArgumentException("el arma " + id + ": forge no dice qué arma mejora (base)");
        }
        return new WeaponDef.Forge(base, material(id, c.getString("template", "")),
                material(id, c.getString("addition", "")));
    }

    static String id(YamlConfiguration config, String what) {
        String id = config.getString("id", "").trim().toLowerCase(Locale.ROOT);
        if (id.isEmpty()) {
            throw new IllegalArgumentException("hay un archivo de " + what + " sin id");
        }
        return id;
    }

    private static Material material(String id, String name) {
        Material material = Material.matchMaterial(name);
        if (material == null) {
            throw new IllegalArgumentException("el arma " + id + " nombra un material que no existe: «" + name + "»");
        }
        return material;
    }

    private static double factor(String id, YamlConfiguration config, String key) {
        double value = config.getDouble(key, 1);
        if (value <= 0) {
            throw new IllegalArgumentException("el arma " + id + ": " + key + " tiene que ser mayor que 0");
        }
        return value;
    }
}
