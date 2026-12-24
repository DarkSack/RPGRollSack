package com.sack.rpgroll.enchantments.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Menús de administrador dibujados: los fondos van en el jar (resourcepack/) y los genera tools/enchantments/menus.py.
 * Las estaciones no pasan por aquí: su fondo es {@code menu-background} en config.yml.
 */
public final class EnchantMenus {

    static final String PREVIOUS = "previous";
    static final String NEXT = "next";

    private static final String MODULE = "enchantments";
    private static final String JAR_PACK = "rpgroll_enchantments:menus";

    private EnchantMenus() {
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

    /** Botón que pasa página dentro de una fila del editor. */
    static ItemStack arrow(Component name) {
        return model(new ItemBuilder(Material.ARROW).setName(name).build(), NEXT);
    }

    /** Flecha de página. No siempre sale, así que no puede ir en el fondo: con él, el ítem lleva su modelo del pack. */
    static ItemStack arrow(LangManager lang, boolean next) {
        return model(new ItemBuilder(Material.ARROW)
                .setName(lang.component(next ? "station.super.next" : "station.super.prev")).build(), next ? NEXT : PREVIOUS);
    }

    private static ItemStack model(ItemStack item, String id) {
        MenuSkin skin = MenuSkin.get(MODULE);
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + id));
            item.setItemMeta(meta);
        }
        return item;
    }
}
