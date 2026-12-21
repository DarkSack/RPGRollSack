package com.sack.rpgroll.mobs.overhaul.action;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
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
import org.bukkit.util.BoundingBox;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bloques puestos por una habilidad durante unos segundos. Mientras existen no
 * dan objetos, no se mueven ni caen, y al apagar el servidor se retiran: nada
 * temporal se queda en el mundo. Y al revés: bloques que una criatura se lleva y vuelven.
 */
public final class TempBlocks implements Listener {

    private final Plugin plugin;
    private final ProtectedLand land;
    private final Map<Block, Material> placed = new HashMap<>();
    private final Map<Block, BlockData> taken = new HashMap<>();

    public TempBlocks(Plugin plugin, ProtectedLand land) {
        this.plugin = plugin;
        this.land = land;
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

    /** Para lo que avisa antes de hacer daño. */
    public void later(Runnable action, long ticks) {
        plugin.getServer().getScheduler().runTaskLater(plugin, action, ticks);
    }

    public boolean isTemp(Block block) {
        return placed.containsKey(block);
    }

    public void restoreAll() {
        List.copyOf(placed.keySet()).forEach(this::remove);
        List.copyOf(taken.keySet()).forEach(this::giveBack);
    }

    private void remove(Block block) {
        Material material = placed.remove(block);
        if (material != null && block.getType() == material) {
            block.setType(Material.AIR, false);
        }
    }

    // ============ Los que se llevan ============

    /** Ni en un terreno o región, ni donde otro plugin lo impida. */
    public boolean mayChange(Entity mob, Block block, BlockData to) {
        if (land.covers(block)) {
            return false;
        }
        EntityChangeBlockEvent check = new EntityChangeBlockEvent(mob, block, to);
        Bukkit.getPluginManager().callEvent(check);
        return !check.isCancelled();
    }

    /**
     * Pregunta a los plugins de zonas protegidas; con {@code mob_griefing} apagado, nunca. Tampoco lo que guarda algo
     * (cofres, colmenas): volvería vacío.
     */
    public boolean mayTake(Entity mob, Block block) {
        if (!ExplosionScope.griefing(block.getWorld()) || block.getState(false) instanceof TileState) {
            return false;
        }
        return mayChange(mob, block, Material.AIR.createBlockData());
    }

    /**
     * Quita el bloque, sin soltar nada ni avisar a los de al lado, y lo devuelve a los {@code ticks}.
     * shortcut: si el servidor se cae de golpe en esos segundos el hueco se queda; guardarlos en el chunk si molesta.
     */
    public void take(Block block, long ticks) {
        taken.put(block, block.getBlockData());
        block.setType(Material.AIR, false);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> giveBackWhenFree(block), ticks);
    }

    /** Encima de alguien lo asfixiaría: espera a que se quite. */
    private void giveBackWhenFree(Block block) {
        if (!taken.containsKey(block)) {
            return;
        }
        if (block.getWorld().getNearbyEntities(BoundingBox.of(block), LivingEntity.class::isInstance).isEmpty()) {
            giveBack(block);
        } else {
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> giveBackWhenFree(block), 20);
        }
    }

    /** Lo que un jugador haya construido en el hueco se queda. */
    private void giveBack(Block block) {
        BlockData data = taken.remove(block);
        if (data != null && block.isReplaceable()) {
            block.setBlockData(data, false);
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
