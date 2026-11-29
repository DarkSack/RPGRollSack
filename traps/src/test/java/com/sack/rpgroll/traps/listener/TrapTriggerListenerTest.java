package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.core.TrapTrigger;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.engine.TriggerContext;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Romper el bloque: las trampas con dueño las dispara TrapPlacementListener, no este listener. */
class TrapTriggerListenerTest {

    @Test
    void blockBreakSkipsOwnedTraps() {
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(new Location(world, 1, 2, 3));
        BlockBreakEvent event = mock(BlockBreakEvent.class);
        when(event.getBlock()).thenReturn(block);
        when(event.getPlayer()).thenReturn(mock(Player.class));

        TrapManager traps = mock(TrapManager.class);
        when(traps.get("vault")).thenReturn(Optional.of(new TrapDefinition("vault", "Cámara", "", null,
                TrapTrigger.BLOCK_BREAK, null, 0.5, null, null, 0, 3, null, null, null)));
        PlacedTrapManager placed = mock(PlacedTrapManager.class);
        when(placed.getAll()).thenReturn(List.of(
                new PlacedTrap("owned", "vault", "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3, 0,
                        UUID.randomUUID(), null),
                new PlacedTrap("admin", "vault", "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3, 0)));
        TrapEngine engine = mock(TrapEngine.class);

        new TrapTriggerListener(traps, placed, engine).onBlockBreak(event);

        verify(engine).tryTrigger(argThat(p -> p.placementId().equals("admin")), any(TriggerContext.class));
        verify(engine, never()).tryTrigger(argThat(p -> p.placementId().equals("owned")), any(TriggerContext.class));
    }
}
