package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.station.Chain;
import com.sack.rpgroll.cooking.station.ChainService;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationService;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Las estaciones que se tocan, vistas como una sola cocina, y sus pedidos en cadena. */
public final class KitchenMenu extends CookingMenu {

    static final String ID = "kitchen";
    /** Una casilla por tipo de estación, desde la 0. */
    static final int STATIONS = 27;
    static final int CHAINS = 36;
    static final int BACK = 45;
    static final int PREPARE = 47;
    static final int PANTRY = 49;
    static final int BOOK = 53;

    record Order(Station pantry, Chain<ItemStack> chain) {
    }

    private final Station at;
    private List<Station> kitchen = List.of();
    private List<StationKind> kinds = List.of();
    private List<Order> orders = List.of();

    public KitchenMenu(Player player, CookingServices s, Station at) {
        super(player, s, ID, s.lang().component("kitchen.title"), 6);
        this.at = at;
    }

    /** La cocina en la que está, si está en alguna. */
    public static void here(Player player, CookingServices s) {
        s.stations().near(player).ifPresentOrElse(at -> new KitchenMenu(player, s, at).open(), () -> s.lang().send(player, "kitchen.none"));
    }

    /** «Preparar todo» con esa receta, en la cocina en la que está. */
    static void prepare(Player player, CookingServices s, Recipe recipe, Runnable back) {
        s.stations().near(player).filter(at -> !s.chains().pantries(player, at).isEmpty())
                .ifPresentOrElse(at -> new ChainMenu(player, s, at, recipe, back).open(), () -> s.lang().send(player, "chain.no_pantry"));
    }

    @Override
    public void build() {
        kitchen = s.stations().kitchen(player, at);
        show();
    }

    private void show() {
        clear();
        Map<StationKind, List<Station>> byKind = new TreeMap<>();
        kitchen.forEach(station -> byKind.computeIfAbsent(station.state().kind(), k -> new ArrayList<>()).add(station));
        kinds = List.copyOf(byKind.keySet());
        for (int i = 0; i < Math.min(STATIONS, kinds.size()); i++) {
            setItem(i, icon(kinds.get(i), byKind.get(kinds.get(i))));
        }
        orders = kitchen.stream().flatMap(p -> p.state().chains().stream().map(c -> new Order(p, c))).limit(9).toList();
        for (int i = 0; i < orders.size(); i++) {
            setItem(CHAINS + i, icon(orders.get(i)));
        }
        button(BACK, Material.BARRIER, "general.back");
        button(PREPARE, Material.CLOCK, "chain.prepare", text("chain.prepare_about"));
        button(PANTRY, Material.BARREL, "kitchen.pantry", text("kitchen.blocks", "count", kitchen.size(), "max", StationService.CONNECTED));
        button(BOOK, Material.BOOK, "hub.book");
    }

    private ItemStack icon(StationKind kind, List<Station> stations) {
        List<Component> lore = new ArrayList<>();
        if (kind.cooks()) {
            lore.add(text("kitchen.working", "count", stations.stream().filter(Station::lit).count(), "total", stations.size()));
            stations.stream().map(x -> s.stations().waiting(x).orElse(null)).filter(Objects::nonNull).distinct()
                    .forEach(lacks -> lore.add(waiting(lacks)));
        }
        if (kind != StationKind.COUNTER && kind != StationKind.SINK) {
            lore.add(text("kitchen.open"));
        }
        return MenuIcons.withLore(s.item(ItemRef.own(kind.id()), stations.size()), lore);
    }

    private ItemStack icon(Order order) {
        List<ChainService.Progress> steps = s.chains().progress(order.pantry(), order.chain());
        int done = steps.stream().mapToInt(ChainService.Progress::done).sum();
        int total = steps.stream().mapToInt(ChainService.Progress::total).sum();
        List<Component> lore = new ArrayList<>();
        lore.add(order.chain().closing() ? text("chain.no_space") : text("chain.progress", "done", done, "total", total));
        steps.stream().map(ChainService.Progress::lacks).filter(Objects::nonNull).distinct().forEach(lacks -> lore.add(waiting(lacks)));
        lore.add(text("chain.see"));
        return s.content().recipe(order.chain().recipe()).map(r -> MenuIcons.withLore(s.item(r.output(), r.amount() * order.chain().batches()), lore))
                .orElseGet(() -> MenuIcons.icon(Material.CLOCK, text("chain.title"), lore));
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            new HubMenu(player, s).open();
            return;
        }
        if (slot == BOOK) {
            new BookMenu(player, s, BookMenu.Section.ALL, false).open();
            return;
        }
        if (!s.stations().allowed(player, at)) {
            close();
            s.lang().send(player, "station.denied");
        } else if (slot >= 0 && slot < Math.min(STATIONS, kinds.size())) {
            go(kinds.get(slot));
        } else if (slot >= CHAINS && slot < CHAINS + orders.size()) {
            Order order = orders.get(slot - CHAINS);
            new ChainMenu(player, s, order.pantry(), order.chain(), this::reopen).open();
        } else if (slot == PANTRY) {
            go(StationKind.PANTRY);
        } else if (slot == PREPARE) {
            pick();
        }
    }

    private void reopen() {
        new KitchenMenu(player, s, at).open();
    }

    /** La primera de ese tipo que tenga a mano. */
    private void go(StationKind kind) {
        if (kind == StationKind.COUNTER || kind == StationKind.SINK) {
            return;
        }
        kitchen.stream().filter(x -> x.state().kind() == kind && s.stations().allowed(player, x)).findFirst()
                .ifPresentOrElse(x -> Stations.open(player, s, x), () -> s.lang().send(player, "kitchen.far", "station", s.name(kind)));
    }

    private void pick() {
        if (s.chains().pantries(player, at).isEmpty()) {
            s.lang().send(player, "chain.no_pantry");
            return;
        }
        List<Recipe> ready = s.chains().possible(player, at);
        List<Recipe> all = Stream.concat(ready.stream(), s.content().recipes().stream().filter(r -> !ready.contains(r))).toList();
        new PickMenu(player, s, text("chain.pick"), all, r -> List.of(text(ready.contains(r) ? "chain.can" : "chain.cannot")),
                r -> new ChainMenu(player, s, at, r, this::pick).open(), this::reopen).open();
    }

    /** Cada segundo: las estaciones avanzan solas. No se vuelve a preguntar por el terreno, que son hasta 64 bloques. */
    public void tick() {
        kitchen = kitchen.stream().filter(x -> s.stations().at(x.block()).filter(now -> now == x).isPresent()).toList();
        show();
    }
}
