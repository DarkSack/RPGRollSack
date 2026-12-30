package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.restaurant.Order;
import com.sack.rpgroll.cooking.restaurant.Restaurant;
import com.sack.rpgroll.cooking.restaurant.RestaurantService;
import com.sack.rpgroll.cooking.station.Station;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** La gestión de un restaurante: su carta, lo que le han pedido y si está abierto. */
public final class RestaurantMenu extends CookingMenu {

    static final String ID = "restaurant";
    static final int DISHES = RestaurantService.CARD;
    static final int ORDERS = 36;
    static final int BACK = 45;
    static final int ADD = 47;
    static final int OPEN = 49;
    static final int NAME = 51;
    static final int REMOVE = 53;

    private final Station pantry;
    private List<String> dishes = List.of();
    private List<Order> orders = List.of();
    private boolean sure;

    RestaurantMenu(Player player, CookingServices s, Station pantry) {
        super(player, s, ID, s.lang().component("restaurant.title"), 6);
        this.pantry = pantry;
    }

    private RestaurantService service() {
        return s.restaurants();
    }

    @Override
    public void build() {
        clear();
        dishes = List.of();
        orders = List.of();
        button(BACK, Material.BARRIER, "general.back");
        button(ADD, Material.WRITABLE_BOOK, "restaurant.add", text("restaurant.add_about"));
        Restaurant restaurant = service().of(pantry).orElse(null);
        if (restaurant == null) {
            setItem(OPEN, service().available() ? MenuIcons.icon(Material.BELL, text("restaurant.create"), List.of(text("restaurant.create_about"),
                    text("restaurant.create_table", "range", service().rules().range())))
                    : MenuIcons.icon(Material.GRAY_DYE, text("restaurant.unavailable"), List.of()));
            return;
        }
        dishes = List.copyOf(restaurant.card().keySet());
        for (int i = 0; i < Math.min(DISHES, dishes.size()); i++) {
            String dish = dishes.get(i);
            setItem(i, MenuIcons.withLore(s.item(ItemRef.own(dish), 1), List.of(price(restaurant.card().get(dish)),
                    text("restaurant.ready", "count", service().ready(restaurant, dish)), text("restaurant.edit"))));
        }
        orders = service().orders(restaurant).stream().limit(9).toList();
        for (int i = 0; i < orders.size(); i++) {
            Order order = orders.get(i);
            setItem(ORDERS + i, MenuIcons.withLore(s.item(ItemRef.own(order.dish()), 1), List.of(text("restaurant.ordered"),
                    text("restaurant.expires", "time", span(order.made() + service().rules().expire() - System.currentTimeMillis())),
                    text("restaurant.cook_it"))));
        }
        setItem(OPEN, MenuIcons.icon(restaurant.serving() ? Material.LIME_DYE : Material.RED_DYE,
                text(restaurant.serving() ? "restaurant.open" : "restaurant.closed"), List.of(text("general.change"))));
        setItem(NAME, MenuIcons.icon(Material.NAME_TAG, text("general.value", "value", Component.text(restaurant.name())), List.of(text("restaurant.name_about"))));
        setItem(REMOVE, MenuIcons.icon(Material.TNT, text("restaurant.remove"), sure ? List.of(text("restaurant.remove_about"), text("chef.confirm"))
                : List.of(text("restaurant.remove_about"))));
    }

    private Component price(double price) {
        return service().money().available() ? text("restaurant.price", "price", service().money().format(price)) : text("restaurant.free");
    }

    private void reopen() {
        new RestaurantMenu(player, s, pantry).open();
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            Stations.open(player, s, pantry);
            return;
        }
        if (!service().manages(player, pantry)) {
            if (service().available()) {
                s.lang().send(player, "restaurant.not_yours");
            }
            return;
        }
        boolean confirmed = sure && slot == REMOVE;
        sure = slot == REMOVE;
        Restaurant restaurant = service().of(pantry).orElse(null);
        if (restaurant == null) {
            if (slot == OPEN && !service().create(player, pantry, PlainTextComponentSerializer.plainText()
                    .serialize(text("restaurant.default_name", "player", player.getName())))) {
                s.lang().send(player, "restaurant.too_many", "max", service().rules().owned());
            }
            build();
        } else if (slot >= 0 && slot < Math.min(DISHES, dishes.size())) {
            new PriceMenu(player, s, pantry, dishes.get(slot)).open();
        } else if (slot >= ORDERS && slot < ORDERS + orders.size()) {
            s.content().producing(ItemRef.own(orders.get(slot - ORDERS).dish())).stream().findFirst()
                    .ifPresent(r -> new ChainMenu(player, s, pantry, r, this::reopen).open());
        } else if (slot == ADD) {
            add(restaurant);
        } else if (slot == OPEN) {
            service().serve(player, pantry, !restaurant.serving());
            build();
        } else {
            if (confirmed) {
                sure = false;
                service().remove(player, pantry);
            }
            build();
        }
    }

    private void add(Restaurant restaurant) {
        List<Recipe> sold = new ArrayList<>(s.content().recipes().stream()
                .filter(r -> service().sellable(r.output().id()) && !restaurant.card().containsKey(r.output().id())).toList());
        new PickMenu(player, s, text("restaurant.pick"), sold, r -> gives(r.output()),
                r -> new PriceMenu(player, s, pantry, r.output().id()).open(), this::reopen).open();
    }

    /** Cada segundo: entran pedidos. */
    public void tick() {
        build();
    }

    /** Una etiqueta con nombre de la mochila le pone ese nombre; no se gasta. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        ItemStack item = player.getInventory().getItem(event.getSlot());
        if (event.getClick() == ClickType.LEFT && item != null && item.getType() == Material.NAME_TAG && item.hasItemMeta()
                && item.getItemMeta().hasDisplayName()
                && service().rename(player, pantry, PlainTextComponentSerializer.plainText().serialize(item.getItemMeta().displayName()))) {
            build();
        }
    }
}
