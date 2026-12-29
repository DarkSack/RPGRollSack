package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.crop.Greenhouse.Cell;
import com.sack.rpgroll.cooking.crop.Greenhouse.State;
import com.sack.rpgroll.cooking.station.World;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GreenhouseTest {

    private final World world = new World();
    private final Block controller = world.block(1, 64, 1);

    private static Cell look(Block block) {
        return switch (block.getType()) {
            case GLASS -> Cell.GLASS;
            case STONE -> Cell.WALL;
            case FARMLAND -> Cell.SOIL;
            case BARRIER -> Cell.UNLOADED;
            default -> Cell.EMPTY;
        };
    }

    /** De (1, 64, 1) hacia arriba, con suelo de tierra y todo lo demás de cristal. */
    private void build(int width, int height, int depth) {
        for (int x = 0; x <= width + 1; x++) {
            for (int z = 0; z <= depth + 1; z++) {
                for (int y = 63; y <= 64 + height; y++) {
                    boolean shell = x == 0 || z == 0 || x > width || z > depth || y == 64 + height;
                    if (shell || y == 63) {
                        world.block(x, y, z).setType(y == 63 ? Material.FARMLAND : Material.GLASS);
                    }
                }
            }
        }
    }

    private Greenhouse scan() {
        return Greenhouse.scan(controller, GreenhouseTest::look);
    }

    @Test
    void theLargestOneFits() {
        build(9, 6, 9);
        Greenhouse house = scan();
        assertEquals(State.CLOSED, house.state());
        assertEquals(List.of(9, 6, 9, 100, 9 * 6 * 9), List.of(house.width(), house.height(), house.depth(), house.glass(), house.inside().size()));
        assertTrue(house.inside().contains(world.block(9, 69, 9)));
        assertFalse(house.inside().contains(world.block(10, 69, 9)));
    }

    @Test
    void aLargerOneDoesNot() {
        build(10, 3, 4);
        assertEquals(State.OPEN, scan().state());
        assertNull(scan().where());
    }

    @Test
    void tellsWhereTheHoleIs() {
        build(5, 4, 5);
        for (Block hole : List.of(world.block(6, 65, 3), world.block(3, 68, 2))) {
            hole.setType(Material.AIR);
            assertEquals(State.OPEN, scan().state());
            assertEquals(hole, scan().where());
            hole.setType(Material.GLASS);
        }
        assertTrue(scan().closed());
    }

    @Test
    void theRoofIsAllGlassAndAShelfIsNotRoof() {
        build(4, 4, 4);
        world.block(2, 65, 2).setType(Material.STONE);
        assertTrue(scan().closed());
        world.block(3, 68, 3).setType(Material.STONE);
        assertEquals(State.ROOF, scan().state());
        assertEquals(world.block(3, 68, 3), scan().where());
    }

    @Test
    void halfTheWallsAreGlass() {
        build(3, 2, 3);
        List<Block> walls = new ArrayList<>();
        for (int y = 64; y < 66; y++) {
            for (int i = 1; i <= 3; i++) {
                walls.addAll(List.of(world.block(0, y, i), world.block(4, y, i), world.block(i, y, 0), world.block(i, y, 4)));
            }
        }
        walls.subList(0, 12).forEach(b -> b.setType(Material.STONE));
        assertEquals(50, scan().glass());
        assertTrue(scan().closed());
        walls.get(12).setType(Material.STONE);
        assertEquals(State.WALLS, scan().state());
    }

    @Test
    void doesNotLookIntoUnloadedChunks() {
        build(3, 3, 3);
        world.block(4, 65, 2).setType(Material.BARRIER);
        assertEquals(State.UNLOADED, scan().state());
        assertTrue(scan().inside().isEmpty());
    }

    /** Lo mirado vale unos segundos; después se vuelve a mirar, y al quitar el controlador deja de contar. */
    @Test
    void looksAgainLater() {
        build(3, 3, 3);
        int[] clock = {0};
        List<Block> loaded = new ArrayList<>(List.of(controller));
        Greenhouses houses = new Greenhouses(() -> loaded, GreenhouseTest::look, () -> clock[0]);
        Block plant = world.block(2, 64, 2);
        assertTrue(houses.covers(plant));
        assertFalse(houses.covers(world.block(8, 64, 2)));
        world.block(4, 65, 2).setType(Material.AIR);
        assertTrue(houses.covers(plant));
        clock[0] = Greenhouses.KEEP;
        assertFalse(houses.covers(plant));
        world.block(4, 65, 2).setType(Material.GLASS);
        assertTrue(houses.look(controller).closed());
        assertTrue(houses.covers(plant), "su menú lo mira en el momento");
        loaded.clear();
        clock[0] += Greenhouses.KEEP;
        assertFalse(houses.covers(plant));
    }
}
