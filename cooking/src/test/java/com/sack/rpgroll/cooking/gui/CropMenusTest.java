package com.sack.rpgroll.cooking.gui;

import com.sack.rpgroll.cooking.crop.Climate;
import com.sack.rpgroll.cooking.crop.Crop;
import com.sack.rpgroll.cooking.crop.Garden;
import org.bukkit.block.Block;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropMenusTest {

    private final Screen s = new Screen();

    @Test
    void fromTheHubToACropAndItsRecipes() {
        s.open(() -> new HubMenu(s.player, s.services));
        s.click(HubMenu.CROPS);
        assertEquals(37, s.between(0, 44).size());
        s.click(s.slotOf("1 tomato"));
        assertInstanceOf(CropMenu.class, s.current());
        assertEquals(5, s.between(CropMenu.STAGES, CropMenu.STAGES + 4).size());
        assertTrue(s.at(CropMenu.STAGES + 4).contains("crop.ripe"), s.at(CropMenu.STAGES + 4));
        assertTrue(s.at(CropMenu.STAGES).contains("minutes, 4"), s.at(CropMenu.STAGES));
        s.click(CropMenu.USES);
        assertInstanceOf(RecipeMenu.class, s.current());
        s.click(RecipeMenu.BACK);
        assertInstanceOf(CropMenu.class, s.current());
        s.click(CropMenu.BACK);
        assertInstanceOf(CropsMenu.class, s.current());
    }

    @Test
    void everyCropFits() {
        for (Crop crop : s.services.content().crops()) {
            s.open(() -> new CropMenu(s.player, s.services, crop, () -> { }));
            assertEquals(5, s.between(CropMenu.STAGES, CropMenu.STAGES + 4).size(), crop::id);
            boolean waiting = crop.id().equals("apple_tree"); // su sidra llega con los banquetes
            assertEquals(waiting, s.between(CropMenu.USES, CropMenu.USES + 6).isEmpty(), crop::id);
        }
    }

    /** Los bloques y biomas los traduce el juego: ni SHORT_GRASS ni una lista sin nombre. */
    @Test
    void seedSourceIsReadable() {
        for (Crop crop : s.services.content().crops()) {
            s.open(() -> new CropMenu(s.player, s.services, crop, () -> { }));
            String text = s.at(CropMenu.SOURCE);
            assertTrue(text.contains("block.minecraft.") || text.contains("crop.source_chests"), text);
            assertFalse(text.contains("SHORT_GRASS") || text.contains("_LEAVES"), text);
        }
    }

    @Test
    void saysWhereAndWithWhichLight() {
        for (var expected : java.util.Map.of("tomato", List.of("crop.on_farmland"), "rice", List.of("crop.on_water"),
                "shiitake", List.of("crop.on_log", "crop.in_the_dark"), "moon_lotus", List.of("crop.on_water", "crop.at_night"),
                "ember_root", List.of("crop.on_soul")).entrySet()) {
            Crop crop = s.services.content().crop(expected.getKey()).orElseThrow();
            s.open(() -> new CropMenu(s.player, s.services, crop, () -> { }));
            expected.getValue().forEach(key -> assertTrue(s.at(CropMenu.SOIL).contains(key), s.at(CropMenu.SOIL)));
        }
    }

    @Test
    void aRawIngredientOpensItsCrop() {
        s.open(() -> new RecipeMenu(s.player, s.services, own("chopped_onion"), () -> { }));
        assertTrue(s.at(RecipeMenu.INGREDIENTS).contains("crop.see"), s.at(RecipeMenu.INGREDIENTS));
        s.click(RecipeMenu.INGREDIENTS);
        assertInstanceOf(CropMenu.class, s.current());
        s.click(CropMenu.BACK);
        assertInstanceOf(RecipeMenu.class, s.current());
    }

    @Test
    void plantShowsWhyItIsSlow() {
        Block block = s.garden.plant("tomato");
        s.open(() -> new PlantMenu(s.player, s.services, block));
        assertTrue(s.at(PlantMenu.CLIMATE).contains("plant.good [factor, 1.0]"), s.at(PlantMenu.CLIMATE));
        assertTrue(s.at(PlantMenu.PLANT).contains("minutes, 16"), s.at(PlantMenu.PLANT));
        s.garden.climate = new Climate(Climate.Heat.COLD, Climate.Damp.NORMAL);
        s.garden.wet = false;
        s.withServer(() -> ((PlantMenu) s.current()).tick());
        assertTrue(s.at(PlantMenu.CLIMATE).contains("plant.bad [factor, 0.5]"), s.at(PlantMenu.CLIMATE));
        assertTrue(s.at(PlantMenu.WATER).contains("plant.bad [factor, 0.6]"), s.at(PlantMenu.WATER));
        assertTrue(s.at(PlantMenu.PLANT).contains("minutes, 53.5"), s.at(PlantMenu.PLANT));
        s.click(PlantMenu.ABOUT);
        assertInstanceOf(CropMenu.class, s.current());
    }

    @Test
    void closesWhenThePlantIsGone() {
        Block block = s.garden.plant("tomato");
        s.open(() -> new PlantMenu(s.player, s.services, block));
        s.garden.service.pop(block, false);
        s.withServer(() -> ((PlantMenu) s.current()).tick());
        assertNull(s.current());
    }

    @Test
    void nothingCanBeTaken() {
        Block block = s.garden.plant("tomato");
        s.open(() -> new PlantMenu(s.player, s.services, block));
        for (ClickType type : ClickType.values()) {
            s.click(PlantMenu.PLANT, type); // comprueba que se cancela
        }
        assertTrue(java.util.Arrays.stream(s.bag.getStorageContents()).allMatch(java.util.Objects::isNull));
    }

    @Test
    void minutesRoundToHalves() {
        assertEquals("4", CropMenu.minutes(4800));
        assertEquals("2.5", CropMenu.minutes(3000));
        assertEquals("0.5", CropMenu.minutes(20));
        assertEquals("16", CropMenu.minutes(Garden.crop("tomato").stageTicks() * 4));
    }
}
