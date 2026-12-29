package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.station.Order;
import com.sack.rpgroll.cooking.station.Running;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationService;
import com.sack.rpgroll.cooking.station.StationState;
import com.sack.rpgroll.gui.listener.GUIListener;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Una estación: qué se puede cocinar en ella, cómo va y qué ha salido. Lo ven a la vez todos los que la tengan abierta. */
public final class StationMenu extends CookingMenu implements StationService.Viewer {

    /** El fondo de cada grupo; el fregadero no tiene menú. */
    static final Map<StationKind.Group, String> IDS = Map.of(StationKind.Group.HAND, "station_hand",
            StationKind.Group.FIRE, "station_fire", StationKind.Group.OVEN, "station_oven",
            StationKind.Group.TIME, "station_time", StationKind.Group.PRESS, "station_press",
            StationKind.Group.BANQUET, "station_banquet");

    /** Cuántas recetas caben, desde la casilla 0. */
    static final int RECIPES = 27;
    static final int PREVIOUS = 27;
    static final int UTENSIL = 28;
    static final int WATER = 29;
    static final int MILK = 30;
    static final int RUNNING = 31;
    static final int HEAT = 32;
    static final int CANCEL = 33;
    static final int NEXT = 35;
    static final int OUTPUTS = 36;
    static final int TAKE_ALL = 45;
    static final int CLOSE = 49;
    static final int BOOK = 53;

    private final Station station;
    private List<Recipe> recipes = List.of();
    private Map<ItemRef, Integer> have = Map.of();
    private int page;
    /** La revisión pintada: es la que vio quien pulsa. */
    private long revision;

    public StationMenu(Player player, CookingServices s, Station station) {
        super(player, s, IDS.get(station.state().kind().group()), s.name(station.state().kind()), 6);
        this.station = station;
    }

    @Override
    public void open() {
        super.open();
        s.stations().watch(station, player, this);
    }

    @Override
    public void build() {
        clear();
        StationState<ItemStack> state = station.state();
        revision = state.revision();
        have = s.stations().stock(player, station);
        List<Recipe> all = s.content().recipesAt(state.kind());
        recipes = Stream.concat(all.stream().filter(this::possible), all.stream().filter(r -> !possible(r))).toList();
        for (int i = 0; i < RECIPES && page * RECIPES + i < recipes.size(); i++) {
            setItem(i, icon(recipes.get(page * RECIPES + i)));
        }
        arrows(PREVIOUS, page > 0, NEXT, hasNext());
        for (int i = 0; i < StationState.OUTPUTS; i++) {
            setItem(OUTPUTS + i, state.outputs().get(i) == null ? null : state.outputs().get(i).clone());
        }
        setItem(UTENSIL, state.utensil() == null ? MenuIcons.icon(Material.STICK, text("station.no_utensil"),
                List.of(text("station.put_utensil"))) : MenuIcons.withLore(state.utensil().clone(), List.of(text("station.take_utensil"))));
        if (all.stream().anyMatch(r -> r.water() > 0)) {
            setItem(WATER, MenuIcons.icon(Material.WATER_BUCKET, text("station.water", "amount", state.water(), "max", Recipe.TANK),
                    List.of(text("station.put_water"))));
        }
        if (all.stream().anyMatch(r -> r.milk() > 0)) {
            setItem(MILK, MenuIcons.icon(Material.MILK_BUCKET, text("station.milk", "amount", state.milk(), "max", Recipe.TANK),
                    List.of(text("station.put_milk"))));
        }
        status();
        if (lastOwn() >= 0) {
            setItem(CANCEL, MenuIcons.icon(Material.RED_DYE, text("station.cancel"), queue()));
        }
        button(TAKE_ALL, Material.HOPPER, "station.take_all");
        button(CLOSE, Material.BARRIER, "general.close");
        button(BOOK, Material.BOOK, "hub.book");
    }

    /** El último pedido que no es de una cadena, o -1: esos se cancelan desde su despensa. */
    private int lastOwn() {
        List<Order<ItemStack>> queue = station.state().queue();
        int at = queue.size() - 1;
        while (at >= 0 && queue.get(at).ticket() != null) {
            at--;
        }
        return at;
    }

    private boolean possible(Recipe r) {
        return CookPlan.batches(r, have, 1) > 0 && s.cooks().knows(player, r);
    }

    private boolean hasNext() {
        return (page + 1) * RECIPES < recipes.size();
    }

