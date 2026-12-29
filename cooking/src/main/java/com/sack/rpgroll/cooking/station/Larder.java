package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** De dónde se saca lo que se cocina: la mochila primero y, después, los almacenes de la cocina. Nada cambia hasta {@link #commit}. */
final class Larder {

    /** @param cold un refrigerador: lo que sale de él dura más */
    private record Shelf(ItemStack[] slots, Consumer<ItemStack[]> write, boolean cold) {
    }

    private final Kitchen kitchen;
    private final List<Shelf> shelves = new ArrayList<>();

    /**
     * @param stored     lo que hacer con un almacén del que se sacó algo
     * @param containers los de otros plugins, como los muebles; van los últimos
     */
    Larder(Kitchen kitchen, PlayerInventory inventory, List<Station> stores, Consumer<Station> stored, List<ItemContainer> containers) {
        this.kitchen = kitchen;
        shelves.add(new Shelf(inventory.getStorageContents(), inventory::setStorageContents, false));
        for (Station store : stores) {
            StationState<ItemStack> state = store.state();
            shelves.add(new Shelf(state.outputs().toArray(ItemStack[]::new), now -> {
                boolean changed = false;
                for (int i = 0; i < now.length; i++) {
                    if (now[i] != state.outputs().get(i)) {
                        state.output(i, now[i]);
                        changed = true;
                    }
                }
                if (changed) {
                    stored.accept(store);
                }
            }, state.kind() == StationKind.FRIDGE));
        }
        containers.forEach(this::add);
    }

    private void add(ItemContainer container) {
        int[] had = new int[container.slots()];
        ItemStack[] slots = new ItemStack[had.length];
        for (int i = 0; i < had.length; i++) {
            had[i] = (int) Math.min(container.amount(i), Integer.MAX_VALUE / had.length); // un cajón guarda más de una pila
            slots[i] = had[i] <= 0 ? null : copy(container.item(i), had[i]);
        }
        shelves.add(new Shelf(slots, now -> {
            for (int i = 0; i < now.length; i++) {
                int out = had[i] - (now[i] == null ? 0 : now[i].getAmount());
                if (out > 0) {
                    container.take(i, out);
                }
            }
        }, false));
    }

    Map<ItemRef, Integer> count() {
        ItemMatcher matcher = kitchen.matcher();
        return matcher.count(shelves.stream().flatMap(s -> Arrays.stream(s.slots())).toList());
    }

    /** Lo saca, de lo primero a lo último. */
    List<List<ItemStack>> take(List<Map<ItemRef, Integer>> chosen) {
        List<List<ItemStack>> out = new ArrayList<>();
        for (Map<ItemRef, Integer> batch : chosen) {
            List<ItemStack> taken = new ArrayList<>();
            batch.forEach((ref, amount) -> {
                int left = amount;
                for (Shelf shelf : shelves) {
                    ItemStack[] slots = shelf.slots();
                    for (int i = 0; i < slots.length && left > 0; i++) {
                        while (left > 0 && slots[i] != null && kitchen.matcher().matches(slots[i], ref)) {
                            int n = Math.min(Math.min(left, slots[i].getAmount()), slots[i].getMaxStackSize());
                            ItemStack some = copy(slots[i], n);
                            taken.add(shelf.cold() ? kitchen.items().chilled(some) : some);
                            slots[i] = n == slots[i].getAmount() ? null : copy(slots[i], slots[i].getAmount() - n);
                            left -= n;
                        }
                    }
                }
            });
            out.add(taken);
        }
        return out;
    }

    void commit() {
        shelves.forEach(shelf -> shelf.write().accept(shelf.slots()));
    }

    static ItemStack copy(ItemStack item, int amount) {
        ItemStack out = item.clone();
        out.setAmount(amount);
        return out;
    }
}
