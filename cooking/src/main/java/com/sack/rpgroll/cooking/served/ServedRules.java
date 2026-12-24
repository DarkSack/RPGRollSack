package com.sack.rpgroll.cooking.served;

import org.bukkit.configuration.ConfigurationSection;

/**
 * El bloque {@code served:} de config.yml.
 *
 * @param anyoneEats si come cualquiera, o solo quien podría recoger el plato
 */
public record ServedRules(boolean enabled, boolean anyoneEats, int perChunk) {

    public static ServedRules read(ConfigurationSection config) {
        return new ServedRules(config.getBoolean("served.enabled", true),
                !"trusted".equalsIgnoreCase(config.getString("served.eat", "anyone")),
                Math.clamp(config.getInt("served.per-chunk", 48), 1, 256));
    }
}
