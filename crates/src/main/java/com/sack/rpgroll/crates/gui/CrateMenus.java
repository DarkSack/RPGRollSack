package com.sack.rpgroll.crates.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/crates/menus.py. */
public final class CrateMenus {

    public static final String MODULE = "crates";

    static final String PREVIOUS = "previous";
    static final String NEXT = "next";
    static final String ON = "on";
    static final String OFF = "off";

    private static final String JAR_PACK = "rpgroll_crates:menus";

    private CrateMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. */
    static Component title(String id, Component title) {
        return MenuSkin.get(MODULE).title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    static ItemStack button(ItemStack item) {
        return MenuSkin.get(MODULE).button(item);
    }

    /** Casilla sin nada: el cristal gris de siempre o, con fondo, un ítem invisible. */
    static ItemStack filler() {
        return filler(ItemBuilder.createFiller());
    }

    /** Lo mismo, con otro cristal para quien no tiene el fondo. */
    static ItemStack filler(ItemStack plain) {
        return MenuSkin.get(MODULE).filler(plain);
    }

    static ItemStack arrow(LangManager lang, boolean next) {
        return drawn(new ItemBuilder(Material.ARROW)
                .setName(lang.component(next ? "browser.next_page" : "browser.previous_page")).build(),
                next ? NEXT : PREVIOUS);
    }

    /** Lo que cambia con el menú abierto no puede ir en el fondo: con él, el ítem lleva este modelo del pack. */
    static ItemStack drawn(ItemStack item, String model) {
        MenuSkin skin = MenuSkin.get(MODULE);
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }
}
