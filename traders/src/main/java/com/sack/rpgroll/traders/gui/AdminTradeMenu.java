package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.traders.model.Direction;
import com.sack.rpgroll.traders.model.ItemStackDef;
import com.sack.rpgroll.traders.model.PriceDef;
import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.registry.ContentEditor.Folder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Un intercambio: qué se entrega, qué se recibe, el dinero, los usos y quién compra a quién. */
public final class AdminTradeMenu extends InventoryGUI {

    static final String ID = "admin_trade";
    static final int INFO = 4;
    static final int COSTS = 10;
    static final int RESULT = 14;
    /** Las que caben a cada lado; si el archivo tiene más, las demás se conservan sin verse. */
    static final int STACKS = 3;
    static final int PRICE = 28;
    static final int USES = 30;
    static final int DIRECTION = 32;
    static final int REMOVE = 34;
    static final int BACK = 49;

    private final TradersServices s;
    private final String trader;
    private final String id;

    AdminTradeMenu(Player player, TradersServices s, String trader, String id) {
        super(player, TradersMenus.skin().title(ID, s.lang().component("editor.trade_title", "id", id)), 54);
        this.s = s;
        this.trader = trader;
        this.id = id;
    }

    @Override
    public void build() {
        clear();
        setItem(BACK, Edits.button(Material.ARROW, s.lang().component("hub.back")));
        TradeDef t = s.registry().trade(id).orElse(null);
        if (t == null) { // alguien rompió o borró su archivo
            return;
        }
        setItem(INFO, MenuIcons.withLore(MenuIcons.offerItem(s, t), List.of(s.lang().component("editor.id", "id", id),
                s.lang().component("editor.file", "file", s.editor().file(Folder.TRADES, id).orElse("-")),
                s.lang().component("editor.shared", "traders", sharedBy(t)), s.lang().component("editor.trade_file_only"))));
        stacks(COSTS, t.costs(), "editor.cost");
        stacks(RESULT, t.result(), "editor.result");
        setItem(PRICE, TradersMenus.skin().button(MenuIcons.icon(Material.GOLD_INGOT, s.lang().component("editor.price"),
                price(t.price()))));
        setItem(USES, Edits.button(Material.CLOCK, s.lang().component("editor.uses"),
                t.maxUses() == 0 ? s.lang().component("editor.unlimited")
                        : s.lang().component("editor.now", "value", t.maxUses()), s.lang().component("editor.click_write")));
        setItem(DIRECTION, Edits.button(Material.COMPARATOR, s.lang().component("editor.direction"),
                s.lang().component(t.direction() == Direction.SELL_TO_PLAYER ? "editor.sells" : "editor.buys"),
                s.lang().component("editor.click_swap")));
        setItem(REMOVE, Edits.button(Material.BARRIER, s.lang().component("editor.remove"),
                s.lang().component("editor.remove_lore")));
    }

    /** Cambiarlo aquí lo cambia para todos. */
    private String sharedBy(TradeDef trade) {
        return s.registry().all().stream().filter(t -> s.registry().tradesOf(t).contains(trade)
                || s.registry().poolOf(t).contains(trade)).map(t -> MenuIcons.plainName(t.displayName()))
                .sorted().collect(Collectors.joining(", "));
    }

    private void stacks(int first, List<ItemStackDef> stacks, String title) {
        for (int i = 0; i < STACKS; i++) {
            ItemStackDef def = i < stacks.size() ? stacks.get(i) : null;
            setItem(first + i, def == null ? MenuIcons.icon(Material.LIGHT_GRAY_STAINED_GLASS_PANE, s.lang().component(title),
                    List.of(s.lang().component("editor.click_hand")))
                    : MenuIcons.withLore(s.items().create(def.ref(), def.amount())
                    .orElseGet(() -> MenuIcons.icon(Material.BARRIER, Component.text(def.ref().toString()), List.of())),
                    List.of(s.lang().component(title), s.lang().component("editor.click_hand"),
                            s.lang().component("editor.click_empty_hand"))));
        }
    }

