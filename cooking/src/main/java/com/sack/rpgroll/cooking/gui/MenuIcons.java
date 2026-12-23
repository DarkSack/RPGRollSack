package com.sack.rpgroll.cooking.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Iconos de los menús. */
public final class MenuIcons {

    private MenuIcons() {
    }

    private static Component plain(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    static ItemStack icon(Material material, Component name, List<Component> lore) {
        return named(ItemStack.of(material), name, lore);
    }

    /** {@code item} con otro nombre y otro lore. */
    static ItemStack named(ItemStack item, Component name, List<Component> lore) {
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(name));
        meta.lore(lore.stream().map(MenuIcons::plain).toList());
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }

    /** Añade líneas tras el lore que ya tenga. */
    static ItemStack withLore(ItemStack item, List<Component> lore) {
        ItemMeta meta = item.getItemMeta();
        List<Component> all = new ArrayList<>(meta.hasLore() ? meta.lore() : List.of());
        lore.stream().map(MenuIcons::plain).forEach(all::add);
        meta.lore(all);
        item.setItemMeta(meta);
        return item;
    }

    static ItemStack glow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.setEnchantmentGlintOverride(true);
        item.setItemMeta(meta);
        return item;
    }
}
