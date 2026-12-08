package com.sack.rpgroll.dungeons.natural.site;

import com.sack.rpgroll.common.lang.LangManager;

import org.bukkit.block.BlockState;
import org.bukkit.block.DoubleChest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;

/**
 * Los contenedores de una ruina despierta no se abren, no se rompen, no los vacía una tolva y no los vuela una
 * explosión: en vanilla cualquiera de esas cosas suelta el botín.
 */
public final class RuinLockListener implements Listener {

    private final NaturalSites sites;
    private final LangManager lang;

    public RuinLockListener(NaturalSites sites, LangManager lang) {
        this.sites = sites;
        this.lang = lang;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (locked(event.getInventory().getHolder())) {
            event.setCancelled(true);
            lang.send(event.getPlayer(), "natural.locked");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (sites.isLockedContainer(event.getBlock())) {
            event.setCancelled(true);
            lang.send(event.getPlayer(), "natural.locked");
        }
    }

    /** Tolvas y vagonetas con tolva. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        if (locked(event.getSource().getHolder())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(sites::isLockedContainer);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(sites::isLockedContainer);
    }

    /** Un cofre doble está cerrado si lo está cualquiera de sus mitades. */
    private boolean locked(InventoryHolder holder) {
        if (holder instanceof DoubleChest both) {
            return locked(both.getLeftSide()) || locked(both.getRightSide());
        }
        return holder instanceof BlockState state && sites.isLockedContainer(state.getBlock());
    }
}
