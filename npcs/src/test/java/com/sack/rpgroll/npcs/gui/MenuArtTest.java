package com.sack.rpgroll.npcs.gui;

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
        MenuArt.assertPlates(NpcAdminGUI.ID, NpcAdminGUI.SIZE, NpcAdminGUI.SLOT_NAME, NpcAdminGUI.SLOT_SKIN,
                NpcAdminGUI.SLOT_POSE, NpcAdminGUI.SLOT_POSITION, NpcAdminGUI.SLOT_ACTIONS, NpcAdminGUI.SLOT_SAVE,
                NpcAdminGUI.SLOT_CANCEL);
        MenuArt.assertPlates(NpcActionsGUI.ID, NpcActionsGUI.SIZE, NpcActionsGUI.SLOT_ADD, NpcActionsGUI.SLOT_BACK);
        MenuArt.assertPlates(NpcPoseSelectGUI.ID, NpcPoseSelectGUI.SIZE, IntStream.concat(
                IntStream.range(0, NpcPoseSelectGUI.POSES.length).map(i -> NpcPoseSelectGUI.FIRST_SLOT + i),
                IntStream.of(NpcPoseSelectGUI.BACK_SLOT)).toArray());
        MenuArt.assertPlates(NpcMenuBrowserGUI.ID, NpcMenuBrowserGUI.SIZE, NpcMenuBrowserGUI.NEW_SLOT,
                NpcMenuBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(NpcMenuEditorGUI.ID, NpcMenuEditorGUI.SIZE, NpcMenuEditorGUI.TITLE_SLOT,
                NpcMenuEditorGUI.ROWS_SLOT, NpcMenuEditorGUI.ADD_ITEM_SLOT, NpcMenuEditorGUI.BACK_SLOT);
    }

    @Test
    void theContentHasItsHoles() throws IOException {
        MenuArt.assertHoles(NpcActionsGUI.ID, NpcActionsGUI.SIZE, 0, NpcActionsGUI.CONTENT_SLOTS - 1);
        MenuArt.assertHoles(NpcMenuBrowserGUI.ID, NpcMenuBrowserGUI.SIZE, 0, NpcMenuBrowserGUI.CONTENT_SLOTS - 1);
        MenuArt.assertHoles(NpcMenuEditorGUI.ID, NpcMenuEditorGUI.SIZE, NpcMenuEditorGUI.ITEMS_START,
                NpcMenuEditorGUI.ITEMS_START + NpcMenuEditorGUI.CONTENT_SLOTS - 1);
    }

    /** Los ítems del menú que se edita no pueden caer sobre los botones: con 32 tapaban «Agregar» y con 36, «Volver». */
    @Test
    void theItemsOfTheEditedMenuDoNotCoverTheButtons() {
        int end = NpcMenuEditorGUI.ITEMS_START + NpcMenuEditorGUI.CONTENT_SLOTS;
        assertTrue(NpcMenuEditorGUI.ADD_ITEM_SLOT >= end);
        assertTrue(NpcMenuEditorGUI.BACK_SLOT >= end);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/npcs"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(5, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("NpcsMenus.title(ID, "), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()"), menu + ": el cristal gris taparía el fondo");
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
