package com.sack.rpgroll.worldforge.gui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;

/**
 * Drawn menus: the backgrounds and button icons travel in the jar (resourcepack/, made by tools/worldforge/menus.py)
 * and SackResourcePack serves them. The ecosystem's MenuSkin lives in RPGRoll-Lib, which does not load on Folia.
 *
 * @param pack prefix of the pack ({@code rpgroll_worldforge:menus}), or empty for plain chest menus
 */
record MenuArt(String pack) {

    static final String JAR_PACK = "rpgroll_worldforge:menus";
    /** To the left edge of the menu, the background, and back to where the title goes. */
    private static final String GLYPHS = "\uF801\uE000\uF802";

    /** Without the pack the player would see "▯" and missing models, so {@code auto} is off when nobody serves it. */
    static MenuArt of(String configured, boolean served) {
        String pack = configured == null ? "" : configured.trim().toLowerCase(Locale.ROOT);
        if (pack.equals("auto")) {
            pack = served ? JAR_PACK : "";
        }
        return new MenuArt(!pack.isEmpty() && Key.parseable(pack) ? pack : "");
    }

    /** The drawn title plate is dark: the title goes in a lighter tone than on a plain chest. */
    Component title(String id, Component title) {
        return pack.isEmpty() ? title : Component.empty()
                .append(Component.text(GLYPHS, NamedTextColor.WHITE).font(Key.key(pack + "/" + id)))
                .append(title.color(NamedTextColor.AQUA));
    }

    void icon(ItemStack stack, String icon) {
        if (pack.isEmpty()) {
            return;
        }
        ItemMeta meta = stack.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString(pack + "/" + icon));
        stack.setItemMeta(meta);
    }

    /**
     * Hands the jar's pack to SackResourcePack; false if it is not running. By reflection: it is one call, and WorldForge
     * is built apart from the rest of the ecosystem.
     */
    static boolean register(JavaPlugin plugin) {
        Plugin srp = Bukkit.getPluginManager().getPlugin("SackResourcePack");
        if (srp == null || !srp.isEnabled()) {
            return false;
        }
        try {
            Object assets = Class.forName("com.sack.rpgroll.sackresourcepack.api.AssetsAPI", true, srp.getClass().getClassLoader())
                    .getMethod("assets").invoke(null);
            return (boolean) assets.getClass().getMethod("registerPlugin", JavaPlugin.class).invoke(assets, plugin);
        } catch (ReflectiveOperationException | LinkageError e) {
            plugin.getLogger().warning("✘ SackResourcePack no aceptó los menús dibujados: " + e + " — se usan los de cofre.");
            return false;
        }
    }
}
