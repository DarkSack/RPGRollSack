package com.sack.rpgroll.quests.gui;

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
import java.util.stream.Stream;

/** Los fondos viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    @Test
    void theButtonsAreDrawnWhereTheMenusPutThem() throws IOException {
        MenuArt.assertPlates(QuestBrowserGUI.ID, QuestBrowserGUI.SIZE, QuestBrowserGUI.NEW_SLOT,
                QuestBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(QuestEditorGUI.ID, QuestEditorGUI.SIZE, QuestEditorGUI.NAME_SLOT,
                QuestEditorGUI.CATEGORY_SLOT, QuestEditorGUI.DIFFICULTY_SLOT, QuestEditorGUI.REPEATABLE_SLOT,
                QuestEditorGUI.COOLDOWN_SLOT, QuestEditorGUI.LEVEL_REQ_SLOT, QuestEditorGUI.REWARD_MONEY_SLOT,
                QuestEditorGUI.REWARD_XP_SLOT, QuestEditorGUI.ADD_STAGE_SLOT, QuestEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(RegionBrowserGUI.ID, RegionBrowserGUI.SIZE, RegionBrowserGUI.NEW_SLOT,
                RegionBrowserGUI.BACK_SLOT);
        MenuArt.assertPlates(RegionEditorGUI.ID, RegionEditorGUI.SIZE, RegionEditorGUI.WORLD_SLOT,
                RegionEditorGUI.MIN_SLOT, RegionEditorGUI.MAX_SLOT, RegionEditorGUI.INFO_SLOT,
                RegionEditorGUI.BACK_SLOT);
    }

    @Test
    void theContentHasItsHoles() throws IOException {
        MenuArt.assertHoles(QuestBrowserGUI.ID, QuestBrowserGUI.SIZE, 0, QuestBrowserGUI.CONTENT_SLOTS - 1);
        MenuArt.assertHoles(QuestEditorGUI.ID, QuestEditorGUI.SIZE, QuestEditorGUI.STAGES_START,
                QuestEditorGUI.STAGES_START + 8);
        MenuArt.assertHoles(RegionBrowserGUI.ID, RegionBrowserGUI.SIZE, 0, RegionBrowserGUI.CONTENT_SLOTS - 1);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/quests"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(4, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("QuestsMenus.title(ID, "), menu + ": sin fondo dibujado");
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
