package com.sack.rpgroll.traps.listener;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.engine.TriggerContext;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;

import com.sack.rpgroll.common.block.MachineBreakEvent;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Camuflar y romper trampas de jugador. */
class TrapPlacementListenerTest {

    private static final UUID OWNER = UUID.randomUUID();

    private final PlacedTrapManager placed = mock(PlacedTrapManager.class);
    private final TrapEngine engine = mock(TrapEngine.class);
    private final TrapManager traps = mock(TrapManager.class);
    private final LangManager lang = mock(LangManager.class);
    private final TrapPlacementListener listener = new TrapPlacementListener(mock(Plugin.class),
            traps, placed, engine, lang);

    private static PlacedTrap owned(TrapState state) {
        return new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null, state, 3, 0, OWNER, null);
    }

    @Test
    void camouflageInCooldownOnlyStoresIt() {
        Block block = mock(Block.class);

        listener.camouflage(owned(TrapState.COOLDOWN), block, Material.STONE);

        verify(placed).update(argThat(p -> p.camouflage() == Material.STONE));
        verify(block, never()).setType(any());
    }

    @Test
    void camouflageWhileArmedChangesTheBlock() {
        Block block = mock(Block.class);

        listener.camouflage(owned(TrapState.ARMED), block, Material.STONE);

        verify(placed).update(argThat(p -> p.camouflage() == Material.STONE));
        verify(block).setType(Material.STONE);
    }

    @Test
    void intruderBreakTriggersAndDropsNothing() {
        World world = mock(World.class);
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(new Location(world, 1, 2, 3));
        Player intruder = mock(Player.class);
        when(intruder.getUniqueId()).thenReturn(UUID.randomUUID());
        when(intruder.getGameMode()).thenReturn(GameMode.SURVIVAL);
        BlockBreakEvent event = mock(BlockBreakEvent.class);
        when(event.getBlock()).thenReturn(block);
        when(event.getPlayer()).thenReturn(intruder);
        PlacedTrap trap = owned(TrapState.ARMED);
        when(placed.findAt(any())).thenReturn(Optional.of(trap));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

            listener.onBreak(event);
        }

        verify(engine).tryTrigger(eq(trap), any(TriggerContext.class));
        verify(event).setDropItems(false);
        verify(placed).remove("p1");
    }

    private BlockBreakEvent breakOfOwnedTrap(BlockBreakEvent event, UUID breaker) {
        Block block = mock(Block.class);
        when(block.getLocation()).thenReturn(new Location(mock(World.class), 1, 2, 3));
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(breaker);
        when(event.getBlock()).thenReturn(block);
        when(event.getPlayer()).thenReturn(player);
        when(placed.findAt(any())).thenReturn(Optional.of(owned(TrapState.ARMED)));
        return event;
    }

    @Test
    void machineBreakOfOwnedTrapIsCancelled() {
        BlockBreakEvent event = breakOfOwnedTrap(mock(MachineBreakEvent.class), UUID.randomUUID());

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

            listener.onBreakCheck(event);
        }

        verify(event).setCancelled(true);
    }

    @Test
    void ownerCannotPickUpATrapWhoseDefinitionIsGone() {
        BlockBreakEvent event = breakOfOwnedTrap(mock(BlockBreakEvent.class), OWNER);
        when(traps.get("landmine")).thenReturn(Optional.empty());

        listener.onBreakCheck(event);

        verify(event).setCancelled(true);
        verify(lang).send(any(), eq("trap.place.unknown"));
    }
}
