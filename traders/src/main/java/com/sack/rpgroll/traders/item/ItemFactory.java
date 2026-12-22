package com.sack.rpgroll.traders.item;

import com.sack.rpgroll.common.quick.Things;
import com.sack.rpgroll.traders.model.ItemRef;
import com.sack.rpgroll.traders.model.ItemStackDef;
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

    /**
     * Lo que da un intercambio, una lista por cada una de las {@code times} veces. Cada vez se crea de nuevo: un ítem con
     * estadísticas al azar no puede salir copiado del primero.
     */
    public Optional<List<List<ItemStack>>> each(List<ItemStackDef> result, int times) {
        List<List<ItemStack>> out = new ArrayList<>();
        for (int i = 0; i < times; i++) {
            List<ItemStack> one = new ArrayList<>();
            for (ItemStackDef r : result) {
                Optional<List<ItemStack>> stacks = stacks(r.ref(), r.amount());
                if (stacks.isEmpty()) {
                    return Optional.empty();
                }
                one.addAll(stacks.get());
            }
            out.add(one);
        }
        return Optional.of(out);
    }

    /** Todo junto en las menos pilas posibles, sin tocar las de {@code each}. */
    public static List<ItemStack> merged(List<List<ItemStack>> each) {
        List<ItemStack> out = new ArrayList<>();
        for (List<ItemStack> one : each) {
            for (ItemStack stack : one) {
                int left = stack.getAmount();
                int max = Math.max(1, stack.getMaxStackSize());
                for (int i = 0; i < out.size() && left > 0; i++) {
                    ItemStack o = out.get(i);
                    if (o.getAmount() < max && o.isSimilar(stack)) {
                        int n = Math.min(left, max - o.getAmount());
                        o.setAmount(o.getAmount() + n);
                        left -= n;
                    }
                }
                if (left > 0) {
                    ItemStack rest = stack.clone();
                    rest.setAmount(left);
                    out.add(rest);
                }
            }
        }
        return out;
    }
}
