package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.item.Live;
import com.sack.rpgroll.cooking.crop.CropService.Result;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropServiceTest {

    private final Garden g = new Garden();

    @Test
    void plantGrowHarvest() {
        Block block = g.plant("tomato");
        assertEquals("sprout_broad", g.looks.get(block));
        g.run(4 * 4800 - 200);
        assertEquals(3, g.at(block).stage);
        assertFalse(g.service.harvest(g.player, block));
        g.run(400);
        assertEquals("tomato_4", g.looks.get(block));
        assertTrue(g.service.harvest(g.player, block));
        assertTrue(g.bag("tomato") >= 2 && g.bag("tomato") <= 3);
        assertTrue(g.bag("tomato_seeds") >= 1);
        assertEquals("tomato_3", g.looks.get(block));
    }

    @Test
    void replantUsesOneSeed() {
        Block block = g.plant("onion");
        g.run(4 * 4200 + 200);
        assertTrue(g.service.harvest(g.player, block));
        assertEquals("sprout_thin", g.looks.get(block));
        assertTrue(g.bag("onion") >= 2);
        assertTrue(g.bag("onion_seeds") <= 1, "una se queda sembrada");
    }

    @Test
    void twoPlayersHarvestOnce() {
        Block block = g.plant("tomato");
        g.run(4 * 4800 + 200);
        assertTrue(g.service.harvest(g.player, block));
        int got = g.bag("tomato");
        assertFalse(g.service.harvest(g.player, block));
        assertEquals(got, g.bag("tomato"));
    }

    @Test
    void fullBagDropsAtTheirFeet() {
        Block block = g.plant("tomato");
        g.run(4 * 4800 + 200);
        java.util.Arrays.fill(g.bag, Live.stack(own("mc:dirt"), 64));
        assertTrue(g.service.harvest(g.player, block));
        assertTrue(g.dropped("tomato") >= 2);
    }

    @Test
    void protectedLand() {
        Block block = g.plant("tomato");
        g.run(4 * 4800 + 200);
        g.protectedLand = true;
        assertFalse(g.service.harvest(g.player, block));
        assertEquals(Crop.RIPE, g.at(block).stage);
        ItemStack compost = Live.stack(own("compost"), 3);
        assertFalse(g.service.feed(g.player, block, compost));
        assertEquals(Result.DENIED, g.sow("onion", 6, 6));
    }

    @Test
    void needsSoilAndRoom() {
        Block stone = g.world.block(1, 63, 1);
        stone.setType(Material.STONE);
        assertEquals(Result.NO_SOIL, g.service.plant(g.player, stone, Garden.crop("tomato"), Garden.seeds("tomato", 1)));
        Block grass = g.world.block(2, 63, 1);
        grass.setType(Material.GRASS_BLOCK);
        assertEquals(Result.NO_SOIL, g.service.plant(g.player, grass, Garden.crop("tomato"), Garden.seeds("tomato", 1)));
        assertEquals(Result.OK, g.service.plant(g.player, grass, Garden.crop("lemon"), Garden.seeds("lemon", 1)));
        g.plant("tomato");
        assertEquals(Result.NO_ROOM, g.sow("onion", 4, 4));
    }

    /** Cada uno en su suelo y en ningún otro. */
    @ParameterizedTest
    @CsvSource({"tomato,FARMLAND", "lemon,GRASS_BLOCK", "rice,WATER", "shiitake,OAK_LOG", "ember_root,SOUL_SAND"})
    void eachBed(String crop, Material bed) {
        for (Material type : List.of(Material.FARMLAND, Material.GRASS_BLOCK, Material.WATER, Material.OAK_LOG, Material.SOUL_SAND)) {
            Block soil = g.world.block(type.ordinal() % 16, 63, 9);
            soil.setType(type);
            boolean fits = type == bed || crop.equals("lemon") && type == Material.FARMLAND;
            assertEquals(fits ? Result.OK : Result.NO_SOIL, g.service.plant(g.player, soil, Garden.crop(crop), Garden.seeds(crop, 1)), type::name);
        }
    }

    @Test
    void onlyStillShallowWater() {
        Block water = g.world.block(4, 63, 4);
        water.setType(Material.WATER);
        g.shallow = false;
        assertEquals(Result.NO_SOIL, g.sow("rice", 4, 4));
        g.shallow = true;
        assertEquals(Result.OK, g.sow("rice", 4, 4));
    }

    /** Agua recogida o tronco picado: suelta lo suyo una vez. */
    @ParameterizedTest
    @CsvSource({"rice,WATER", "shiitake,OAK_LOG"})
    void losesItsBed(String crop, Material bed) {
        g.lit = !crop.equals("shiitake");
        for (boolean ripe : new boolean[]{false, true}) {
            g.world.block(4, 63, 4).setType(bed);
            Block block = g.plant(crop);
            if (ripe) {
                g.run(9 * Garden.crop(crop).stageTicks());
                assertEquals(Crop.RIPE, g.at(block).stage);
            }
            g.world.dropped.clear();
            g.world.block(4, 63, 4).setType(Material.AIR);
            g.run(200);
            g.run(200);
            assertTrue(g.service.at(block).isEmpty());
            assertEquals(Material.AIR, block.getType());
            assertEquals(ripe, g.dropped(crop) >= 2);
            assertTrue(g.dropped(crop + "_seeds") >= 1 && g.dropped(crop + "_seeds") <= 2);
        }
    }

    @Test
    void growsOnlyWithItsLight() {
        g.world.block(4, 63, 4).setType(Material.WATER);
        Block lotus = g.plant("moon_lotus");
        g.run(9600 + 200);
        assertEquals(0, g.at(lotus).stage, "de día espera");
        g.night = true;
        g.run(5000);
        g.night = false;
        g.run(9600);
        g.night = true;
        g.run(5000);
        assertEquals(1, g.at(lotus).stage, "no pierde lo de la noche anterior");
        g.world.block(6, 63, 6).setType(Material.OAK_LOG);
        assertEquals(Result.OK, g.sow("shiitake", 6, 6));
        Block shiitake = g.world.block(6, 64, 6);
        g.run(6000);
        assertEquals(0, g.at(shiitake).stage);
        g.lit = false;
        g.run(12_200); // fuera de su humedad, a la mitad
        assertEquals(1, g.at(shiitake).stage);
    }

    @Test
    void limitPerChunk() {
        g.settings = new CropService.Settings(144_000, 2, Garden.ALL);
        assertEquals(Result.OK, g.sow("tomato", 0, 0));
        assertEquals(Result.OK, g.sow("tomato", 1, 0));
        assertEquals(Result.FULL, g.sow("tomato", 2, 0));
        assertEquals(Material.AIR, g.world.block(2, 64, 0).getType());
    }

    @Test
    void harvestIsWrittenAtOnce() {
        Block block = g.plant("tomato");
        g.run(4 * 4800 + 200);
        g.service.harvest(g.player, block);
        g.restart(); // un corte: sin guardar nada al cerrar
        assertEquals(3, g.at(block).stage);
        assertFalse(g.service.harvest(g.player, block));
    }

    @Test
    void offlineGrowthIsCapped() {
        g.settings = new CropService.Settings(5000, 256, Garden.ALL);
        Block block = g.plant("tomato");
        g.service.unload(g.world.chunk);
        g.world.time += 720_000;
        g.restart();
        g.run(100);
        assertEquals(1, g.at(block).stage);
    }

    /** Descargar un mundo entero no avisa chunk por chunk. */
    @Test
    void worldUnloaded() {
        Block block = g.plant("tomato");
        g.service.unload(org.mockito.Mockito.mock(org.bukkit.World.class));
        assertTrue(g.service.at(block).isPresent());
        g.service.unload(g.world.world);
        assertTrue(g.repository.loaded().isEmpty());
        g.service.load(g.world.chunk);
        assertTrue(g.service.at(block).isPresent());
    }

    @Test
    void replacedBlockIsForgotten() {
        Block block = g.plant("tomato");
        block.setType(Material.STONE);
        g.run(200);
        assertTrue(g.service.at(block).isEmpty());
        assertEquals(Material.STONE, block.getType());
        assertTrue(g.world.dropped.isEmpty());
        assertTrue(g.world.saved.isEmpty(), "un campo vacío no deja rastro");
    }

    /** WorldEdit o un comando la quitan sin avisar: el siguiente clic no puede caer en una planta que ya no está. */
    @Test
    void clearedLandCanBeSownAtOnce() {
        Block block = g.plant("tomato");
        g.run(4 * 4800 + 200);
        block.setType(Material.AIR);
        assertTrue(g.service.at(block).isEmpty());
        assertFalse(g.service.harvest(g.player, block));
        assertEquals(Result.OK, g.sow("onion", 4, 4));
        assertEquals("onion", g.at(block).crop);
        g.run(200);
        assertEquals("onion", g.at(block).crop);
    }

    @Test
    void darkStopsIt() {
        Block block = g.plant("tomato");
        g.lit = false;
        g.run(10_000);
        g.lit = true;
        g.run(200);
        assertEquals(0, g.at(block).stage);
    }

    @Test
    void feeding() {
        Block block = g.plant("tomato");
        ItemStack compost = Live.stack(own("compost"), 5);
        assertTrue(g.service.feed(g.player, block, compost));
        assertEquals(4, compost.getAmount());
        assertEquals(75, g.service.at(block).orElseThrow().soil().fertility());
        assertTrue(g.service.feed(g.player, block, compost));
        assertFalse(g.service.feed(g.player, block, compost), "ya está al máximo");
        assertEquals(3, compost.getAmount());
        ItemStack growth = Live.stack(own("growth_fertilizer"), 2);
        assertTrue(g.service.feed(g.player, block, growth));
        assertFalse(g.service.feed(g.player, block, growth));
        ItemStack fine = Live.stack(own("quality_fertilizer"), 2);
        assertTrue(g.service.feed(g.player, block, fine));
        assertFalse(g.service.feed(g.player, block, fine));
        assertEquals(1, fine.getAmount());
        ItemStack bone = Live.stack(own("mc:bone_meal"), 64);
        for (int i = 0; i < 4; i++) {
            assertTrue(g.service.feed(g.player, block, bone));
        }
        assertEquals(1, g.at(block).stage);
        assertEquals("tomato_1", g.looks.get(block));
        assertFalse(g.service.feed(g.player, block, Live.stack(own("mc:stick"), 1)));
    }

    @Test
    void soilRemembersAfterReplanting() {
        Block block = g.plant("onion");
        g.run(4 * 4200 + 200);
        g.service.harvest(g.player, block);
        assertTrue(g.service.pop(block, true));
        assertEquals(1, g.dropped("onion_seeds"));
        assertEquals(Result.OK, g.sow("onion", 4, 4));
        assertEquals(new Soil(42, "onion"), g.service.at(block).orElseThrow().soil());
    }

    @Test
    void tallCornNeedsRoomAndIsOnePlant() {
        Block block = g.plant("corn");
        Block top = Garden.above(block);
        top.setType(Material.STONE);
        g.run(30_000);
        assertEquals(1, g.at(block).stage);
        top.setType(Material.AIR);
        g.run(200);
        assertEquals("corn_2", g.looks.get(block));
        assertEquals("corn_2_top", g.looks.get(top));
        assertEquals(g.at(block), g.at(top));
        assertTrue(g.service.pop(top, true));
        assertEquals(Material.AIR, block.getType());
        assertEquals(Material.AIR, top.getType());
        assertEquals(1, g.dropped("corn_seeds"));
        assertFalse(g.service.pop(block, true));
    }

    @Test
    void ripeCornLosesBothHalves() {
        Block block = g.plant("corn");
        g.run(4 * 6000 + 400);
        assertEquals("corn_4_top", g.looks.get(Garden.above(block)));
        assertTrue(g.service.breakAt(g.player, Garden.above(block), true));
        assertEquals(Material.AIR, Garden.above(block).getType());
        assertEquals(Material.AIR, block.getType());
        assertTrue(g.dropped("corn") >= 2);
    }

    @Test
    void harvestedCornShrinks() {
        Block block = g.plant("corn");
        g.run(4 * 6000 + 400);
        assertTrue(g.service.harvest(g.player, Garden.above(block)));
        assertEquals("sprout_thin", g.looks.get(block));
        assertEquals(Material.AIR, Garden.above(block).getType());
    }

    @Test
    void losingItsSoilPopsIt() {
        Block block = g.plant("tomato");
        g.run(4 * 4800 + 200);
        g.soil(4, 4).setType(Material.DIRT);
        g.service.touched(block);
        g.service.tick();
        assertTrue(g.service.at(block).isEmpty());
        assertEquals(Material.AIR, block.getType());
        assertTrue(g.dropped("tomato") >= 2 && g.dropped("tomato_seeds") >= 1);
    }

    @Test
    void neighbourChangeIsRepaired() {
        Block block = g.plant("tomato");
        g.looks.put(block, "hilo torcido");
        g.service.touched(block);
        g.service.tick();
        assertEquals("sprout_broad", g.looks.get(block));
    }

    @Test
    void unreadableChunkIsNotTouched() {
        Block block = g.plant("tomato");
        byte[] data = {9, 9, 9};
        g.world.saved.replaceAll((k, v) -> data);
        g.restart();
        assertTrue(g.service.at(block).isEmpty());
        assertEquals(Result.DENIED, g.sow("tomato", 5, 5));
        g.service.unload(g.world.chunk);
        assertEquals(data, g.world.saved.values().iterator().next());
    }

    // ---- árboles

    private Block tree() {
        Block block = g.plant("lemon");
        g.run(2 * 4 * 9600 + 400); // en clima templado va a la mitad
        return block;
    }

    @Test
    void growsWithFruit() {
        Block trunk = tree();
        assertEquals(Material.ACACIA_LOG, trunk.getType());
        assertTrue(g.service.at(trunk).isEmpty());
        long fruits = g.looks.values().stream().filter("lemon_fruit"::equals).count();
        assertEquals(4, fruits);
        g.looks.keySet().forEach(b -> assertEquals(Material.ACACIA_LEAVES, Garden.above(b).getType()));
    }

    @Test
    void blockedWaits() {
        Block sapling = g.plant("lemon");
        Block stone = g.world.block(4, 68, 4);
        stone.setType(Material.STONE);
        g.run(2 * 4 * 9600 + 400);
        assertEquals("lemon_young", g.looks.get(sapling));
        assertEquals(Material.AIR, g.world.block(4, 66, 4).getType());
        assertFalse(g.service.harvest(g.player, sapling), "un árbol joven no se cosecha");
        stone.setType(Material.AIR);
        g.growAllowed = false;
        g.run(200);
        assertEquals("lemon_young", g.looks.get(sapling));
        g.growAllowed = true;
        g.run(200);
        assertEquals(Material.ACACIA_LOG, sapling.getType());
    }

    /** El maíz quitado por una orden dejaba su mitad de arriba flotando al volver a sembrar. */
    @Test
    void oldTopIsClearedWhenSowing() {
        Block block = g.plant("corn");
        g.run(3 * Garden.crop("corn").stageTicks() + 200);
        Block top = block.getRelative(BlockFace.UP);
        assertEquals(Material.TRIPWIRE, top.getType());
        block.setType(Material.AIR);
        assertEquals(Result.OK, g.sow("tomato", 4, 4));
        assertEquals(Material.AIR, top.getType());
    }

    /** Un cultivo que falla no para a los demás de su chunk ni tumba la reparación. */
    @Test
    void oneFailureDoesNotStopTheRest() {
        g.sow("tomato", 4, 4);
        g.sow("onion", 5, 4);
        Block bad = Garden.above(g.soil(4, 4));
        Block good = Garden.above(g.soil(5, 4));
        g.broken = bad;
        g.run(4 * 4800 + 200);
        assertEquals(Crop.RIPE, g.at(good).stage);
        g.service.touched(bad);
        g.looks.put(good, "torcido");
        g.service.touched(good);
        g.service.tick();
        assertEquals("onion_4", g.looks.get(good));
    }

    /** Dejó de ser árbol en su archivo: la fruta colgada se queda quieta. */
    @Test
    void fruitOfAFormerTree() {
        tree();
        Block fruit = g.looks.keySet().iterator().next();
        g.repository.get(g.world.chunk).plants.replaceAll((cell, old) -> {
            Plant plant = new Plant("tomato", 0);
            plant.fruit = old.fruit;
            plant.stage = Crop.RIPE;
            return plant;
        });
        g.run(200);
        assertEquals(Material.TRIPWIRE, fruit.getType());
        assertFalse(g.service.harvest(g.player, fruit));
    }

    @Test
    void acrossChunks() {
        org.mockito.Mockito.when(g.world.world.isChunkLoaded(org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.anyInt())).thenReturn(false);
        assertEquals("lemon_young", g.looks.get(tree()));
    }

    @Test
    void fruitRegrowsAndFallsWithItsLeaf() {
        tree();
        Block fruit = g.looks.keySet().iterator().next();
        g.run(2 * 12_000 + 200);
        assertEquals("lemon_ripe", g.looks.get(fruit));
        assertTrue(g.service.harvest(g.player, fruit));
        assertEquals(0, g.bag("lemon_seeds"));
        assertEquals("lemon_fruit", g.looks.get(fruit));
        assertFalse(g.service.breakAt(g.player, fruit, true), "la verde se queda colgada");
        fruit.getRelative(BlockFace.UP).setType(Material.AIR);
        g.service.touched(fruit);
        g.service.tick();
        assertEquals(0, g.dropped("lemon"));
        assertEquals(Material.AIR, fruit.getType());
        Block ripe = g.looks.keySet().iterator().next();
        ripe.getRelative(BlockFace.UP).setType(Material.AIR);
        g.service.touched(ripe);
        g.service.tick();
        assertTrue(g.dropped("lemon") >= 1);
    }

    /** Vienen de 26.1 a 26.3 o de otro servidor: un cultivo que ya no está en los YAML se queda quieto. */
    @Test
    void cropRemovedFromTheFilesStays() {
        Block block = g.plant("tomato");
        g.world.content = com.sack.rpgroll.cooking.plan.Catalog.get();
        g.run(10_000);
        assertEquals(Material.TRIPWIRE, block.getType());
        assertTrue(g.service.at(block).isPresent());
        assertFalse(g.service.harvest(g.player, block));
        g.world.content = com.sack.rpgroll.cooking.plan.Bundled.get();
        g.run(200);
        assertTrue(g.service.at(block).isPresent());
    }
}
