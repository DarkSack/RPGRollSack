package com.sack.rpgroll.mobs.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/** Los fondos (tools/mobs/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    @Test
    void theBrowserDrawsItsButtons() throws IOException {
        // Las flechas son ítems: no siempre están. El bestiario se mira en BestiaryArtTest y los editores, en EditorArtTest.
        MenuArt.assertMenu(MobBrowserGUI.BACKGROUND, MobBrowserGUI.SIZE, MobBrowserGUI.CONTENT_SLOTS,
                MobBrowserGUI.NEW_SLOT, MobBrowserGUI.SEARCH_SLOT, MobBrowserGUI.ALL_CATEGORIES_SLOT,
                MobBrowserGUI.CLEAR_SEARCH_SLOT);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/mobs"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java")
                    && !f.endsWith("PaginatedGUI.java")).toList();
            assertEquals(21, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                String code = Files.readString(menu);
                assertTrue(code.contains("MobMenus.title(") || code.contains("MobMenus.altars().title(")
                        || code.contains("super(player, BACKGROUND, "), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String item : List.of("invisible", "previous", "next", "todas_on", "todas_off", "brillo_on", "brillo_off",
                "invisible_on", "invisible_off", "barra_on", "barra_off", "natural_on", "natural_off")) {
            assertNotNull(getClass().getResource(MenuArt.BASE + "items/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(MenuArt.BASE + "models/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(MenuArt.BASE + "textures/item/menus/" + item + ".png"), item);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }
}
