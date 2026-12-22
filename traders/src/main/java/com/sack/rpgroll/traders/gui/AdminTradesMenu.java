package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.TradeDef;
import com.sack.rpgroll.traders.model.TraderDef;
import com.sack.rpgroll.traders.registry.ContentEditor.Folder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** Los intercambios de un comerciante o, para añadirle alguno, los que no tiene. */
public final class AdminTradesMenu extends PagedMenu<TradeDef> {

    static final String ID = "admin_trades";
    static final int ADD = 47;
    static final int NEW = 51;
    private static final double NEW_PRICE = 100;

    private final String trader;
    private final boolean adding;

    AdminTradesMenu(Player player, TradersServices s, String trader, boolean adding) {
        super(player, s, ID, s.lang().component(adding ? "editor.adding_title" : "editor.trades_title", "id", trader), 0);
        this.trader = trader;
        this.adding = adding;
    }

    private List<TradeDef> own() {
        return s.registry().any(trader).map(t -> Stream.concat(s.registry().tradesOf(t).stream(),
                s.registry().poolOf(t).stream()).distinct().toList()).orElse(List.of());
    }

    @Override
    List<TradeDef> entries() {
        List<TradeDef> own = own();
        return !adding ? own : s.registry().trades().stream().filter(t -> !own.contains(t))
                .sorted(Comparator.comparing(TradeDef::id)).toList();
    }

    @Override
    ItemStack icon(TradeDef trade) {
        List<Component> lore = new ArrayList<>();
        lore.add(s.lang().component("editor.id", "id", trade.id()));
        if (!adding && s.registry().any(trader).filter(t -> !t.tradeIds().contains(trade.id())).isPresent()) {
            lore.add(s.lang().component("editor.rotating"));
        }
        lore.add(s.lang().component(adding ? "editor.click_add" : "editor.click_edit"));
        return MenuIcons.withLore(MenuIcons.offerItem(s, trade), lore);
    }

    @Override
    String empty() {
        return adding ? "editor.adding_empty" : "editor.trades_empty";
    }

    @Override
    void clicked(TradeDef trade) {
        if (!adding) {
            new AdminTradeMenu(player, s, trader, trade.id()).open();
        } else if (add(trade.id())) {
            build();
        }
    }

    private boolean add(String trade) {
        return Edits.save(s, player, Folder.TRADERS, trader, c -> add(c, trade));
    }

    private static void add(YamlConfiguration c, String trade) {
        List<String> all = new ArrayList<>(c.getStringList("trades"));
        all.add(trade);
        c.set("trades", all);
    }

    @Override
    void back() {
        if (adding) {
            new AdminTradesMenu(player, s, trader, false).open();
        } else {
            new AdminTraderMenu(player, s, trader).open();
        }
    }

    @Override
    void extras() {
        setItem(ADD, adding ? Edits.button(Material.CHEST, s.lang().component("editor.own"))
                : Edits.button(Material.BOOKSHELF, s.lang().component("editor.add"), s.lang().component("editor.add_lore")));
        setItem(NEW, Edits.button(Material.WRITABLE_BOOK, s.lang().component("editor.new"),
                s.lang().component("editor.new_lore"), s.lang().component("editor.click_write")));
    }

    @Override
    void extraClicked(int slot) {
        if (slot == ADD) {
            new AdminTradesMenu(player, s, trader, !adding).open();
        } else if (slot == NEW) {
            if (Edits.emptyHand(player)) {
                s.lang().send(player, "editor.empty_hand");
                return;
            }
            Edits.held(s, player).ifPresent(held -> Edits.ask(s, player, "editor.ask_id",
                    text -> create(text.toLowerCase(Locale.ROOT), held)));
        }
    }

    private void create(String id, Map<String, Object> sold) {
        boolean created = Edits.allowed(s, player, "edit")
                && Edits.saved(s, player, s.editor().create(Folder.TRADES, id, c -> {
                    c.set("direction", "SELL_TO_PLAYER");
                    c.set("costs", List.of());
                    c.set("result", List.of(sold));
                    c.set("price.base", NEW_PRICE);
                })) && add(id);
        if (created) {
            new AdminTradeMenu(player, s, trader, id).open();
        } else {
            new AdminTradesMenu(player, s, trader, adding).open();
        }
    }
}
