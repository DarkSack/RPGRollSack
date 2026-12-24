package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.gui.MenuSkin;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/cooking/menus.py. */
public final class CookingMenus {

    private static final String MODULE = "cooking";
    private static final String JAR_PACK = "rpgroll_cooking:menus";

    static final String PREVIOUS = "previous";
    static final String FOLLOWING = "next";

    private CookingMenus() {
    }

    static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }

    /** Lo que cambia no va en el fondo, sino en un modelo suelto del paquete: las flechas de página, las piezas de las barras… */
    static ItemStack model(ItemStack item, String model) {
        if (skin().drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin().pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }
}
