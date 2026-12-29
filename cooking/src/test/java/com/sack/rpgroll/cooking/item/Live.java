package com.sack.rpgroll.cooking.item;

import com.sack.rpgroll.cooking.model.ItemRef;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Ítems y mochilas simulados que se comportan: cantidades, copias, apilar y huecos llenos. */
public final class Live {

    private static final Map<ItemStack, ItemRef> REFS = new WeakHashMap<>();

    private Live() {
    }

    public static ItemStack stack(ItemRef ref, int amount) {
        ItemStack item = ref.isOwn() ? Stacks.own(ref.id(), amount)
                : Stacks.plain(Material.valueOf(ref.id().toUpperCase(Locale.ROOT)), amount);
        int[] now = {amount};
        when(item.getAmount()).thenAnswer(i -> now[0]);
        org.mockito.Mockito.doAnswer(i -> now[0] = i.getArgument(0)).when(item).setAmount(anyInt());
        when(item.clone()).thenAnswer(i -> stack(ref, now[0]));
        when(item.getMaxStackSize()).thenReturn(ref.id().startsWith("knife") || ref.id().endsWith("bucket") ? 1 : 64);
        when(item.isSimilar(any())).thenAnswer(i -> ref.equals(REFS.get(i.<ItemStack>getArgument(0))));
        when(item.effectiveName()).thenReturn(net.kyori.adventure.text.Component.text(ref.id()));
        when(item.toString()).thenAnswer(i -> now[0] + " " + ref.id());
        REFS.put(item, ref);
        return item;
    }

    public static Optional<ItemStack> create(ItemRef ref, int amount) {
        return Optional.of(stack(ref, amount));
    }

    public static ItemRef ref(ItemStack item) {
        return REFS.get(item);
    }

    /** Una mochila con esos huecos. */
    public static PlayerInventory inventory(ItemStack... slots) {
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getStorageContents()).thenAnswer(i -> slots.clone());
        org.mockito.Mockito.doAnswer(i -> {
            ItemStack[] now = i.getArgument(0);
            System.arraycopy(now, 0, slots, 0, slots.length);
            return null;
        }).when(inventory).setStorageContents(any());
        when(inventory.firstEmpty()).thenAnswer(i -> java.util.Arrays.asList(slots).indexOf(null));
        when(inventory.getItem(anyInt())).thenAnswer(i -> slots[i.<Integer>getArgument(0)]);
        org.mockito.Mockito.doAnswer(i -> slots[i.<Integer>getArgument(0)] = i.getArgument(1)).when(inventory)
                .setItem(anyInt(), any());
        when(inventory.addItem(any(ItemStack[].class))).thenAnswer(call -> {
            ItemStack item = ((ItemStack) call.getArguments()[0]).clone();
            int left = item.getAmount();
            for (boolean empty : new boolean[]{false, true}) {
                for (int s = 0; s < slots.length && left > 0; s++) {
                    if (empty != (slots[s] == null) || slots[s] != null && !slots[s].isSimilar(item)) {
                        continue;
                    }
                    int had = slots[s] == null ? 0 : slots[s].getAmount();
                    int n = Math.min(left, item.getMaxStackSize() - had);
                    if (n > 0) {
                        slots[s] = stack(ref(item), had + n);
                        left -= n;
                    }
                }
            }
            HashMap<Integer, ItemStack> rest = new HashMap<>();
            if (left > 0) {
                rest.put(0, stack(ref(item), left));
            }
            return rest;
        });
        return inventory;
    }

    public static Map<ItemRef, Integer> count(ItemStack... items) {
        Map<ItemRef, Integer> out = new HashMap<>();
        for (ItemStack item : items) {
            if (item != null) {
                out.merge(ref(item), item.getAmount(), Integer::sum);
            }
        }
        return out;
    }
}
