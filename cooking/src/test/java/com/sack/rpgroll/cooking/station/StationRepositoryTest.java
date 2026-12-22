package com.sack.rpgroll.cooking.station;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.model.StationKind;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StationRepositoryTest {

    private final World world = new World();

    private Station millWithWheat(int batches) {
        Station mill = world.place(StationKind.MILL);
        assertEquals(batches, world.service.enqueue(world.player(Live.inventory(Live.stack(own("mc:wheat"), 64))), mill,
                world.content.recipe("flour").orElseThrow(), batches));
        return mill;
    }

    private Station reloaded() {
        return world.service.at(world.block(0, 64, 0)).orElseThrow();
    }

    private static Map<?, Integer> outputs(Station station) {
        return Live.count(station.state().outputs().toArray(ItemStack[]::new));
    }

    /** Un corte de luz justo después de encargar: la cola ya estaba escrita. */
    @Test
    void writesEveryChange() {
        millWithWheat(3);
        world.restart();
        assertEquals(2, reloaded().state().queue().getFirst().batches().size());
        assertEquals("flour", reloaded().state().running().recipe());
    }

    @Test
    void chunkReloadContinuesWithoutRepeating() {
        millWithWheat(3);
        world.run(100);
        world.service.unload(world.chunk);
        assertTrue(world.service.at(world.block(0, 64, 0)).isEmpty());
        world.service.load(world.chunk);
        assertEquals(100, reloaded().state().running().done());

        world.service.unload(world.chunk);
        world.time += 300; // el resto de la primera y media segunda, con el chunk descargado
        world.service.load(world.chunk);
        assertEquals(Map.of(own("flour"), 4, own("bran"), 2), outputs(reloaded()));
        world.run(400);
        assertEquals(Map.of(own("flour"), 6, own("bran"), 3), outputs(reloaded()));
    }

    @Test
    void offlineProgressIsCapped() {
        Station barrel = world.place(StationKind.MILL);
        world.service.enqueue(world.player(Live.inventory(Live.stack(own("mc:wheat"), 32))), barrel,
                world.content.recipe("flour").orElseThrow(), 16);
        barrel.state().progress(-1_000_000);
        world.service.unload(world.chunk);
        world.time += 10_000_000;
        world.service.load(world.chunk);
        assertEquals(StationService.MAX_OFFLINE - 1_000_000, reloaded().state().running().done());
    }

    @Test
    void unknownVersionLocksAndSurvives() {
        millWithWheat(1);
        byte[] bytes = world.saved.values().iterator().next();
        bytes[0] = 99;
        byte[] before = Arrays.copyOf(bytes, bytes.length);
        world.restart();
        Station station = reloaded();
        assertTrue(station.locked());
        world.run(100);
        assertFalse(world.service.allowed(world.player(Live.inventory()), station));
        assertFalse(world.service.breakAt(station, true));
        world.service.unload(world.chunk);
        assertArrayEquals(before, world.saved.values().iterator().next());
    }

    /** Alguien quitó el bloque sin eventos (WorldEdit, /setblock): al cargar se suelta lo que tenía. */
    @Test
    void missingBlockDropsTheContents() {
        Block block = millWithWheat(2).block();
        world.service.unload(world.chunk);
        block.setType(Material.STONE);
        world.service.load(world.chunk);
        assertTrue(world.service.at(block).isEmpty());
        assertEquals(Map.of(own("mc:wheat"), 4, own("mill"), 1), Live.count(world.dropped.toArray(ItemStack[]::new)));
        assertEquals(Material.STONE, block.getType());
    }

    @Test
    void positionsBelowZeroAndTwoStations() {
        world.service.place(world.player(Live.inventory()), world.block(-5, -60, 14), StationKind.POT);
        world.place(StationKind.MILL);
        world.restart();
        assertEquals(StationKind.POT, world.service.at(world.block(-5, -60, 14)).orElseThrow().state().kind());
        assertEquals(StationKind.MILL, reloaded().state().kind());
    }

    /** Unos datos rotos no se borran ni se llevan por delante a las demás estaciones del chunk. */
    @Test
    void brokenDataLocksOnlyThatStation() {
        Block broken = millWithWheat(1).block();
        Station other = world.service.place(world.player(Live.inventory()), world.block(4, 64, 0), StationKind.POT);
        NamespacedKey key = world.saved.keySet().stream().filter(k -> k.getKey().endsWith("0_64_0")).findFirst().orElseThrow();
        for (byte[] bytes : List.of(Arrays.copyOf(world.saved.get(key), 40), new byte[]{1, 0, 0, 3, 'p', 'o', 't'})) {
            world.saved.put(key, bytes);
            world.saved.put(new NamespacedKey("rpgroll_cooking", "station/roto"), bytes);
            world.restart();
            assertTrue(world.service.at(broken).orElseThrow().locked());
            assertFalse(world.service.at(other.block()).orElseThrow().locked());
            assertArrayEquals(bytes, world.saved.get(key));
        }
    }
}
