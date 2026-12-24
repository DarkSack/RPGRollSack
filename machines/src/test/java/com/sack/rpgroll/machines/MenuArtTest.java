package com.sack.rpgroll.machines;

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

    private static final String BASE = "/resourcepack/assets/rpgroll_machines/";

    @Test
    void everyMenuHasItsBackgroundAndEveryButtonItsModel() throws IOException {
        Map<String, Integer> rows = Map.ofEntries(
                Map.entry("cantera", 4), Map.entry("cantera_mejoras", 5), Map.entry("cantera_modulos", 4),
                Map.entry("horno", 3), Map.entry("generador", 3), Map.entry("pescadora", 4), Map.entry("granja", 4),
                Map.entry("lenadora", 4), Map.entry("pescadora_mejoras", 4), Map.entry("granja_mejoras", 4),
                Map.entry("lenadora_mejoras", 4));
        for (Map.Entry<String, Integer> menu : rows.entrySet()) {
            assertNotNull(getClass().getResource(BASE + "font/menus/" + menu.getKey() + ".json"), menu.getKey());
            BufferedImage image = ImageIO.read(getClass().getResource(BASE + "textures/menus/" + menu.getKey() + ".png"));
            assertEquals(114 + menu.getValue() * 18, image.getHeight(), menu.getKey());
        }
        for (String item : List.of(
                "invisible", "interruptor_on", "interruptor_off", "nivel_1", "nivel_5", "nivel_ok_1", "nivel_ok_5",
                "nivel_bloqueado", "cantera_profundidad_0", "cantera_profundidad_8", "pescadora_indicador_8",
                "granja_indicador_8", "lenadora_indicador_8")) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + item + ".png"), item);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }
}
