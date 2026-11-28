package com.sack.rpgroll.utilities.device;

import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pilas falsas: un mock de ItemStack con cantidad y «tipo» guardados aparte (sin servidor no se puede crear uno real). */
public final class FakeStacks implements Stacks {
    private final Map<ItemStack, String> kind = new IdentityHashMap<>();

    public ItemStack of(String k, int amount) {
        ItemStack s = mock(ItemStack.class);
        when(s.getAmount()).thenReturn(amount);
        kind.put(s, k);
        return s;
    }

    @Override public boolean empty(ItemStack s) { return s == null || s.getAmount() <= 0; }
    @Override public boolean similar(ItemStack a, ItemStack b) { return kind.get(a).equals(kind.get(b)); }
    @Override public int maxStack(ItemStack s) { return 64; }
    @Override public ItemStack withAmount(ItemStack s, int amount) { return of(kind.get(s), amount); }
    @Override public byte[] toBytes(ItemStack s) { return (kind.get(s) + ":" + s.getAmount()).getBytes(StandardCharsets.UTF_8); }
    @Override public ItemStack air() { return of("AIR", 0); }
    @Override public ItemStack fromBytes(byte[] b) {
        String[] p = new String(b, StandardCharsets.UTF_8).split(":");
        return of(p[0], Integer.parseInt(p[1]));
    }
}
