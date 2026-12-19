package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.MenuSkin;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/traders/menus.py. */
public final class TradersMenus {

    private static final String MODULE = "traders";
    private static final String JAR_PACK = "rpgroll_traders:menus";

    private TradersMenus() {
    }

    static MenuSkin skin() {
        return MenuSkin.get(MODULE);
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
