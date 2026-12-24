package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.nutrition.Nutrient;
import com.sack.rpgroll.cooking.nutrition.Nutrients;
import com.sack.rpgroll.cooking.nutrition.NutritionRules;
import com.sack.rpgroll.cooking.nutrition.Profile;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.gui.InventoryGUI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Base de los menús. Todos cancelan cualquier clic y solo actúan con el izquierdo, que no mueve pilas con mayúsculas ni con
 * teclas numéricas.
 */
public abstract class CookingMenu extends InventoryGUI {

    final CookingServices s;

    CookingMenu(Player player, CookingServices s, String id, Component title, int rows) {
        super(player, CookingMenus.skin().title(id, title), rows * 9);
        this.s = s;
    }

    @Override
    public final void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getClick() == ClickType.LEFT) {
            clicked(event.getRawSlot());
        }
    }

    abstract void clicked(int slot);

    Component text(String key, Object... args) {
        return s.lang().component(key, args);
    }

    /** Un botón que ya está dibujado en el fondo. */
    void button(int slot, Material plain, String key, Component... lore) {
        setItem(slot, CookingMenus.skin().button(MenuIcons.icon(plain, text(key), List.of(lore))));
    }

    void arrows(int previous, boolean hasPrevious, int next, boolean hasNext) {
        setItem(previous, hasPrevious ? CookingMenus.model(MenuIcons.icon(Material.ARROW, text("general.previous"), List.of()),
                CookingMenus.PREVIOUS) : null);
        setItem(next, hasNext ? CookingMenus.model(MenuIcons.icon(Material.ARROW, text("general.next"), List.of()),
                CookingMenus.FOLLOWING) : null);
    }

    /** Lo que pide una tanda: lo que ya lleva, en verde, y lo que falta, en rojo. */
    List<Component> needs(Recipe r, Map<ItemRef, Integer> have) {
        List<Component> lore = new ArrayList<>();
        for (Part part : CookPlan.costs(r)) {
            int carried = part.options().stream().mapToInt(o -> have.getOrDefault(o, 0)).sum();
            Component name = s.name(part.options().stream().filter(o -> have.getOrDefault(o, 0) > 0).findFirst()
                    .orElse(part.options().getFirst()));
            if (part.options().size() > 1) {
                name = text("recipe.or_similar", "item", name);
            }
            lore.add(carried >= part.amount() ? text("station.has", "amount", part.amount(), "item", name)
                    : text("station.lacks", "amount", part.amount(), "item", name, "have", carried));
        }
        if (r.water() > 0) {
            lore.add(text("recipe.water", "amount", r.water()));
        }
        if (r.milk() > 0) {
            lore.add(text("recipe.milk", "amount", r.milk()));
        }
        if (r.utensil() != null) {
            lore.add(text("recipe.utensil", "item", s.name(s.utensil(r.utensil()))));
        }
        lore.add(text("recipe.time", "seconds", seconds(r.ticks())));
        return lore;
    }

    Component list(List<Component> parts) {
        return Component.join(JoinConfiguration.commas(true), parts);
    }

    /** Lo que alimenta un plato y su efecto, con lo que le duraría a este jugador. Vacío si no se come. */
    List<Component> gives(ItemRef dish) {
        Nutrients nutrients = s.kitchen().nutrients().of(dish);
        List<Component> parts = Arrays.stream(Nutrient.values()).filter(n -> Math.round(nutrients.get(n)) > 0)
                .map(n -> text("recipe.nutrient", "nutrient", n, "amount", Math.round(nutrients.get(n)))).toList();
        List<Component> lore = new ArrayList<>();
        if (!parts.isEmpty()) {
            lore.add(text("recipe.gives", "list", list(parts)));
        }
        s.content().item(dish).flatMap(i -> s.content().effect(i.effect())).ifPresent(effect ->
                lore.add(s.nutrition().get().effectLine(effect, s.nutrition().get().duration(player, effect))));
        return lore;
    }

    ItemStack streak(Profile profile) {
        List<Component> lore = new ArrayList<>();
        NutritionRules rules = s.content().nutrition();
        int longer = (int) Math.round((profile.durationFactor(rules) - 1) * 100);
        if (longer > 0) {
            lore.add(text("nutrition.streak_bonus", "percent", longer));
        }
        rules.streak().stream().filter(n -> n > profile.streak()).findFirst()
                .ifPresent(n -> lore.add(text("nutrition.streak_next", "count", n)));
        return MenuIcons.icon(Material.CLOCK, text("nutrition.streak", "count", profile.streak(), "last", Profile.RECENT), lore);
    }

    static int seconds(int ticks) {
        return Math.ceilDiv(ticks, 20);
    }

    ItemStack dish(Recipe r) {
        return s.item(r.output(), r.amount());
    }
}
