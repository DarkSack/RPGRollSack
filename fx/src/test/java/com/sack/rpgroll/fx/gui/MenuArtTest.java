package com.sack.rpgroll.fx.gui;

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
        MenuArt.assertPlates(EffectBrowserGUI.ID, EffectBrowserGUI.SIZE, EffectBrowserGUI.NEW_SLOT,
                EffectBrowserGUI.BACK_SLOT);
        MenuArt.assertHoles(EffectBrowserGUI.ID, EffectBrowserGUI.SIZE, 0, EffectBrowserGUI.CONTENT_SLOTS - 1);
    }

    @Test
    void theEditorDrawsItsButtonsAndHoles() throws IOException {
        MenuArt.assertPlates(EffectEditorGUI.ID, EffectEditorGUI.SIZE, EffectEditorGUI.DISPLAY_NAME_SLOT,
                EffectEditorGUI.DESCRIPTION_SLOT, EffectEditorGUI.TEST_SLOT, EffectEditorGUI.ADD_STEP_SLOT,
                EffectEditorGUI.BACK_SLOT);
        MenuArt.assertHoles(EffectEditorGUI.ID, EffectEditorGUI.SIZE, EffectEditorGUI.STEPS_START_SLOT,
                EffectEditorGUI.STEPS_START_SLOT + EffectEditorGUI.STEPS_PER_PAGE - 1);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/fx"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(2, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("FxMenus.title(ID,"), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()") || read(menu).contains("GLASS_PANE"),
                        menu + ": el cristal taparía el fondo");
            }
        }
    }

    @Test
    void theItemModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", FxMenus.PREVIOUS, FxMenus.NEXT)) {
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
