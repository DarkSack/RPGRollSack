package com.sack.rpgroll.cooking.restaurant;

import org.bukkit.configuration.ConfigurationSection;

/**
 * {@code restaurants:} de config.yml.
 *
 * @param expire milisegundos que se guarda un pedido
 * @param orders pedidos sin entregar que puede tener un cliente en un restaurante
 * @param owned  restaurantes por jugador
 * @param range  bloques entre la despensa y sus mesas
 */
public record RestaurantRules(long expire, int orders, int owned, int range, double maxPrice) {

    public static RestaurantRules read(ConfigurationSection config) {
        return new RestaurantRules(Math.clamp(config.getInt("restaurants.expire-minutes", 30), 1, 10_080) * 60_000L,
                Math.clamp(config.getInt("restaurants.orders-per-customer", 3), 1, 9), Math.clamp(config.getInt("restaurants.per-player", 3), 0, 100),
                Math.clamp(config.getInt("restaurants.table-range", 48), 8, 128), Math.clamp(config.getDouble("restaurants.max-price", 1_000_000), 0, 1e12));
    }
}
