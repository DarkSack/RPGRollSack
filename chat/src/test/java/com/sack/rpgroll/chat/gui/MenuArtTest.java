package com.sack.rpgroll.chat.gui;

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
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        list(ChannelBrowserGUI.ID, ChannelBrowserGUI.SIZE, ChannelBrowserGUI.CONTENT_SLOTS, ChannelBrowserGUI.NEW_SLOT);
        list(ChatRoleBrowserGUI.ID, ChatRoleBrowserGUI.SIZE, ChatRoleBrowserGUI.CONTENT_SLOTS,
                ChatRoleBrowserGUI.NEW_SLOT, ChatRoleBrowserGUI.BACK_SLOT);
        list(EmoteBrowserGUI.ID, EmoteBrowserGUI.SIZE, EmoteBrowserGUI.CONTENT_SLOTS, EmoteBrowserGUI.NEW_SLOT,
                EmoteBrowserGUI.BACK_SLOT);
        list(LanguageBrowserGUI.ID, LanguageBrowserGUI.SIZE, LanguageBrowserGUI.CONTENT_SLOTS,
                LanguageBrowserGUI.NEW_SLOT, LanguageBrowserGUI.BACK_SLOT);
    }

    private static void list(String id, int size, int holes, int... buttons) throws IOException {
        MenuArt.assertPlates(id, size, buttons);
        MenuArt.assertHoles(id, size, 0, holes - 1);
    }

    @Test
    void theEditorsDrawTheirButtons() throws IOException {
        MenuArt.assertPlates(ChannelEditorGUI.ID, ChannelEditorGUI.SIZE, ChannelEditorGUI.NAME_SLOT,
                ChannelEditorGUI.ICON_SLOT, ChannelEditorGUI.COLOR_SLOT, ChannelEditorGUI.PRIORITY_SLOT,
                ChannelEditorGUI.SCOPE_SLOT, ChannelEditorGUI.DISTANCE_SLOT, ChannelEditorGUI.VIEW_PERM_SLOT,
                ChannelEditorGUI.SPEAK_PERM_SLOT, ChannelEditorGUI.COOLDOWN_SLOT, ChannelEditorGUI.FORMAT_SLOT,
                ChannelEditorGUI.TEXT_FORMAT_SLOT, ChannelEditorGUI.SOUND_SLOT, ChannelEditorGUI.FILTER_PROFANITY_SLOT,
                ChannelEditorGUI.FILTER_CAPS_SLOT, ChannelEditorGUI.ALLOW_URLS_SLOT,
                ChannelEditorGUI.DEFAULT_JOINED_SLOT, ChannelEditorGUI.CROSS_WORLD_SLOT,
                ChannelEditorGUI.ACTION_BAR_SLOT, ChannelEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(ChatRoleEditorGUI.ID, ChatRoleEditorGUI.SIZE, ChatRoleEditorGUI.PREFIX_SLOT,
                ChatRoleEditorGUI.SUFFIX_SLOT, ChatRoleEditorGUI.COLOR_SLOT, ChatRoleEditorGUI.ICON_SLOT,
                ChatRoleEditorGUI.PRIORITY_SLOT, ChatRoleEditorGUI.PERMISSION_SLOT, ChatRoleEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(EmoteEditorGUI.ID, EmoteEditorGUI.SIZE, EmoteEditorGUI.TEMPLATE_SLOT,
                EmoteEditorGUI.TARGET_TEMPLATE_SLOT, EmoteEditorGUI.RADIUS_SLOT, EmoteEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(LanguageEditorGUI.ID, LanguageEditorGUI.SIZE, LanguageEditorGUI.NAME_SLOT,
                LanguageEditorGUI.OBFUSCATION_SLOT, LanguageEditorGUI.RACES_SLOT, LanguageEditorGUI.BACK_SLOT);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/chat"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains("public class") && (read(f).contains(" extends InventoryGUI")
                            || read(f).contains(" extends PaginatedGUI"))).toList();
            assertEquals(8, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("ChatMenus.title(ID,"), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.createFiller()") || read(menu).contains("GLASS_PANE"),
                        menu + ": el cristal taparía el fondo");
            }
        }
    }

    @Test
    void theItemModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", ChatMenus.PREVIOUS, ChatMenus.NEXT, ChatMenus.ON, ChatMenus.OFF)) {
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
