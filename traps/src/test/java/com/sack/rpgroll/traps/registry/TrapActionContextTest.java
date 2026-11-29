package com.sack.rpgroll.traps.registry;

import com.sack.rpgroll.traps.core.TrapAction;
import com.sack.rpgroll.traps.core.TrapBlockConfig;
import com.sack.rpgroll.traps.core.TrapDefinition;
import com.sack.rpgroll.traps.core.TrapDisguiseConfig;
import com.sack.rpgroll.traps.core.TrapManager;
import com.sack.rpgroll.traps.core.TrapState;
import com.sack.rpgroll.traps.core.TrapTrigger;
import com.sack.rpgroll.traps.condition.TrapConditionEvaluator;
import com.sack.rpgroll.traps.engine.TrapEngine;
import com.sack.rpgroll.traps.location.PlacedTrapManager;
import com.sack.rpgroll.traps.location.PlacedTrap;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Zombie;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class TrapActionContextTest {

    private final TrapDefinition definition = new TrapDefinition("landmine", "Landmine", "", null,
            TrapTrigger.PRESSURE, Map.of(), 1.5, List.of(), List.of(), 0, -1, List.of(),
            TrapBlockConfig.none(), TrapDisguiseConfig.none());

    @Test
    void anchorLocationPrefersPlacedTrapLocationOverOverride() {
        PlacedTrap placed = new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null, null, -1, 0);
        Location override = mock(Location.class);
        World world = mock(World.class);

        try (MockedStatic<Bukkit> bukkitMock = mockStatic(Bukkit.class)) {
            bukkitMock.when(() -> Bukkit.getWorld("world")).thenReturn(world);

            TrapActionContext ctx = new TrapActionContext(placed, definition, mock(LivingEntity.class), null,
                    override, null);

            Location anchor = ctx.anchorLocation();

            assertEquals(world, anchor.getWorld());
            assertEquals(1, anchor.getBlockX());
            assertNotSame(override, anchor);
        }
    }

    @Test
    void anchorLocationFallsBackToOverrideWhenNoPlacedTrap() {
        Location override = mock(Location.class);

        TrapActionContext ctx = new TrapActionContext(null, null, mock(LivingEntity.class), null, override, "turret");

        assertSame(override, ctx.anchorLocation());
    }

    @Test
    void anchorLocationIsNullWhenNeitherPlacedNorOverridePresent() {
        TrapActionContext ctx = new TrapActionContext(null, null, mock(LivingEntity.class), null, null, "turret");

        assertNull(ctx.anchorLocation());
    }

    @Test
    void triggeringPlayerReturnsTargetWhenItIsAPlayer() {
        Player player = mock(Player.class);
        TrapActionContext ctx = new TrapActionContext(null, null, player, null, null, null);

        assertSame(player, ctx.triggeringPlayer());
    }

    @Test
    void triggeringPlayerIsNullWhenTargetIsNonPlayerLivingEntity() {
        LivingEntity mob = mock(LivingEntity.class);
        TrapActionContext ctx = new TrapActionContext(null, null, mob, null, null, null);

        assertNull(ctx.triggeringPlayer());
    }

    @Test
    void sourceIdPrefersDefinitionIdOverSourceLabel() {
        TrapActionContext ctx = new TrapActionContext(null, definition, mock(LivingEntity.class), null, null,
                "turret-1");

        assertEquals("landmine", ctx.sourceId());
    }

    @Test
    void sourceIdFallsBackToSourceLabelWhenNoDefinition() {
        TrapActionContext ctx = new TrapActionContext(null, null, mock(LivingEntity.class), null, null, "turret-1");

        assertEquals("turret-1", ctx.sourceId());
    }

    @Test
    void contextAffectsUsesRules() {
        UUID owner = UUID.randomUUID();
        Plugin plugin = mock(Plugin.class);
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        TrapEngine engine = new TrapEngine(plugin, mock(TrapManager.class), mock(PlacedTrapManager.class),
                mock(TrapActionRegistry.class), mock(TrapConditionEvaluator.class));
        PlacedTrap owned = new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3, 0,
                owner, null);
        PlacedTrap unowned = new PlacedTrap("p2", "landmine", "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3,
                0);
        Player ally = mock(Player.class);
        when(ally.getUniqueId()).thenReturn(owner);

        assertFalse(new TrapActionContext(owned, definition, ally, engine, null, null).affects(ally, true));
        assertTrue(new TrapActionContext(owned, definition, ally, engine, null, null).affects(mock(Zombie.class), true));
        assertTrue(new TrapActionContext(unowned, definition, ally, engine, null, null).affects(ally, true));
        // Torreta: sin motor, mantiene su propio criterio de objetivo.
        assertTrue(new TrapActionContext(null, null, ally, null, null, "turret").affects(ally, true));
    }

    @Test
    void harmfulActionsSkipStrangersInWorldsWithoutPvp() {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getConfig()).thenReturn(new YamlConfiguration());
        TrapEngine engine = new TrapEngine(plugin, mock(TrapManager.class), mock(PlacedTrapManager.class),
                mock(TrapActionRegistry.class), mock(TrapConditionEvaluator.class));
        PlacedTrap owned = new PlacedTrap("p1", "landmine", "world", 1, 2, 3, null, null, null, TrapState.ARMED, 3, 0,
                UUID.randomUUID(), null);
        World noPvp = mock(World.class);
        when(noPvp.getPVP()).thenReturn(false);
        Player stranger = mock(Player.class);
        when(stranger.getUniqueId()).thenReturn(UUID.randomUUID());
        when(stranger.getGameMode()).thenReturn(GameMode.SURVIVAL);
        when(stranger.getWorld()).thenReturn(noPvp);
        TrapActionContext ctx = new TrapActionContext(owned, definition, stranger, engine, null, null);

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

            assertFalse(ctx.affects(stranger, true));
            assertTrue(ctx.affects(stranger, false));
        }
    }
}
