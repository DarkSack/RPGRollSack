package com.sack.rpgroll.fishing.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.NamespacedKey;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/fishing/menus.py. */
public final class FishingMenus {

    private static final String MODULE = "fishing";
    private static final String JAR_PACK = "rpgroll_fishing:menus";

    private FishingMenus() {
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

    /** Un interruptor: el modelo {@code name} del pack, encendido o apagado, porque cambia con el menú abierto. */
    static ItemStack lamp(ItemStack item, String name, boolean on) {
        MenuSkin skin = MenuSkin.get(MODULE);
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + name + (on ? "_on" : "_off")));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** La descripción que se edita, y cómo vaciarla. */
    static List<Component> descriptionLore(LangManager lang, String description) {
        List<Component> lore = new ArrayList<>(ItemBuilder.toLoreLines(
                description.isBlank() ? lang.raw("gui.common.no_description") : description));
        lore.add(lang.component("gui.common.clear_hint"));
        return lore;
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }
}
