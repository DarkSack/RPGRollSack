package com.sack.rpgroll.cooking.gui;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** El menú de {@code /cocina}. */
public final class HubMenu extends CookingMenu {

    static final String ID = "hub";
    private static final BookMenu.Section FOOD = BookMenu.Section.FOOD;
    static final int BOOK = 9;
    static final int READY = 11;
    static final int ADMIN = 17;
    static final int CROPS = 13;
    static final int NUTRITION = 15;
    static final int PROFILE = 22;
    static final int KITCHEN = 20;
    static final int CONTEST = 24;

    public HubMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("hub.title"), 3);
    }

    @Override
    public void build() {
        button(BOOK, Material.BOOK, "hub.book", text("hub.book_about"));
        button(READY, Material.CAMPFIRE, "hub.ready", text("hub.ready_about"));
        button(CROPS, Material.WHEAT_SEEDS, "hub.crops", text("hub.crops_about"));
        button(NUTRITION, Material.GOLDEN_CARROT, "hub.nutrition", text("hub.nutrition_about"));
        button(PROFILE, Material.EXPERIENCE_BOTTLE, "hub.profile", text("hub.profile_about"));
        button(KITCHEN, Material.BARREL, "hub.kitchen", text("hub.kitchen_about"));
        button(CONTEST, Material.GOLD_INGOT, "hub.contest", text("hub.contest_about"));
        if (player.hasPermission(CookingServices.ADMIN)) {
            setItem(ADMIN, MenuIcons.icon(Material.COMMAND_BLOCK, text("hub.admin"), List.of(text("hub.admin_about"))));
        } else { // el fondo lleva cinco botones: vacío parecería un fallo
            setItem(ADMIN, MenuIcons.icon(FOOD.icon, text("book.section", "section", FOOD), List.of(text("hub.book_about"))));
        }
    }

    @Override
    void clicked(int slot) {
        if (slot == BOOK || slot == READY) {
            new BookMenu(player, s, BookMenu.Section.ALL, slot == READY).open();
        } else if (slot == CROPS) {
            new CropsMenu(player, s).open();
        } else if (slot == NUTRITION) {
            new NutritionMenu(player, s).open();
        } else if (slot == PROFILE) {
            new ProfileMenu(player, s).open();
        } else if (slot == KITCHEN) {
            KitchenMenu.here(player, s);
        } else if (slot == CONTEST) {
            new ContestMenu(player, s).open();
        } else if (slot == ADMIN && player.hasPermission(CookingServices.ADMIN)) {
            new AdminMenu(player, s).open();
        } else if (slot == ADMIN) {
            new BookMenu(player, s, FOOD, false).open();
        }
    }
}
