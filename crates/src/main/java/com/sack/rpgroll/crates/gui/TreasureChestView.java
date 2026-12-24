package com.sack.rpgroll.crates.gui;

import com.sack.rpgroll.gui.InventoryGUI;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/**
 * El cofre de un tesoro: un cofre normal, del que se saca el botín, con su fondo si el jugador tiene el paquete. Hereda
 * de InventoryGUI solo por eso: no se abre con {@link #open()}, que lo registraría como menú y bloquearía los clics.
 */
public final class TreasureChestView extends InventoryGUI {

    static final String ID = "tesoro_";

    public TreasureChestView(Player player, Component title, int rows) {
        super(player, CrateMenus.title(ID + rows, title), rows * 9);
    }

    @Override
    public void build() {
        // El botín lo pone TreasureChests.
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        // No llega: el cofre no es un menú registrado.
    }
}
