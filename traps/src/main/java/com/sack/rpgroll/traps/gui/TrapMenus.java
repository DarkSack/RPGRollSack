package com.sack.rpgroll.traps.gui;

import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.gui.util.ItemBuilder;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/traps/menus.py. */
public final class TrapMenus {

    private static final String MODULE = "traps";
    private static final String JAR_PACK = "rpgroll_traps:menus";

    private TrapMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    /** El título con el fondo {@code id} detrás. */
    public static Component title(String id, Component title) {
        return MenuSkin.get(MODULE).title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    public static ItemStack button(ItemStack item) {
        return MenuSkin.get(MODULE).button(item);
    }

    /** Lo que cambia con el menú abierto no puede ir en el fondo: con él, el ítem lleva este modelo del pack. */
    static ItemStack drawn(ItemStack item, String model) {
        MenuSkin skin = MenuSkin.get(MODULE);
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Un interruptor: verde encendido, rojo apagado. */
    static ItemStack toggle(ItemStack item, boolean on) {
        return drawn(item, on ? "on" : "off");
    }

    /** Un interruptor con el dibujo de a quién apunta: {@code who} es el nombre de tools/traps/menus.py. */
    public static ItemStack target(ItemStack item, String who, boolean on) {
        return drawn(item, who + (on ? "_on" : "_off"));
    }

    /** Relleno: invisible con fondo, el cristal gris de siempre sin él. */
    public static ItemStack filler() {
        return filler(ItemBuilder.createFiller());
    }

    public static ItemStack filler(ItemStack plain) {
        return MenuSkin.get(MODULE).filler(plain);
    }

    /**
     * Si {@code player} ve los dibujos: los hay y tiene cargado el paquete. Los menús que heredan de InventoryGUI no lo
     * necesitan, porque la Lib ya lo mira por ellos.
     */
    public static boolean sees(Player player, String id) {
        // El título no puede ir vacío: la Lib lo busca detrás del fondo y Adventure no guarda un texto vacío.
        return MenuSkin.get(MODULE).drawn() && new Probe(player, title(id, Component.text("-"))).sees();
    }

    /** Hereda de InventoryGUI solo para que la Lib decida si el jugador ve los dibujos; no se abre nunca. */
    private static final class Probe extends InventoryGUI {

        Probe(Player player, Component title) {
            super(player, title, 9);
        }

        /** A quien le falta el paquete, setItem le quita el modelo al ítem. */
        boolean sees() {
            setItem(0, drawn(ItemStack.of(Material.PAPER), "on"));
            ItemStack item = inventory.getItem(0);
            return item != null && item.hasItemMeta() && item.getItemMeta().hasItemModel();
        }

        @Override
        public void build() {
            // No se abre.
        }

        @Override
        public void handleClick(InventoryClickEvent event) {
            // No se abre.
        }
    }
}
