package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.item.Bags;
import com.sack.rpgroll.cooking.item.CookingItems;
import com.sack.rpgroll.cooking.item.Qualities;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import java.util.Optional;

/** La bolsa que lleva en la mano. Un clic en la mochila guarda esa pila, y un clic en la bolsa la saca. */
public final class BagMenu extends CookingMenu {

    static final String ID = "bag";
    static final int INSIDE = 9;
    static final int CLOSE = 22;

    public BagMenu(Player player, CookingServices s) {
        super(player, s, ID, s.name(ItemRef.own("ingredient_bag")), 3);
    }

    /** La de la mano, ahora mismo: es la que manda, no lo que se pintó. */
    private Optional<ItemStack> bag() {
        ItemStack held = player.getInventory().getItemInMainHand();
        return CookingItems.id(held).flatMap(s.content()::item).filter(i -> i.kind() == ItemKind.BAG).map(i -> held);
    }

    @Override
    public void build() {
        clear();
        List<ItemStack> inside = bag().flatMap(s.bags()::inside).orElse(List.of());
        for (int i = 0; i < Bags.SLOTS; i++) {
            setItem(INSIDE + i, i < inside.size() ? inside.get(i).clone() : null);
        }
        button(CLOSE, Material.BARRIER, "general.close", text("bag.about"));
    }

    @Override
    void clicked(int slot) {
        if (slot == CLOSE) {
            close();
        } else if (slot >= INSIDE && slot < INSIDE + Bags.SLOTS) {
            change(inside -> {
                int at = slot - INSIDE;
                if (at >= inside.size()) {
                    return false;
                }
                ItemStack rest = player.getInventory().addItem(inside.get(at).clone()).values().stream().findFirst().orElse(null);
                if (rest == null) {
                    inside.remove(at);
                } else if (rest.getAmount() == inside.get(at).getAmount()) {
                    return false;
                } else {
                    inside.set(at, rest);
                }
                return true;
            });
        }
    }

    @Override
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
        if (event.getClick() != ClickType.LEFT) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack item = inventory.getItem(event.getSlot());
        if (item == null || item.isEmpty() || event.getSlot() == inventory.getHeldItemSlot()) {
            return;
        }
        if (!food(item)) {
            s.lang().send(player, "bag.only_food");
            return;
        }
        change(inside -> {
            int left = Bags.add(inside, item);
            if (left == item.getAmount()) {
                s.lang().send(player, "bag.full");
                return false;
            }
            inventory.setItem(event.getSlot(), left == 0 ? null : Bags.amount(item, left));
            return true;
        });
    }

    /** Lo de cocinar: lo nuestro que se come o se cocina, y lo de Minecraft que se come o que pide alguna receta. */
    private boolean food(ItemStack item) {
        Optional<CookItem> own = CookingItems.id(item).flatMap(s.content()::item);
        if (own.isPresent()) {
            return Qualities.graded(own.get());
        }
        return s.kitchen().matcher().paid(item).filter(ref -> s.content().nutrition().foods().containsKey(ref) || !s.content().using(ref).isEmpty()).isPresent();
    }

    private interface Change {
        /** @return si cambió algo */
        boolean apply(List<ItemStack> inside);
    }

    private void change(Change change) {
        ItemStack bag = bag().orElse(null);
        List<ItemStack> inside = bag == null ? null : s.bags().inside(bag).orElse(null);
        if (inside == null) {
            close();
            return;
        }
        if (change.apply(inside)) {
            player.getInventory().setItemInMainHand(s.bags().with(bag, inside, text("bag.inside", "count", inside.size(), "total", Bags.SLOTS)));
        }
        build();
    }
}
