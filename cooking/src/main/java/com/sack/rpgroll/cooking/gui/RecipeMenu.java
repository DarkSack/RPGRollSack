package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Cómo se hace algo y para qué sirve. Pulsar un ingrediente baja a su receta, y volver deshace el camino. */
public final class RecipeMenu extends CookingMenu {

    static final String ID = "recipe";
    static final int DISH = 4;
    static final int VESSEL = 11;
    static final int STATION = 13;
    static final int UTENSIL = 15;
    /** Hasta seis ingredientes, el agua y la leche. */
    static final int INGREDIENTS = 27;
    static final int USES = 36;
    static final int BACK = 45;
    static final int STEPS = 47;
    static final int PREPARE = 51;
    private static final int ROW = 9;

    private final Deque<ItemRef> trail = new ArrayDeque<>();
    private final Runnable back;
    private Recipe recipe;
    private List<Recipe> uses = List.of();
    private int turn;

    /** @param back a dónde se vuelve desde la primera receta */
    public RecipeMenu(Player player, CookingServices s, ItemRef item, Runnable back) {
        super(player, s, ID, s.lang().component("recipe.title"), 6);
        this.back = back;
        trail.push(item);
    }

    @Override
    public void build() {
        clear();
        ItemRef item = trail.peek();
        recipe = s.content().producing(item).stream().findFirst().orElse(null);
        // Una receta que lo saca de sobra también lo da, pero el plato es otro.
        List<Component> about = new ArrayList<>();
        boolean edible = s.content().item(item).filter(i -> i.kind().edible()).isPresent();
        if (edible) {
            about.add(text("recipe.hunger", "amount", s.kitchen().effort().hunger(item)));
        }
        int portions = s.content().item(item).map(CookItem::portions).orElse(0);
        if (portions > 0) {
            about.add(text("recipe.portions", "amount", portions));
        }
        about.addAll(gives(item));
        if (edible && s.serves().getAsBoolean()) {
            about.add(text(portions > 0 ? "recipe.serve_feast" : "recipe.serve"));
        }
        if (recipe == null) {
            about.add(text("recipe.raw"));
        } else if (!recipe.output().equals(item)) {
            about.add(text("recipe.leftover", "item", s.name(recipe.output())));
        } else {
            if (recipe.specialty() != null) {
                about.add(text("recipe.specialty", "specialty", recipe.specialty()));
            }
            about.addAll(mastery(item.id()));
            about.addAll(locked(recipe));
        }
        setItem(DISH, MenuIcons.withLore(s.item(item, recipe != null && recipe.output().equals(item) ? recipe.amount() : 1), about));
        if (recipe != null) {
            setItem(STATION, MenuIcons.withLore(s.item(ItemRef.own(recipe.station().id()), 1),
                    List.of(text("recipe.time", "seconds", seconds(recipe.ticks())), text("station.heat", "heat", recipe.heat()))));
            if (recipe.vessel() != null) {
                setItem(VESSEL, MenuIcons.withLore(s.item(recipe.vessel(), recipe.amount()), List.of(text("recipe.vessel"))));
            }
            if (recipe.utensil() != null) {
                setItem(UTENSIL, MenuIcons.withLore(s.item(s.utensil(recipe.utensil()), 1), List.of(text("recipe.any_material"))));
            }
            button(STEPS, Material.FILLED_MAP, "recipe.steps", text("recipe.steps_about"));
            button(PREPARE, Material.CLOCK, "chain.prepare", text("chain.prepare_about"));
        }
        ingredients();
        uses = s.content().using(item).stream().limit(ROW).toList();
        for (int i = 0; i < uses.size(); i++) {
            setItem(USES + i, MenuIcons.withLore(dish(uses.get(i)), List.of(text("recipe.used_in"))));
        }
        button(BACK, Material.BARRIER, "general.back");
    }

    private ItemRef option(Part part) {
        return part.options().get(turn % part.options().size());
    }

    private void ingredients() {
        if (recipe == null) {
            return;
        }
        int slot = INGREDIENTS;
        for (Part part : recipe.parts()) {
            List<Component> lore = new ArrayList<>();
            if (part.options().size() > 1) {
                lore.add(text("recipe.any_of"));
            }
            lore.add(text(!s.content().producing(option(part)).isEmpty() ? "station.see_recipe"
                    : s.content().cropGiving(option(part)).isPresent() ? "crop.see" : "recipe.raw"));
            setItem(slot++, MenuIcons.withLore(s.item(option(part), part.amount()), lore));
        }
        if (recipe.water() > 0) {
            setItem(slot++, MenuIcons.icon(Material.WATER_BUCKET, text("recipe.water", "amount", recipe.water()),
                    List.of(text("recipe.poured"))));
        }
        if (recipe.milk() > 0) {
            setItem(slot, MenuIcons.icon(Material.MILK_BUCKET, text("recipe.milk", "amount", recipe.milk()),
                    List.of(text("recipe.poured"))));
        }
    }

    /** Cada segundo: donde vale cualquiera, enseña la siguiente. */
    public void tick() {
        if (recipe != null && recipe.parts().stream().anyMatch(p -> p.options().size() > 1)) {
            turn++;
            ingredients();
        }
    }

    @Override
    void clicked(int slot) {
        if (slot == BACK) {
            trail.pop();
            if (trail.isEmpty()) {
                back.run();
            } else {
                build();
            }
        } else if (slot == STEPS && recipe != null) {
            ItemRef item = trail.peek();
            new StepsMenu(player, s, item, () -> new RecipeMenu(player, s, item, back).open()).open();
        } else if (slot == PREPARE && recipe != null) {
            ItemRef item = trail.peek();
            KitchenMenu.prepare(player, s, recipe, () -> new RecipeMenu(player, s, item, back).open());
        } else if (recipe != null && slot >= INGREDIENTS && slot < INGREDIENTS + recipe.parts().size()) {
            go(option(recipe.parts().get(slot - INGREDIENTS)));
        } else if (slot >= USES && slot < USES + uses.size()) {
            go(uses.get(slot - USES).output());
        }
    }

    private void go(ItemRef item) {
        if (!s.content().producing(item).isEmpty()) {
            trail.push(item);
            turn = 0;
            build();
        } else {
            ItemRef here = trail.peek();
            s.content().cropGiving(item).ifPresent(crop ->
                    new CropMenu(player, s, crop, () -> new RecipeMenu(player, s, here, back).open()).open());
        }
    }
}
