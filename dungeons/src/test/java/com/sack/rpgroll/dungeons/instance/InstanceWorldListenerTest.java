package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.dungeons.engine.DungeonEngine;
import com.sack.rpgroll.dungeons.engine.DungeonSession;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InstanceWorldListenerTest {

    private final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
    private final World main = mock(World.class);
    private final World instances = mock(World.class);
    private final Location spawn = new Location(main, 0, 64, 0);
    private final DungeonEngine engine = mock(DungeonEngine.class);
    private final Player player = mock(Player.class);
    private final InstanceWorldListener listener;

    InstanceWorldListenerTest() {
        when(main.getName()).thenReturn("world");
        when(main.getSpawnLocation()).thenReturn(spawn);
        when(instances.getName()).thenReturn("rpgroll_instances");
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(main, instances));
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        when(player.getWorld()).thenReturn(instances);
        when(player.getPersistentDataContainer()).thenReturn(mock(PersistentDataContainer.class));
        when(engine.findSessionByPlayer(id)).thenReturn(Optional.empty());
        listener = new InstanceWorldListener(InstancesConfig.from(null), engine);
    }

    @AfterEach
    void close() {
        bukkit.close();
    }

    private void changeWorld() {
        PlayerChangedWorldEvent event = mock(PlayerChangedWorldEvent.class);
        when(event.getPlayer()).thenReturn(player);
        listener.onChangedWorld(event);
    }

    @Test
    void strangerIsSentBack() {
        changeWorld();

        verify(player).teleport(spawn);
    }

    @Test
    void strangerJoiningInsideIsSentBack() {
        PlayerJoinEvent event = mock(PlayerJoinEvent.class);
        when(event.getPlayer()).thenReturn(player);

        listener.onJoin(event);

        verify(player).teleport(spawn);
    }

    @Test
    void adminMayStay() {
        when(player.hasPermission("rpgrolldungeons.admin.*")).thenReturn(true);

        changeWorld();

        verify(player, never()).teleport(any(Location.class));
    }

    @Test
    void aRunMemberMayStay() {
        when(engine.findSessionByPlayer(player.getUniqueId())).thenReturn(Optional.of(mock(DungeonSession.class)));

        changeWorld();

        verify(player, never()).teleport(any(Location.class));
    }

    @Test
    void otherWorldsAreNotWatched() {
        when(player.getWorld()).thenReturn(main);

        changeWorld();

        verify(player, never()).teleport(any(Location.class));
    }

    @Test
    void deathKeepsInventory() {
        PlayerDeathEvent event = mock(PlayerDeathEvent.class);
        when(event.getEntity()).thenReturn(player);
        List<ItemStack> drops = new ArrayList<>(List.of(mock(ItemStack.class)));
        when(event.getDrops()).thenReturn(drops);

        listener.onDeath(event);

        verify(event).setKeepInventory(true);
        verify(event).setKeepLevel(true);
        verify(event).setDroppedExp(0);
        assertTrue(drops.isEmpty());
    }

    @Test
    void naturalSpawnsAreCancelled() {
        Zombie zombie = mock(Zombie.class);
        when(zombie.getWorld()).thenReturn(instances);
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(zombie);
        when(event.getSpawnReason()).thenReturn(SpawnReason.NATURAL);

        listener.onSpawn(event);

        verify(event).setCancelled(true);
    }

    @Test
    void pluginSpawnsAreAllowed() {
        Zombie zombie = mock(Zombie.class);
        when(zombie.getWorld()).thenReturn(instances);
        CreatureSpawnEvent event = mock(CreatureSpawnEvent.class);
        when(event.getEntity()).thenReturn(zombie);
        when(event.getSpawnReason()).thenReturn(SpawnReason.CUSTOM);

        listener.onSpawn(event);

        verify(event, never()).setCancelled(true);
    }
}
