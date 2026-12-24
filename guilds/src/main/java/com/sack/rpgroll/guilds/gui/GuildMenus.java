package com.sack.rpgroll.guilds.gui;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;
import com.sack.rpgroll.guilds.GuildsAPI;
import com.sack.rpgroll.guilds.guild.Guild;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/guilds/menus.py. */
public final class GuildMenus {

    private static final String MODULE = "guilds";
    private static final String JAR_PACK = "rpgroll_guilds:menus";

    private GuildMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. Dorado si no trae color: la barra del título es oscura. */
    public static Component title(String id, Component title) {
        return MenuSkin.get(MODULE).title(id, title.colorIfAbsent(NamedTextColor.GOLD));
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    public static ItemStack button(ItemStack item) {
        return MenuSkin.get(MODULE).button(item);
    }

    /** Un interruptor: el modelo {@code name} del pack, encendido o apagado. */
    public static ItemStack lamp(ItemStack item, String name, boolean on) {
        return drawn(item, name + (on ? "_on" : "_off"));
    }

    /** Lo que cambia con el menú abierto no puede ir en el fondo: con él, el ítem lleva este modelo del pack. */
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
        lore.add(lang.component("common.clear_hint"));
        return lore;
    }

    /**
     * Expulsado, o gremio borrado, con un menú suyo abierto: ya no puede tocar nada, así que se cierra. Sin esto, el
     * botón de abandonar disolvía el gremio del que acababan de echarlo si solo quedaba el líder.
     */
    public static boolean leftGuild(Player player, Guild guild) {
        if (isMember(player, guild)) {
            return false;
        }
        player.closeInventory();
        return true;
    }

    /** Si {@code player} sigue en {@code guild}, y {@code guild} sigue siendo un gremio. */
    public static boolean isMember(Player player, Guild guild) {
        return GuildsAPI.getGuildManager().findByMember(player.getUniqueId()).filter(current -> current == guild)
                .isPresent();
    }

    /** Si puede cambiar los ajustes de {@code guild}: también se mira al contestar por chat, que tarda. */
    public static boolean canManage(Player player, Guild guild) {
        return isMember(player, guild) && guild.roleOf(player.getUniqueId()).canManageSettings();
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return MenuSkin.get(MODULE).filler(ItemBuilder.createFiller());
    }
}
