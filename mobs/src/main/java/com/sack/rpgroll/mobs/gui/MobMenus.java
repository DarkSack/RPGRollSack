package com.sack.rpgroll.mobs.gui;

import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import org.bukkit.inventory.ItemStack;

/**
 * Menús dibujados de Mobs: el skin que registra el plugin con {@code menus.pack} de config.yml
 * (vacío de fábrica = menús de cofre normales).
 */
public final class MobMenus {

    public static final String MODULE = "mobs";

    /** El menú de altares lleva su fondo en el jar, aparte de {@code menus.pack}, que es de los demás. */
    private static final String ALTARS = "mobs-altars";
    private static final String JAR_PACK = "rpgroll_mobs:menus";

    /** {@code configured} es {@code menus.altars-pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void registerAltars(String configured, boolean served) {
        MenuSkin.register(ALTARS, MenuSkin.of(configured, JAR_PACK, served));
    }

    public static MenuSkin altars() {
        return MenuSkin.get(ALTARS);
    }

    public static ItemStack altarsFiller() {
        return altars().filler(ItemBuilder.createFiller());
    }

    /** Las flechas no siempre salen: no van en el fondo, sino en un modelo del paquete. */
    public static ItemStack altarsArrow(ItemStack arrow, String model) {
        if (altars().drawn()) {
            var meta = arrow.getItemMeta();
            meta.setItemModel(org.bukkit.NamespacedKey.fromString(altars().pack() + "/" + model));
            arrow.setItemMeta(meta);
        }
        return arrow;
    }

    private MobMenus() {
    }

    public static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return skin().filler(ItemBuilder.createFiller());
    }
}
