package com.sack.rpgroll.magic.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.magic.item.MagicItemFactory;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.inventory.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/magic/menus.py. */
public final class MagicMenus {

    private static final String MODULE = "magic";
    private static final String JAR_PACK = "rpgroll_magic:menus";

    private MagicMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. Dorado si no trae color: la barra del título es oscura. */
    static Component title(String id, Component title) {
        return MenuSkin.get(MODULE).title(id, title.colorIfAbsent(NamedTextColor.GOLD));
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    static ItemStack button(ItemStack item) {
        return MenuSkin.get(MODULE).button(item);
    }

    /** La descripción que se edita, y cómo vaciarla. */
    static List<Component> descriptionLore(LangManager lang, String description) {
        List<Component> lore = new ArrayList<>(MagicItemFactory.description(
                description.isBlank() ? lang.raw("gui.common.no_description") : description));
        lore.add(lang.component("gui.common.clear_hint"));
        return lore;
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }
}
