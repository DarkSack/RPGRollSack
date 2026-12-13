package com.sack.rpgroll.traders.fakes;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.concurrent.atomic.AtomicInteger;

/** ItemStack simulados con cantidad de verdad (setAmount cambia getAmount) y clone que copia. */
public final class Stacks {

    private Stacks() {
    }

    /** Un ítem vanilla limpio. */
    public static ItemStack plain(Material type, int amount) {
        return build(type, amount, null, null);
    }

    /** Un ítem vanilla con nombre puesto. */
    public static ItemStack renamed(Material type, int amount) {
        return build(type, amount, "renamed", null);
    }

    /** Un ítem de RPGRoll-Items (marca rpgroll-items:item-id) hecho sobre {@code type}. */
    public static ItemStack rpgItem(Material type, String itemId, int amount) {
        return build(type, amount, null, itemId);
    }

    private static ItemStack build(Material type, int amount, String flavour, String itemId) {
        ItemStack s = mock(ItemStack.class);
        AtomicInteger n = new AtomicInteger(amount);
        when(s.getType()).thenReturn(type);
        when(s.getAmount()).thenAnswer(i -> n.get());
        doAnswer(i -> {
            n.set(i.getArgument(0));
            return null;
        }).when(s).setAmount(anyInt());
        // Material.getMaxStackSize() pide el Registry del servidor: una tabla mínima basta.
        when(s.getMaxStackSize()).thenReturn(type.name().endsWith("_PICKAXE") ? 1 : 64);
        boolean hasMeta = flavour != null || itemId != null;
        when(s.hasItemMeta()).thenReturn(hasMeta);
        if (hasMeta) {
            ItemMeta meta = mock(ItemMeta.class);
            PersistentDataContainer pdc = mock(PersistentDataContainer.class);
            when(meta.getPersistentDataContainer()).thenReturn(pdc);
            when(meta.hasDisplayName()).thenReturn(flavour != null);
            when(pdc.isEmpty()).thenReturn(itemId == null);
            when(pdc.get(new NamespacedKey("rpgroll-items", "item-id"), PersistentDataType.STRING)).thenReturn(itemId);
            when(s.getItemMeta()).thenReturn(meta);
        }
        String kind = type + "|" + flavour + "|" + itemId;
        when(s.toString()).thenReturn(kind + "x" + amount);
        when(s.clone()).thenAnswer(i -> build(type, n.get(), flavour, itemId));
        when(s.isSimilar(any())).thenAnswer(i -> {
            ItemStack o = i.getArgument(0);
            return o != null && o.toString().startsWith(kind + "x");
        });
        return s;
    }

    /** Material, cantidad y variante, para comparar en las pruebas. */
    public static String describe(ItemStack s) {
        return s == null ? "-" : s.toString().replaceFirst("x\\d+$", "") + "x" + s.getAmount();
    }
}
