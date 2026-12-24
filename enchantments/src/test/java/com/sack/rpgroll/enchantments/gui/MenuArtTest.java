package com.sack.rpgroll.enchantments.gui;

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
        MenuArt.assertPlates(EnchantmentBrowserGUI.ID, EnchantmentBrowserGUI.SIZE, EnchantmentBrowserGUI.NEW_SLOT,
                EnchantmentBrowserGUI.BACK_SLOT);
        MenuArt.assertHoles(EnchantmentBrowserGUI.ID, EnchantmentBrowserGUI.SIZE, 0, EnchantmentBrowserGUI.PER_PAGE - 1);
    }

    @Test
    void theEditorDrawsItsButtonsAndHoles() throws IOException {
        MenuArt.assertPlates(EnchantmentEditorGUI.ID, EnchantmentEditorGUI.SIZE, EnchantmentEditorGUI.NAME_SLOT,
                EnchantmentEditorGUI.RARITY_SLOT, EnchantmentEditorGUI.MAX_LEVEL_SLOT, EnchantmentEditorGUI.CHANCE_SLOT,
                EnchantmentEditorGUI.CONFLICTS_SLOT, EnchantmentEditorGUI.CONDITIONS_SLOT,
                EnchantmentEditorGUI.ADD_EFFECT_SLOT, EnchantmentEditorGUI.BACK_SLOT);
        for (int row : new int[] {EnchantmentEditorGUI.CATEGORY_ROW, EnchantmentEditorGUI.TRIGGER_ROW,
                EnchantmentEditorGUI.EFFECTS_ROW}) {
            MenuArt.assertHoles(EnchantmentEditorGUI.ID, EnchantmentEditorGUI.SIZE, row,
                    row + EnchantmentEditorGUI.ROW - 1);
        }
    }

    /** Todo menú de administrador lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/enchantments/gui"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(2, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("EnchantMenus.title(ID,"), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()") || read(menu).contains("GLASS_PANE"),
                        menu + ": el cristal taparía el fondo");
            }
        }
    }

    @Test
    void theItemModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", EnchantMenus.PREVIOUS, EnchantMenus.NEXT)) {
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
