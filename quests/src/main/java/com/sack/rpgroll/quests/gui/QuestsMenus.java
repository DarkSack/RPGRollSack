package com.sack.rpgroll.quests.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/quests/menus.py. */
public final class QuestsMenus {

    private static final String MODULE = "quests";
    private static final String JAR_PACK = "rpgroll_quests:menus";

    private QuestsMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. */
    static Component title(String id, Component title) {
        return MenuSkin.get(MODULE).title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. Los que cambian de ítem no pasan por aquí. */
    static ItemStack button(ItemStack item) {
        return MenuSkin.get(MODULE).button(item);
    }

    /** Casilla sin nada: el cristal gris de siempre o, con fondo, un ítem invisible. */
    static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }
}
