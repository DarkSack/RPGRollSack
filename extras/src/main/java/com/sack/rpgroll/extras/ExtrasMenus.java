package com.sack.rpgroll.extras;

import com.sack.rpgroll.common.menu.MenuDefinition;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuBackground;
import com.sack.rpgroll.gui.MenuSkin;

import net.kyori.adventure.text.Component;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Menús dibujados del módulo: los fondos van en el jar (resourcepack/) y los genera tools/extras/menus.py. */
public final class ExtrasMenus {

    public static final String PREVIOUS = "previous";
    public static final String NEXT = "next";
    public static final String MINUS = "minus";
    public static final String PLUS = "plus";

    private static final String MODULE = "extras";
    private static final String JAR_PACK = "rpgroll_extras:menus";

    private ExtrasMenus() {
    }

    /** {@code configured} es {@code menus.pack}; {@code served}, si SackResourcePack registró el pack del jar. */
    public static void register(String configured, boolean served) {
        MenuSkin.register(MODULE, MenuSkin.of(configured, JAR_PACK, served));
    }

    public static MenuSkin skin() {
        return MenuSkin.get(MODULE);
    }

    /** El título con el fondo {@code id} detrás. */
    public static Component title(String id, Component title) {
        return skin().title(id, title);
    }

    /** Botón cuyo dibujo ya está en el fondo: conserva nombre y lore. */
    public static ItemStack button(ItemStack item) {
        return skin().button(item);
    }

    /** Lo que cambia con el menú abierto no puede ir en el fondo: con él, el ítem lleva este modelo del pack. */
    public static ItemStack drawn(ItemStack item, String model) {
        MenuSkin skin = skin();
        if (skin.drawn()) {
            ItemMeta meta = item.getItemMeta();
            meta.setItemModel(NamespacedKey.fromString(skin.pack() + "/" + model));
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Si este jugador ve el fondo {@code background} (una fuente): lo hay y tiene cargado el paquete. */
    public static boolean sees(Player player, String background) {
        // El título no puede ir vacío: la Lib lo busca detrás del fondo y Adventure no guarda un texto vacío.
        return skin().drawn() && new Probe(player, MenuBackground.title(background, Component.text("-"))).sees();
    }

    /** El menú YAML con el fondo que le toca, o sin él para quien no tiene el paquete. */
    public static MenuDefinition withBackground(Player player, MenuDefinition menu) {
        String background = background(skin(), menu);
        if (background != null && !background.equals(menu.background())
                && !sees(player, background)) {
            background = null;
        }
        return new MenuDefinition(menu.id(), menu.title(), menu.rows(), menu.items(), menu.filler(), background);
    }

    /**
     * La fuente del fondo de un menú YAML según su {@code background:}: sin él o {@code auto}, el del jar para sus filas;
     * {@code none}, ninguno; un nombre suelto ({@code servidor}), ese del módulo; una clave {@code namespace:ruta}, esa.
     */
    static String background(MenuSkin skin, MenuDefinition menu) {
        String asked = menu.background();
        if (asked == null || asked.equalsIgnoreCase("auto")) {
            return skin.jar() ? skin.background("menu_" + menu.rows()) : null;
        }
        if (asked.equalsIgnoreCase("none")) {
            return null;
        }
        return asked.contains(":") ? asked : skin.drawn() ? skin.background(asked) : null;
    }

    /** Hereda de InventoryGUI solo para que la Lib decida si el jugador ve los dibujos; no se abre nunca. */
    private static final class Probe extends InventoryGUI {

        Probe(Player player, Component title) {
            super(player, title, 9);
        }

        /** A quien le falta el paquete, setItem le quita el modelo al ítem. */
        boolean sees() {
            setItem(0, drawn(ItemStack.of(org.bukkit.Material.PAPER), PREVIOUS));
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
