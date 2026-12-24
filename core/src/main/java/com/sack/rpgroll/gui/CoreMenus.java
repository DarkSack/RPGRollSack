package com.sack.rpgroll.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Menús dibujados del core: los fondos van en el jar (resourcepack/) y los genera tools/core/menus.py. */
public final class CoreMenus {

    private static final String MODULE = "core";
    private static final String JAR_PACK = "rpgroll_core:menus";

    private CoreMenus() {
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

    /** Un botón que no siempre está no puede ir en el fondo: con él, el ítem lleva este modelo del pack. */
    public static ItemStack drawn(ItemStack item, String model) {
        MenuSkin skin = MenuSkin.get(MODULE);
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** El texto que se edita, y cómo vaciarlo. */
    public static List<Component> clearable(LangManager lang, String text) {
        List<Component> lore = new ArrayList<>(ItemBuilder.toLoreLines(text));
        lore.add(lang.component("chat_prompt_manager.clear_hint"));
        return lore;
    }

    /** Relleno de los menús del core: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }
}
