package com.sack.rpgroll.mobs.overhaul.action;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bloques puestos por una habilidad durante unos segundos. Mientras existen no
 * dan objetos, no se mueven ni caen, y al apagar el servidor se retiran: nada
 * temporal se queda en el mundo.
 */
public final class TempBlocks implements Listener {

    private final Plugin plugin;
    private final Map<Block, Material> placed = new HashMap<>();

    public TempBlocks(Plugin plugin) {
        this.plugin = plugin;
    }

    public void place(Block block, BlockData data, long ticks) {
        block.setBlockData(data, false);
        placed.put(block, data.getMaterial());
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> remove(block), ticks);
    }

    /** Para lo que debe esperar a que termine la explosión en curso. */
    public void nextTick(Runnable action) {
        plugin.getServer().getScheduler().runTask(plugin, action);
    }

    public boolean isTemp(Block block) {
        return placed.containsKey(block);
    }

    public void restoreAll() {
        List.copyOf(placed.keySet()).forEach(this::remove);
    }

    private void remove(Block block) {
        Material material = placed.remove(block);
        if (material != null && block.getType() == material) {
            block.setType(Material.AIR, false);
        }
    }

    // ============ Mientras existen ============

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (isTemp(event.getBlock())) {
            event.setDropItems(false);
            event.setExpToDrop(0);
        }
    }

    /** Lo que alguien pone encima ya no es nuestro: el temporizador no lo toca. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        placed.remove(event.getBlockPlaced());
    }

    /** Se rompe solo (le quitan el suelo, lo arrastra el agua). */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDestroy(BlockDestroyEvent event) {
        if (isTemp(event.getBlock())) {
            event.setWillDrop(false);
        }
    }

    /** Grava que empieza a caer, enderman que se lo lleva… */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent event) {
        if (isTemp(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHarvest(PlayerHarvestBlockEvent event) {
        if (isTemp(event.getHarvestedBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isTemp)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(this::isTemp)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isTemp);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isTemp);
    }

}
