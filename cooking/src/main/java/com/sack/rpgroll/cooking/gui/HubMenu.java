package com.sack.rpgroll.cooking.gui;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** El menú de {@code /cocina}. */
public final class HubMenu extends CookingMenu {

    static final String ID = "hub";
    private static final BookMenu.Section FOOD = BookMenu.Section.FOOD;
    static final int BOOK = 11;
    static final int READY = 13;
    static final int ADMIN = 15;

    public HubMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("hub.title"), 3);
    }

    @Override
    public void build() {
        button(BOOK, Material.BOOK, "hub.book", text("hub.book_about"));
        button(READY, Material.CAMPFIRE, "hub.ready", text("hub.ready_about"));
        if (player.hasPermission(CookingServices.ADMIN)) {
            setItem(ADMIN, MenuIcons.icon(Material.COMMAND_BLOCK, text("hub.admin"), List.of(text("hub.admin_about"))));
        } else { // el fondo lleva tres botones: vacío parecería un fallo
            setItem(ADMIN, MenuIcons.icon(FOOD.icon, text("book.section", "section", FOOD), List.of(text("hub.book_about"))));
        }
    }

    @Override
    void clicked(int slot) {
        if (slot == BOOK || slot == READY) {
            new BookMenu(player, s, BookMenu.Section.ALL, slot == READY).open();
        } else if (slot == ADMIN && player.hasPermission(CookingServices.ADMIN)) {
            new AdminMenu(player, s).open();
        } else if (slot == ADMIN) {
            new BookMenu(player, s, FOOD, false).open();
        }
    }
}
