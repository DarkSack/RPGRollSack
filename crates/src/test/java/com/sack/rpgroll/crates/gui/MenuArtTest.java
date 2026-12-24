package com.sack.rpgroll.crates.gui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Los fondos viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    @Test
    void theListDrawsItsButtonsAndHoles() throws IOException {
        MenuArt.assertPlates(CrateBrowserGUI.ID, CrateBrowserGUI.SIZE, CrateBrowserGUI.NEW_SLOT,
                CrateBrowserGUI.BACK_SLOT);
        MenuArt.assertHoles(CrateBrowserGUI.ID, CrateBrowserGUI.SIZE, 0, CrateBrowserGUI.CONTENT_SLOTS - 1);
    }

    @Test
    void theEditorDrawsItsButtonsAndHoles() throws IOException {
        MenuArt.assertPlates(CrateEditorGUI.ID, CrateEditorGUI.SIZE, CrateEditorGUI.NAME_SLOT,
                CrateEditorGUI.REQUIRE_KEY_SLOT, CrateEditorGUI.HOLOGRAM_SLOT, CrateEditorGUI.ADD_REWARD_SLOT,
                CrateEditorGUI.BACK_SLOT);
        MenuArt.assertHoles(CrateEditorGUI.ID, CrateEditorGUI.SIZE, CrateEditorGUI.KEY_MATERIAL_SLOT,
                CrateEditorGUI.KEY_MATERIAL_SLOT);
        MenuArt.assertHoles(CrateEditorGUI.ID, CrateEditorGUI.SIZE, CrateEditorGUI.REWARDS_START_SLOT,
                CrateEditorGUI.REWARDS_START_SLOT + CrateEditorGUI.REWARDS_PER_PAGE - 1);
    }

    /** El id es el que ya tenía en el pack de Sackito: cambiarlo dejaría su ruleta sin fondo. */
    @Test
    void theSpinDrawsItsReel() throws IOException {
        assertEquals("cofre_premio", CrateSpinGUI.ID);
        MenuArt.assertPlates(CrateSpinGUI.ID, CrateSpinGUI.SIZE);
        MenuArt.assertHoles(CrateSpinGUI.ID, CrateSpinGUI.SIZE, CrateSpinGUI.REEL_SLOTS[0],
                CrateSpinGUI.REEL_SLOTS[CrateSpinGUI.REEL_SLOTS.length - 1]);
    }

    /** chest.rows va de 1 a 6, y cada alto necesita su dibujo. */
    @Test
    void aTreasureChestOfAnyHeightHasItsHoles() throws IOException {
        for (int rows = 1; rows <= 6; rows++) {
            MenuArt.assertHoles(TreasureChestView.ID + rows, rows * 9, 0, rows * 9 - 1);
        }
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/crates"))) {
            List<Path> sources = files.filter(f -> f.toString().endsWith(".java")).toList();
            List<Path> menus = sources.stream().filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(4, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("CrateMenus.title(ID"), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()"), menu + ": el cristal taparía el fondo");
            }
            for (Path source : sources) {
                assertFalse(read(source).contains("createInventory("), source + ": inventario sin fondo");
            }
        }
    }

    @Test
    void theItemModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", CrateMenus.PREVIOUS, CrateMenus.NEXT, CrateMenus.ON,
                CrateMenus.OFF)) {
            assertNotNull(getClass().getResource(MenuArt.BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(MenuArt.BASE + "models/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(MenuArt.BASE + "textures/item/menus/" + model + ".png"), model);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
