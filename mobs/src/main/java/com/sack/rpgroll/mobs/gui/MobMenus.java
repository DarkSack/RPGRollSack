package com.sack.rpgroll.mobs.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados de Mobs: los fondos van en el jar (resourcepack/) y los genera tools/mobs/menus.py. */
public final class MobMenus {

    private static final String MODULE = "mobs";
    private static final String JAR_PACK = "rpgroll_mobs:menus";

    /** El de /altares tuvo su propia clave en la 1.8.0: quien la tenga escrita la conserva. */
    private static final String ALTARS = "mobs-altars";

    private MobMenus() {
    }

    /**
     * {@code configured} es {@code menus.pack}; {@code altars}, {@code menus.altars-pack} o lo mismo; {@code served}, si
     * SackResourcePack registró el pack del jar.
     */
    public static void register(String configured, String altars, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
        MenuSkin.register(ALTARS, MenuSkin.of(altars, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. */
    public static Component title(String id, Component title) {
        return MenuSkin.get(MODULE).title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    public static ItemStack button(ItemStack item) {
        return MenuSkin.get(MODULE).button(item);
    }

    /** Lo que no siempre está, o cambia con el menú abierto: con el fondo, el ítem lleva este modelo del pack. */
    public static ItemStack drawn(ItemStack item, String model) {
        return drawn(MenuSkin.get(MODULE), item, model);
    }

    /** Un interruptor: su dibujo con la luz verde o la roja. */
    public static ItemStack lamp(ItemStack item, String model, boolean on) {
        return drawn(item, model + (on ? "_on" : "_off"));
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }

    public static MenuSkin altars() {
        return MenuSkin.get(ALTARS);
    }

    public static ItemStack altarsFiller() {
        return altars().filler(ItemBuilder.createFiller());
    }

    /** Las flechas no siempre salen: no van en el fondo, sino en un modelo del paquete. */
    public static ItemStack altarsArrow(ItemStack arrow, String model) {
        return drawn(altars(), arrow, model);
    }

    private static ItemStack drawn(MenuSkin skin, ItemStack item, String model) {
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }
}
