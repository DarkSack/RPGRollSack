package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.station.CustomStation;
import com.sack.rpgroll.gui.InventoryGUI;
import com.sack.rpgroll.gui.MenuSkin;
import com.sack.rpgroll.util.ComponentUtils;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.TreeMap;

/**
 * El título de la ventana de una estación. Sus casillas las pone su YAML, así que el fondo ({@code estacion_<filas>})
 * las lleva todas iguales y encima van las marcas de ingrediente, combustible y salida, una a una: caracteres de la
 * misma fuente que tools/crafting/menus.py coloca por fila, entre dos saltos que los llevan a su columna y vuelven.
 */
public final class StationMenus {

    static final char INGREDIENT = '\ue010';
    static final char FUEL = '\ue020';
    static final char OUTPUT = '\ue030';
    static final char TO_COLUMN = '\uf810';
    static final char FROM_COLUMN = '\uf820';

    private StationMenus() {
    }

    public static Component title(CustomStation station, int size, boolean drawn) {
        if (!drawn) {
            return ComponentUtils.parse(station.guiTitle());
        }
        Component marks = Component.text(marks(station, size), NamedTextColor.WHITE)
                .font(Key.key(MenuSkin.get(CraftingMenus.MODULE).background(background(size))));
        // La placa del título es oscura: sin color propio, el gris de los cofres no se leería.
        return CraftingMenus.title(background(size), Component.empty().append(marks)
                .append(ComponentUtils.parseWithDefault(station.guiTitle(), NamedTextColor.GOLD)));
    }

    static String background(int size) {
        return "estacion_" + size / 9;
    }

    static String marks(CustomStation station, int size) {
        Map<Integer, Character> marked = new TreeMap<>();
        station.ingredientSlots().forEach(slot -> marked.put(slot, INGREDIENT));
        marked.put(station.fuelSlot(), FUEL);
        marked.put(station.outputSlot(), OUTPUT);
        StringBuilder text = new StringBuilder();
        marked.forEach((slot, mark) -> {
            if (slot >= 0 && slot < size) {
                text.append((char) (TO_COLUMN + slot % 9)).append((char) (mark + slot / 9))
                        .append((char) (FROM_COLUMN + slot % 9));
            }
        });
        return text.toString();
    }

    /** Si {@code player} ve los dibujos: los hay y tiene cargado el paquete. */
    public static boolean sees(Player player, int size) {
        // El título no puede ir vacío: la Lib lo busca detrás del fondo y Adventure no guarda un texto vacío.
        return MenuSkin.get(CraftingMenus.MODULE).drawn()
                && new Probe(player, CraftingMenus.title(background(size), Component.text("-"))).sees();
    }

    /** Hereda de InventoryGUI solo para que la Lib decida si el jugador ve los dibujos; no se abre nunca. */
    private static final class Probe extends InventoryGUI {

        Probe(Player player, Component title) {
            super(player, title, 9);
        }

        /** A quien le falta el paquete, setItem le quita el modelo al ítem. */
        boolean sees() {
            setItem(0, CraftingMenus.drawn(ItemStack.of(Material.PAPER), "on"));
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
