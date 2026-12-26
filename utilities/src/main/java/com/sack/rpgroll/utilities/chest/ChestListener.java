package com.sack.rpgroll.utilities.chest;

import com.sack.rpgroll.common.block.Protection;
import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.utilities.device.BlockPos;
import com.sack.rpgroll.utilities.device.ChunkKey;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.InventoryHolder;

import java.util.List;

/** Avisa a {@link ChestStore} de los chunks y de los cofres que desaparecen, y no deja abrir uno sin comparar. */
public final class ChestListener implements Listener {
    private final ChestStore store;
    private final LangManager lang;
    private final ChestWatch watch;

    public ChestListener(ChestStore store, LangManager lang, ChestWatch watch) {
        this.watch = watch;
        this.store = store;
        this.lang = lang;
    }

    public static ChunkKey key(Chunk c) {
        return new ChunkKey(c.getWorld().getName(), c.getX(), c.getZ());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLoad(ChunkLoadEvent e) {
        store.onChunk(key(e.getChunk()), e.isNewChunk());
        watch.loaded(key(e.getChunk()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(ChunkUnloadEvent e) {
        store.onUnload(key(e.getChunk()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!Protection.testing()) watch.changed(e.getBlockPlaced());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!Protection.testing()) gone(List.of(e.getBlock())); // una de prueba no rompe nada
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        gone(e.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        gone(e.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        if (e.getTo().name().endsWith("COPPER_CHEST")) return; // raspado o encerado: sigue ahí, con lo suyo
        store.onGone(BlockPos.of(e.getBlock()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) {
        gone(e.getBlocks()); // las shulkers que empuja se rompen
    }

    private void gone(List<Block> blocks) {
        for (Block b : blocks) {
            store.onGone(BlockPos.of(b));
            watch.changed(b);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        InventoryHolder h = e.getInventory().getHolder(false);
        boolean waiting = h instanceof DoubleChest d ? waiting(d.getLeftSide(false)) || waiting(d.getRightSide(false)) : waiting(h);
        if (!waiting) return;
        e.setCancelled(true);
        lang.send(e.getPlayer(), "chest.waiting");
    }

    private boolean waiting(InventoryHolder h) {
        return h instanceof Container c && store.waiting(BlockPos.of(c.getBlock()));
    }
}
