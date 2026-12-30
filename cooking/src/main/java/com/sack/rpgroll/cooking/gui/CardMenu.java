package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.restaurant.Order;
import com.sack.rpgroll.cooking.restaurant.Restaurant;
import com.sack.rpgroll.cooking.restaurant.RestaurantService;
import com.sack.rpgroll.cooking.station.Station;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** La carta de un restaurante, desde una de sus mesas. */
public final class CardMenu extends CookingMenu {

    static final String ID = "card";
    static final int DISHES = RestaurantService.CARD;
    static final int ORDERS = 36;
    static final int ABOUT = 45;
    static final int CLOSE = 49;

    private final Station table;
    private final Restaurant restaurant;
    private List<String> dishes = List.of();
    private List<Order> orders = List.of();

    CardMenu(Player player, CookingServices s, Station table, Restaurant restaurant) {
        super(player, s, ID, Component.text(restaurant.name()), 6);
        this.table = table;
        this.restaurant = restaurant;
    }

    @Override
    public void build() {
        clear();
        dishes = restaurant.serving() ? List.copyOf(restaurant.card().keySet()) : List.of();
        for (int i = 0; i < Math.min(DISHES, dishes.size()); i++) {
            String dish = dishes.get(i);
            List<Component> lore = new ArrayList<>(gives(ItemRef.own(dish)));
            lore.add(cost(s, this, restaurant, dish));
            lore.add(text(s.restaurants().ready(restaurant, dish) > 0 ? "restaurant.now" : "restaurant.to_order"));
            lore.add(text("restaurant.ask"));
            setItem(i, MenuIcons.withLore(s.item(ItemRef.own(dish), 1), lore));
        }
        if (dishes.isEmpty()) {
            setItem(13, MenuIcons.icon(Material.GLASS_PANE, text(restaurant.serving() ? "restaurant.no_dishes" : "restaurant.closed"), List.of()));
        }
        orders = s.restaurants().orders(restaurant, player.getUniqueId()).stream().limit(9).toList();
        for (int i = 0; i < orders.size(); i++) {
            Order order = orders.get(i);
            setItem(ORDERS + i, MenuIcons.withLore(s.item(ItemRef.own(order.dish()), 1), List.of(text("restaurant.yours"),
                    text("restaurant.expires", "time", span(order.made() + s.restaurants().rules().expire() - System.currentTimeMillis())),
                    text("restaurant.cancel"))));
        }
        setItem(ABOUT, MenuIcons.icon(Material.BELL, text("general.value", "value", Component.text(restaurant.name())),
                List.of(text("restaurant.how"), text("restaurant.how_paid"))));
        button(CLOSE, Material.BARRIER, "general.close");
    }

    static Component cost(CookingServices s, CookingMenu menu, Restaurant restaurant, String dish) {
        return s.restaurants().money().available()
                ? menu.text("restaurant.price", "price", s.restaurants().money().format(s.restaurants().cost(restaurant, dish))) : menu.text("restaurant.free");
    }

    @Override
    void clicked(int slot) {
        if (slot == CLOSE || !s.stations().reaches(player, table)) {
            close();
        } else if (slot >= 0 && slot < Math.min(DISHES, dishes.size())) {
            new OrderMenu(player, s, table, restaurant, dishes.get(slot)).open();
        } else if (slot >= ORDERS && slot < ORDERS + orders.size()) {
            s.restaurants().cancel(player, orders.get(slot - ORDERS).id());
            build();
        }
    }

    /** Cada segundo: los pedidos llegan solos. */
    public void tick() {
        build();
    }
}
