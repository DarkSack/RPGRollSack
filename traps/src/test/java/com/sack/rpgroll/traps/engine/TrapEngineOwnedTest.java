package com.sack.rpgroll.traps.engine;

import com.sack.rpgroll.traps.condition.TrapConditionEvaluator;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.core.TrapTrigger;
import com.sack.rpgroll.traps.location.PlacedTrap;
import com.sack.rpgroll.traps.location.PlacedTrapManager;
import com.sack.rpgroll.traps.registry.TrapActionRegistry;

import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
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
}
