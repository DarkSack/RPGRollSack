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
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Trampas con dueño: no siguen la cadena y no se disparan contra su dueño. */
class TrapEngineOwnedTest {

    private static final UUID OWNER = UUID.randomUUID();

    private final Plugin plugin = mock(Plugin.class);
    private final TrapManager traps = mock(TrapManager.class);
    private final PlacedTrapManager placed = mock(PlacedTrapManager.class);
    private final TrapConditionEvaluator conditions = mock(TrapConditionEvaluator.class);
    private final TrapEngine engine = new TrapEngine(plugin, traps, placed, mock(TrapActionRegistry.class), conditions);

    TrapEngineOwnedTest() {
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        when(conditions.evaluateAll(anyList(), any())).thenReturn(true);
    }

    private static TrapDefinition mine(List<String> chain) {
        return new TrapDefinition("landmine", "Mina", "", null, TrapTrigger.PRESSURE, null, 0.5, null, null,
                10_000, 3, chain, null, null);
    }

    private static TrapDefinition polled(String id, TrapTrigger trigger) {
        return new TrapDefinition(id, id, "", null, trigger, null, 5, null, null, 10_000, 3, null, null, null);
    }

    private static PlacedTrap unowned(String id, String trapId) {
        return new PlacedTrap(id, trapId, "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3, 0);
    }

    private static World world(boolean chunkLoaded) {
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        when(world.getUID()).thenReturn(UUID.nameUUIDFromBytes(new byte[] {1}));
        when(world.isChunkLoaded(anyInt(), anyInt())).thenReturn(chunkLoaded);
        return world;
    }

    private static Player stranger(World world, double x) {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenReturn(new Location(world, x, 2, 3));
        return player;
    }

    private static MockedStatic<Bukkit> bukkit(World world) {
        MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getWorld("world")).thenReturn(world);
        bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
        return bukkit;
    }

    private void verifyTriggered(String placementId) {
        verify(placed, atLeastOnce()).update(argThat(p -> p.placementId().equals(placementId)
                && p.state() == TrapState.TRIGGERED));
    }

    private static PlacedTrap owned(String id, String trapId) {
        return new PlacedTrap(id, trapId, "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3, 0, OWNER, null);
    }

    @Test
    void ownedTrapIgnoresChain() {
        when(traps.get("landmine")).thenReturn(Optional.of(mine(List.of("x"))));
        when(placed.getAll()).thenReturn(List.of(owned("p2", "x")));

        assertTrue(engine.tryTrigger(owned("p1", "landmine"), TriggerContext.of(mock(Zombie.class))));

        verify(traps, never()).get("x");
    }

    @Test
    void ownedTrapDoesNotFireForOwner() {
        when(traps.get("landmine")).thenReturn(Optional.of(mine(List.of())));
        Player owner = mock(Player.class);
        when(owner.getUniqueId()).thenReturn(OWNER);
        when(owner.getGameMode()).thenReturn(GameMode.SURVIVAL);

        assertFalse(engine.tryTrigger(owned("p1", "landmine"), TriggerContext.of(owner)));

        verify(placed, never()).update(any());
    }

    @Test
    void proximityChecksRulesOnlyForTargetsInRange() {
        World world = world(true);
        Player far = stranger(world, 1000);
        Player near = stranger(world, 2);
        when(world.getPlayers()).thenReturn(List.of(far, near));
        when(world.getNearbyEntities(any(Location.class), anyDouble(), anyDouble(), anyDouble())).thenReturn(List.of());
        when(traps.get("alarm")).thenReturn(Optional.of(polled("alarm", TrapTrigger.PROXIMITY)));
        when(placed.getAll()).thenReturn(List.of(owned("p1", "alarm")));

        try (MockedStatic<Bukkit> ignored = bukkit(world)) {
            engine.tick();
        }

        verify(far, never()).getGameMode();
        verify(far, never()).getUniqueId();
        verifyTriggered("p1");
    }

    @Test
    void unloadedChunkSkipsOnlyOwnedTraps() {
        World world = world(false);
        when(traps.get("clock")).thenReturn(Optional.of(polled("clock", TrapTrigger.TIMER)));
        when(placed.getAll()).thenReturn(List.of(unowned("admin", "clock"), owned("mine", "clock")));

        try (MockedStatic<Bukkit> ignored = bukkit(world)) {
            engine.tick();
        }

        verifyTriggered("admin");
        verify(placed, never()).update(argThat(p -> p.placementId().equals("mine")));
    }

    @Test
    void rearmShowsCamouflageStoredDuringCooldown() {
        World world = world(true);
        org.bukkit.block.Block block = mock(org.bukkit.block.Block.class);
        when(world.getBlockAt(any(Location.class))).thenReturn(block);
        when(traps.get("landmine")).thenReturn(Optional.of(mine(List.of())));
        when(placed.getAll()).thenReturn(List.of(new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null,
                TrapState.COOLDOWN, 3, 0, OWNER, org.bukkit.Material.MOSSY_COBBLESTONE)));

        try (MockedStatic<Bukkit> ignored = bukkit(world)) {
            engine.tick();
        }

        verify(block).setType(org.bukkit.Material.MOSSY_COBBLESTONE);
    }
}
