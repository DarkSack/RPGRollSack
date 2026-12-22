package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Una lista de 45 en 45, con flechas y un botón para volver. */
abstract class PagedMenu<T> extends InventoryGUI {

    static final int PAGE = 45;
    static final int PREVIOUS = 45;
    static final int BACK = 49;
    static final int NEXT = 53;

    final TradersServices s;
    private int page;
    private List<T> entries = List.of();

    PagedMenu(Player player, TradersServices s, String id, Component title, int page) {
        super(player, TradersMenus.skin().title(id, title), 54);
        this.s = s;
        this.page = Math.max(0, page);
    }

    abstract List<T> entries();

    abstract ItemStack icon(T entry);

    /** Clave del aviso cuando no hay nada. */
    abstract String empty();

    abstract void clicked(T entry);

    abstract void back();

    /** Más botones en la fila de abajo (los del editor). */
    void extras() {
    }

    void extraClicked(int slot) {
    }

    private int from() {
        return Math.min(page, Math.max(0, entries.size() - 1) / PAGE) * PAGE;
    }

    @Override
    public final void build() {
        clear();
        entries = entries();
        int from = from();
        for (int i = 0; i < PAGE && from + i < entries.size(); i++) {
            setItem(i, icon(entries.get(from + i)));
        }
        if (entries.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, s.lang().component(empty()), List.of()));
        }
        if (from > 0) {
            setItem(PREVIOUS, TradersMenus.arrow(
                    MenuIcons.icon(Material.ARROW, s.lang().component("shop.previous"), List.of()), TradersMenus.PREVIOUS));
        }
        if (from + PAGE < entries.size()) {
            setItem(NEXT, TradersMenus.arrow(
                    MenuIcons.icon(Material.ARROW, s.lang().component("shop.next"), List.of()), TradersMenus.NEXT));
        }
        setItem(BACK, TradersMenus.skin().button(
                MenuIcons.icon(Material.BARRIER, s.lang().component("hub.back"), List.of())));
        extras();
    }

    @Override
    public final void handleClick(InventoryClickEvent event) {
        if (!MenuIcons.leftClick(event)) {
            return;
        }
        int slot = event.getRawSlot();
        int from = from();
        if (slot >= 0 && slot < PAGE) {
            if (from + slot < entries.size()) {
                clicked(entries.get(from + slot));
            }
        } else if (slot == BACK) {
            back();
        } else if (slot == PREVIOUS && from > 0) {
            page = from / PAGE - 1;
            build();
        } else if (slot == NEXT && from + PAGE < entries.size()) {
            page = from / PAGE + 1;
            build();
        } else {
            extraClicked(slot);
        }
    }
}
