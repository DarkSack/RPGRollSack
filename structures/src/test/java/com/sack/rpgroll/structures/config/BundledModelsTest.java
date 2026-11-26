package com.sack.rpgroll.structures.config;

import com.sack.rpgroll.structures.workbench.WorkbenchTier;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** El workbench.yml de fábrica apunta a modelos que el jar trae en su resourcepack/. */
class BundledModelsTest {

    private static InputStream resource(String path) {
        return BundledModelsTest.class.getClassLoader().getResourceAsStream(path);
    }

    @Test
    void everyDefaultTierModelShipsInTheEmbeddedPack() throws Exception {
        YamlConfiguration yaml;
        try (InputStream in = resource("workbench.yml")) {
            assertNotNull(in, "falta workbench.yml");
            yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        assertNotNull(resource("resourcepack/pack.yml"), "falta resourcepack/pack.yml");
        for (WorkbenchTier tier : WorkbenchTier.values()) {
            String model = yaml.getString("tiers." + tier.name().toLowerCase(java.util.Locale.ROOT) + ".model", "");
            assertFalse(model.isBlank(), tier + " sin modelo de fábrica");
            String[] id = model.split(":", 2);
            String definition = "resourcepack/assets/" + id[0] + "/items/" + id[1] + ".json";
            try (InputStream in = resource(definition)) {
                assertNotNull(in, tier + ": no está " + definition);
            }
        }
    }

    /** Con {@code menus.pack: auto} el jar trae el fondo de cada menú en cada familia y el modelo invisible. */
    @Test
    void everyMenuBackgroundShipsInTheEmbeddedPack() throws Exception {
        for (var layout : com.sack.rpgroll.structures.gui.StructuresMenus.LAYOUTS) {
            for (WorkbenchTier tier : WorkbenchTier.values()) {
                String id = com.sack.rpgroll.structures.gui.StructuresMenus.background(layout.id(), tier);
                try (InputStream in = resource("resourcepack/assets/rpgroll_structures/font/menus/" + id + ".json")) {
                    assertNotNull(in, "falta el fondo " + id);
                }
                try (InputStream in = resource("resourcepack/assets/rpgroll_structures/textures/menus/" + id + ".png")) {
                    assertNotNull(in, "falta la textura " + id);
                }
            }
        }
        try (InputStream in = resource("resourcepack/assets/rpgroll_structures/items/menus/invisible.json")) {
            assertNotNull(in, "falta items/menus/invisible.json");
        }
    }
}
