package com.sack.rpgroll.dungeons.access;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PortalListenerTest {

    @TempDir
    Path dir;

    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final List<String> opened = new ArrayList<>();
    private PortalListener listener;
    private Location at;

    private void setUp(Portal... portals) {
        when(world.getName()).thenReturn("world");
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        PortalStore store = new PortalStore(dir.resolve("portals.yml"));
        for (Portal portal : portals) {
            store.add(portal);
        }
        listener = new PortalListener(store, (who, portal) -> opened.add(portal.id()));
        at = new Location(world, 20, 64, 20);
    }

    private void walk(double x, double z) {
        Location to = new Location(world, x, 64, z);
        PlayerMoveEvent event = mock(PlayerMoveEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getFrom()).thenReturn(at);
        when(event.getTo()).thenReturn(to);
        listener.onMove(event);
        at = to;
    }

    @Test
    void opensOncePerEntry() {
        setUp(new Portal("gate", "crypt", "world", 0, 60, 0, 3, 70, 3));

        walk(1.2, 1.2);
        walk(1.7, 1.4);
        walk(2.3, 1.4);
        assertEquals(List.of("gate"), opened);

        walk(10, 10);
        walk(2, 2);
        assertEquals(List.of("gate", "gate"), opened);
    }

    @Test
    void overlappingPortalsOpenOnlyTheFirst() {
        setUp(new Portal("first", "crypt", "world", 0, 60, 0, 5, 70, 5),
                new Portal("second", "trial_of_ash", "world", 3, 60, 3, 8, 70, 8));

        walk(4, 4);
        walk(7, 7);
        walk(4, 4);

        assertEquals(List.of("first", "second", "first"), opened);
    }

    @Test
    void quittingForgetsThePortal() {
        setUp(new Portal("gate", "crypt", "world", 0, 60, 0, 3, 70, 3));
        walk(1, 1);
        PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(player);

        listener.onQuit(quit);
        at = new Location(world, 1.5, 64, 1.5);
        walk(2, 2);

        assertEquals(List.of("gate", "gate"), opened);
    }
}
