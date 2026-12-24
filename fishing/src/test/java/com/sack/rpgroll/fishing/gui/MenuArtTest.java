package com.sack.rpgroll.fishing.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

/** Los fondos (tools/fishing/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_fishing/";
    private static final int RIM = 0xFF7CE8E2;

    @Test
    void theStudioAndItsEditorsDrawTheirButtons() throws IOException {
        assertMenu(FishingBrowserGUI.BACKGROUND, FishingBrowserGUI.SIZE, 0, FishingBrowserGUI.SPECIES_SLOT,
                FishingBrowserGUI.RODS_SLOT, FishingBrowserGUI.BAITS_SLOT, FishingBrowserGUI.TREASURES_SLOT,
                FishingBrowserGUI.JUNK_SLOT, FishingBrowserGUI.REGIONS_SLOT, FishingBrowserGUI.CLOSE_SLOT);
        assertMenu(SpeciesEditorGUI.BACKGROUND, SpeciesEditorGUI.SIZE, 0, SpeciesEditorGUI.NAME_SLOT,
                SpeciesEditorGUI.ICON_SLOT, SpeciesEditorGUI.MODEL_DATA_SLOT, SpeciesEditorGUI.DESCRIPTION_SLOT,
                SpeciesEditorGUI.CATEGORY_SLOT, SpeciesEditorGUI.RARITY_SLOT, SpeciesEditorGUI.WATER_TYPES_SLOT,
                SpeciesEditorGUI.BIOMES_SLOT, SpeciesEditorGUI.DEPTHS_SLOT, SpeciesEditorGUI.WEIGHT_SLOT,
                SpeciesEditorGUI.LENGTH_SLOT, SpeciesEditorGUI.PRICE_SLOT, SpeciesEditorGUI.XP_SLOT,
                SpeciesEditorGUI.BEHAVIOR_SLOT, SpeciesEditorGUI.SEASONS_SLOT, SpeciesEditorGUI.WEATHERS_SLOT,
                SpeciesEditorGUI.TIMES_SLOT, SpeciesEditorGUI.BAIT_TAGS_SLOT, SpeciesEditorGUI.LEVEL_SLOT,
                SpeciesEditorGUI.REQUIRED_BAIT_SLOT, SpeciesEditorGUI.CATCH_EFFECT_SLOT,
                SpeciesEditorGUI.CATCH_STATUS_EFFECT_SLOT, SpeciesEditorGUI.BACK_SLOT);
        assertMenu(RodEditorGUI.BACKGROUND, RodEditorGUI.SIZE, 0, RodEditorGUI.NAME_SLOT, RodEditorGUI.MATERIAL_SLOT,
                RodEditorGUI.DESCRIPTION_SLOT, RodEditorGUI.DURABILITY_SLOT, RodEditorGUI.CAST_POWER_SLOT,
                RodEditorGUI.REEL_SPEED_SLOT, RodEditorGUI.PRECISION_SLOT, RodEditorGUI.RESISTANCE_SLOT,
                RodEditorGUI.LUCK_SLOT, RodEditorGUI.CATEGORIES_SLOT, RodEditorGUI.GIVE_SLOT,
                RodEditorGUI.BACK_SLOT);
        assertMenu(BaitEditorGUI.BACKGROUND, BaitEditorGUI.SIZE, 0, BaitEditorGUI.NAME_SLOT,
                BaitEditorGUI.MATERIAL_SLOT, BaitEditorGUI.DESCRIPTION_SLOT, BaitEditorGUI.TAGS_SLOT,
                BaitEditorGUI.QUALITY_BONUS_SLOT, BaitEditorGUI.LEGENDARY_MULT_SLOT, BaitEditorGUI.GIVE_SLOT,
                BaitEditorGUI.BACK_SLOT);
        assertMenu(TreasureEditorGUI.BACKGROUND, TreasureEditorGUI.SIZE, 0, TreasureEditorGUI.NAME_SLOT,
                TreasureEditorGUI.ICON_SLOT, TreasureEditorGUI.DESCRIPTION_SLOT, TreasureEditorGUI.RARITY_SLOT,
                TreasureEditorGUI.REWARD_SLOT, TreasureEditorGUI.WEIGHT_SLOT, TreasureEditorGUI.BACK_SLOT);
        assertMenu(JunkEditorGUI.BACKGROUND, JunkEditorGUI.SIZE, 0, JunkEditorGUI.NAME_SLOT, JunkEditorGUI.ICON_SLOT,
                JunkEditorGUI.DESCRIPTION_SLOT, JunkEditorGUI.WEIGHT_SLOT, JunkEditorGUI.BACK_SLOT);
        assertMenu(FishingRegionEditorGUI.BACKGROUND, FishingRegionEditorGUI.SIZE, 0,
                FishingRegionEditorGUI.BOUNDS_SLOT, FishingRegionEditorGUI.CORNER_A_SLOT,
                FishingRegionEditorGUI.CORNER_B_SLOT, FishingRegionEditorGUI.WATER_TYPE_SLOT,
                FishingRegionEditorGUI.BACK_SLOT);
    }

    @Test
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(SpeciesBrowserGUI.BACKGROUND, SpeciesBrowserGUI.SIZE, 36, SpeciesBrowserGUI.NEW_SLOT,
                SpeciesBrowserGUI.BACK_SLOT);
        assertMenu(RodBrowserGUI.BACKGROUND, RodBrowserGUI.SIZE, 36, RodBrowserGUI.NEW_SLOT,
                RodBrowserGUI.BACK_SLOT);
        assertMenu(BaitBrowserGUI.BACKGROUND, BaitBrowserGUI.SIZE, 36, BaitBrowserGUI.NEW_SLOT,
                BaitBrowserGUI.BACK_SLOT);
        assertMenu(TreasureBrowserGUI.BACKGROUND, TreasureBrowserGUI.SIZE, 36, TreasureBrowserGUI.NEW_SLOT,
                TreasureBrowserGUI.BACK_SLOT);
        assertMenu(JunkBrowserGUI.BACKGROUND, JunkBrowserGUI.SIZE, 36, JunkBrowserGUI.NEW_SLOT,
                JunkBrowserGUI.BACK_SLOT);
        assertMenu(FishingRegionBrowserGUI.BACKGROUND, FishingRegionBrowserGUI.SIZE, 36,
                FishingRegionBrowserGUI.NEW_SLOT, FishingRegionBrowserGUI.BACK_SLOT);
        assertMenu(EncyclopediaGUI.BACKGROUND, EncyclopediaGUI.SIZE, 45, EncyclopediaGUI.BACK_SLOT);
    }

    /** Las placas están en {@code plates} y en ninguna otra casilla, y las {@code holes} primeras tienen hueco. */
    private static void assertMenu(String id, int size, int holes, int... plates) throws IOException {
        assertNotNull(MenuArtTest.class.getResource(BASE + "font/menus/" + id + ".json"), id + ": falta su fuente");
        URL file = MenuArtTest.class.getResource(BASE + "textures/menus/" + id + ".png");
        assertNotNull(file, id + ": falta su dibujo");
        BufferedImage image = ImageIO.read(file);
        assertEquals(176, image.getWidth());
        assertEquals(114 + size * 2, image.getHeight(), id + ": un alto que no es el del menú descuadra el dibujo");
        int hole = image.getRGB(12, 30 + size * 2 + 12); // una casilla del inventario: todas son del mismo color
        for (int slot = 0; slot < size; slot++) {
            int current = slot;
            int x = 7 + slot % 9 * 18;
            int y = 17 + slot / 9 * 18;
            assertEquals(Arrays.stream(plates).anyMatch(s -> s == current), plate(image, x, y),
                    id + ", placa en la casilla " + slot);
            if (slot < holes) {
                assertEquals(hole, image.getRGB(x + 5, y + 12), id + ", hueco en la casilla " + slot);
            }
        }
    }

    /** El marco mide dos píxeles; la placa de al lado puede tapar uno, así que vale verlo entero por un lado. */
    private static boolean plate(BufferedImage image, int x, int y) {
        return rim(image, x, y + 9) && rim(image, x + 1, y + 9)
                || rim(image, x + 17, y + 9) && rim(image, x + 18, y + 9)
                || rim(image, x + 3, y + 1) && rim(image, x + 14, y + 1);
    }

    private static boolean rim(BufferedImage image, int x, int y) {
        return image.getRGB(x, y) == RIM;
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/fishing"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .toList();
            assertEquals(14, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("FishingMenus.title(BACKGROUND,"), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String item : List.of("invisible", "legendario_on", "legendario_off", "luna_llena_on",
                "luna_llena_off")) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + item + ".json"), item);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + item + ".png"), item);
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
