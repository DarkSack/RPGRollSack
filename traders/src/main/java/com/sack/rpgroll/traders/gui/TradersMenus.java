package com.sack.rpgroll.traders.gui;

import com.sack.rpgroll.gui.MenuSkin;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Optional;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/traders/menus.py. */
public final class TradersMenus {

    private static final String MODULE = "traders";
    private static final String JAR_PACK = "rpgroll_traders:menus";

    static final String PREVIOUS = "previous";
    static final String NEXT = "next";
    static final String BOARD = "board";
    static final String ACCEPT = "accept";
    static final String DELIVER = "deliver";
    static final String ABANDON = "abandon";
    static final String TALK = "talk";
    static final String COUPON = "coupon";
    static final String CHEST = "stall_chest";

    private TradersMenus() {
    }

    static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }

    /** Flechas de página y otros botones que no siempre salen: no van en el fondo, sino en un modelo del paquete. */
    static ItemStack arrow(ItemStack item, String model) {
        if (skin().drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin().pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * El título del cofre comercial con su fondo, o vacío si {@code player} no lo vería.
     * shortcut: mira si aceptó un paquete, no si ya trae este fondo; InventoryGUI sí lo mira, pero la Lib no lo ofrece.
     * Entre poner el jar y /srp publish se ve «▯» delante del nombre. Cambiarlo cuando la Lib lo haga público.
     */
    public static Optional<Component> chestTitle(Player player, TradersServices s, String name) {
        return skin().drawn() && (!skin().jar() || player.hasResourcePack())
                ? Optional.of(skin().title(CHEST, s.lang().component("stall.title", "name", MenuIcons.plainName(name))))
                : Optional.empty();
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }
}
