package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** El plazo de un concurso nuevo: elegirlo lo abre. */
public final class ContestNewMenu extends CookingMenu {

    static final String ID = "contest_new";
    static final int DISH = 4;
    static final List<Integer> TIMES = List.of(10, 11, 13, 15, 16);
    private static final List<Integer> HOURS = List.of(1, 6, 24, 72, 168);
    static final int BACK = 22;

    private final String dish;

    ContestNewMenu(Player player, CookingServices s, String dish) {
        super(player, s, ID, s.lang().component("contest.new_title"), 3);
        this.dish = dish;
    }

    @Override
    public void build() {
        setItem(DISH, s.item(ItemRef.own(dish), 1));
        for (int i = 0; i < TIMES.size(); i++) {
            setItem(TIMES.get(i), CookingMenus.skin().button(MenuIcons.icon(Material.CLOCK, span(HOURS.get(i) * 3_600_000L), List.of(text("contest.open_it")))));
        }
        button(BACK, Material.BARRIER, "general.back");
    }

    @Override
    void clicked(int slot) {
        if (TIMES.contains(slot) && player.hasPermission(CookingServices.ADMIN)
                && !s.contests().start(dish, HOURS.get(TIMES.indexOf(slot)) * 3_600_000L)) {
            s.lang().send(player, "contest.not_opened");
        }
        if (TIMES.contains(slot) || slot == BACK) {
            new ContestMenu(player, s).open();
        }
    }
}
