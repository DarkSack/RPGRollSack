package com.sack.rpgroll.cooking.crop;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sack.rpgroll.cooking.plan.Bundled;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropLookTest {

    private static final Path ASSETS = Path.of("src/main/resources/resourcepack/assets");

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    private static Plant plant(Crop crop, int stage, boolean fruit) {
        Plant plant = new Plant(crop.id(), 0);
        plant.stage = stage;
        plant.fruit = fruit;
        return plant;
    }

    @Test
    void names() {
        Crop tomato = Bundled.get().crop("tomato").orElseThrow();
        Crop onion = Bundled.get().crop("onion").orElseThrow();
        Crop lemon = Bundled.get().crop("lemon").orElseThrow();
        assertEquals("sprout_broad", CropLook.look(tomato, plant(tomato, 0, false)));
        assertEquals("tomato_2", CropLook.look(tomato, plant(tomato, 2, false)));
        assertEquals("sprout_thin", CropLook.look(onion, plant(onion, 0, false)));
        assertEquals("sprout_broad", CropLook.look(lemon, plant(lemon, 1, false)));
        assertEquals("lemon_young", CropLook.look(lemon, plant(lemon, 4, false)));
        assertEquals("lemon_fruit", CropLook.look(lemon, plant(lemon, 3, true)));
        assertEquals("lemon_ripe", CropLook.look(lemon, plant(lemon, 4, true)));
    }

    @Test
    void everyStageHasArt() throws IOException {
        Set<String> looks = new HashSet<>();
        for (Crop crop : Bundled.get().crops()) {
            for (int stage = 0; stage < Crop.STAGES; stage++) {
                looks.add(CropLook.look(crop, plant(crop, stage, false)));
                if (crop.form() == Crop.Form.TALL && stage >= CropLook.TALL_FROM) {
                    looks.add(CropLook.look(crop, plant(crop, stage, false)) + CropLook.TOP);
                }
            }
            if (crop.form() == Crop.Form.TREE) {
                looks.add(CropLook.look(crop, plant(crop, Crop.RIPE - 1, true)));
                looks.add(CropLook.look(crop, plant(crop, Crop.RIPE, true)));
            }
        }
        Map<String, String> states = CropLook.states();
        assertEquals(states.keySet(), looks, "ni falta ninguno ni sobra");
        assertEquals(states.size(), Set.copyOf(states.values()).size());
        JsonObject variants = json(ASSETS.resolve("minecraft/blockstates/tripwire.json")).getAsJsonObject("variants");
        for (String look : looks) {
            assertEquals("rpgroll_cooking:crop/" + look, variants.getAsJsonObject(states.get(look)).get("model").getAsString());
            assertTrue(states.get(look).contains("disarmed=true"), look);
            assertTrue(Files.exists(ASSETS.resolve("rpgroll_cooking/models/crop/" + look + ".json")), look);
            assertTrue(Files.exists(ASSETS.resolve("rpgroll_cooking/items/crop/" + look + ".json")), look);
            assertTrue(Files.exists(ASSETS.resolve("rpgroll_cooking/textures/block/crop/" + look + ".png")), look);
        }
    }

    /** Un cultivo de otro, sin dibujo propio. */
    @Test
    void unknownCropLooksLikeASprout() {
        assertEquals("sprout_broad", CropLook.known("dragonfruit_3"));
        assertEquals("tomato_3", CropLook.known("tomato_3"));
    }

    @Test
    void vanillaStringIsUntouched() throws IOException {
        JsonObject variants = json(ASSETS.resolve("minecraft/blockstates/tripwire.json")).getAsJsonObject("variants");
        assertEquals(128, variants.size());
        for (String key : variants.keySet()) {
            if (key.contains("disarmed=false")) {
                assertFalse(variants.get(key).toString().contains("rpgroll"), key);
            }
        }
    }

    /** Si un dibujo cambiara de estado, lo plantado en los servidores se vería como otra cosa. */
    @Test
    void statesDoNotMove() throws IOException {
        json(Path.of("src/test/resources/crop_states_0_2_0.json")).asMap()
                .forEach((look, state) -> assertEquals(state.getAsString(), CropLook.states().get(look), look));
    }
}
