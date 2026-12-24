package com.sack.rpgroll.seasons.gui;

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
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        list(CalendarBrowserGUI.ID, CalendarBrowserGUI.SIZE, CalendarBrowserGUI.LIST_SLOTS,
                CalendarBrowserGUI.NEW_SLOT, CalendarBrowserGUI.BACK_SLOT);
        list(SeasonBrowserGUI.ID, SeasonBrowserGUI.SIZE, SeasonBrowserGUI.LIST_SLOTS, SeasonBrowserGUI.NEW_SLOT,
                SeasonBrowserGUI.BACK_SLOT);
        list(WorldEventBrowserGUI.ID, WorldEventBrowserGUI.SIZE, WorldEventBrowserGUI.LIST_SLOTS,
                WorldEventBrowserGUI.NEW_SLOT, WorldEventBrowserGUI.BACK_SLOT);
        list(SeasonRegionBrowserGUI.ID, SeasonRegionBrowserGUI.SIZE, SeasonRegionBrowserGUI.LIST_SLOTS,
                SeasonRegionBrowserGUI.NEW_SLOT, SeasonRegionBrowserGUI.BACK_SLOT);
        list(SubSeasonsEditorGUI.ID, SubSeasonsEditorGUI.SIZE, SubSeasonsEditorGUI.LIST_SLOTS,
                SubSeasonsEditorGUI.ADD_SLOT, SubSeasonsEditorGUI.BACK_SLOT);
        list(MobModifiersEditorGUI.ID, MobModifiersEditorGUI.SIZE, MobModifiersEditorGUI.LIST_SLOTS,
                MobModifiersEditorGUI.ADD_SLOT, MobModifiersEditorGUI.BACK_SLOT);
        list(WorldEventComponentsEditorGUI.ID, WorldEventComponentsEditorGUI.SIZE,
                WorldEventComponentsEditorGUI.LIST_SLOTS, WorldEventComponentsEditorGUI.ADD_SLOT,
                WorldEventComponentsEditorGUI.BACK_SLOT);
    }

    private static void list(String id, int size, int holes, int... buttons) throws IOException {
        MenuArt.assertPlates(id, size, buttons);
        MenuArt.assertHoles(id, size, 0, holes - 1);
    }

    @Test
    void theEditorsDrawTheirButtons() throws IOException {
        MenuArt.assertPlates(SeasonsBrowserGUI.ID, SeasonsBrowserGUI.SIZE, SeasonsBrowserGUI.CALENDARS_SLOT,
                SeasonsBrowserGUI.SEASONS_SLOT, SeasonsBrowserGUI.WORLD_EVENTS_SLOT, SeasonsBrowserGUI.REGIONS_SLOT,
                SeasonsBrowserGUI.CLOSE_SLOT);
        MenuArt.assertPlates(CalendarEditorGUI.ID, CalendarEditorGUI.SIZE, CalendarEditorGUI.NAME_SLOT,
                CalendarEditorGUI.DESCRIPTION_SLOT, CalendarEditorGUI.ADD_SLOT, CalendarEditorGUI.BACK_SLOT);
        MenuArt.assertHoles(CalendarEditorGUI.ID, CalendarEditorGUI.SIZE, CalendarEditorGUI.SEASONS_START,
                CalendarEditorGUI.SEASONS_START + CalendarEditorGUI.SEASONS_MAX - 1);
        MenuArt.assertPlates(SeasonEditorHubGUI.ID, SeasonEditorHubGUI.SIZE, SeasonEditorHubGUI.NAME_SLOT,
                SeasonEditorHubGUI.ICON_SLOT, SeasonEditorHubGUI.COLOR_SLOT, SeasonEditorHubGUI.DESCRIPTION_SLOT,
                SeasonEditorHubGUI.DURATION_SLOT, SeasonEditorHubGUI.CLIMATE_SLOT,
                SeasonEditorHubGUI.EXCLUSIVE_BOSS_SLOT, SeasonEditorHubGUI.WORLD_EVENT_CHANCE_SLOT,
                SeasonEditorHubGUI.TAGS_SLOT, SeasonEditorHubGUI.BIOME_MODIFIERS_SLOT,
                SeasonEditorHubGUI.VEGETATION_SLOT, SeasonEditorHubGUI.SUB_SEASONS_SLOT,
                SeasonEditorHubGUI.MOB_MODIFIERS_SLOT, SeasonEditorHubGUI.WORLD_EVENTS_SLOT,
                SeasonEditorHubGUI.BACK_SLOT);
        MenuArt.assertPlates(WorldEventEditorGUI.ID, WorldEventEditorGUI.SIZE, WorldEventEditorGUI.NAME_SLOT,
                WorldEventEditorGUI.ICON_SLOT, WorldEventEditorGUI.DESCRIPTION_SLOT,
                WorldEventEditorGUI.DURATION_SLOT, WorldEventEditorGUI.TEST_SLOT, WorldEventEditorGUI.COMPONENTS_SLOT,
                WorldEventEditorGUI.BACK_SLOT);
        MenuArt.assertPlates(SeasonRegionEditorGUI.ID, SeasonRegionEditorGUI.SIZE, SeasonRegionEditorGUI.BOUNDS_SLOT,
                SeasonRegionEditorGUI.CORNER_A_SLOT, SeasonRegionEditorGUI.CORNER_B_SLOT,
                SeasonRegionEditorGUI.MODE_SLOT, SeasonRegionEditorGUI.PINNED_SEASON_SLOT,
                SeasonRegionEditorGUI.PINNED_CALENDAR_SLOT, SeasonRegionEditorGUI.BACK_SLOT);
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/seasons"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI")).toList();
            assertEquals(12, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("SeasonsMenus.title(ID,"), menu + ": sin fondo dibujado");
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
