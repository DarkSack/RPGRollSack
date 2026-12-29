package com.sack.rpgroll.cooking.gui;

import net.kyori.adventure.text.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.station.Station;
import com.sack.rpgroll.cooking.station.StationService;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Cuántas tandas encargar. */
public final class AmountMenu extends CookingMenu {

    static final String ID = "amount";
    static final int DISH = 4;
    static final int ONE = 10;
    static final int FOUR = 11;
    static final int SIXTEEN = 12;
    static final int MAX = 13;
    static final int BACK = 15;
    static final int QUALITY = 16;

    private final Station station;
    private final Recipe recipe;

    AmountMenu(Player player, CookingServices s, Station station, Recipe recipe) {
        super(player, s, ID, s.name(recipe.output()), 3);
        this.station = station;
        this.recipe = recipe;
    }

    @Override
    public void build() {
        Map<ItemRef, Integer> have = s.stations().stock(player, station);
        List<Component> lore = new ArrayList<>(needs(recipe, have));
        s.stations().guess(player, station, recipe).ifPresent(guess -> lore.add(QualityMenu.expected(this, guess)));
        int possible = CookPlan.batches(recipe, have, StationService.MAX_BATCHES);
        setItem(DISH, MenuIcons.withLore(dish(recipe), lore));
        button(ONE, Material.PAPER, "amount.one");
        button(FOUR, Material.PAPER, "amount.four");
        button(SIXTEEN, Material.PAPER, "amount.sixteen");
        button(MAX, Material.CHEST, "amount.max", text("amount.possible", "batches", possible, "units", possible * recipe.amount()));
        button(BACK, Material.BARRIER, "general.back");
        button(QUALITY, Material.NETHER_STAR, "quality.button", text("quality.button_about"));
    }

    @Override
    void clicked(int slot) {
        switch (slot) {
            case ONE -> order(1);
            case FOUR -> order(4);
            case SIXTEEN, MAX -> order(StationService.MAX_BATCHES);
            case BACK -> back();
            case QUALITY -> new QualityMenu(player, s, station, recipe).open();
            default -> {
            }
        }
    }

    private void back() {
        if (s.stations().allowed(player, station)) {
            new StationMenu(player, s, station).open();
        } else {
            close();
            s.lang().send(player, "station.denied");
        }
    }

    private void order(int batches) {
        int queued = s.stations().enqueue(player, station, recipe, batches);
        if (queued == 0 && s.stations().allowed(player, station)) {
            switch (s.stations().check(station, recipe)) {
                case QUEUE_FULL -> s.lang().send(player, "station.queue_full");
                case NO_UTENSIL -> s.lang().send(player, "station.needs_utensil", "item", s.name(s.utensil(recipe.utensil())));
                case OK -> s.lang().send(player, "station.not_enough");
            }
            return;
        }
        back();
    }
}
