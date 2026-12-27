package com.sack.rpgroll.furniture.storage;

import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Pilas e inventarios sin servidor: solo tipo y cantidad. */
final class FakeItems {

    /** Lo escrito: los bytes son el número de copia. */
    private final List<ItemStack[]> saved = new ArrayList<>();

    final StorageService.Codec codec = new StorageService.Codec() {
        @Override public byte[] encode(List<ItemStack> items) {
            saved.add(items.stream().map(s -> s.isEmpty() ? null : of(s.getType(), s.getAmount())).toArray(ItemStack[]::new));
            return new byte[] {(byte) (saved.size() - 1)};
        }

        @Override public ItemStack[] decode(byte[] bytes) {
            ItemStack[] there = saved.get(bytes[0]);
            ItemStack[] out = new ItemStack[there.length];
            for (int i = 0; i < out.length; i++) out[i] = there[i] == null ? null : of(there[i].getType(), there[i].getAmount());
            return out;
        }

        @Override public ItemStack empty() {
            return of(Material.AIR, 0);
        }
    };

    ItemStack of(Material type, int amount) {
        int[] n = {amount};
        ItemStack s = mock(ItemStack.class);
        when(s.getType()).thenReturn(type);
        when(s.getAmount()).thenAnswer(i -> n[0]);
        doAnswer(i -> n[0] = i.getArgument(0)).when(s).setAmount(anyInt());
        when(s.isEmpty()).thenAnswer(i -> n[0] <= 0);
        when(s.getMaxStackSize()).thenReturn(64);
        when(s.isSimilar(any())).thenAnswer(i -> i.getArgument(0) != null && ((ItemStack) i.getArgument(0)).getType() == type);
        when(s.asQuantity(anyInt())).thenAnswer(i -> of(type, i.getArgument(0)));
        when(s.asOne()).thenAnswer(i -> of(type, 1));
        return s;
    }

    Inventory inventory(InventoryHolder holder, int size, List<HumanEntity> viewers) {
        ItemStack[] slots = new ItemStack[size];
        Inventory inv = mock(Inventory.class);
        when(inv.getSize()).thenReturn(size);
        when(inv.getHolder(anyBoolean())).thenReturn(holder);
        when(inv.getViewers()).thenReturn(viewers);
        when(inv.getItem(anyInt())).thenAnswer(i -> slots[i.<Integer>getArgument(0)]);
        when(inv.getContents()).thenAnswer(i -> slots.clone());
        doAnswer(i -> slots[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inv).setItem(anyInt(), any());
        when(inv.addItem(any(ItemStack[].class))).thenAnswer(i -> {
            Map<Integer, ItemStack> rest = new HashMap<>();
            ItemStack add = i.getArgument(0);
            int left = add.getAmount();
            for (int k = 0; k < size && left > 0; k++) {
                int has = slots[k] == null || slots[k].isEmpty() ? 0 : slots[k].getAmount();
                if (has > 0 && !slots[k].isSimilar(add)) continue;
                int in = Math.min(left, 64 - has);
                if (in > 0) slots[k] = of(add.getType(), has + in);
                left -= in;
            }
            if (left > 0) rest.put(0, of(add.getType(), left));
            return rest;
        });
        return inv;
    }
}
