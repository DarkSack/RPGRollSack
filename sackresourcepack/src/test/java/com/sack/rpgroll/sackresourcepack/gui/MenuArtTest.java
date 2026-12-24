package com.sack.rpgroll.sackresourcepack.gui;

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
    void theDashboardDrawsItsButtonsAndHoles() throws IOException {
        MenuArt.assertPlates(DashboardGUI.ID, DashboardGUI.SIZE, DashboardGUI.INFO_SLOT, DashboardGUI.REBUILD_SLOT,
                DashboardGUI.VALIDATE_SLOT, DashboardGUI.PUBLISH_SLOT, DashboardGUI.DEV_MODE_SLOT,
                DashboardGUI.BROWSER_SLOT, DashboardGUI.CLOSE_SLOT);
        MenuArt.assertHoles(DashboardGUI.ID, DashboardGUI.SIZE, DashboardGUI.MODULE_START, DashboardGUI.MODULE_END);
    }

    @Test
    void theBrowserDrawsItsButtonsAndHoles() throws IOException {
        MenuArt.assertPlates(AssetBrowserGUI.ID, AssetBrowserGUI.SIZE, AssetBrowserGUI.FILTER_SLOT,
                AssetBrowserGUI.BACK_SLOT);
        MenuArt.assertHoles(AssetBrowserGUI.ID, AssetBrowserGUI.SIZE, 0, AssetBrowserGUI.PER_PAGE - 1);
    }

    /** Todo menú del plugin lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(2, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("menus.title(ID,"), menu + ": sin fondo dibujado");
                assertFalse(read(menu).contains("ItemBuilder.filler()"), menu + ": el cristal taparía el fondo");
            }
        }
    }

    @Test
    void theItemModelsAndThePackDescriptorAreInTheJar() {
        for (String model : List.of("invisible", SrpMenus.PREVIOUS, SrpMenus.NEXT, SrpMenus.ON, SrpMenus.OFF)) {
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
