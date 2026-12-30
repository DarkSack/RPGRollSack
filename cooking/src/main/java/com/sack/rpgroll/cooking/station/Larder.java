package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.common.block.ItemContainer;
import com.sack.rpgroll.cooking.item.ItemMatcher;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** De dónde se saca lo que se cocina: la mochila primero y, después, los almacenes de la cocina. Nada cambia hasta {@link #commit}. */
final class Larder {

    /** @param cold un refrigerador: lo que sale de él dura más */
    private record Shelf(ItemStack[] slots, Consumer<ItemStack[]> write, boolean cold) {
    }

    /** El almacén de otro plugin, con lo que enseñaba al mirarlo. */
    private record Outside(ItemContainer container, ItemStack[] had, ItemStack[] slots) {
    }

    /** Lo que salió de verdad de uno. */
    private record Out(ItemContainer container, ItemStack item) {
    }

    /** Lo que se lleva sacado de un intento a otro. No se devuelve entre medias: un cajón vacío olvida de qué era y ya no lo admite. */
    static final class Held {
        private final Set<Block> without = new HashSet<>();
        private final List<Out> out = new ArrayList<>();

        /** Lo que no se usó, a su almacén; lo que ya no admita, a quien lo pidió. */
        void giveBack(Player player) {
            for (Out some : out) {
                for (int left = some.item().getAmount(); left > 0; ) {
                    ItemStack stack = copy(some.item(), Math.min(left, some.item().getMaxStackSize()));
                    left -= stack.getAmount();
                    int in = some.container().insert(stack.clone(), false);
                    if (in < stack.getAmount()) {
                        player.getInventory().addItem(copy(stack, stack.getAmount() - in)).values()
                                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
                    }
                }
            }
            out.clear();
        }
    }

    private final Kitchen kitchen;
    private final Held held;
    private final List<Out> fresh = new ArrayList<>();
    private final List<Outside> outside = new ArrayList<>();
    private final List<Shelf> shelves = new ArrayList<>();

    /**
     * @param stored     lo que hacer con un almacén del que se sacó algo
     * @param containers los de otros plugins, como los muebles; van los últimos, y primero los de más huecos: un controlador antes que sus cajones
     * @param held       lo sacado en los intentos anteriores; es lo primero que se gasta
     */
    Larder(Kitchen kitchen, PlayerInventory inventory, List<Station> stores, Consumer<Station> stored, List<ItemContainer> containers, Held held) {
        this.kitchen = kitchen;
        this.held = held;
        shelves.add(new Shelf(held.out.stream().map(Out::item).toArray(ItemStack[]::new), left -> {
            for (int i = left.length - 1; i >= 0; i--) {
                if (left[i] == null) {
                    held.out.remove(i);
                } else {
                    held.out.set(i, new Out(held.out.get(i).container(), left[i]));
                }
            }
        }, false));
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
        containers.stream().filter(c -> !held.without.contains(c.anchor()))
                .sorted(Comparator.comparingInt(ItemContainer::slots).reversed()).forEach(this::add);
    }

    private void add(ItemContainer container) {
        ItemStack[] slots = new ItemStack[container.slots()];
        for (int i = 0; i < slots.length; i++) {
            int had = (int) Math.min(container.amount(i), Integer.MAX_VALUE / slots.length); // un cajón guarda más de una pila
            slots[i] = had <= 0 ? null : copy(container.item(i), had);
        }
        outside.add(new Outside(container, slots.clone(), slots));
        shelves.add(new Shelf(slots, now -> { }, false)); // se saca aparte, en commit
    }

    // shortcut: lo que enseñan dos almacenes a la vez cuenta doble en los menús; commit no lo entrega. Quitarlo pide que la Lib lo diga.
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

    /**
     * Lo retira de verdad.
     *
     * @return false si un almacén no dio lo que enseñaba, como un cajón ya vaciado por su controlador: hay que volver a
     *         mirar sin él, contando con lo que ya salió
     */
    boolean commit() {
        for (Outside o : outside) {
            for (int i = 0; i < o.slots().length; i++) {
                int wanted = o.had()[i] == null ? 0 : o.had()[i].getAmount() - (o.slots()[i] == null ? 0 : o.slots()[i].getAmount());
                int got = wanted == 0 ? 0 : o.container().take(i, wanted);
                if (got > 0) {
                    fresh.add(new Out(o.container(), copy(o.had()[i], got)));
                }
                if (got < wanted) {
                    held.out.addAll(fresh);
                    held.without.add(o.container().anchor());
                    return false;
                }
            }
        }
        shelves.forEach(shelf -> shelf.write().accept(shelf.slots()));
        return true;
    }

    static ItemStack copy(ItemStack item, int amount) {
        ItemStack out = item.clone();
        out.setAmount(amount);
        return out;
    }
}
