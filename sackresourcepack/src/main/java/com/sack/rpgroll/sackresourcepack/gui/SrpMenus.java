package com.sack.rpgroll.sackresourcepack.gui;

import com.sack.rpgroll.sackresourcepack.gui.util.ItemBuilder;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Locale;

/**
 * Los fondos dibujados de los menús, que van en el jar (resourcepack/) y genera tools/sackresourcepack/menus.py. Versión
 * mínima del {@code MenuSkin} de RPGRoll-Lib, porque este plugin no depende de ella.
 *
 * @param pack prefijo de las fuentes y los modelos, o vacío para los menús de cofre de siempre
 */
public record SrpMenus(String pack) {

    static final String PREVIOUS = "previous";
    static final String NEXT = "next";
    static final String ON = "on";
    static final String OFF = "off";

    private static final String INVISIBLE = "invisible";
    private static final String JAR_PACK = "sackresourcepack:menus";

    /** {@code configured} es {@code menus.pack}; {@code loaded}, si el jugador tiene cargado el paquete con los fondos. */
    public static SrpMenus of(String configured, boolean loaded) {
        String pack = configured == null ? "" : configured.trim().toLowerCase(Locale.ROOT);
        if (pack.equals("auto")) {
            pack = loaded ? JAR_PACK : "";
        }
        return new SrpMenus(Key.parseable(pack) ? pack : "");
    }

    private boolean drawn() {
        return !pack.isEmpty();
    }

    /** El título con el fondo {@code id} detrás. La placa es oscura: un título sin color va en dorado. */
    Component title(String id, Component title) {
        if (!drawn()) {
            return title;
        }
        Component background = Component.text("\uf801\ue000\uf802", NamedTextColor.WHITE).font(Key.key(pack + "/" + id));
        return Component.empty().append(background).append(title.colorIfAbsent(NamedTextColor.GOLD));
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    ItemStack button(ItemStack item) {
        return model(item, INVISIBLE);
    }

    /** Ítem que cambia con el menú abierto y no puede ir en el fondo: con él, lleva el modelo {@code name} del pack. */
    ItemStack model(ItemStack item, String name) {
        return drawn() ? ItemBuilder.withModel(item, NamespacedKey.fromString(pack + "/" + name)) : item;
    }

    ItemStack filler() {
        ItemStack item = button(ItemBuilder.filler());
        if (drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setHideTooltip(true);
            item.setItemMeta(meta);
        }
        return item;
    }
}
