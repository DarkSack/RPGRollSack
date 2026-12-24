package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.nutrition.NutritionService;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Optional;

/** Los últimos platos que comió, el más nuevo primero. */
public final class HistoryMenu extends CookingMenu {

    static final String ID = "history";
    static final int STREAK = 29;
    static final int BACK = 31;

    private List<CookItem> dishes = List.of();

    public HistoryMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("nutrition.history_title"), 4);
    }

    @Override
    public void build() {
        clear();
        button(BACK, Material.BARRIER, "general.back");
        NutritionService.View view = s.nutrition().get().view(player);
        if (view == null || view.profile().locked) {
            setItem(STREAK, MenuIcons.icon(Material.BARRIER, text("nutrition.locked"), List.of(text("nutrition.locked_about"))));
            return;
        }
        dishes = view.profile().recent.reversed().stream().map(s.content()::item).flatMap(Optional::stream).toList();
        for (int i = 0; i < dishes.size(); i++) {
            setItem(i, MenuIcons.withLore(s.item(dishes.get(i).ref(), 1), gives(dishes.get(i).ref())));
        }
        if (dishes.isEmpty()) {
            setItem(13, MenuIcons.icon(Material.GLASS_PANE, text("nutrition.history_empty"), List.of()));
        }
        setItem(STREAK, streak(view.profile()));
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            new NutritionMenu(player, s).open();
        } else if (slot >= 0 && slot < dishes.size()) {
            new RecipeMenu(player, s, dishes.get(slot).ref(), () -> new HistoryMenu(player, s).open()).open();
        }
    }
}
