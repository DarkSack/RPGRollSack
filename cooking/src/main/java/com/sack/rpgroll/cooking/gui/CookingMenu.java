package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Part;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.plan.CookPlan;
import com.sack.rpgroll.gui.InventoryGUI;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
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
        setItem(previous, hasPrevious ? CookingMenus.arrow(MenuIcons.icon(Material.ARROW, text("general.previous"), List.of()),
                CookingMenus.PREVIOUS) : null);
        setItem(next, hasNext ? CookingMenus.arrow(MenuIcons.icon(Material.ARROW, text("general.next"), List.of()),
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

    static int seconds(int ticks) {
        return Math.ceilDiv(ticks, 20);
    }

    ItemStack dish(Recipe r) {
        return s.item(r.output(), r.amount());
    }
}
