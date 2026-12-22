package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Todo el camino hasta un plato, en orden, con lo que ya está hecho y lo que se puede hacer ahora. */
public final class StepsMenu extends PagedMenu<StepsMenu.Row> {

    static final String ID = "steps";
    static final int NEXT_STEP = 47;

    /** Un paso, o algo que hay que conseguir si {@code recipe} es null. {@code step} es null si ya está hecho. */
    record Row(Recipe recipe, CookPlan.Step step, CookPlan.Missing missing) {
    }

    private final ItemRef item;
    private final Runnable back;
    private CookPlan plan;

    StepsMenu(Player player, CookingServices s, ItemRef item, Runnable back) {
        super(player, s, ID, s.lang().component("steps.title", "item", s.name(item)));
        this.item = item;
        this.back = back;
    }

    @Override
    List<Row> entries() {
        Map<ItemRef, Integer> have = new HashMap<>(s.carried(player));
        have.remove(item); // tener ya uno no quita querer hacer otro
        plan = CookPlan.of(s.content(), item, 1, have);
        Map<String, CookPlan.Step> left = new HashMap<>();
        plan.steps().forEach(step -> left.put(step.recipe().id(), step));
        List<Row> out = new ArrayList<>();
        plan.missing().forEach(m -> out.add(new Row(null, null, m)));
        for (CookPlan.Step step : CookPlan.of(s.content(), item, 1, Map.of()).steps()) {
            out.add(new Row(step.recipe(), left.get(step.recipe().id()), null));
        }
        return out;
    }

    @Override
    ItemStack icon(Row row) {
        if (row.recipe() == null) {
            ItemRef first = row.missing().part().options().getFirst();
            Component name = s.name(first);
            if (row.missing().part().options().size() > 1) {
                name = text("recipe.or_similar", "item", name);
            }
            return MenuIcons.withLore(s.item(first, row.missing().amount()),
                    List.of(text("steps.missing", "amount", row.missing().amount(), "item", name)));
        }
        Recipe r = row.recipe();
        List<Component> lore = new ArrayList<>();
        lore.add(text(row.step() == null ? "steps.done" : row.step().ready() ? "steps.ready" : "steps.waiting"));
        lore.add(text("recipe.station", "station", s.name(r.station())));
        if (row.step() != null) {
            lore.add(text("steps.batches", "batches", row.step().batches()));
        }
        lore.add(text("station.see_recipe"));
        ItemStack icon = MenuIcons.withLore(s.item(r.output(), r.amount()), lore);
        return row.step() != null && row.step().ready() ? MenuIcons.glow(icon) : icon;
    }

    @Override
    String empty() {
        return "recipe.raw";
    }

    @Override
    void extras() {
        plan.next().ifPresentOrElse(
                step -> setItem(NEXT_STEP, MenuIcons.withLore(dish(step.recipe()), List.of(text("steps.next"),
                        text("recipe.station", "station", s.name(step.recipe().station()))))),
                () -> setItem(NEXT_STEP, MenuIcons.icon(Material.CLOCK, text("steps.gather"), List.of())));
    }

    @Override
    void extraClicked(int slot) {
        if (slot == NEXT_STEP) {
            plan.next().ifPresent(step -> show(step.recipe()));
        }
    }

    @Override
    void chosen(Row row) {
        if (row.recipe() != null) {
            show(row.recipe());
        }
    }

    private void show(Recipe r) {
        new RecipeMenu(player, s, r.output(), () -> new StepsMenu(player, s, item, back).open()).open();
    }

    @Override
    void back() {
        back.run();
    }
}
