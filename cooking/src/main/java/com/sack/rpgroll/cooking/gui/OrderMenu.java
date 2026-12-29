package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.restaurant.Restaurant;
import com.sack.rpgroll.cooking.restaurant.RestaurantService;
import com.sack.rpgroll.cooking.station.Station;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Confirmar un pedido antes de pagarlo. */
public final class OrderMenu extends CookingMenu {

    static final String ID = "order";
    static final int DISH = 4;
    static final int PAY = 11;
    static final int BACK = 15;

    private final Station table;
    private final Restaurant restaurant;
    private final String dish;
    /** El precio que vio: si cambia, no se cobra. */
    private final double cost;

    OrderMenu(Player player, CookingServices s, Station table, Restaurant restaurant, String dish) {
        super(player, s, ID, s.lang().component("restaurant.order_title"), 3);
        this.table = table;
        this.restaurant = restaurant;
        this.dish = dish;
        this.cost = s.restaurants().cost(restaurant, dish);
    }

    @Override
    public void build() {
        List<Component> lore = new ArrayList<>(gives(ItemRef.own(dish)));
        lore.add(CardMenu.cost(s, this, restaurant, dish));
        setItem(DISH, MenuIcons.withLore(s.item(ItemRef.own(dish), 1), lore));
        button(PAY, Material.GOLD_INGOT, "restaurant.pay", text("restaurant.how_paid"),
                text("restaurant.how_back", "time", span(s.restaurants().rules().expire())));
        button(BACK, Material.BARRIER, "general.back");
    }

    @Override
    void clicked(int slot) {
        if (slot != PAY && slot != BACK) {
            return;
        }
        if (slot == PAY) {
            RestaurantService.Result result = s.stations().reaches(player, table) ? s.restaurants().order(player, restaurant, dish, cost)
                    : RestaurantService.Result.CLOSED;
            s.lang().send(player, switch (result) {
                case OK -> "restaurant.sent";
                case CLOSED -> "restaurant.is_closed";
                case CHANGED -> "restaurant.changed";
                case NO_MONEY -> "restaurant.no_money";
                case TOO_MANY -> "restaurant.many_orders";
                case UNAVAILABLE -> "restaurant.unavailable";
            });
        }
        new CardMenu(player, s, table, restaurant).open();
    }
}
