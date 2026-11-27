package com.sack.rpgroll.structures.editor;

import org.bukkit.Material;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.data.type.Slab;
import org.bukkit.block.data.type.Stairs;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MaterialEstimatorTest {

    /** Las pruebas no tienen registro de Paper: los bloques que no son ítem, a mano. */
    static final Predicate<Material> IS_ITEM = m -> !Set.of(Material.FIRE, Material.PISTON_HEAD, Material.WATER,
            Material.WALL_TORCH, Material.MOVING_PISTON).contains(m);

    static <T extends BlockData> T data(Class<T> type, Material m) {
        T d = mock(type);
        when(d.getMaterial()).thenReturn(m);
        return d;
    }

    static BlockData data(Material m) {
        return data(BlockData.class, m);
    }

    static Map<String, Integer> estimate(BlockData... blocks) {
        return MaterialEstimator.estimate(List.of(blocks), IS_ITEM);
    }

    @Test void doorHalvesCountOnce() {
        Door low = data(Door.class, Material.OAK_DOOR), high = data(Door.class, Material.OAK_DOOR);
        when(low.getHalf()).thenReturn(Bisected.Half.BOTTOM);
        when(high.getHalf()).thenReturn(Bisected.Half.TOP);
        assertEquals(Map.of("minecraft:oak_door", 1), estimate(low, high));
    }

    @Test void stairsUpsideDownStillCount() {
        Stairs s = data(Stairs.class, Material.OAK_STAIRS);
        when(s.getHalf()).thenReturn(Bisected.Half.TOP);
        assertEquals(Map.of("minecraft:oak_stairs", 1), estimate(s));
    }

    @Test void bedPartsCountOnce() {
        Bed foot = data(Bed.class, Material.RED_BED), head = data(Bed.class, Material.RED_BED);
        when(foot.getPart()).thenReturn(Bed.Part.FOOT);
        when(head.getPart()).thenReturn(Bed.Part.HEAD);
        assertEquals(Map.of("minecraft:red_bed", 1), estimate(foot, head));
    }

    @Test void wallTorchIsATorch() {
        assertEquals(Map.of("minecraft:torch", 1), estimate(data(Material.WALL_TORCH)));
    }

    @Test void sourceWaterIsABucketAndFlowingIsNothing() {
        Levelled source = data(Levelled.class, Material.WATER), flowing = data(Levelled.class, Material.WATER);
        when(source.getLevel()).thenReturn(0);
        when(flowing.getLevel()).thenReturn(3);
        assertEquals(Map.of("minecraft:water_bucket", 1), estimate(source, flowing));
    }

    @Test void airVoidAndBarrierAreNothing() {
        assertEquals(Map.of(), estimate(data(Material.AIR), data(Material.CAVE_AIR), data(Material.STRUCTURE_VOID),
                data(Material.BARRIER)));
    }

    @Test void doubleSlabIsTwoSlabs() {
        Slab dbl = data(Slab.class, Material.OAK_SLAB), half = data(Slab.class, Material.OAK_SLAB);
        when(dbl.getType()).thenReturn(Slab.Type.DOUBLE);
        when(half.getType()).thenReturn(Slab.Type.BOTTOM);
        assertEquals(Map.of("minecraft:oak_slab", 3), estimate(dbl, half));
    }

    @Test void blocksWithoutItemAreNothing() {
        assertEquals(Map.of(), estimate(data(Material.FIRE), data(Material.PISTON_HEAD)));
    }

    @Test void mostUsedFirst() {
        var r = estimate(data(Material.STONE), data(Material.OAK_PLANKS), data(Material.OAK_PLANKS));
        assertEquals(List.of("minecraft:oak_planks", "minecraft:stone"), List.copyOf(r.keySet()));
    }
}
