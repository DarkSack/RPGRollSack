package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados de Ranching: los fondos van en el jar (resourcepack/) y los genera tools/ranching/menus.py. */
public final class RanchMenus {

    private static final String MODULE = "ranching";
    private static final String JAR_PACK = "rpgroll_ranching:menus";

    private RanchMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. */
    public static Component title(String id, Component title) {
        return MenuSkin.get(MODULE).title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    public static ItemStack button(ItemStack item) {
        return MenuSkin.get(MODULE).button(item);
    }

    /** Lo que no siempre está, o cambia con el menú abierto: con el fondo, el ítem lleva este modelo del pack. */
    public static ItemStack drawn(ItemStack item, String model) {
        MenuSkin skin = MenuSkin.get(MODULE);
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }
}
