package com.sack.rpgroll.utilities.device;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Protege los bloques portadores contra pistones, explosiones y cambios de bloque.
 * Solo decide: el cierre real de un dispositivo lo hace {@link DeviceService#breakDevice}.
 */
public final class DeviceGuardListener implements Listener {
    public enum ExplosionPolicy { IMMUNE, BREAK }

    private final ChunkIndex index;
    private final DeviceService service;
    private volatile ExplosionPolicy policy; // /rpgu reload la cambia

    public DeviceGuardListener(ChunkIndex index, DeviceService service, ExplosionPolicy policy) {
        this.index = index;
        this.service = service;
        this.policy = policy;
    }

    public void policy(ExplosionPolicy policy) {
        this.policy = policy;
    }

    private boolean isCarrier(Block b) {
        return index.at(BlockPos.of(b)).isPresent();
    }

    private boolean anyCarrier(List<Block> moved, BlockFace dir) {
        for (Block b : moved) {
            if (isCarrier(b) || isCarrier(b.getRelative(dir))) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        // también el hueco de la cabeza del pistón
        if (anyCarrier(e.getBlocks(), e.getDirection()) || isCarrier(e.getBlock().getRelative(e.getDirection()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        Block piston = e.getBlock();
        // no se fía de getDirection(): los bloques se mueven hacia el pistón, o sea, contra su cara
        if (!(piston.getBlockData() instanceof Directional d)) {
            if (e.getBlocks().stream().anyMatch(this::isCarrier)) {
                e.setCancelled(true);
            }
            return;
        }
        if (anyCarrier(e.getBlocks(), d.getFacing().getOppositeFace()) || isCarrier(piston.getRelative(d.getFacing()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        explode(e.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        explode(e.blockList());
    }

    private void explode(List<Block> blocks) {
        List<Device> hit = new ArrayList<>();
        // primero se quitan de la lista, para que el juego nunca retire el portador por su cuenta
        blocks.removeIf(b -> index.at(BlockPos.of(b)).map(hit::add).orElse(false));
        if (policy == ExplosionPolicy.BREAK) {
            hit.forEach(d -> service.breakDevice(d, null));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent e) {
        cancelIfCarrier(e.getBlock(), e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) {
        cancelIfCarrier(e.getBlock(), e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) {
        cancelIfCarrier(e.getBlock(), e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent e) {
        cancelIfCarrier(e.getBlock(), e);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onForm(BlockFormEvent e) {
        cancelIfCarrier(e.getBlock(), e);
    }

    /** La diana de un detector: una flecha le cambiaría la señal. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectile(ProjectileHitEvent e) {
        if (e.getHitBlock() != null && e.getHitBlock().getType() == Material.TARGET) {
            cancelIfCarrier(e.getHitBlock(), e);
        }
    }

    /** Un cubo con agua (también los de peces) anegaría el portador: la rejilla y la barrera lo admiten. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) {
        if (e.getItem().getType().name().endsWith("_BUCKET") && e.getBlock().getBlockData() instanceof Directional d) {
            cancelIfCarrier(e.getBlock().getRelative(d.getFacing()), e);
        }
    }

    private void cancelIfCarrier(Block b, Cancellable e) {
        if (isCarrier(b)) {
            e.setCancelled(true);
        }
    }
}
