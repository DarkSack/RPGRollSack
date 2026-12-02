package com.sack.rpgroll.utilities.device;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.ToIntFunction;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Pilas falsas: un mock de ItemStack con cantidad y «tipo» guardados aparte (sin servidor no se puede crear uno real).
 * Lo que va antes de {@code #} es su {@code Material}: «IRON_INGOT#renamed» es hierro, pero no similar a «IRON_INGOT».
 */
public final class FakeStacks implements Stacks {
    private final Map<ItemStack, String> kind = new IdentityHashMap<>();
    /** Máximo de una pila según su «tipo». */
    public ToIntFunction<String> max = k -> 64;
    /** Lo que una prueba necesite de más en cada pila (su nombre, por ejemplo), según su «tipo». */
    public BiConsumer<String, ItemStack> setup = (k, s) -> { };

    public String kind(ItemStack s) { return kind.get(s); }

    public ItemStack of(String k, int amount) {
        // k es null si la pila viene de otro FakeStacks
        Material type = k == null ? null : Material.getMaterial(k.split("#")[0]);
        ItemStack s = mock(ItemStack.class);
        when(s.getAmount()).thenReturn(amount);
        when(s.getType()).thenReturn(type);
        kind.put(s, k);
        setup.accept(k, s);
        return s;
    }

    @Override public boolean empty(ItemStack s) { return s == null || s.getAmount() <= 0; }
    @Override public boolean similar(ItemStack a, ItemStack b) { return kind.get(a).equals(kind.get(b)); }
    @Override public int maxStack(ItemStack s) { return max.applyAsInt(kind.get(s)); }
    @Override public ItemStack withAmount(ItemStack s, int amount) { return of(kind.get(s), amount); }
    @Override public byte[] toBytes(ItemStack s) { return (kind.get(s) + ":" + s.getAmount()).getBytes(StandardCharsets.UTF_8); }
    @Override public ItemStack air() { return of("AIR", 0); }
    @Override public ItemStack fromBytes(byte[] b) {
        String[] p = new String(b, StandardCharsets.UTF_8).split(":");
        return of(p[0], Integer.parseInt(p[1]));
    }
}
