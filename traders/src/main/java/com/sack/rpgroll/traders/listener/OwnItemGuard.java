package com.sack.rpgroll.traders.listener;

import com.sack.rpgroll.traders.item.OwnItems;
import org.bukkit.block.Crafter;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.FurnaceBurnEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;

/** Un objeto propio no es el material del que está hecho: no se funde, no arde y no sirve de ingrediente. */
public final class OwnItemGuard implements Listener {

    private static boolean own(ItemStack... stacks) {
        return Arrays.stream(stacks).anyMatch(s -> OwnItems.id(s).isPresent());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onCraft(PrepareItemCraftEvent event) {
        if (own(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (event.getBlock().getState(false) instanceof Crafter crafter && own(crafter.getInventory().getContents())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSmith(PrepareSmithingEvent event) {
        ItemStack[] inputs = event.getInventory().getContents();
        if (own(Arrays.copyOf(inputs, Math.min(3, inputs.length)))) { // la cuarta es el resultado
            event.setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCook(BlockCookEvent event) {
        if (own(event.getSource())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(FurnaceBurnEvent event) {
        if (own(event.getFuel())) {
            event.setCancelled(true);
        }
    }
}
