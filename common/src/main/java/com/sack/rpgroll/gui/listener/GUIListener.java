package com.sack.rpgroll.gui.listener;

import org.bukkit.plugin.Plugin;
import com.sack.rpgroll.gui.InventoryGUI;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Listener para manejar eventos de inventario de las GUIs.
 */
public class GUIListener implements Listener {

    private static final Map<UUID, InventoryGUI> activeGUIs = new HashMap<>();

    private final Plugin plugin;

    public GUIListener(Plugin plugin) {
        this.plugin = plugin;
    }

    public static void registerGUI(Player player, InventoryGUI gui) {
        activeGUIs.put(player.getUniqueId(), gui);
    }

    public static void unregisterGUI(Player player) {
        activeGUIs.remove(player.getUniqueId());
    }

    public static InventoryGUI getActiveGUI(Player player) {
        return activeGUIs.get(player.getUniqueId());
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        InventoryGUI gui = activeGUIs.get(player.getUniqueId());

        if (gui == null) {
            return;
        }

        Inventory clickedInventory = event.getClickedInventory();

        if (clickedInventory == null) {
            return;
        }

        if (clickedInventory.equals(gui.getInventory())) {
            gui.handleClick(event);
        } else if (event.getView().getTopInventory().equals(gui.getInventory())) {
            event.setCancelled(true);
            gui.handlePlayerInventoryClick(event);
        }
    }

    /**
     * Arrastrar ítems que caen en el menú: se cancela (si no, quedan en casillas que el menú repinta y se pierden) y se le ofrece por si
     * sabe apuntarlo ({@link InventoryGUI#handleDrag}). HIGHEST: el menú decide el último, y nunca sobre lo que otro ya canceló.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        InventoryGUI gui = activeGUIs.get(player.getUniqueId());
        if (gui != null && event.getView().getTopInventory().equals(gui.getInventory())
                && touchesMenu(event.getRawSlots(), event.getView().getTopInventory().getSize())) {
            event.setCancelled(true);
            gui.handleDrag(event);
        }
    }

    /** Alguna casilla (numeración de la vista: primero las del menú) es del menú de arriba. */
    static boolean touchesMenu(Set<Integer> rawSlots, int menuSize) {
        return rawSlots.stream().anyMatch(slot -> slot < menuSize);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {

        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }

        InventoryGUI gui = activeGUIs.get(player.getUniqueId());

        if (gui == null || !event.getInventory().equals(gui.getInventory())) {
            return;
        }

        unregisterGUI(player);

        if (gui.isSelectionRequired() && !gui.isSelectionMade()) {

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    gui.open();
                }
            });
        }
    }

}