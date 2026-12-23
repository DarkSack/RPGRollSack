package com.sack.rpgroll.seasons.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/seasons/menus.py. */
public final class SeasonsMenus {

    private static final String MODULE = "seasons";
    private static final String JAR_PACK = "rpgroll_seasons:menus";

    private SeasonsMenus() {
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

    /** La descripción, o «(sin descripción)», y cómo vaciarla. */
    static List<Component> descriptionLore(LangManager lang, String description) {
        List<Component> lore = new ArrayList<>(ItemBuilder.toLoreLines(
                description.isBlank() ? lang.raw("gui.common.no_description") : description));
        lore.add(lang.component("gui.common.clear_hint"));
        return lore;
    }
}
