package com.sack.rpgroll.gui;

import com.sack.rpgroll.gui.listener.GUIListener;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

/**
 * Clase base para todas las GUIs basadas en inventario.
 */
public abstract class InventoryGUI {

    protected final Player player;
    protected final Inventory inventory;

    /** El skin del jar que a este jugador le falta, o null: con él, el menú sale como un cofre normal. */
    private final MenuSkin missing;

    private boolean selectionMade = false;

    public InventoryGUI(Player player, Component title, int size) {
        this.player = player;
        this.missing = MenuSkin.missing(player, title);
        this.inventory = Bukkit.createInventory(null, size, missing == null ? title : MenuBackground.plain(title));
    }

    public abstract void build();

    public abstract void handleClick(InventoryClickEvent event);

    /**
     * Arrastrar ítems sobre el menú, con el evento ya cancelado. Quien guarde de verdad lo que hay en sus casillas puede apuntar
     * {@link InventoryDragEvent#getNewItems()} y quitar la cancelación.
     */
    public void handleDrag(InventoryDragEvent event) {
    }

    /**
     * Clic en el inventario del propio jugador con esta GUI abierta. GUIListener ya canceló
     * el evento; por defecto no hace nada más (el visor de recetas lo usa para "¿cómo se
     * hace esto que llevo?").
     */
    public void handlePlayerInventoryClick(InventoryClickEvent event) {
    }

    /**
     * Si es true, GUIListener reabrirá esta GUI automáticamente cuando
     * el jugador la cierre sin haber hecho una selección (ESC, click afuera).
     * Por defecto false — las GUIs deben declararse explícitamente obligatorias.
     */
    public boolean isSelectionRequired() {
        return false;
    }

    /**
     * @return true si el jugador ya completó una selección válida en esta GUI.
     */
    public boolean isSelectionMade() {
        return selectionMade;
    }

    /**
     * Marca que se realizó una selección válida. Debe llamarse en handleClick()
     * antes de close(), justo cuando se confirma la elección del jugador.
     */
    protected void markSelectionMade() {
        this.selectionMade = true;
    }

    /**
     * Pinta el menú y se lo muestra al jugador. Si ya lo tiene delante solo se repinta: abrir otra vez el mismo
     * inventario lo cierra antes, y ese cierre haría que GUIListener diera de baja el menú con el jugador dentro.
     */
    public void open() {
        build();
        GUIListener.registerGUI(player, this);
        InventoryView open = player.getOpenInventory();
        if (open == null || !inventory.equals(open.getTopInventory())) {
            player.openInventory(inventory);
        }
    }

    /**
     * Cierra el inventario. No desregistra la GUI aquí — eso lo hace
     * GUIListener al recibir InventoryCloseEvent, que es el único punto
     * que decide si corresponde reabrir por selección obligatoria.
     */
    public void close() {
        player.closeInventory();
    }

    public Inventory getInventory() {
        return inventory;
    }

    public Player getPlayer() {
        return player;
    }

    protected void setItem(int slot, ItemStack item) {
        inventory.setItem(slot, missing == null ? item : missing.plain(item));
    }

    protected void fill(ItemStack item) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            setItem(slot, item);
        }
    }

    protected void clear() {
        inventory.clear();
    }

}