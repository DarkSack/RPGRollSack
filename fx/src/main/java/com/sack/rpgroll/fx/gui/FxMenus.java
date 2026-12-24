package com.sack.rpgroll.fx.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/fx/menus.py. */
public final class FxMenus {

    static final String PREVIOUS = "previous";
    static final String NEXT = "next";

    private static final String MODULE = "fx";
    private static final String JAR_PACK = "rpgroll_fx:menus";

    private FxMenus() {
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
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }

    /** Flecha de página. No siempre sale, así que no puede ir en el fondo: con él, el ítem lleva su modelo del pack. */
    static ItemStack arrow(LangManager lang, boolean next) {
        ItemStack item = new ItemBuilder(Material.ARROW)
                .setName(lang.component(next ? "browser.next_page" : "browser.previous_page")).build();
        MenuSkin skin = MenuSkin.get(MODULE);
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + (next ? NEXT : PREVIOUS)));
            item.setItemMeta(meta);
        }
        return item;
    }
}
