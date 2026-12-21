package com.sack.rpgroll.dungeons.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/dungeons/menus.py. */
public final class DungeonsMenus {

    private static final String MODULE = "dungeons";
    private static final String JAR_PACK = "rpgroll_dungeons:menus";

    static final String PREVIOUS = "previous";
    static final String NEXT = "next";

    private DungeonsMenus() {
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

    static boolean drawn() {
        return skin().drawn();
    }

    /** El título con el fondo {@code id} detrás. */
    public static Component title(String id, Component title) {
        return skin().title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. Los que cambian de ítem no pasan por aquí. */
    public static ItemStack button(ItemStack item) {
        return skin().button(item);
    }

    /** Casilla sin nada: el cristal gris de siempre o, con fondo, un ítem invisible. */
    public static ItemStack filler() {
        return skin().filler(ItemBuilder.createFiller());
    }

    /** Flechas de página: no siempre salen, así que no van en el fondo, sino en un modelo del paquete. */
    static ItemStack arrow(ItemStack item, String model) {
        if (drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin().pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }
}
