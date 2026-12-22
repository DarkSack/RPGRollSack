package com.sack.rpgroll.traders.stall;

import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.registry.TraderParser;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.time.Duration;
import java.util.Locale;

/**
 * {@code stalls:} de config.yml.
 *
 * @param trader     el comerciante que atiende los puestos
 * @param license    lo que hay que llevar encima para poner uno; null = nada
 * @param maxStock   hasta cuántas unidades llena el cofre comercial cada línea de la tienda
 * @param chestEvery cada cuánto pasa lo suyo a la tienda
 */
public record StallSettings(String trader, ItemRef license, int maxPerPlayer, int maxStock,
                            Duration chestEvery) {

    /**
     * @param s null = de fábrica (el config.yml es de una versión anterior)
     * @throws IllegalArgumentException si la licencia o el tiempo están mal escritos
     */
    public static StallSettings parse(ConfigurationSection s) {
        ConfigurationSection c = s == null ? new YamlConfiguration() : s;
        String license = c.getString("license", "traders:licencia").trim();
        Duration chestEvery;
        try {
            chestEvery = TraderParser.duration(c.getString("chest-every", "5s"));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("config.yml: stalls.chest-every " + e.getMessage(), e);
        }
        try {
            return new StallSettings(c.getString("trader", "player_stand").trim().toLowerCase(Locale.ROOT),
                    license.isEmpty() ? null : ItemRef.parse(license), c.getInt("max-per-player", 2),
                    c.getInt("max-stock", 3456), chestEvery);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("config.yml: stalls.license " + e.getMessage(), e);
        }
    }
}
