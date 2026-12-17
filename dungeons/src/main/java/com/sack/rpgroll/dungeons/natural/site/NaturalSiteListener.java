package com.sack.rpgroll.dungeons.natural.site;

import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;

/** Lleva a {@link NaturalSites} las muertes de guardianes y lo que se carga y descarga. */
public final class NaturalSiteListener implements Listener {

    private final NaturalSites sites;

    public NaturalSiteListener(NaturalSites sites) {
        this.sites = sites;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        sites.onGuardianDeath(event.getEntity());
    }

    /** Un zombi que se ahoga pasaría a ser otra criatura: la ruina la perdía de vista y quedaba suelta. */
    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        if (sites.isGuardian(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** El sol prende sin bloque ni criatura de por medio. */
    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent event) {
        if (!(event instanceof EntityCombustByBlockEvent) && !(event instanceof EntityCombustByEntityEvent)
                && sites.isSunproof(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    /** Una flecha perdida no enfrenta a los guardianes entre sí. */
    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Object attacker = event.getDamager() instanceof Projectile projectile ? projectile.getShooter()
                : event.getDamager();
        if (attacker instanceof Entity entity && sites.isGuardian(entity) && sites.isGuardian(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getState(false) instanceof Container) {
            sites.onContainerPlaced(event.getBlockPlaced());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntitiesUnload(EntitiesUnloadEvent event) {
        sites.onEntitiesUnload(event.getEntities());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        sites.onChunkLoad(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        sites.onChunkUnload(event.getChunk());
    }
}
