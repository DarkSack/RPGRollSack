package com.sack.rpgroll.traps.item;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * El ítem de una trampa colocable por jugadores. Lleva el id y las cargas en su PDC
 * ({@code rpgroll_traps:trap_id} / {@code rpgroll_traps:charges}); las cargas -1 son infinitas.
 */
public final class TrapItem {

    public static final String NAMESPACE = "rpgroll_traps";

    private static final NamespacedKey ID_KEY = new NamespacedKey(NAMESPACE, "trap_id");
    private static final NamespacedKey CHARGES_KEY = new NamespacedKey(NAMESPACE, "charges");

    private TrapItem() {
    }

    public static ItemStack create(Plugin plugin, TrapDefinition def, LangManager lang, int charges, int amount) {

        Material material = TrapItemConfig.of(def.id()).map(TrapItemConfig::block)
                .orElse(TrapItemConfig.none().block());

        ItemStack item = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();

        meta.displayName(ComponentUtils.parse(TrapTexts.name(lang, def)).decoration(TextDecoration.ITALIC, false));

        List<Component> lore = new ArrayList<>();
        for (String line : TrapTexts.lore(lang, def)) {
            lore.add(ComponentUtils.parse(line).decoration(TextDecoration.ITALIC, false));
        }
        lore.add(ComponentUtils.parse(charges < 0
                ? lang.raw("item.charges_infinite")
                : lang.raw("item.charges", "charges", charges)).decoration(TextDecoration.ITALIC, false));
        lore.add(ComponentUtils.parse(lang.raw("item.lore_place")).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);

        meta.getPersistentDataContainer().set(ID_KEY, PersistentDataType.STRING, def.id());
        meta.getPersistentDataContainer().set(CHARGES_KEY, PersistentDataType.INTEGER, charges);

        item.setItemMeta(meta);
        return ItemModels.apply(item, "trap", def.id());
    }

    /** El id de trampa que lleva el ítem, o null si no es uno. */
    public static String trapIdOf(Plugin plugin, ItemStack item) {

        if (item == null || !item.hasItemMeta()) {
            return null;
        }

        return item.getItemMeta().getPersistentDataContainer().get(ID_KEY, PersistentDataType.STRING);
    }

    /** Cargas del ítem; -1 = infinitas (también si falta la marca). */
    public static int chargesOf(Plugin plugin, ItemStack item) {

        if (item == null || !item.hasItemMeta()) {
            return -1;
        }

        Integer charges = item.getItemMeta().getPersistentDataContainer().get(CHARGES_KEY, PersistentDataType.INTEGER);
        return charges == null ? -1 : charges;
    }
}
