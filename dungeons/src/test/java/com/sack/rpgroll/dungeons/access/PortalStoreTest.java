package com.sack.rpgroll.dungeons.access;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PortalStoreTest {

    @TempDir
    Path dir;

    @Test
    void portalsRoundTrip() {
        Path file = dir.resolve("portals.yml");
        PortalStore store = new PortalStore(file);
        Portal gate = new Portal("gate", "crypt", "world", 0, 60, 0, 2, 63, 1);
        Portal other = new Portal("other", "trial_of_ash", "world_nether", -5, 10, -5, -3, 12, -3);
        store.add(gate);
        store.add(other);

        PortalStore again = new PortalStore(file);

        assertEquals(List.of(gate, other), again.list());
        assertTrue(again.remove("gate"));
        assertFalse(again.remove("gate"));
        assertEquals(List.of(other), new PortalStore(file).list());
    }

    @Test
    void cornersAreSortedAndInclusive() {
        Portal portal = new Portal("p", "crypt", "world", 2, 63, 1, 0, 60, 0);
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        World nether = mock(World.class);
        when(nether.getName()).thenReturn("world_nether");

        assertTrue(portal.contains(new Location(world, 2.9, 63.5, 1.2)));
        assertTrue(portal.contains(new Location(world, 0, 60, 0)));
        assertFalse(portal.contains(new Location(world, 3, 62, 1)));
        assertFalse(portal.contains(new Location(nether, 1, 61, 0)));
    }

    @Test
    void atGivesTheFirstOfTheList() {
        PortalStore store = new PortalStore(dir.resolve("portals.yml"));
        store.add(new Portal("first", "crypt", "world", 0, 0, 0, 5, 5, 5));
        store.add(new Portal("second", "crypt", "world", 3, 3, 3, 8, 8, 8));
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");

        assertEquals("first", store.at(new Location(world, 4, 4, 4)).orElseThrow().id());
        assertEquals("second", store.at(new Location(world, 7, 7, 7)).orElseThrow().id());
        assertTrue(store.at(new Location(world, 20, 4, 4)).isEmpty());
    }

    @Test
    void replacingKeepsOneWithTheSameId() {
        PortalStore store = new PortalStore(dir.resolve("portals.yml"));
        store.add(new Portal("gate", "crypt", "world", 0, 0, 0, 1, 1, 1));
        store.add(new Portal("gate", "trial_of_ash", "world", 0, 0, 0, 1, 1, 1));

        assertEquals(1, store.list().size());
        assertEquals("trial_of_ash", store.list().get(0).dungeonId());
    }
}
