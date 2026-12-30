package com.sack.rpgroll.cooking.restaurant;

import com.sack.rpgroll.common.lang.LangManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Cuenta a cada uno lo de sus pedidos, si está conectado.
 *
 * @param name el nombre de un plato por su id
 */
public record RestaurantNews(LangManager lang, UnaryOperator<String> name) implements RestaurantService.Listener {

    @Override
    public void ordered(Restaurant restaurant, Order order) {
        Player customer = Bukkit.getPlayer(order.customer());
        tell(restaurant.owner(), "restaurant.new_order", "restaurant", Component.text(restaurant.name()), "dish", name.apply(order.dish()),
                "player", customer == null ? "?" : customer.getName());
    }

    @Override
    public void served(Restaurant restaurant, Order order) {
        tell(order.customer(), "restaurant.served", "dish", name.apply(order.dish()));
        if (order.price() > 0) {
            tell(restaurant.owner(), "restaurant.sold", "dish", name.apply(order.dish()), "price", Money.VAULT.format(order.price()));
        }
    }

    @Override
    public void refunded(Order order) {
        tell(order.customer(), "restaurant.refunded", "dish", name.apply(order.dish()));
    }

    private void tell(UUID id, String key, Object... args) {
        Player player = Bukkit.getPlayer(id);
        if (player != null) {
            lang.send(player, key, args);
        }
    }
}
