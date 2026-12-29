package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.restaurant.Restaurant;
import com.sack.rpgroll.cooking.station.Station;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

/** El precio de un plato, a clics. */
public final class PriceMenu extends CookingMenu {

    static final String ID = "price";
    static final int DISH = 4;
    static final int PRICE = 13;
    static final int BACK = 18;
    static final int SAVE = 22;
    static final int REMOVE = 26;
    /** Lo que hace cada botón, desde la casilla 10 y saltando la del precio. */
    static final List<Integer> STEPS = List.of(10, 11, 12, 14, 15, 16);
    private static final List<DoubleUnaryOperator> CHANGES = List.of(p -> Math.floor(p / 10), p -> p - 10, p -> p - 1, p -> p + 1, p -> p + 10, p -> p * 10);
    private static final List<String> NAMES = List.of("restaurant.tenth", "restaurant.minus_ten", "restaurant.minus_one",
            "restaurant.plus_one", "restaurant.plus_ten", "restaurant.tenfold");

    private final Station pantry;
    private final String dish;
    private double price;

    PriceMenu(Player player, CookingServices s, Station pantry, String dish) {
        super(player, s, ID, s.lang().component("restaurant.price_title"), 3);
        this.pantry = pantry;
        this.dish = dish;
        Double now = s.restaurants().of(pantry).map(Restaurant::card).map(card -> card.get(dish)).orElse(null);
        this.price = now != null ? now : s.restaurants().suggested(dish);
    }

    @Override
    public void build() {
        List<Component> about = gives(ItemRef.own(dish));
        setItem(DISH, MenuIcons.withLore(s.item(ItemRef.own(dish), 1), about));
        setItem(PRICE, MenuIcons.icon(Material.GOLD_INGOT, text("restaurant.price", "price", s.restaurants().money().format(price)),
                s.restaurants().money().available() ? List.of() : List.of(text("restaurant.no_economy"))));
        for (int i = 0; i < STEPS.size(); i++) {
            button(STEPS.get(i), i < 3 ? Material.RED_DYE : Material.LIME_DYE, NAMES.get(i));
        }
        button(BACK, Material.BARRIER, "general.back");
        button(SAVE, Material.WRITABLE_BOOK, "restaurant.save");
        button(REMOVE, Material.TNT, "restaurant.take_off", text("restaurant.take_off_about"));
    }

    @Override
    void clicked(int slot) {
        if (STEPS.contains(slot)) {
            price = Math.clamp(CHANGES.get(STEPS.indexOf(slot)).applyAsDouble(price), 0, s.restaurants().rules().maxPrice());
            build();
        } else if (slot == BACK || slot == SAVE || slot == REMOVE) {
            if (slot != BACK && !s.restaurants().price(player, pantry, dish, slot == SAVE ? price : null)) {
                s.lang().send(player, "restaurant.not_saved");
            }
            new RestaurantMenu(player, s, pantry).open();
        }
    }
}
