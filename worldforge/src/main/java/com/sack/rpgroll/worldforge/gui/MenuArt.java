package com.sack.rpgroll.worldforge.gui;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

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
    private static volatile Built built = new Built(null, 0, Set.of());

    /** Without the pack the player would see "▯" and missing models, so {@code auto} draws only for who has it. */
    static MenuArt of(String configured, boolean seen) {
        String pack = configured == null ? "" : configured.trim().toLowerCase(Locale.ROOT);
        if (pack.equals("auto")) {
            pack = seen ? JAR_PACK : "";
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

    static Plugin packPlugin() {
        return Bukkit.getPluginManager().getPlugin("SackResourcePack");
    }

    /**
     * The player accepted the server's pack, and the one SackResourcePack built has this background: between installing
     * WorldForge and the first {@code /srp publish} it does not. {@code srp} is null if it is not installed.
     */
    static boolean seenBy(Player p, Plugin srp, String id) {
        return srp != null && srp.isEnabled() && p.hasResourcePack()
                && builtFonts(new File(srp.getDataFolder(), "build/resourcepack.zip"))
                        .contains("assets/rpgroll_worldforge/font/menus/" + id + ".json");
    }

    /** The zip's fonts, read again only when it changes. Not build/merged: it is written long before the zip. */
    private static Set<String> builtFonts(File zip) {
        Built last = built;
        if (!zip.equals(last.zip) || zip.lastModified() != last.modified) {
            long modified = zip.lastModified();
            Set<String> fonts = Set.of();
            try (ZipFile file = new ZipFile(zip)) {
                fonts = file.stream().map(ZipEntry::getName).filter(name -> name.contains("/font/"))
                        .collect(Collectors.toUnmodifiableSet());
            } catch (IOException e) {
                // No zip yet: nobody has the art.
            }
            last = new Built(zip, modified, fonts);
            built = last;
        }
        return last.fonts;
    }

    private record Built(File zip, long modified, Set<String> fonts) {
    }

    /**
     * Hands the jar's pack to SackResourcePack; false if it is not running. By reflection: it is one call, and WorldForge
     * is built apart from the rest of the ecosystem.
     */
    static boolean register(JavaPlugin plugin) {
        Plugin srp = packPlugin();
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
