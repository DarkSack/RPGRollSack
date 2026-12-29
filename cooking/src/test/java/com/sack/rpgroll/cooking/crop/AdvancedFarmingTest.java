package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.crop.CropService.Advanced;
import com.sack.rpgroll.cooking.crop.CropService.Result;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Macetas, enrejados, invernaderos, cruces y estaciones del año, desde la planta. */
class AdvancedFarmingTest {

    private static final Advanced NONE = new Advanced(false, false, false, false, false);

    private final Garden g = new Garden();

    private Block planter() {
        Block soil = g.world.block(4, 63, 4);
        soil.setType(Material.WAXED_COPPER_GRATE);
        g.planters.add(soil);
        return soil;
    }

    private CropService.Spot spot(Block block) {
        return g.service.at(block).orElseThrow();
    }

    @Test
    void planterHoldsWhatGrowsInSoilButNotTrees() {
        Block soil = planter();
        for (String crop : List.of("lemon", "rice", "shiitake", "ember_root")) {
            assertEquals(Result.NO_SOIL, g.service.plant(g.player, soil, Garden.crop(crop), Garden.seeds(crop, 1)), crop);
        }
        Block block = g.plant("tomato");
        g.run(4 * 4800 + 200);
        assertEquals(Crop.RIPE, g.at(block).stage);
        g.planters.clear();
        soil.setType(Material.AIR);
        g.run(200);
        assertTrue(g.service.at(block).isEmpty(), "sin su maceta cae");
        assertTrue(g.dropped("tomato") >= 2);
    }

    /** Apagarlas no destroza lo que ya estaba plantado. */
    @Test
    void planterTurnedOff() {
        planter();
        Block block = g.plant("tomato");
        g.settings = new CropService.Settings(144_000, 256, NONE);
        g.run(300);
        assertTrue(g.service.at(block).isPresent());
        g.service.pop(block, false);
        assertEquals(Result.NO_SOIL, g.sow("tomato", 4, 4));
    }

    @Test
    void trellisHelpsOnlyClimbers() {
        Block block = g.plant("tomato");
        double alone = g.service.speed(spot(block));
        g.trellis = true;
        assertEquals(alone * 1.25, g.service.speed(spot(block)), 1e-9);
        g.run(4 * 4800);
        assertTrue(g.service.harvest(g.player, block));
        assertTrue(g.bag("tomato") >= 3 && g.bag("tomato") <= 4);
        g.service.pop(block, false);
        block = g.plant("onion");
        assertFalse(g.service.climbs(spot(block)));
    }

    @Test
    void greenhouseForgetsClimateAndSeason() {
        g.climate = new Climate(Climate.Heat.COLD, Climate.Damp.NORMAL);
        g.season = Season.WINTER;
        Block block = g.plant("tomato");
        assertEquals(0.25, g.service.speed(spot(block)), 1e-9);
        g.sheltered = true;
        assertEquals(1, g.service.speed(spot(block)), 1e-9);
        g.settings = new CropService.Settings(144_000, 256, NONE);
        assertEquals(0.5, g.service.speed(spot(block)), 1e-9);
    }

    /** Al volver, su invernadero puede no estar cargado aún: cuenta lo que había al irse. */
    @Test
    void awayTimeCountsAsItWasLeft() {
        g.climate = new Climate(Climate.Heat.COLD, Climate.Damp.NORMAL);
        g.sheltered = true;
        Block block = g.plant("tomato");
        g.run(200);
        g.service.unload(g.world.chunk);
        g.sheltered = false;
        g.restart();
        assertTrue(g.at(block).sheltered);
        g.world.time += 4800;
        g.service.tick();
        assertEquals(1, g.at(block).stage);
        assertFalse(g.at(block).sheltered);
    }

    @Test
    void seasons() {
        Crop tomato = Garden.crop("tomato");
        Crop cabbage = Garden.crop("cabbage");
        assertTrue(cabbage.heat().contains(Climate.Heat.COLD));
        assertEquals(List.of(1.0, 1.0, 1.25, 1.0, 0.5), java.util.stream.Stream.of(null, Season.SPRING, Season.SUMMER, Season.AUTUMN, Season.WINTER)
                .map(s -> CropLogic.season(tomato, s)).toList());
        assertEquals(1, CropLogic.season(cabbage, Season.WINTER));
        assertEquals(1, CropLogic.season(cabbage, Season.SUMMER));
        assertEquals(Season.WINTER, Season.byId("winter").orElseThrow());
        assertTrue(Season.byId("monsoon").isEmpty());
    }

    private int crossings(String other, int harvests) {
        assertEquals(Result.OK, g.sow("tomato", 4, 4));
        assertEquals(Result.OK, g.sow(other, 5, 4));
        Block block = g.world.block(4, 64, 4);
        int before = g.bag("bell_pepper_seeds");
        for (int i = 0; i < harvests; i++) {
            g.at(block).stage = Crop.RIPE;
            g.at(g.world.block(5, 64, 4)).stage = Crop.RIPE;
            assertTrue(g.service.harvest(g.player, block));
        }
        g.service.pop(block, false);
        g.service.pop(g.world.block(5, 64, 4), false);
        return g.bag("bell_pepper_seeds") - before;
    }

    @Test
    void crossesNeedTheRightNeighbour() {
        int got = crossings("chili", 300);
        assertTrue(got > 8 && got < 45, "un 8 %: " + got);
        assertEquals(0, crossings("onion", 100));
        g.settings = new CropService.Settings(144_000, 256, NONE);
        assertEquals(0, crossings("chili", 100));
    }

    @Test
    void tellsEachHarvestOnce() {
        List<String> told = new ArrayList<>();
        g.service.onHarvest((player, spot, items) -> told.add(spot.crop().id() + " " + items.getFirst().getAmount()));
        Block block = g.plant("tomato");
        g.at(block).stage = Crop.RIPE;
        assertTrue(g.service.harvest(g.player, block));
        assertFalse(g.service.harvest(g.player, block));
        assertEquals(List.of("tomato " + g.bag("tomato")), told);
    }

    /** Una máquina o un trabajador: cosecha y replanta, y no cuenta como hecho a mano. */
    @Test
    void aMachineCollects() {
        List<String> byHand = new java.util.ArrayList<>();
        g.service.onHarvest((player, spot, items) -> byHand.add(spot.crop().id()));
        var others = new com.sack.rpgroll.cooking.integration.CookingCrops(g.service);
        Block block = g.plant("tomato");
        assertEquals(new com.sack.rpgroll.common.crop.CropAdapter.State("tomato", false), others.at(block).orElseThrow());
        assertEquals(List.of(), others.harvest(block, null));
        g.at(block).stage = Crop.RIPE;
        g.protectedLand = true;
        assertEquals(List.of(), others.harvest(block, g.player));
        g.protectedLand = false;
        assertTrue(others.at(block).orElseThrow().ripe());
        assertTrue(others.harvest(block, g.player).stream().mapToInt(org.bukkit.inventory.ItemStack::getAmount).sum() >= 2);
        assertEquals(List.of(), others.harvest(block, g.player));
        assertFalse(others.at(block).orElseThrow().ripe());
        assertEquals(List.of(), byHand);
        assertTrue(others.at(g.world.block(9, 64, 9)).isEmpty());
    }
}
