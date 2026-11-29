package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Endermans y fuego no se llevan el bloque de una trampa con dueño (quedaría registrada sobre aire). */
class TrapBlockProtectionListenerTest {

    private final PlacedTrapManager placed = mock(PlacedTrapManager.class);
    private final TrapBlockProtectionListener listener = new TrapBlockProtectionListener(mock(Plugin.class),
            mock(TrapManager.class), placed, mock(LangManager.class));

    private Block blockWith(PlacedTrap... traps) {
        Block block = mock(Block.class);
        Location location = new Location(mock(World.class), 1, 2, 3);
        when(block.getLocation()).thenReturn(location);
        when(placed.findAllAt(location)).thenReturn(List.of(traps));
        return block;
    }

    private static PlacedTrap trap(UUID owner) {
        return new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3, 0, owner,
                null);
    }

    @Test
    void ownedTrapBlockIsNotTakenNorBurnt() {
        Block block = blockWith(trap(UUID.randomUUID()));
        EntityChangeBlockEvent change = mock(EntityChangeBlockEvent.class);
        when(change.getBlock()).thenReturn(block);
        BlockBurnEvent burn = mock(BlockBurnEvent.class);
        when(burn.getBlock()).thenReturn(block);

        listener.onEntityChangeBlock(change);
        listener.onBlockBurn(burn);

        verify(change).setCancelled(true);
        verify(burn).setCancelled(true);
    }

    @Test
    void unownedTrapsKeepVanillaBehaviour() {
        Block block = blockWith(trap(null));
        EntityChangeBlockEvent change = mock(EntityChangeBlockEvent.class);
        when(change.getBlock()).thenReturn(block);

        listener.onEntityChangeBlock(change);

        verify(change, never()).setCancelled(anyBoolean());
    }
}
