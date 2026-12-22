package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.traders.model.TraderDef;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** El editor: todos los comerciantes, también los apagados. */
public final class AdminMenu extends PagedMenu<TraderDef> {

    static final String ID = "admin";
    static final int CREATE = 47;
    static final int MONITOR = 51;

    public AdminMenu(Player player, TradersServices s, int page) {
        super(player, s, ID, s.lang().component("editor.title"), page);
    }

    @Override
    List<TraderDef> entries() {
        return s.registry().all().stream().sorted(Comparator.comparing(TraderDef::id)).toList();
    }

    @Override
    ItemStack icon(TraderDef trader) {
        return MenuIcons.trader(s, trader, List.of(s.lang().component("editor.id", "id", trader.id()),
                s.lang().component(trader.enabled() ? "editor.switched_on" : "editor.switched_off"), s.lang().component("editor.click_edit")));
    }

    @Override
    String empty() {
        return "editor.empty";
    }

    @Override
    void clicked(TraderDef trader) {
        new AdminTraderMenu(player, s, trader.id()).open();
    }

    @Override
    void back() {
        new HubMenu(player, s).open();
    }

    @Override
    void extras() {
        setItem(CREATE, Edits.button(Material.WRITABLE_BOOK, s.lang().component("editor.create"),
                s.lang().component("editor.create_lore"), s.lang().component("editor.click_write")));
        setItem(MONITOR, Edits.button(Material.SPYGLASS, s.lang().component("monitor.open"),
                s.lang().component("monitor.open_lore")));
    }

    @Override
    void extraClicked(int slot) {
        if (slot == CREATE) {
            Edits.ask(s, player, "editor.ask_id", text -> {
                String id = text.toLowerCase(Locale.ROOT);
                if (Edits.allowed(s, player, "edit") && Edits.saved(s, player, s.editor().createTrader(id))) {
                    new AdminTraderMenu(player, s, id).open();
                } else {
                    new AdminMenu(player, s, 0).open();
                }
            });
        } else if (slot == MONITOR) {
            MonitorMenu.show(player, s);
        }
    }
}
