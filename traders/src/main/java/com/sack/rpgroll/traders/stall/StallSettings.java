package com.sack.rpgroll.traders.stall;

import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.Locale;

/**
 * {@code stalls:} de config.yml.
 *
 * @param trader  el comerciante que atiende los puestos
 * @param license lo que hay que llevar encima para poner uno; null = nada
 */
public record StallSettings(String trader, ItemRef license, int maxPerPlayer) {

    /**
     * @param s null = de fábrica (el config.yml es de una versión anterior)
     * @throws IllegalArgumentException si la licencia está mal escrita
     */
    public static StallSettings parse(ConfigurationSection s) {
        ConfigurationSection c = s == null ? new YamlConfiguration() : s;
        String license = c.getString("license", "traders:licencia").trim();
        try {
            return new StallSettings(c.getString("trader", "player_stand").trim().toLowerCase(Locale.ROOT),
                    license.isEmpty() ? null : ItemRef.parse(license), c.getInt("max-per-player", 2));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("config.yml: stalls.license " + e.getMessage(), e);
        }
    }
}
