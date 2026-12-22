package com.sack.rpgroll.traders.fakes;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.item.OwnItems;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;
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

    /** Un objeto propio de Traders, con su marca. */
    public static ItemStack own(Material type, String id, int amount) {
        ItemStack s = blank(type);
        s.getItemMeta().getPersistentDataContainer().set(OwnItems.ID, PersistentDataType.STRING, id);
        s.setAmount(amount);
        return s;
    }

    /** El papel de un encargo. */
    public static ItemStack paper(String contract) {
        ItemStack s = own(Material.PAPER, "contrato", 1);
        s.getItemMeta().getPersistentDataContainer().set(OwnItems.CONTRACT, PersistentDataType.STRING, contract);
        return s;
    }

    /** Uno recién hecho: guarda de verdad los datos que se le pongan. */
    public static ItemStack blank(Material type) {
        return marked(type, 1, new HashMap<>(), mock(ItemMeta.class));
    }

    /** Le cambia el meta por {@code meta}, sin perder sus datos. */
    public static void meta(ItemStack s, ItemMeta meta) {
        PersistentDataContainer pdc = s.getItemMeta().getPersistentDataContainer();
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(s.getItemMeta()).thenReturn(meta);
    }

    private static ItemStack marked(Material type, int amount, Map<NamespacedKey, String> data, ItemMeta meta) {
        ItemStack s = mock(ItemStack.class);
        AtomicInteger n = new AtomicInteger(amount);
        when(s.getType()).thenReturn(type);
        when(s.getAmount()).thenAnswer(i -> n.get());
        doAnswer(i -> {
            n.set(i.getArgument(0));
            return null;
        }).when(s).setAmount(anyInt());
        when(s.getMaxStackSize()).thenReturn(64);
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        doAnswer(i -> data.put(i.getArgument(0), i.getArgument(2))).when(pdc).set(any(), any(), any());
        when(pdc.get(any(), any())).thenAnswer(i -> data.get(i.<NamespacedKey>getArgument(0)));
        when(pdc.isEmpty()).thenAnswer(i -> data.isEmpty());
        when(meta.getPersistentDataContainer()).thenReturn(pdc);
        when(s.hasItemMeta()).thenReturn(true);
        when(s.getItemMeta()).thenReturn(meta);
        when(s.toString()).thenAnswer(i -> "traders:" + data.get(OwnItems.ID) + "x" + n.get());
        when(s.clone()).thenAnswer(i -> marked(type, n.get(), new HashMap<>(data), s.getItemMeta()));
        when(s.isSimilar(any())).thenAnswer(i -> i.getArgument(0) != null && describe(i.getArgument(0)).replaceFirst("x\\d+$", "")
                .equals("traders:" + data.get(OwnItems.ID)));
        return s;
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
