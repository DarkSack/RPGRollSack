package com.sack.rpgroll.traps.engine;

import com.sack.rpgroll.traps.condition.TrapConditionEvaluator;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.core.TrapTrigger;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;
import com.sack.rpgroll.traps.registry.TrapActionRegistry;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Una trampa de cargas contadas que gasta la última no se queda guardada como DEPLETED: se borra. */
class TrapEngineDepletionTest {

    private final TrapManager traps = mock(TrapManager.class);
    private final PlacedTrapManager placed = mock(PlacedTrapManager.class);
    private final TrapConditionEvaluator conditions = mock(TrapConditionEvaluator.class);
    private final TrapEngine engine = new TrapEngine(mock(Plugin.class), traps, placed,
            mock(TrapActionRegistry.class), conditions);

    private static TrapDefinition mine(int charges, long cooldown) {
        return new TrapDefinition("landmine", "Mina", "", null, TrapTrigger.PRESSURE, null, 0.5, null, null,
                cooldown, charges, null, null, null);
    }

    private static PlacedTrap at(int charges) {
        return new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null, TrapState.ARMED, charges, 0);
    }

    @Test
    void lastChargeRemovesThePlacement() {
        when(traps.get("landmine")).thenReturn(Optional.of(mine(1, 10_000)));
        when(conditions.evaluateAll(anyList(), any())).thenReturn(true);

        assertTrue(engine.tryTrigger(at(1), TriggerContext.none()));

        verify(placed).remove("p1");
        ArgumentCaptor<PlacedTrap> updates = ArgumentCaptor.forClass(PlacedTrap.class);
        verify(placed, atLeastOnce()).update(updates.capture());
        assertTrue(updates.getAllValues().stream().noneMatch(p -> p.state() == TrapState.DEPLETED));
    }

    @Test
    void chargesLeftKeepThePlacementInCooldown() {
        when(traps.get("landmine")).thenReturn(Optional.of(mine(3, 10_000)));
        when(conditions.evaluateAll(anyList(), any())).thenReturn(true);

        engine.tryTrigger(at(3), TriggerContext.none());

        verify(placed, never()).remove(any());
        ArgumentCaptor<PlacedTrap> updates = ArgumentCaptor.forClass(PlacedTrap.class);
        verify(placed, atLeastOnce()).update(updates.capture());
        PlacedTrap last = updates.getAllValues().getLast();
        assertEquals(TrapState.COOLDOWN, last.state());
        assertEquals(2, last.chargesRemaining());
    }

    @Test
    void depletedOwnedTrapRestoresCamouflage() {
        when(traps.get("landmine")).thenReturn(Optional.of(mine(1, 10_000)));
        when(conditions.evaluateAll(anyList(), any())).thenReturn(true);
        World world = mock(World.class);
        Block block = mock(Block.class);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        PlacedTrap owned = new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null, TrapState.ARMED, 1,
                0, UUID.randomUUID(), Material.DIAMOND_BLOCK);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(world);

            assertTrue(engine.tryTrigger(owned, TriggerContext.none()));
        }

        InOrder order = inOrder(block, placed);
        order.verify(block).setType(Material.DIAMOND_BLOCK);
        order.verify(placed).remove("p1");
    }
}
