package com.sack.rpgroll.furniture.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

/** Los fondos viajan en el jar (tools/furniture/menus.py) y sus huecos están donde pone los ítems cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_furniture/";

    @Test
    void theCatalogAndTheCarpenterHaveTheirHoles() throws IOException {
        assertHoles(FurnitureMenu.CATALOG_ID, FurnitureMenu.SIZE, FurnitureMenu.PAGE, 0xFF2A364E);
        assertHoles(FurnitureMenu.CARPENTER_ID, FurnitureMenu.SIZE, FurnitureMenu.PAGE, 0xFF4A3428);
    }

    /** rows va de 1 a 6 en los dos, y cada alto necesita su dibujo. */
    @Test
    void aStorageOrATrashOfAnyHeightHasItsHoles() throws IOException {
        for (int rows = 1; rows <= 6; rows++) {
            assertHoles(StorageView.STORAGE + rows, rows * 9, rows * 9, 0xFF304C42);
            assertHoles(StorageView.TRASH + rows, rows * 9, rows * 9, 0xFF363A40);
        }
    }

    @Test
    void theItemModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", FurnitureMenus.PREVIOUS, FurnitureMenus.NEXT, FurnitureMenus.BACK,
                FurnitureMenus.HELP)) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + model + ".png"), model);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    /** Todo inventario del módulo lleva fondo: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyInventoryOfTheModuleHasItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String name = file.getFileName().toString();
                String code = Files.readString(file);
                assertEquals(List.of("FurnitureMenu.java", "StorageView.java").contains(name),
                        code.contains(" extends InventoryGUI"), name);
                assertEquals("StorageService.java".equals(name), code.contains("createInventory("), name);
                if (!"FurnitureMenus.java".equals(name)) {
                    assertFalse(code.contains("createFiller()"), name + ": el cristal taparía el fondo");
                }
            }
        }
    }

    /** Un alto que no es el del menú descuadra el dibujo con las casillas. */
    private void assertHoles(String id, int size, int holes, int color) throws IOException {
        assertNotNull(getClass().getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
        URL file = getClass().getResource(BASE + "textures/menus/" + id + ".png");
        assertNotNull(file, id + ": falta su dibujo");
        BufferedImage image = ImageIO.read(file);
        assertEquals(176, image.getWidth());
        assertEquals(114 + size * 2, image.getHeight(), id + ": alto");
        for (int slot = 0; slot < size; slot++) {
            boolean hole = image.getRGB(7 + slot % 9 * 18 + 5, 17 + slot / 9 * 18 + 3) == color;
            assertTrue(hole == slot < holes, id + ", casilla " + slot);
        }
    }
}
