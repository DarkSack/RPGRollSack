package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.traders.model.ItemRef;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/** Crea ítems a partir de {@code tipo:id} con el registro Things de la Lib (vanilla incluido). */
public final class ItemFactory {

    private final BiFunction<ItemRef, Integer, Optional<ItemStack>> creator;

    public ItemFactory() {
        this((ref, amount) -> Things.resolve(Things.sources(Things.Give.class), ref.toString())
                .flatMap(m -> ((Things.Give) m.source()).create(m.id()))
                .map(stack -> {
                    stack.setAmount(amount);
                    return stack;
                }));
    }

    public ItemFactory(BiFunction<ItemRef, Integer, Optional<ItemStack>> creator) {
        this.creator = creator;
    }

    /** Una pila nueva de {@code amount}; vacío si el tipo o el id no existen (o su módulo no está). */
    public Optional<ItemStack> create(ItemRef ref, int amount) {
        try {
            return creator.apply(ref, amount);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** {@code amount} unidades partidas en pilas que respetan el máximo del ítem. */
    public Optional<List<ItemStack>> stacks(ItemRef ref, int amount) {
        Optional<ItemStack> sample = create(ref, 1);
        if (sample.isEmpty()) {
            return Optional.empty();
        }
        int max = Math.max(1, sample.get().getMaxStackSize());
        List<ItemStack> out = new ArrayList<>();
        for (int left = amount; left > 0; left -= max) {
            ItemStack s = sample.get().clone();
            s.setAmount(Math.min(max, left));
            out.add(s);
        }
        return Optional.of(out);
    }
}
