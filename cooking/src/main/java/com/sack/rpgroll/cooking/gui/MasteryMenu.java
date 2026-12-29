package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.chef.Chef;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Comparator;
import java.util.List;

/** Lo que ha cocinado, de lo que más a lo que menos. */
public final class MasteryMenu extends PagedMenu<Recipe> {

    static final String ID = "mastery";

    public MasteryMenu(Player player, CookingServices s) {
        super(player, s, ID, s.lang().component("chef.mastery_title"));
    }

    @Override
    List<Recipe> entries() {
        Chef chef = s.cooks().of(player);
        return s.content().recipes().stream().filter(r -> r.output().equals(ItemRef.own(r.id())) && chef.dish(r.id()).cooked() > 0)
                .sorted(Comparator.comparingInt((Recipe r) -> -chef.dish(r.id()).cooked())).toList();
    }

    @Override
    ItemStack icon(Recipe r) {
        return MenuIcons.withLore(s.item(r.output(), 1), mastery(r.id()));
    }

    @Override
    String empty() {
        return "chef.mastery_empty";
    }

    @Override
    void chosen(Recipe r) {
        new RecipeMenu(player, s, r.output(), () -> new MasteryMenu(player, s).open()).open();
    }

    @Override
    void back() {
        new ProfileMenu(player, s).open();
    }
}
