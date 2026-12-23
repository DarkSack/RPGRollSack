package com.sack.rpgroll.effects.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Los fondos viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    @Test
    void theButtonsAreDrawnWhereTheMenusPutThem() throws IOException {
        MenuArt.assertPlates(EffectBrowserGUI.ID, EffectBrowserGUI.SIZE, EffectBrowserGUI.SEARCH_SLOT,
                EffectBrowserGUI.FILTER_SLOT, EffectBrowserGUI.NEW_SLOT, EffectBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(EffectEditorHubGUI.ID, EffectEditorHubGUI.SIZE, IntStream.concat(
                IntStream.rangeClosed(EffectEditorHubGUI.ICON_SLOT, EffectEditorHubGUI.VISIBLE_SLOT),
                IntStream.of(EffectEditorHubGUI.CONDITIONS_SLOT, EffectEditorHubGUI.COMPONENTS_SLOT,
                        EffectEditorHubGUI.STACKING_SLOT, EffectEditorHubGUI.TEST_SLOT, EffectEditorHubGUI.BACK_SLOT))
                .toArray());
        MenuArt.assertPlates(EffectComponentsEditorGUI.ID, EffectComponentsEditorGUI.SIZE,
                EffectComponentsEditorGUI.ADD_SLOT, EffectComponentsEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(EffectConditionsEditorGUI.ID, EffectConditionsEditorGUI.SIZE,
                EffectConditionsEditorGUI.ADD_SLOT, EffectConditionsEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(EffectStackingEditorGUI.ID, EffectStackingEditorGUI.SIZE, EffectStackingEditorGUI.MODE_SLOT,
                EffectStackingEditorGUI.MAX_STACKS_SLOT, EffectStackingEditorGUI.UPGRADE_TO_SLOT,
                EffectStackingEditorGUI.TAGS_SLOT, EffectStackingEditorGUI.CONFLICTS_SLOT,
                EffectStackingEditorGUI.BACK_SLOT);
    }

    @Test
    void theContentHasItsHoles() throws IOException {
        MenuArt.assertHoles(EffectBrowserGUI.ID, EffectBrowserGUI.SIZE, 0, EffectBrowserGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(EffectComponentsEditorGUI.ID, EffectComponentsEditorGUI.SIZE, 0,
                EffectComponentsEditorGUI.LIST_SLOTS - 1);
        MenuArt.assertHoles(EffectConditionsEditorGUI.ID, EffectConditionsEditorGUI.SIZE, 0,
                EffectConditionsEditorGUI.LIST_SLOTS - 1);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/effects"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(5, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("EffectsMenus.title(ID, "), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()") || read(menu).contains("GLASS_PANE"),
                        menu + ": el cristal taparía el fondo");
            }
        }
    }

    @Test
    void theInvisibleModelAndThePackDescriptorAreInTheJar() {
        assertNotNull(getClass().getResource(MenuArt.BASE + "items/menus/invisible.json"));
        assertNotNull(getClass().getResource(MenuArt.BASE + "models/menus/invisible.json"));
        assertNotNull(getClass().getResource(MenuArt.BASE + "textures/item/menus/invisible.png"));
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
