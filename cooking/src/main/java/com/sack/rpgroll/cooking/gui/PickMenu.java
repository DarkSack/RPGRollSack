package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.Recipe;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/** Elegir un plato de una lista. */
public final class PickMenu extends PagedMenu<Recipe> {

    static final String ID = "pick";

    private final List<Recipe> dishes;
    private final Function<Recipe, List<Component>> about;
    private final Consumer<Recipe> then;
    private final Runnable back;

    PickMenu(Player player, CookingServices s, Component title, List<Recipe> dishes, Function<Recipe, List<Component>> about,
            Consumer<Recipe> then, Runnable back) {
        super(player, s, ID, title);
        this.dishes = dishes;
        this.about = about;
        this.then = then;
        this.back = back;
    }

    @Override
    List<Recipe> entries() {
        return dishes;
    }

    @Override
    ItemStack icon(Recipe r) {
        return MenuIcons.withLore(dish(r), about.apply(r));
    }

    @Override
    String empty() {
        return "book.empty";
    }

    @Override
    void chosen(Recipe r) {
        then.accept(r);
    }

    @Override
    void back() {
        back.run();
    }
}
