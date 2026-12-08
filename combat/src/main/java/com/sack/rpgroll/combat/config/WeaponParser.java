package com.sack.rpgroll.combat.config;

import com.sack.rpgroll.combat.model.AttackDef;
import com.sack.rpgroll.combat.model.AttackKind;
import com.sack.rpgroll.combat.weapon.WeaponDef;
import com.sack.rpgroll.common.content.ContentParser;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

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
                c.getDouble("damage", 6), c.getDouble("speed", 1.6), c.getStringList("lore"));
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
