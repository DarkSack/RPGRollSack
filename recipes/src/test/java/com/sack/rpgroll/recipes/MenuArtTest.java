package com.sack.rpgroll.recipes;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** El arte que piden los menús viene en el jar (tools/menus_sackito.py) y mide lo que su cofre. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_recipes/";

    @Test
    void everyMenuHasItsBackgroundAndEveryButtonItsModel() throws IOException {
        Map<String, Integer> rows = Map.ofEntries(
                Map.entry("recetario_categorias", 4), Map.entry("recetario_plugins", 4),
                Map.entry("recetario_catalogo", 6), Map.entry("recetario_receta", 6));
        for (Map.Entry<String, Integer> menu : rows.entrySet()) {
            assertNotNull(getClass().getResource(BASE + "font/menus/" + menu.getKey() + ".json"), menu.getKey());
            BufferedImage image = ImageIO.read(getClass().getResource(BASE + "textures/menus/" + menu.getKey() + ".png"));
            assertEquals(114 + menu.getValue() * 18, image.getHeight(), menu.getKey());
        }
        for (String item : List.of("invisible")) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + item + ".png"), item);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }
}
