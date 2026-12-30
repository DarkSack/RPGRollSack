package com.sack.rpgroll.utilities.gui;

import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import com.sack.rpgroll.utilities.recipe.RecipeRegistry;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;

/** Lo que se puede pedir en la red de una terminal, con el mismo buscador. */
final class CraftablesMenu extends OrderGui {
    static final String ID = "craftables";
    private static final int PAGE = 45;
    private static final int PREV = 45;
    static final int ORDERS = 46;
    static final int SEARCH = 49;
    static final int BACK = 52;
    private static final int NEXT = 53;

    private record Entry(String key, String text) {}

    private final List<Entry> all;
    private Map<String, Long> stock;
    private List<Entry> shown = List.of();
    private String query = "";
    private int page;

    CraftablesMenu(Place at) {
        super(at, ID, at.lang().component("menu.craftables.title"), 54);
        all = kit.asks().craftable(player, terminal).stream().map(k -> new Entry(k, RecipeRegistry.fold(kit.text().apply(player, k))))
                .sorted(Comparator.comparing(Entry::text)).toList();
        stock = kit.asks().stock(terminal, session);
    }

    @Override
    void read() {
        stock = kit.asks().stock(terminal, session);
        build();
    }

    @Override
    public void build() {
        fill(PAGE);
        String find = RecipeRegistry.fold(query);
        List<Entry> found = query.isEmpty() ? all : all.stream().filter(e -> RecipeRegistry.contains(e.text(), find)).toList();
        page = Math.clamp(page, 0, Math.max(0, (found.size() - 1) / PAGE));
        shown = found.stream().skip((long) page * PAGE).limit(PAGE).toList();
        for (int i = 0; i < shown.size(); i++) {
            String k = shown.get(i).key();
            setItem(i, thing(k, 1, List.of(lang.component("menu.craftables.has", "count", UtilitiesItems.number(stock.getOrDefault(k, 0L))),
                    lang.component("menu.craftables.hint"))));
        }
        if (page > 0) setItem(PREV, arrow("menu.table.prev"));
        if ((page + 1) * PAGE < found.size()) setItem(NEXT, arrow("menu.table.next"));
        List<Component> search = new ArrayList<>();
        if (!query.isEmpty()) search.add(lang.component("menu.table.search_current", "query", Component.text(query)));
        search.add(lang.component("menu.table.search_hint"));
        setItem(SEARCH, new ItemBuilder(Material.SPYGLASS).setName(lang.component("menu.indexer.search")).setLore(search).build());
        setItem(BACK, button(Material.CHEST, "menu.craftables.back"));
        setItem(ORDERS, button(Material.WRITABLE_BOOK, "menu.terminal.orders"));
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        ClickType click = event.getClick();
        if (gone() || click != ClickType.LEFT && click != ClickType.RIGHT) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= 0 && raw < shown.size()) {
            String key = shown.get(raw).key();
            amount(this, key, n -> new PlanMenu(at.back(this::again), key, n).open());
            return;
        }
        switch (raw) {
            case PREV -> page--;
            case NEXT -> page++;
            case BACK -> {
                at.back().run();
                return;
            }
            case ORDERS -> {
                new OrdersMenu(at.back(this::again)).open();
                return;
            }
            case SEARCH -> {
                if (click == ClickType.LEFT) {
                    kit.search().search(player, terminal, query, text -> {
                        search(text.trim());
                        again();
                    });
                    return;
                }
                search("");
            }
            default -> {
                return;
            }
        }
        build();
    }

    private void search(String text) {
        query = text;
        page = 0;
    }

    /** Pide una cantidad y, si vale, sigue; si no, lo dice y vuelve al menú. */
    static void amount(OrderGui from, String key, LongConsumer then) {
        Kit kit = from.kit;
        kit.ask().text(from.at.player(), "menu.craftables.ask", kit.items().get().icon(new Part(key, 1)), "", text -> {
            long n = parse(text, kit.most().getAsInt());
            if (n > 0) {
                if (!from.gone()) then.accept(n);
                return;
            }
            from.lang.send(from.at.player(), "menu.craftables.bad_amount", "max", UtilitiesItems.number(kit.most().getAsInt()));
            from.again();
        });
    }

    /** Solo cifras, de 1 a {@code max}; si no, 0. */
    static long parse(String text, int max) {
        String t = text.strip();
        if (!t.matches("[0-9]{1,9}")) return 0;
        long n = Long.parseLong(t);
        return n <= max ? n : 0;
    }
}
