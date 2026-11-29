package com.sack.rpgroll.common.block;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProtectionTest {

    @Test
    void checksPermissionsWithoutPublishingRealBlockEvents() {
        PluginManager plugins = mock(PluginManager.class);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            Block block = mock(Block.class);
            when(block.getType()).thenReturn(Material.STONE);
            Player player = mock(Player.class);

            assertTrue(Protection.canBreak(player, block));
            assertTrue(Protection.canPlace(player, List.of(block), null));
            verify(plugins, times(2)).callEvent(isA(BlockPermissionEvent.class));
            verify(plugins, never()).callEvent(isA(BlockBreakEvent.class));
            verify(plugins, never()).callEvent(isA(BlockPlaceEvent.class));
        }
    }

    @Test
    void honorsCancellationOfPermissionChecks() {
        PluginManager plugins = mock(PluginManager.class);
        doAnswer(invocation -> {
            BlockPermissionEvent query = invocation.getArgument(0);
            query.setCancelled(true);
            return null;
        }).when(plugins).callEvent(isA(BlockPermissionEvent.class));

        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getPluginManager).thenReturn(plugins);
            Block block = mock(Block.class);
            Player player = mock(Player.class);

            assertFalse(Protection.canBreak(player, block));
            assertFalse(Protection.canPlace(player, List.of(block), null));
            assertFalse(Protection.testing());
        }
    }
}
