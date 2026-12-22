package com.sack.rpgroll.cooking.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Una lista de 45 en 45, con flechas y un botón para volver. */
abstract class PagedMenu<T> extends CookingMenu {

    static final int PAGE = 45;
    static final int PREVIOUS = 45;
    static final int BACK = 49;
    static final int NEXT = 53;

    private int page;
    private List<T> entries = List.of();

    PagedMenu(Player player, CookingServices s, String id, Component title) {
        super(player, s, id, title, 6);
    }

    abstract List<T> entries();

    abstract ItemStack icon(T entry);

    /** Clave del aviso cuando no hay nada. */
    abstract String empty();

    abstract void chosen(T entry);

    abstract void back();

    /** Los demás botones de la fila de abajo. */
    void extras() {
    }

    void extraClicked(int slot) {
    }

    @Override
    public final void build() {
        clear();
        entries = entries();
        page = Math.min(page, Math.max(0, entries.size() - 1) / PAGE);
        for (int i = 0; i < PAGE && page * PAGE + i < entries.size(); i++) {
            setItem(i, icon(entries.get(page * PAGE + i)));
        }
        if (entries.isEmpty()) {
            setItem(22, MenuIcons.icon(Material.GLASS_PANE, text(empty()), List.of()));
        }
        arrows(PREVIOUS, page > 0, NEXT, hasNext());
        button(BACK, Material.BARRIER, "general.back");
        extras();
    }

    private boolean hasNext() {
        return (page + 1) * PAGE < entries.size();
    }

    @Override
    final void clicked(int slot) {
        if (slot >= 0 && slot < PAGE) {
            if (page * PAGE + slot < entries.size()) {
                chosen(entries.get(page * PAGE + slot));
            }
        } else if (slot == BACK) {
            back();
        } else if (slot == PREVIOUS && page > 0) {
            page--;
            build();
        } else if (slot == NEXT && hasNext()) {
            page++;
            build();
        } else {
            extraClicked(slot);
        }
    }

    /** Otra lista: desde el principio. */
    void restart() {
        page = 0;
        build();
    }
}
