package com.sack.rpgroll.dungeons.listener;

import com.sack.rpgroll.common.block.MachineBreakEvent;
import com.sack.rpgroll.dungeons.core.DungeonObjective;
import com.sack.rpgroll.dungeons.core.DungeonRoom;
import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.DungeonSession;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * Quien está jugando una corrida no puede cavar un atajo ni taparse con bloques. Solo se rompe lo que pide un
 * objetivo de la sala. Fuera de las corridas no se protege nada: eso es cosa del plugin de regiones.
 */
public class DungeonProtectionListener implements Listener {

    private final DungeonEngine engine;
    private final BooleanSupplier enabled;

    public DungeonProtectionListener(DungeonEngine engine, BooleanSupplier enabled) {
        this.engine = engine;
        this.enabled = enabled;
    }

    // LOW: antes que los objetivos y que los plugins que dan premio por romper.
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {

        // Su máquina trabaja lejos de aquí: no es el jugador quien rompe.
        if (event instanceof MachineBreakEvent) {
            return;
        }

        Optional<DungeonSession> run = protectedRun(event.getPlayer());
        if (run.isPresent() && !isObjective(run.get(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (protectedRun(event.getPlayer()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (protectedRun(event.getPlayer()).isPresent()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (protectedRun(event.getPlayer()).isPresent()) {
            event.setCancelled(true);
        }
    }

    private Optional<DungeonSession> protectedRun(Player player) {

        if (!enabled.getAsBoolean() || player.getGameMode() == GameMode.CREATIVE) {
            return Optional.empty();
        }

        return engine.findSessionByPlayer(player.getUniqueId())
                .filter(session -> session.isAlive(player.getUniqueId()));
    }

    private boolean isObjective(DungeonSession session, Block block) {

        return engine.getDungeonManager().get(session.dungeonId())
                .flatMap(definition -> definition.roomAt(session.currentRoomIndex()))
                .map(DungeonRoom::objectives).stream().flatMap(List::stream)
                .anyMatch(objective -> asksFor(objective, block));
    }

    private static boolean asksFor(DungeonObjective objective, Block block) {

        String material = objective.param("material", "");

        return switch (objective.type()) {
            case DESTROY_BLOCK -> material.isBlank() || material.equalsIgnoreCase(block.getType().name());
            case COLLECT_ITEM -> material.equalsIgnoreCase(block.getType().name())
                    || block.getDrops().stream().anyMatch(drop -> material.equalsIgnoreCase(drop.getType().name()));
            default -> false;
        };
    }
}
