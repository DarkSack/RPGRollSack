package com.sack.rpgroll.cooking.item;

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import org.bukkit.Keyed;
import org.bukkit.block.Crafter;
import org.bukkit.block.Furnace;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CartographyInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.LoomInventory;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.StonecutterInventory;

/** Un ítem de Cooking no se gasta como su material vanilla: solo vale en nuestras recetas. Sigue al guarda de Utilities. */
public final class VanillaGuard implements Listener {

    private static boolean ours(ItemStack item) {
        return CookingItems.id(item).isPresent();
    }

    private static boolean anyOurs(ItemStack[] items) {
        for (ItemStack item : items) {
            if (ours(item)) {
                return true;
            }
        }
        return false;
    }

    /** Sin receta también es ajena: así llega la reparación de dos utensilios gastados, que daría una llave. */
    private static boolean foreign(Recipe recipe) {
        return !(recipe instanceof Keyed keyed) || !keyed.getKey().getNamespace().equals(CookingItems.NAMESPACE);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent e) {
        if (foreign(e.getRecipe()) && anyOurs(e.getInventory().getMatrix())) {
            e.getInventory().setResult(null);
        }
    }

    /** Yunque, afiladora, herrería, cartografía, telar y cortapiedras. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareResult(PrepareResultEvent e) {
        if (anyOurs(e.getInventory().getContents())) {
            e.setResult(null);
        }
    }

    /** Por si la estación no pasa por PrepareResultEvent. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onResultClick(InventoryClickEvent e) {
        Inventory inv = e.getClickedInventory();
        if (e.getSlotType() == InventoryType.SlotType.RESULT
                && (inv instanceof StonecutterInventory || inv instanceof LoomInventory || inv instanceof CartographyInventory)
                && anyOurs(inv.getContents())) {
            e.setCancelled(true);
        }
    }

    /** Ni como combustible ni encendiendo el horno para fundir uno nuestro. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(FurnaceBurnEvent e) {
        if (ours(e.getFuel()) || e.getBlock().getState(false) instanceof Furnace f
                && ours(f.getInventory().getSmelting())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCook(BlockCookEvent e) {
        if (foreign(e.getRecipe()) && ours(e.getSource())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTrade(PlayerPurchaseEvent e) {
        if (e.getPlayer().getOpenInventory().getTopInventory() instanceof MerchantInventory m
                && (ours(m.getItem(0)) || ours(m.getItem(1)))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent e) {
        if (foreign(e.getRecipe()) && e.getBlock().getState(false) instanceof Crafter c
                && anyOurs(c.getInventory().getContents())) {
            e.setCancelled(true);
        }
    }
}
