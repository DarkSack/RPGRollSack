package com.sack.rpgroll.cooking.crop;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sack.rpgroll.cooking.plan.Bundled;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.MossyCarpet;
import org.bukkit.block.data.type.Wall;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
        Map<String, String> owner = new HashMap<>();
        looks.stream().filter(look -> !look.matches(".*(_[012]|_young)")).forEach(look ->
                assertNull(owner.put(states.get(look), look), look + " repite el estado de otra ya crecida"));
        JsonObject variants = json(ASSETS.resolve("minecraft/blockstates/tripwire.json")).getAsJsonObject("variants");
        Map<String, List<String>> carpet = carpet();
        for (String look : looks) {
            String state = states.get(look).replaceAll(".*\\[|]", "");
            String model = json(ASSETS.resolve("rpgroll_cooking/items/crop/" + look + ".json")).getAsJsonObject("model").get("model").getAsString();
            if (states.get(look).startsWith("tripwire[")) {
                assertEquals(model, variants.getAsJsonObject(state).get("model").getAsString());
                assertTrue(state.contains("disarmed=true"), look);
            } else {
                assertEquals(List.of(model), carpet.get(state), look);
                assertTrue(state.startsWith("bottom=false") && state.contains("=tall"), look);
            }
            String drawn = model.replace("rpgroll_cooking:crop/", "");
            assertTrue(Files.exists(ASSETS.resolve("rpgroll_cooking/models/crop/" + drawn + ".json")), look);
            assertTrue(Files.exists(ASSETS.resolve("rpgroll_cooking/items/crop/icon/" + look + ".json")), look);
            assertTrue(Files.exists(ASSETS.resolve("rpgroll_cooking/textures/block/crop/" + drawn + ".png")), look);
        }
    }

    /** Un cultivo de otro, sin dibujo propio. */
    @Test
    void unknownCropLooksLikeASprout() {
        assertEquals("sprout_broad", CropLook.known("dragonfruit_3"));
        assertEquals("tomato_3", CropLook.known("tomato_3"));
        assertEquals("cucumber_1", CropLook.known("cucumber_1"));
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

    /** Estado de la alfombra → los modelos que le pone el paquete. */
    private static Map<String, List<String>> carpet() throws IOException {
        List<JsonObject> parts = json(ASSETS.resolve("minecraft/blockstates/pale_moss_carpet.json")).getAsJsonArray("multipart").asList()
                .stream().map(JsonElement::getAsJsonObject).toList();
        Map<String, List<String>> out = new HashMap<>();
        for (int n = 0; n < 162; n++) {
            Map<String, String> state = new TreeMap<>(Map.of("bottom", n < 81 ? "true" : "false"));
            int k = n % 81;
            for (String side : List.of("east", "north", "south", "west")) {
                state.put(side, List.of("none", "low", "tall").get(k % 3));
                k /= 3;
            }
            out.put(state.toString().replaceAll("[{} ]", ""), parts.stream().filter(p -> p.getAsJsonObject("when").entrySet().stream()
                            .allMatch(w -> List.of(w.getValue().getAsString().split("\\|")).contains(state.get(w.getKey()))))
                    .map(p -> p.getAsJsonObject("apply")).map(a -> a.get("model").getAsString() + (a.has("y") ? " " + a.get("y") : "")).toList());
        }
        return out;
    }

    /** La de verdad se ve como siempre: su suelo y cada lado, y nada nuestro. */
    @Test
    void vanillaCarpetIsUntouched() throws IOException {
        Map<String, Integer> turn = Map.of("north", 0, "east", 90, "south", 180, "west", 270);
        carpet().forEach((state, models) -> {
            if (state.startsWith("bottom=false") && (state.contains("tall") || !state.contains("low"))) {
                return; // nuestros, y el que el juego no usa
            }
            List<String> expected = new ArrayList<>();
            if (state.startsWith("bottom=true")) {
                expected.add("minecraft:block/pale_moss_carpet");
            }
            turn.forEach((side, y) -> {
                String tail = y == 0 ? "" : " " + y;
                if (state.contains(side + "=low")) {
                    expected.add("minecraft:block/pale_moss_carpet_side_small" + tail);
                } else if (state.contains(side + "=tall")) {
                    expected.add("minecraft:block/pale_moss_carpet_side_tall" + tail);
                }
            });
            assertEquals(expected.stream().sorted().toList(), models.stream().sorted().toList(), state);
        });
    }

    @Test
    void realCarpetIsNotOurs() {
        for (Wall.Height height : Wall.Height.values()) {
            for (boolean bottom : new boolean[]{true, false}) {
                MossyCarpet carpet = mock(MossyCarpet.class);
                when(carpet.isBottom()).thenReturn(bottom);
                when(carpet.getHeight(any())).thenReturn(Wall.Height.NONE);
                when(carpet.getHeight(BlockFace.WEST)).thenReturn(height);
                assertEquals(!bottom && height == Wall.Height.TALL, CropLook.ours(carpet), height + " " + bottom);
            }
        }
    }

    /** Pequeña se parece a otra y comparte su dibujo, pero conserva su nombre: sin el paquete se ve su propia semilla. */
    @Test
    void sharedLooks() {
        Crop cucumber = Bundled.get().crop("cucumber").orElseThrow();
        assertEquals("cucumber_1", CropLook.look(cucumber, plant(cucumber, 1, false)));
        assertEquals(CropLook.states().get("bean_1"), CropLook.states().get("cucumber_1"));
        Crop lotus = Bundled.get().crop("moon_lotus").orElseThrow();
        assertEquals("moon_lotus_0", CropLook.look(lotus, plant(lotus, 0, false)));
    }

    /** Si un dibujo cambiara de estado, lo plantado en los servidores se vería como otra cosa. */
    @Test
    void statesDoNotMove() throws IOException {
        json(Path.of("src/test/resources/crop_states_0_2_0.json")).asMap()
                .forEach((look, state) -> assertEquals("tripwire[" + state.getAsString() + "]", CropLook.states().get(look), look));
    }
}
