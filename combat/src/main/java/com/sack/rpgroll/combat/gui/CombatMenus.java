package com.sack.rpgroll.combat.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/** Menús dibujados del módulo: los fondos y los iconos van en el jar (resourcepack/) y los genera tools/combat/menus.py. */
public final class CombatMenus {

    private static final String MODULE = "combat";
    private static final String JAR_PACK = "rpgroll_combat:menus";

    private CombatMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. */
    static Component title(String id, Component title) {
        return skin().title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. Los que cambian de ítem no pasan por aquí. */
    static ItemStack button(ItemStack item) {
        return skin().button(item);
    }

    /** Casilla sin nada: el cristal gris de siempre o, con fondo, un ítem invisible. */
    static ItemStack filler() {
        return skin().filler(ItemBuilder.createFiller());
    }

    /** Lo que cambia con el jugador (nodos, candados, flechas): un modelo del paquete, o el material sin él. */
    static ItemStack model(ItemStack item, String model) {
        if (skin().drawn()) {
            item.editMeta(meta -> meta.setItemModel(NamespacedKey.fromString(skin().pack() + "/" + model)));
        }
        return item;
    }

    private static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }
}