    private List<Component> price(PriceDef p) {
        List<Component> lore = new ArrayList<>();
        if (p == null) {
            lore.add(s.lang().component("editor.none"));
        } else {
            lore.add(s.lang().component("editor.now", "value", s.currency().get().format(p.currency(), p.base())));
            if (p.min() > 0 || p.max() < Double.MAX_VALUE) {
                lore.add(s.lang().component("editor.price_range", "min", TradersServices.number(p.min()),
                        "max", p.max() < Double.MAX_VALUE ? TradersServices.number(p.max()) : "∞"));
            }
            if (p.market() != null) {
                lore.add(s.lang().component("editor.price_market", "product", p.market()));
            }
        }
        lore.add(s.lang().component("editor.click_write"));
        return lore;
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int slot = event.getRawSlot();
        if (slot == BACK) {
            list();
            return;
        }
        TradeDef t = s.registry().trade(id).orElse(null);
        if (t == null) {
            return;
        }
        if (slot >= COSTS && slot < COSTS + STACKS) {
            put("costs", slot - COSTS, t.costs().size());
        } else if (slot >= RESULT && slot < RESULT + STACKS) {
            put("result", slot - RESULT, t.result().size());
        } else if (slot == PRICE) {
            number("editor.ask_price", n -> save(c -> price(c, n)));
        } else if (slot == USES) {
            number("editor.ask_uses", n -> save(c -> c.set("max-uses", (int) n.doubleValue())));
        } else if (slot == DIRECTION) {
            save(c -> swap(c, t.direction()));
            build();
        } else if (slot == REMOVE && remove()) {
            list();
        }
    }

    private void list() {
        new AdminTradesMenu(player, s, trader, false).open();
    }

    private boolean save(Consumer<YamlConfiguration> change) {
        return Edits.save(s, player, Folder.TRADES, id, change);
    }

    /** Pone ahí una copia de lo que lleva en la mano; con la mano vacía, quita lo que hubiera. */
    private void put(String field, int index, int size) {
        boolean take = Edits.emptyHand(player);
        Map<String, Object> held = take ? null : Edits.held(s, player).orElse(null);
        if (take ? index >= size : held == null) {
            return;
        }
        save(c -> {
            List<Map<?, ?>> all = new ArrayList<>(c.getMapList(field));
            if (take) {
                all.remove(index);
            } else if (index < all.size()) {
                all.set(index, held);
            } else {
                all.add(held);
            }
            c.set(field, all);
        });
        build();
    }

    private void number(String question, Consumer<Double> then) {
        Edits.ask(s, player, question, text -> {
            try {
                then.accept(Double.parseDouble(text.replace(',', '.')));
            } catch (NumberFormatException e) {
                s.lang().send(player, "editor.bad_number", "value", text);
            }
            new AdminTradeMenu(player, s, trader, id).open();
        });
    }

    /** Los límites se ensanchan si el precio se sale; uno fijo (mínimo y máximo iguales) sigue siendo fijo. 0 = sin dinero. */
    private static void price(YamlConfiguration c, double base) {
        if (base == 0) {
            c.set("price", null);
            return;
        }
        c.set("price.base", base);
        boolean fixed = c.isSet("price.min") && c.getDouble("price.min") == c.getDouble("price.max");
        if (c.isSet("price.min") && (fixed || base < c.getDouble("price.min"))) {
            c.set("price.min", base);
        }
        if (c.isSet("price.max") && (fixed || base > c.getDouble("price.max"))) {
            c.set("price.max", base);
        }
    }

    /** «Vende pan por 10» pasa a «compra pan por 10»: lo que se entregaba se recibe, y al revés. */
    private static void swap(YamlConfiguration c, Direction now) {
        Object costs = c.get("costs");
        c.set("costs", c.get("result"));
        c.set("result", costs);
        c.set("direction", (now == Direction.SELL_TO_PLAYER ? Direction.BUY_FROM_PLAYER : Direction.SELL_TO_PLAYER).name());
    }

    private boolean remove() {
        return Edits.save(s, player, Folder.TRADERS, trader, c -> {
            for (String field : List.of("trades", "rotation.pool")) {
                if (c.isSet(field)) {
                    c.set(field, c.getStringList(field).stream().filter(t -> !t.equalsIgnoreCase(id)).toList());
                }
            }
        });
    }
}
