package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.MenuSkin;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/traders/menus.py. */
public final class TradersMenus {

    private static final String MODULE = "traders";
    private static final String JAR_PACK = "rpgroll_traders:menus";

    static final String PREVIOUS = "previous";
    static final String NEXT = "next";
    static final String BOARD = "board";
    static final String ACCEPT = "accept";
    static final String DELIVER = "deliver";
    static final String ABANDON = "abandon";
    static final String TALK = "talk";
    static final String COUPON = "coupon";

    private TradersMenus() {
    }

    static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }

    /** Flechas de página y otros botones que no siempre salen: no van en el fondo, sino en un modelo del paquete. */
    static ItemStack arrow(ItemStack item, String model) {
        if (skin().drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin().pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(pack(configured, served)));
    }

    /** Sin el paquete el jugador vería «▯» y botones invisibles: {@code auto} se apaga si nadie lo sirve. */
    static String pack(String configured, boolean served) {
        String pack = configured == null ? "" : configured.trim();
        if (pack.equalsIgnoreCase("auto")) {
            return served ? JAR_PACK : "";
        }
        return pack;
    }
}