    private ItemStack icon(Recipe r) {
        List<Component> lore = new ArrayList<>(locked(r));
        lore.addAll(needs(r, have));
        boolean possible = possible(r);
        lore.add(text(possible ? "station.cook" : "station.see_recipe"));
        ItemStack item = MenuIcons.withLore(dish(r), lore);
        return possible ? MenuIcons.glow(item) : item;
    }

    /** La tanda en marcha y el fuego: es lo único que cambia sin que nadie toque nada. */
    private void status() {
        StationState<ItemStack> state = station.state();
        Running<ItemStack> running = state.running();
        List<Component> lore = new ArrayList<>();
        s.stations().waiting(station).ifPresent(w -> lore.add(waiting(w)));
        String id = running != null ? running.recipe() : state.queue().isEmpty() ? null : state.queue().getFirst().recipe();
        ItemStack shown = id == null ? null : s.content().recipe(id).map(this::dish).orElse(null);
        if (running != null) {
            lore.add(0, text("station.time", "percent", running.done() * 100 / running.total(),
                    "seconds", seconds(running.total() - running.done())));
        }
        setItem(RUNNING, shown == null ? MenuIcons.icon(Material.CLOCK, text("station.idle"), lore) : MenuIcons.withLore(shown, lore));
        if (state.kind().burnsFuel()) {
            setItem(HEAT, MenuIcons.icon(state.fuel() > 0 ? Material.BLAZE_POWDER : Material.COAL,
                    text("station.fuel", "seconds", seconds(state.fuel())), List.of(text("station.put_fuel"))));
        } else if (state.kind().defaultHeat() != Heat.NONE) {
            Heat heat = s.stations().heat(station);
            setItem(HEAT, MenuIcons.icon(heat == Heat.NONE ? Material.CAMPFIRE : Material.BLAZE_POWDER,
                    text("station.heat", "heat", heat), List.of(text("station.put_heat"))));
        }
    }

    private List<Component> queue() {
        List<Component> lore = new ArrayList<>();
        for (Order<ItemStack> order : station.state().queue()) {
            lore.add(s.content().recipe(order.recipe()).map(r -> text(order.ticket() == null ? "station.order" : "station.chain_order", "batches", order.batches().size(),
                    "item", s.name(r.output()))).orElseGet(() -> text("station.refund")));
        }
        lore.add(text("station.cancel_last"));
        return lore;
    }

    @Override
    void clicked(int slot) {
        if (!s.stations().allowed(player, station)) {
            close();
            s.lang().send(player, "station.denied");
            return;
        }
        if (slot >= 0 && slot < RECIPES) {
            if (page * RECIPES + slot < recipes.size()) {
                choose(recipes.get(page * RECIPES + slot));
            }
        } else if (slot >= OUTPUTS && slot < OUTPUTS + StationState.OUTPUTS) {
            if (station.state().outputs().get(slot - OUTPUTS) != null
                    && !s.stations().take(player, station, slot - OUTPUTS, revision)) {
                s.lang().send(player, "station.no_room");
            }
        } else {
            switch (slot) {
                case PREVIOUS -> turn(page > 0 ? -1 : 0);
                case NEXT -> turn(hasNext() ? 1 : 0);
                case UTENSIL -> s.stations().takeUtensil(player, station);
                case CANCEL -> s.stations().cancel(player, station, lastOwn());
                case TAKE_ALL -> s.stations().takeAll(player, station);
                case CLOSE -> close();
                case BOOK -> new BookMenu(player, s, BookMenu.Section.ALL, false).open();
                default -> {
                }
            }
        }
    }

    private void turn(int pages) {
        page += pages;
        build();
    }

    private void choose(Recipe r) {
        if (possible(r)) {
            new AmountMenu(player, s, station, r).open();
        } else {
            new RecipeMenu(player, s, r.output(), () -> new StationMenu(player, s, station).open()).open();
        }
    }

    /** Un cubo, un combustible o un utensilio de la mochila entra en la estación con un clic. */
    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (event.getClick() == ClickType.LEFT) {
            s.stations().insert(player, station, event.getSlot());
        }
    }

    private boolean stale() {
        if (GUIListener.getActiveGUI(player) == this) {
            return false;
        }
        s.stations().unwatch(station, player);
        return true;
    }

    @Override
    public void changed() {
        if (stale()) {
            return;
        }
        if (station.state().revision() == revision) {
            status();
        } else {
            build();
        }
    }

    @Override
    public void gone() {
        if (GUIListener.getActiveGUI(player) == this) {
            close();
        }
    }
}
