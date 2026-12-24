package com.sack.rpgroll.crafting.gui;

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

/** Los fondos (tools/crafting/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_crafting/";
    private static final int RIM = 0xFF68E8D6;

    @Test
    void theListsDrawTheirButtons() throws IOException {
        assertMenu(CraftingStudioHubGUI.BACKGROUND, CraftingStudioHubGUI.SIZE, 0, CraftingStudioHubGUI.STATIONS_SLOT,
                CraftingStudioHubGUI.RECIPES_SLOT, CraftingStudioHubGUI.FUELS_SLOT,
                CraftingStudioHubGUI.VANILLA_RECIPES_SLOT, CraftingStudioHubGUI.ANVIL_RECIPES_SLOT,
                CraftingStudioHubGUI.BREW_RECIPES_SLOT, CraftingStudioHubGUI.GRINDSTONE_RECIPES_SLOT,
                CraftingStudioHubGUI.CARTOGRAPHY_RECIPES_SLOT, CraftingStudioHubGUI.LOOM_RECIPES_SLOT,
                CraftingStudioHubGUI.VILLAGER_TRADES_SLOT, CraftingStudioHubGUI.CLOSE_SLOT);
        assertMenu(RecipeBookGUI.BACKGROUND, RecipeBookGUI.SIZE, RecipeBookGUI.PAGE); // las flechas son ítems
        for (String list : List.of(CustomStationBrowserGUI.BACKGROUND, CustomRecipeBrowserGUI.BACKGROUND, VanillaRecipeBrowserGUI.BACKGROUND,
                FuelBrowserGUI.BACKGROUND, AnvilRecipeBrowserGUI.BACKGROUND, BrewRecipeBrowserGUI.BACKGROUND,
                GrindstoneRecipeBrowserGUI.BACKGROUND, CartographyRecipeBrowserGUI.BACKGROUND, LoomRecipeBrowserGUI.BACKGROUND,
                VillagerTradeBrowserGUI.BACKGROUND)) {
            assertMenu(list, ContentBrowser.SIZE, ContentBrowser.PAGE, ContentBrowser.NEW_SLOT, ContentBrowser.BACK_SLOT);
        }
        assertMenu(IngredientListEditorGUI.BACKGROUND, IngredientListEditorGUI.SIZE, 36,
                IngredientListEditorGUI.ADD_SLOT, IngredientListEditorGUI.BACK_SLOT);
        assertMenu(RecipeConditionsEditorGUI.BACKGROUND, RecipeConditionsEditorGUI.SIZE, 36,
                RecipeConditionsEditorGUI.ADD_SLOT, RecipeConditionsEditorGUI.BACK_SLOT);
    }

    @Test
    void theEditorsDrawTheirButtons() throws IOException {
        // El segundo coste de un comercio puede no estar: es un ítem.
        assertMenu(CustomStationEditorGUI.BACKGROUND, CustomStationEditorGUI.SIZE, 0,
                CustomStationEditorGUI.NAME_SLOT, CustomStationEditorGUI.ICON_SLOT,
                CustomStationEditorGUI.BLOCK_SLOT, CustomStationEditorGUI.INVENTORY_SIZE_SLOT,
                CustomStationEditorGUI.FUEL_SLOT_SLOT, CustomStationEditorGUI.OUTPUT_SLOT_SLOT,
                CustomStationEditorGUI.REQUIRES_FUEL_SLOT, CustomStationEditorGUI.GUI_TITLE_SLOT,
                CustomStationEditorGUI.MAX_TIER_SLOT, CustomStationEditorGUI.SPEED_BONUS_SLOT,
                CustomStationEditorGUI.FAIL_REDUCTION_SLOT, CustomStationEditorGUI.SKILL_CATEGORY_SLOT,
                CustomStationEditorGUI.EXPERIMENTATION_SLOT, CustomStationEditorGUI.DELETE_SLOT,
                CustomStationEditorGUI.BACK_SLOT);
        assertMenu(CustomRecipeEditorGUI.BACKGROUND, CustomRecipeEditorGUI.SIZE, 0, CustomRecipeEditorGUI.NAME_SLOT,
                CustomRecipeEditorGUI.ICON_SLOT, CustomRecipeEditorGUI.STATION_SLOT,
                CustomRecipeEditorGUI.PROCESSING_TIME_SLOT, CustomRecipeEditorGUI.FUEL_PER_CRAFT_SLOT,
                CustomRecipeEditorGUI.XP_SLOT, CustomRecipeEditorGUI.ECONOMY_COST_SLOT,
                CustomRecipeEditorGUI.ECONOMY_CURRENCY_SLOT, CustomRecipeEditorGUI.FAIL_CHANCE_SLOT,
                CustomRecipeEditorGUI.QUALITY_ENABLED_SLOT, CustomRecipeEditorGUI.RESULT_TYPE_SLOT,
                CustomRecipeEditorGUI.RESULT_VALUE_SLOT, CustomRecipeEditorGUI.RESULT_AMOUNT_SLOT,
                CustomRecipeEditorGUI.INGREDIENTS_SLOT, CustomRecipeEditorGUI.CONDITIONS_SLOT,
                CustomRecipeEditorGUI.DELETE_SLOT, CustomRecipeEditorGUI.BACK_SLOT);
        assertMenu(VanillaRecipeEditorGUI.BACKGROUND, VanillaRecipeEditorGUI.SIZE, 0,
                VanillaRecipeEditorGUI.TYPE_SLOT, VanillaRecipeEditorGUI.SHAPE_SLOT, VanillaRecipeEditorGUI.KEY_SLOT,
                VanillaRecipeEditorGUI.INGREDIENTS_SLOT, VanillaRecipeEditorGUI.TEMPLATE_MATERIAL_SLOT,
                VanillaRecipeEditorGUI.BASE_MATERIAL_SLOT, VanillaRecipeEditorGUI.COOKING_TIME_SLOT,
                VanillaRecipeEditorGUI.EXPERIENCE_SLOT, VanillaRecipeEditorGUI.RESULT_TYPE_SLOT,
                VanillaRecipeEditorGUI.RESULT_VALUE_SLOT, VanillaRecipeEditorGUI.RESULT_AMOUNT_SLOT,
                VanillaRecipeEditorGUI.CONDITIONS_SLOT, VanillaRecipeEditorGUI.DELETE_SLOT,
                VanillaRecipeEditorGUI.BACK_SLOT);
        assertMenu(FuelEditorGUI.BACKGROUND, FuelEditorGUI.SIZE, 0, FuelEditorGUI.NAME_SLOT, FuelEditorGUI.ICON_SLOT,
                FuelEditorGUI.MATERIAL_OR_ITEM_SLOT, FuelEditorGUI.IS_CUSTOM_ITEM_SLOT,
                FuelEditorGUI.BURN_TICKS_SLOT, FuelEditorGUI.CONSUME_AMOUNT_SLOT, FuelEditorGUI.DELETE_SLOT,
                FuelEditorGUI.BACK_SLOT);
        assertMenu(AnvilRecipeEditorGUI.BACKGROUND, AnvilRecipeEditorGUI.SIZE, 0, AnvilRecipeEditorGUI.BASE_SLOT,
                AnvilRecipeEditorGUI.ADDITION_SLOT, AnvilRecipeEditorGUI.RESULT_TYPE_SLOT,
                AnvilRecipeEditorGUI.RESULT_VALUE_SLOT, AnvilRecipeEditorGUI.RESULT_AMOUNT_SLOT,
                AnvilRecipeEditorGUI.REPAIR_COST_SLOT, AnvilRecipeEditorGUI.CONDITIONS_SLOT,
                AnvilRecipeEditorGUI.DELETE_SLOT, AnvilRecipeEditorGUI.BACK_SLOT);
        assertMenu(BrewRecipeEditorGUI.BACKGROUND, BrewRecipeEditorGUI.SIZE, 0, BrewRecipeEditorGUI.INGREDIENT_SLOT,
                BrewRecipeEditorGUI.RESULT_TYPE_SLOT, BrewRecipeEditorGUI.RESULT_VALUE_SLOT,
                BrewRecipeEditorGUI.RESULT_AMOUNT_SLOT, BrewRecipeEditorGUI.CONDITIONS_SLOT,
                BrewRecipeEditorGUI.DELETE_SLOT, BrewRecipeEditorGUI.BACK_SLOT);
        assertMenu(GrindstoneRecipeEditorGUI.BACKGROUND, GrindstoneRecipeEditorGUI.SIZE, 0,
                GrindstoneRecipeEditorGUI.UPPER_SLOT, GrindstoneRecipeEditorGUI.LOWER_SLOT,
                GrindstoneRecipeEditorGUI.RESULT_TYPE_SLOT, GrindstoneRecipeEditorGUI.RESULT_VALUE_SLOT,
                GrindstoneRecipeEditorGUI.RESULT_AMOUNT_SLOT, GrindstoneRecipeEditorGUI.CONDITIONS_SLOT,
                GrindstoneRecipeEditorGUI.DELETE_SLOT, GrindstoneRecipeEditorGUI.BACK_SLOT);
        assertMenu(CartographyRecipeEditorGUI.BACKGROUND, CartographyRecipeEditorGUI.SIZE, 0,
                CartographyRecipeEditorGUI.MAP_SLOT, CartographyRecipeEditorGUI.ITEM_SLOT,
                CartographyRecipeEditorGUI.RESULT_TYPE_SLOT, CartographyRecipeEditorGUI.RESULT_VALUE_SLOT,
                CartographyRecipeEditorGUI.RESULT_AMOUNT_SLOT, CartographyRecipeEditorGUI.CONDITIONS_SLOT,
                CartographyRecipeEditorGUI.DELETE_SLOT, CartographyRecipeEditorGUI.BACK_SLOT);
        assertMenu(LoomRecipeEditorGUI.BACKGROUND, LoomRecipeEditorGUI.SIZE, 0, LoomRecipeEditorGUI.BANNER_SLOT,
                LoomRecipeEditorGUI.DYE_SLOT, LoomRecipeEditorGUI.PATTERN_SLOT, LoomRecipeEditorGUI.RESULT_TYPE_SLOT,
                LoomRecipeEditorGUI.RESULT_VALUE_SLOT, LoomRecipeEditorGUI.RESULT_AMOUNT_SLOT,
                LoomRecipeEditorGUI.CONDITIONS_SLOT, LoomRecipeEditorGUI.DELETE_SLOT, LoomRecipeEditorGUI.BACK_SLOT);
        assertMenu(VillagerTradeEditorGUI.BACKGROUND, VillagerTradeEditorGUI.SIZE, 0,
                VillagerTradeEditorGUI.NAME_SLOT, VillagerTradeEditorGUI.ICON_SLOT,
                VillagerTradeEditorGUI.COST1_TYPE_SLOT, VillagerTradeEditorGUI.COST1_VALUE_SLOT,
                VillagerTradeEditorGUI.COST1_AMOUNT_SLOT, VillagerTradeEditorGUI.RESULT_TYPE_SLOT,
                VillagerTradeEditorGUI.RESULT_VALUE_SLOT, VillagerTradeEditorGUI.RESULT_AMOUNT_SLOT,
                VillagerTradeEditorGUI.MAX_USES_SLOT, VillagerTradeEditorGUI.VILLAGER_XP_SLOT,
                VillagerTradeEditorGUI.REWARDS_EXP_SLOT, VillagerTradeEditorGUI.QUALITY_ENABLED_SLOT,
                VillagerTradeEditorGUI.TOGGLE_COST2_SLOT, VillagerTradeEditorGUI.CONDITIONS_SLOT,
                VillagerTradeEditorGUI.XP_AMOUNT_SLOT, VillagerTradeEditorGUI.ECONOMY_CURRENCY_SLOT,
                VillagerTradeEditorGUI.ECONOMY_COST_SLOT, VillagerTradeEditorGUI.DELETE_SLOT,
                VillagerTradeEditorGUI.BACK_SLOT);
    }

    /** Las casillas de una estación las elige su YAML: el fondo las lleva todas y la fuente tiene las marcas. */
    @Test
    void theStationWindowsHaveEveryMark() throws IOException {
        for (int rows = 1; rows <= 6; rows++) {
            String id = StationMenus.background(rows * 9);
            assertMenu(id, rows * 9, rows * 9);
            String font = Files.readString(Path.of("src/main/resources" + BASE + "font/menus/" + id + ".json"));
            for (int row = 0; row < rows; row++) {
                for (char mark : new char[] {StationMenus.INGREDIENT, StationMenus.FUEL, StationMenus.OUTPUT}) {
                    assertTrue(has(font, (char) (mark + row)), id + ": falta la marca de la fila " + row);
                }
            }
            for (int column = 0; column < 9; column++) {
                assertTrue(has(font, (char) (StationMenus.TO_COLUMN + column))
                        && has(font, (char) (StationMenus.FROM_COLUMN + column)), id + ": columna " + column);
            }
        }
    }

    private static boolean has(String font, char letter) {
        return font.indexOf(letter) >= 0 || font.toLowerCase().contains(String.format("\\u%04x", (int) letter));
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
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/crafting"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .toList();
            assertEquals(24, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("CraftingMenus.title(")
                        || read(menu).contains("super(player, BACKGROUND, "), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String item : List.of("invisible", "previous", "next", "on", "off", "coste_tipo", "coste_valor",
                "coste_cantidad")) {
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
