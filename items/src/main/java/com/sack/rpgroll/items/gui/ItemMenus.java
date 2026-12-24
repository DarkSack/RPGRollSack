package com.sack.rpgroll.items.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados de Items: los fondos van en el jar (resourcepack/) y los genera tools/items/menus.py. */
public final class ItemMenus {

    private static final String MODULE = "items";
    private static final String JAR_PACK = "rpgroll_items:menus";

    private ItemMenus() {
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

    /** Un interruptor. */
    public static ItemStack lamp(ItemStack item, boolean on) {
        return drawn(item, on ? "on" : "off");
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }

    /** Un cristal que separa secciones: solo hace falta sin fondo. */
    public static ItemStack pane(Material glass, Component label) {
        return MenuSkin.get(MODULE).filler(new ItemBuilder(glass).setName(label).build());
    }

    /** La fila de controles. */
    public static ItemStack control() {
        return pane(Material.BLACK_STAINED_GLASS_PANE, Component.text(" "));
    }
}
