package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.core.TrapTrigger;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.engine.TriggerContext;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import io.papermc.paper.event.entity.EntityMoveEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.entity.ProjectileHitEvent;

import java.util.List;
import java.util.Optional;

/**
 * Escucha los eventos vanilla que corresponden a los triggers dirigidos por
 * evento (todos salvo PROXIMITY/LINE_OF_SIGHT/TIMER, que resuelve el tick
 * periódico del motor — ver {@link TrapEngine}). Cada handler solo busca
 * instancias colocadas cuya posición/zona coincide y delega la decisión de
 * disparar (condiciones, cooldown, cargas) al motor.
 */
public class TrapTriggerListener implements Listener {

    private final TrapManager trapManager;
    private final PlacedTrapManager placedTrapManager;
    private final TrapEngine engine;

    public TrapTriggerListener(TrapManager trapManager, PlacedTrapManager placedTrapManager, TrapEngine engine) {
        this.trapManager = trapManager;
        this.placedTrapManager = placedTrapManager;
        this.engine = engine;
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {

        if (samePosition(event.getFrom(), event.getTo())) {
            return;
        }

        stepOn(event.getPlayer(), event.getTo(), inChunkOf(event.getTo()));
    }

    /** PRESSURE (pisar el bloque) y MOVEMENT (entrar en el radio) para quien se movió. */
    private void stepOn(LivingEntity target, Location feet, List<PlacedTrap> nearby) {

        Location feetBelow = feet.clone().subtract(0, 1, 0);

        for (PlacedTrap placed : matchingTrigger(nearby, TrapTrigger.PRESSURE)) {
            if (placed.contains(feetBelow)) {
                engine.tryTrigger(placed, TriggerContext.of(target));
            }
        }

        for (PlacedTrap placed : matchingTrigger(nearby, TrapTrigger.MOVEMENT)) {
            if (withinTrap(placed, feet)) {
                engine.tryTrigger(placed, TriggerContext.of(target));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityMove(EntityMoveEvent event) {

        if (event.getEntity() instanceof Player) {
            return; // los jugadores ya se manejan en onMove (MOVEMENT/PRESSURE)
        }

        if (!(event.getEntity() instanceof LivingEntity mob)) {
            return;
        }

        List<PlacedTrap> nearby = inChunkOf(event.getTo());
        if (nearby.isEmpty()) {
            return; // la gran mayoría de los mobs: ninguna trampa alcanza este chunk
        }

        // Las de mapa siguen igual que antes de 1.2.0: cualquier mob, sin objetivo.
        for (PlacedTrap placed : matchingTrigger(nearby, TrapTrigger.ENTITY)) {
            if (withinTrap(placed, event.getTo())) {
                engine.tryTrigger(placed, placed.isOwned() ? TriggerContext.of(mob) : TriggerContext.none());
            }
        }

        // Las de jugador también saltan al pisarlas un mob hostil (solo al cambiar de bloque, como los jugadores).
        if (mob instanceof Enemy && !samePosition(event.getFrom(), event.getTo())) {
            stepOn(mob, event.getTo(), nearby.stream().filter(PlacedTrap::isOwned).toList());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {

        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }

        for (PlacedTrap placed : matchingTrigger(TrapTrigger.INTERACTION)) {
            if (placed.contains(clicked.getLocation())) {
                engine.tryTrigger(placed, TriggerContext.of(event.getPlayer()));
            }
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBlockBreak(BlockBreakEvent event) {

        // Lo rompe una máquina (la cantera) en nombre de su dueño: no es trabajo del jugador.
        if (event instanceof MachineBreakEvent) {
            return;
        }

        for (PlacedTrap placed : matchingTrigger(TrapTrigger.BLOCK_BREAK)) {
            // Las de jugador las dispara TrapPlacementListener, que además quita los drops al intruso.
            if (!placed.isOwned() && placed.contains(event.getBlock().getLocation())) {
                engine.tryTrigger(placed, TriggerContext.of(event.getPlayer()));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {

        for (PlacedTrap placed : matchingTrigger(TrapTrigger.BLOCK_PLACE)) {
            if (placed.contains(event.getBlock().getLocation())) {
                engine.tryTrigger(placed, TriggerContext.of(event.getPlayer()));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {

        Location hitLocation = event.getHitBlock() != null
                ? event.getHitBlock().getLocation()
                : event.getEntity().getLocation();

        Player shooter = event.getEntity().getShooter() instanceof Player p ? p : null;

        for (PlacedTrap placed : matchingTrigger(TrapTrigger.PROJECTILE)) {
            if (placed.contains(hitLocation)) {
                engine.tryTrigger(placed, TriggerContext.of(shooter));
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRedstone(BlockRedstoneEvent event) {

        if (event.getOldCurrent() > 0 || event.getNewCurrent() <= 0) {
            return; // solo flanco de subida (0 -> algo) — evita reintentar en cada tick de señal sostenida
        }

        for (PlacedTrap placed : matchingTrigger(TrapTrigger.REDSTONE)) {
            if (placed.contains(event.getBlock().getLocation())) {
                engine.tryTrigger(placed, TriggerContext.none());
            }
        }
    }

    private boolean withinTrap(PlacedTrap placed, Location location) {

        if (placed.isZone()) {
            return placed.contains(location);
        }

        Optional<TrapDefinition> definitionOpt = trapManager.get(placed.trapId());
        return definitionOpt.isPresent() && location.getWorld() != null
                && location.getWorld().getName().equals(placed.world())
                && location.distance(placed.primaryLocation()) <= definitionOpt.get().radius();
    }

    private boolean samePosition(Location a, Location b) {
        return a.getBlockX() == b.getBlockX() && a.getBlockY() == b.getBlockY() && a.getBlockZ() == b.getBlockZ();
    }

    private List<PlacedTrap> inChunkOf(Location location) {
        return location.getWorld() == null ? List.of()
                : placedTrapManager.inChunk(location.getWorld().getName(), location.getBlockX() >> 4,
                        location.getBlockZ() >> 4);
    }

    private List<PlacedTrap> matchingTrigger(TrapTrigger trigger) {
        return matchingTrigger(placedTrapManager.getAll(), trigger);
    }

    private List<PlacedTrap> matchingTrigger(java.util.Collection<PlacedTrap> candidates, TrapTrigger trigger) {
        return candidates.stream()
                .filter(placed -> placed.state() == TrapState.ARMED)
                .filter(placed -> trapManager.get(placed.trapId())
                        .map(TrapDefinition::trigger)
                        .map(t -> t == trigger)
                        .orElse(false))
                .toList();
    }

}
