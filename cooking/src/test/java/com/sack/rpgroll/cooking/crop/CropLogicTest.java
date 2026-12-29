package com.sack.rpgroll.cooking.crop;

import com.sack.rpgroll.cooking.crop.Climate.Damp;
import com.sack.rpgroll.cooking.crop.Climate.Heat;
import com.sack.rpgroll.cooking.model.Quality;
import com.sack.rpgroll.cooking.plan.Bundled;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropLogicTest {

    private static final Climate PLAINS = new Climate(Heat.TEMPERATE, Damp.NORMAL);
    private static final Climate TAIGA = new Climate(Heat.COLD, Damp.NORMAL);

    private final Crop tomato = Bundled.get().crop("tomato").orElseThrow();
    private final Crop onion = Bundled.get().crop("onion").orElseThrow();
    private final Crop lemon = Bundled.get().crop("lemon").orElseThrow();

    private static Plant ripe(Crop crop) {
        Plant plant = new Plant(crop.id(), 0);
        plant.stage = Crop.RIPE;
        return plant;
    }

    private static Soil soil(int fertility) {
        return new Soil(fertility, null);
    }

    @Test
    void speeds() {
        Plant plant = new Plant("tomato", 0);
        assertEquals(1, CropLogic.speed(tomato, tomato.likes(PLAINS), true, soil(50), plant), 1e-9);
        assertEquals(0.5 * 0.6 * 0.75, CropLogic.speed(tomato, tomato.likes(TAIGA), false, soil(10), plant), 1e-9);
        assertEquals(1.15, CropLogic.speed(tomato, tomato.likes(PLAINS), true, soil(70), plant), 1e-9);
        plant.boosted = true;
        assertEquals(1.3 * 1.5, CropLogic.speed(tomato, tomato.likes(PLAINS), true, soil(100), plant), 1e-9);
    }

    @Test
    void treesDoNotNeedWater() {
        assertEquals(1, CropLogic.speed(lemon, lemon.likes(new Climate(Heat.WARM, Damp.DRY)), false, soil(50), new Plant("lemon", 0)), 1e-9);
    }

    @Test
    void oneBigStepEqualsMany() {
        Plant one = new Plant("tomato", 0);
        Plant many = new Plant("tomato", 0);
        CropLogic.advance(one, tomato, 10_000, 0.69, Crop.RIPE);
        for (int i = 0; i < 100; i++) {
            CropLogic.advance(many, tomato, 100, 0.69, Crop.RIPE);
        }
        assertEquals(1, one.stage);
        assertEquals(one.stage, many.stage);
        assertEquals(one.progress, many.progress, 1e-6);
    }

    @Test
    void doesNotGrowPastRipe() {
        Plant plant = new Plant("tomato", 0);
        assertFalse(CropLogic.advance(plant, tomato, 4799, 1, Crop.RIPE));
        assertTrue(CropLogic.advance(plant, tomato, 1_000_000, 1, Crop.RIPE));
        assertEquals(Crop.RIPE, plant.stage);
        assertEquals(0, plant.progress);
        assertFalse(CropLogic.advance(plant, tomato, 1_000_000, 1, Crop.RIPE));
    }

    @Test
    void waitsForRoom() {
        Plant plant = new Plant("corn", 0);
        Crop corn = Bundled.get().crop("corn").orElseThrow();
        CropLogic.advance(plant, corn, 1_000_000, 1, 1);
        assertEquals(1, plant.stage);
        CropLogic.advance(plant, corn, 1, 1, Crop.RIPE);
        assertEquals(2, plant.stage, "con sitio, sigue; y solo una etapa, sin cobrar la espera");
    }

    @Test
    void harvestTwice() {
        Plant plant = ripe(tomato);
        int got = CropLogic.harvest(plant, tomato, soil(50), new Random(1));
        assertTrue(got >= 2 && got <= 3);
        assertEquals(3, plant.stage);
        assertEquals(0, CropLogic.harvest(plant, tomato, soil(50), new Random(1)));
    }

    @Test
    void harvestedOnionStartsAgain() {
        Plant plant = ripe(onion);
        CropLogic.harvest(plant, onion, soil(50), new Random(1));
        assertEquals(0, plant.stage);
    }

    @Test
    void richSoilGivesMore() {
        assertEquals(CropLogic.harvest(ripe(tomato), tomato, soil(50), new Random(3)) + 1,
                CropLogic.harvest(ripe(tomato), tomato, soil(90), new Random(3)));
        int extra = 0;
        Random random = new Random(7);
        for (int i = 0; i < 2000; i++) {
            extra += CropLogic.harvest(ripe(tomato), tomato, soil(70), random);
        }
        assertEquals(3.0, extra / 2000.0, 0.1);
    }

    @Test
    void fertilizersAreSpent() {
        Plant plant = ripe(tomato);
        plant.boosted = true;
        plant.rich = true;
        assertTrue(CropLogic.harvest(plant, tomato, soil(50), new Random(1)) >= 4);
        assertFalse(plant.rich);
        assertFalse(plant.boosted);
    }

    @Test
    void fruitComesBackOnItsOwnClock() {
        Plant fruit = new Plant("lemon", 0);
        fruit.fruit = true;
        fruit.stage = Crop.RIPE - 1;
        assertFalse(CropLogic.advance(fruit, lemon, 11_999, 1, Crop.RIPE));
        assertTrue(CropLogic.advance(fruit, lemon, 1, 1, Crop.RIPE));
        assertTrue(CropLogic.harvest(fruit, lemon, Soil.FRESH, new Random(1)) >= 1);
        assertEquals(Crop.RIPE - 1, fruit.stage);
    }

    /** Cuántas de mil salen de cada calidad. */
    private Map<Quality, Integer> thousand(Climate climate, boolean wet, int fertility, boolean fine, double extra) {
        Map<Quality, Integer> out = new EnumMap<>(Quality.class);
        Random random = new Random(11);
        Plant plant = ripe(tomato);
        plant.fine = fine;
        for (int i = 0; i < 1000; i++) {
            out.merge(CropLogic.quality(plant, tomato, tomato.likes(climate), wet, soil(fertility), extra, random), 1, Integer::sum);
        }
        return out;
    }

    @Test
    void careMakesBetterHarvests() {
        assertEquals(Set.of(Quality.COMMON), thousand(TAIGA, false, 10, false, 0).keySet());
        assertEquals(500, thousand(PLAINS, true, 50, false, 0).get(Quality.GOOD), 60);
        assertEquals(Set.of(Quality.GOOD), thousand(PLAINS, true, 70, false, 0).keySet());
        assertEquals(Set.of(Quality.EXCELLENT), thousand(PLAINS, true, 100, true, 0).keySet());
    }

    /** Ni con todo a favor pasa de excelente: lo demás es cosa de cocinar. */
    @Test
    void aHarvestIsNeverGourmet() {
        assertEquals(Set.of(Quality.EXCELLENT), thousand(PLAINS, true, 100, true, 100).keySet());
    }

    @Test
    void theQualityFertilizerIsSpentToo() {
        Plant plant = ripe(tomato);
        plant.fine = true;
        CropLogic.harvest(plant, tomato, soil(50), new Random(1));
        assertFalse(plant.fine);
    }
}
