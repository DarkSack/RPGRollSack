package com.sack.rpgroll.combat.gui;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.List;

/** Una lista de cinco filas con páginas. */
abstract class PagedMenu<T> extends CombatMenu {

    static final int SIZE = 54;
    static final int PER_PAGE = 45;
    static final int PREVIOUS_SLOT = 45;
    static final int BACK_SLOT = 49;
    static final int NEXT_SLOT = 53;

    private List<T> shown = List.of();
    private int page;

    PagedMenu(Menus menus, Player player, String id, Component title) {
        super(menus, player, id, SIZE, title);
    }

    abstract List<T> all();

    abstract void entry(int slot, T value);

    abstract void pick(T value);

    @Override
    final void paint() {
        List<T> all = all();
        page = Math.clamp(page, 0, Math.max(0, (all.size() - 1) / PER_PAGE));
        shown = all.subList(page * PER_PAGE, Math.min(all.size(), (page + 1) * PER_PAGE));
        for (int i = 0; i < shown.size(); i++) {
            entry(i, shown.get(i));
        }
        if (page > 0) {
            piece(PREVIOUS_SLOT, Material.ARROW, "previous", 1, lang.raw("gui.previous"), List.of());
        }
        if ((page + 1) * PER_PAGE < all.size()) {
            piece(NEXT_SLOT, Material.ARROW, "next", 1, lang.raw("gui.next"), List.of());
        }
        back(BACK_SLOT);
    }

    @Override
    final void click(int slot, InventoryClickEvent event) {
        if (slot < shown.size()) {
            pick(shown.get(slot));
        } else if (slot == BACK_SLOT) {
            menus.hub(player);
        } else if (slot == PREVIOUS_SLOT && page > 0) {
            page--;
            build();
        } else if (slot == NEXT_SLOT && shown.size() == PER_PAGE) {
            page++;
            build();
        }
    }
}
