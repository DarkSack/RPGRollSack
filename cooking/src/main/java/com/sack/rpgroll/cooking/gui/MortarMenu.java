package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.cooking.station.StationService;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** El mortero portátil: cada clic muele una tanda en el acto y gasta un uso. */
public final class MortarMenu extends PagedMenu<Recipe> {

    static final String ID = "mortar";

    private Map<ItemRef, Integer> have = Map.of();

    public MortarMenu(Player player, CookingServices s) {
        super(player, s, ID, s.name(ItemRef.own("portable_mortar")));
    }

    private boolean possible(Recipe r) {
        return CookPlan.batches(r, have, 1) > 0 && s.cooks().knows(player, r);
    }

    @Override
    List<Recipe> entries() {
        have = s.carried(player);
        List<Recipe> all = s.content().recipesAt(StationKind.MORTAR).stream().filter(StationService::byHand).toList();
        return Stream.concat(all.stream().filter(this::possible), all.stream().filter(r -> !possible(r))).toList();
    }

    @Override
    ItemStack icon(Recipe r) {
        List<Component> lore = new ArrayList<>(locked(r));
        lore.addAll(needs(r, have));
        lore.removeLast(); // el tiempo: aquí sale en el acto
        lore.add(text(possible(r) ? "station.cook" : "station.see_recipe"));
        ItemStack item = MenuIcons.withLore(dish(r), lore);
        return possible(r) ? MenuIcons.glow(item) : item;
    }

    @Override
    String empty() {
        return "book.empty";
    }

    @Override
    void chosen(Recipe r) {
        if (!possible(r)) {
            new RecipeMenu(player, s, r.output(), () -> new MortarMenu(player, s).open()).open();
        } else if (s.stations().grind(player, r)) {
            build();
        } else {
            close();
        }
    }

    @Override
    void back() {
        close();
    }
}
