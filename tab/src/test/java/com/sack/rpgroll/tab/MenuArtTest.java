package com.sack.rpgroll.tab;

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

    private static final String BASE = "/resourcepack/assets/rpgroll_tab/";

    @Test
    void everyMenuHasItsBackgroundAndEveryButtonItsModel() throws IOException {
        Map<String, Integer> rows = Map.ofEntries(
                Map.entry("tab_opciones_3", 3), Map.entry("tab_opciones_4", 4), Map.entry("tab_opciones_5", 5),
                Map.entry("tab_opciones_6", 6));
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
