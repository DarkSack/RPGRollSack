package com.sack.rpgroll.furniture.gui;

import com.sack.rpgroll.gui.InventoryGUI;

import net.kyori.adventure.text.Component;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * El título de un almacén o una papelera, con su fondo si este jugador tiene el paquete. Un almacén lo miran varios a la
 * vez y es un solo inventario: cada uno ve su título (InventoryOpenEvent#titleOverride). Hereda de InventoryGUI solo para
 * que la Lib decida si el jugador ve los dibujos; no se abre nunca.
 */
public final class StorageView extends InventoryGUI {

    static final String STORAGE = "almacen_";
    static final String TRASH = "papelera_";

    private StorageView(Player player, Component title) {
        super(player, title, 9);
    }

    public static Component storageTitle(Player player, Component title, int rows) {
        return titleFor(player, STORAGE + rows, title);
    }

    public static Component trashTitle(Player player, Component title, int rows) {
        return titleFor(player, TRASH + rows, title);
    }

    private static Component titleFor(Player player, String id, Component title) {
        Component drawn = FurnitureMenus.title(id, title);
        return drawn.equals(title) || !new StorageView(player, drawn).seesDrawings() ? title : drawn;
    }

    /** A quien le falta el paquete, setItem le quita el modelo al ítem. */
    private boolean seesDrawings() {
        setItem(0, FurnitureMenus.filler());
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
