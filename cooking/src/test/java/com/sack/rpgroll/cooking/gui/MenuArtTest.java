package com.sack.rpgroll.cooking.gui;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Los fondos van en el jar (tools/cooking/menus.py) y sus casillas son las de las clases. */
class MenuArtTest {

    private static final Path ASSETS = Path.of("src/main/resources/resourcepack/assets/rpgroll_cooking");
    // JSON también es YAML.
    private static final YamlConfiguration DRAWN = YamlConfiguration.loadConfiguration(new File("src/test/resources/menus.json"));

    private static Set<Integer> range(int from, int to) {
        return IntStream.rangeClosed(from, to).boxed().collect(Collectors.toSet());
    }

    private static void assertDrawn(String id, int rows, Set<Integer> content, Set<Integer> buttons, Set<Integer> sockets) {
        assertEquals(rows, DRAWN.getInt(id + ".rows"), id);
        assertEquals(content, Set.copyOf(DRAWN.getIntegerList(id + ".content")), id + ": contenido");
        assertEquals(buttons, Set.copyOf(DRAWN.getIntegerList(id + ".buttons")), id + ": botones");
        assertEquals(sockets, Set.copyOf(DRAWN.getIntegerList(id + ".sockets")), id + ": huecos");
    }

    /** Si una casilla cambia en el menú y no en el dibujo, el jugador pulsaría al lado del botón. */
    @Test
    void buttonsAreWhereTheyAreDrawn() {
        Set<Integer> station = range(0, StationMenu.RECIPES - 1);
        station.addAll(range(StationMenu.OUTPUTS, StationMenu.OUTPUTS + 8));
        for (String id : StationMenu.IDS.values()) {
            assertDrawn(id, 6, station, Set.of(StationMenu.TAKE_ALL, StationMenu.CLOSE, StationMenu.BOOK),
                    Set.of(StationMenu.PREVIOUS, StationMenu.UTENSIL, StationMenu.WATER, StationMenu.MILK, StationMenu.RUNNING,
                            StationMenu.HEAT, StationMenu.CANCEL, StationMenu.NEXT));
        }
        assertDrawn(AmountMenu.ID, 3, Set.of(), Set.of(AmountMenu.ONE, AmountMenu.FOUR, AmountMenu.SIXTEEN, AmountMenu.MAX,
                AmountMenu.BACK, AmountMenu.QUALITY), Set.of(AmountMenu.DISH));
        assertDrawn(HubMenu.ID, 3, Set.of(), Set.of(HubMenu.BOOK, HubMenu.READY, HubMenu.CROPS, HubMenu.NUTRITION, HubMenu.PROFILE,
                HubMenu.KITCHEN, HubMenu.CONTEST), Set.of(HubMenu.ADMIN));
        assertDrawn(ProfileMenu.ID, 3, range(ProfileMenu.LEVEL, ProfileMenu.BAR + NutritionMenu.PIECES - 1), Set.of(ProfileMenu.MASTERY,
                ProfileMenu.SPECIALTY, ProfileMenu.CHALLENGES, ProfileMenu.BACK), Set.of(ProfileMenu.RECIPES));
        assertDrawn(MasteryMenu.ID, 6, range(0, PagedMenu.PAGE - 1), Set.of(PagedMenu.BACK), Set.of(PagedMenu.PREVIOUS, PagedMenu.NEXT));
        assertDrawn(MortarMenu.ID, 6, range(0, PagedMenu.PAGE - 1), Set.of(PagedMenu.BACK), Set.of(PagedMenu.PREVIOUS, PagedMenu.NEXT));
        assertDrawn(SpecialtyMenu.ID, 3, Set.of(), Set.of(SpecialtyMenu.BACK), Set.copyOf(SpecialtyMenu.SLOTS));
        assertDrawn(ChallengesMenu.ID, 4, range(0, ChallengesMenu.SHOWN - 1), Set.of(ChallengesMenu.BACK), Set.of());
        assertDrawn(QualityMenu.ID, 3, Set.of(), Set.of(QualityMenu.BACK),
                Set.of(QualityMenu.DISH, QualityMenu.INGREDIENTS, QualityMenu.LEVEL, QualityMenu.TOOL, QualityMenu.MASTERY));
        assertDrawn(BagMenu.ID, 3, range(BagMenu.INSIDE, BagMenu.INSIDE + com.sack.rpgroll.cooking.item.Bags.SLOTS - 1), Set.of(BagMenu.CLOSE), Set.of());
        Set<Integer> bars = IntStream.range(0, 5).boxed().flatMap(r -> range(r * 9, r * 9 + NutritionMenu.PIECES).stream()).collect(Collectors.toSet());
        assertDrawn(NutritionMenu.ID, 6, bars, Set.of(NutritionMenu.BACK, NutritionMenu.HISTORY, NutritionMenu.COLLECTION),
                Set.of(NutritionMenu.STATUS, NutritionMenu.STREAK, NutritionMenu.HYDRATION, NutritionMenu.FOOD, NutritionMenu.DRINK));
        assertDrawn(HistoryMenu.ID, 4, range(0, 26), Set.of(HistoryMenu.BACK), Set.of(HistoryMenu.STREAK));
        assertDrawn(CollectionMenu.ID, 6, range(0, PagedMenu.PAGE - 1), Set.of(PagedMenu.BACK),
                Set.of(PagedMenu.PREVIOUS, CollectionMenu.HEARTS, PagedMenu.NEXT));
        Set<Integer> page = range(0, PagedMenu.PAGE - 1);
        assertDrawn(BookMenu.ID, 6, page, Set.of(PagedMenu.BACK, BookMenu.READY),
                Set.of(PagedMenu.PREVIOUS, BookMenu.SECTION, PagedMenu.NEXT));
        assertDrawn(RecipeMenu.ID, 6, range(RecipeMenu.INGREDIENTS, RecipeMenu.USES + 8), Set.of(RecipeMenu.BACK, RecipeMenu.STEPS, RecipeMenu.PREPARE),
                Set.of(RecipeMenu.DISH, RecipeMenu.VESSEL, RecipeMenu.STATION, RecipeMenu.UTENSIL));
        assertDrawn(StepsMenu.ID, 6, page, Set.of(PagedMenu.BACK), Set.of(PagedMenu.PREVIOUS, StepsMenu.NEXT_STEP, PagedMenu.NEXT));
        assertDrawn(AdminMenu.ID, 6, page, Set.of(AdminMenu.PROBLEMS, PagedMenu.BACK),
                Set.of(PagedMenu.PREVIOUS, AdminMenu.SECTION, PagedMenu.NEXT));
        assertDrawn(CropsMenu.ID, 6, page, Set.of(PagedMenu.BACK), Set.of(PagedMenu.PREVIOUS, PagedMenu.NEXT));
        Set<Integer> crop = range(CropMenu.STAGES, CropMenu.STAGES + 4);
        crop.addAll(range(CropMenu.USES, CropMenu.USES + CropMenu.MAX_USES - 1));
        assertDrawn(CropMenu.ID, 6, crop, Set.of(CropMenu.BACK),
                Set.of(CropMenu.ITEM, CropMenu.CLIMATE, CropMenu.SOURCE, CropMenu.YIELD, CropMenu.SOIL));
        assertDrawn(PlantMenu.ID, 3, Set.of(), Set.of(PlantMenu.ABOUT),
                Set.of(PlantMenu.PLANT, PlantMenu.CLIMATE, PlantMenu.WATER, PlantMenu.SOIL, PlantMenu.FOOD));
        assertDrawn(GreenhouseMenu.ID, 3, Set.of(), Set.of(GreenhouseMenu.CLOSE),
                Set.of(GreenhouseMenu.STATE, GreenhouseMenu.SIZE, GreenhouseMenu.GLASS, GreenhouseMenu.PLANTS, GreenhouseMenu.ABOUT));
        assertDrawn(PantryMenu.ID, 4, range(0, PantryMenu.SHELVES - 1), Set.of(PantryMenu.TRUST, PantryMenu.KITCHEN, PantryMenu.RESTAURANT, PantryMenu.CLOSE),
                Set.of(PantryMenu.ACCESS));
        assertDrawn(TrustMenu.ID, 6, page, Set.of(PagedMenu.BACK), Set.of(PagedMenu.PREVIOUS, PagedMenu.NEXT));
        assertDrawn(PickMenu.ID, 6, page, Set.of(PagedMenu.BACK), Set.of(PagedMenu.PREVIOUS, PagedMenu.NEXT));
        Set<Integer> kitchen = range(0, KitchenMenu.STATIONS - 1);
        kitchen.addAll(range(KitchenMenu.CHAINS, KitchenMenu.CHAINS + 8));
        assertDrawn(KitchenMenu.ID, 6, kitchen, Set.of(KitchenMenu.BACK, KitchenMenu.PREPARE, KitchenMenu.PANTRY, KitchenMenu.BOOK), Set.of());
        assertDrawn(ChainMenu.ID, 6, range(0, ChainMenu.ROWS - 1), Set.of(ChainMenu.BACK), Set.of(ChainMenu.LESS, ChainMenu.DISH, ChainMenu.MORE, ChainMenu.GO));
        Set<Integer> restaurant = range(0, RestaurantMenu.DISHES - 1);
        restaurant.addAll(range(RestaurantMenu.ORDERS, RestaurantMenu.ORDERS + 8));
        assertDrawn(RestaurantMenu.ID, 6, restaurant, Set.of(RestaurantMenu.BACK, RestaurantMenu.ADD),
                Set.of(RestaurantMenu.OPEN, RestaurantMenu.NAME, RestaurantMenu.REMOVE));
        assertDrawn(CardMenu.ID, 6, restaurant, Set.of(CardMenu.CLOSE), Set.of(CardMenu.ABOUT));
        assertDrawn(OrderMenu.ID, 3, Set.of(), Set.of(OrderMenu.PAY, OrderMenu.BACK), Set.of(OrderMenu.DISH));
        Set<Integer> price = new HashSet<>(PriceMenu.STEPS);
        price.addAll(Set.of(PriceMenu.BACK, PriceMenu.SAVE, PriceMenu.REMOVE));
        assertDrawn(PriceMenu.ID, 3, Set.of(), price, Set.of(PriceMenu.DISH, PriceMenu.PRICE));
        assertDrawn(ContestMenu.ID, 4, range(ContestMenu.RANKING, ContestMenu.RANKING + 8), Set.of(ContestMenu.BACK, ContestMenu.ENTER),
                Set.of(ContestMenu.DISH, ContestMenu.YOURS, ContestMenu.MANAGE));
        Set<Integer> times = new HashSet<>(ContestNewMenu.TIMES);
        times.add(ContestNewMenu.BACK);
        assertDrawn(ContestNewMenu.ID, 3, Set.of(), times, Set.of(ContestNewMenu.DISH));
        assertDrawn(ProblemsMenu.ID, 6, page, Set.of(ProblemsMenu.VALIDATE, PagedMenu.BACK), Set.of(PagedMenu.PREVIOUS, PagedMenu.NEXT));
    }

    @Test
    void everyMenuHasItsOwnBackground() throws Exception {
        Set<String> used = new HashSet<>(StationMenu.IDS.values());
        used.addAll(List.of(AmountMenu.ID, HubMenu.ID, BookMenu.ID, RecipeMenu.ID, StepsMenu.ID, AdminMenu.ID, ProblemsMenu.ID,
                CropsMenu.ID, CropMenu.ID, PlantMenu.ID, NutritionMenu.ID, HistoryMenu.ID, CollectionMenu.ID,
                ProfileMenu.ID, MasteryMenu.ID, SpecialtyMenu.ID, ChallengesMenu.ID, QualityMenu.ID, MortarMenu.ID, BagMenu.ID,
                GreenhouseMenu.ID, PantryMenu.ID, TrustMenu.ID, PickMenu.ID, KitchenMenu.ID, ChainMenu.ID, RestaurantMenu.ID, CardMenu.ID, OrderMenu.ID, PriceMenu.ID,
                ContestMenu.ID, ContestNewMenu.ID));
        assertEquals(used, DRAWN.getKeys(false));
        Map<Integer, String> seen = new HashMap<>();
        for (String id : used) {
            assertTrue(Files.exists(ASSETS.resolve("font/menus/" + id + ".json")), id);
            BufferedImage image = ImageIO.read(ASSETS.resolve("textures/menus/" + id + ".png").toFile());
            assertEquals(176, image.getWidth(), id);
            assertEquals(114 + DRAWN.getInt(id + ".rows") * 18, image.getHeight(), id);
            int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
            assertNull(seen.put(Arrays.hashCode(pixels), id), id + " repite dibujo");
        }
        try (Stream<Path> files = Files.list(ASSETS.resolve("textures/menus"))) {
            assertEquals(used, files.map(f -> f.getFileName().toString().replace(".png", "")).collect(Collectors.toSet()));
        }
        List<String> models = new java.util.ArrayList<>(List.of("invisible", CookingMenus.PREVIOUS, CookingMenus.FOLLOWING, CollectionMenu.UNTRIED, "medal", "medal_off"));
        com.sack.rpgroll.cooking.nutrition.Nutrient.FOOD.forEach(n -> IntStream.rangeClosed(0, 4).forEach(k -> models.add(NutritionMenu.model(n, k))));
        assertEquals(31, models.size());
        for (String loose : models) {
            assertTrue(Files.exists(ASSETS.resolve("items/menus/" + loose + ".json")), loose);
        }
        assertTrue(Files.exists(Path.of("src/main/resources/resourcepack/pack.yml")));
    }

    /** Ningún menú del paquete se queda sin fondo. */
    @Test
    void noClassIsForgotten() throws Exception {
        try (Stream<Path> files = Files.list(Path.of("src/main/java/com/sack/rpgroll/cooking/gui"))) {
            assertEquals(Set.of("StationMenu", "AmountMenu", "HubMenu", "BookMenu", "RecipeMenu", "StepsMenu", "AdminMenu",
                            "ProblemsMenu", "NutritionMenu", "HistoryMenu", "CollectionMenu", "CropsMenu", "CropMenu", "PlantMenu", "PagedMenu", "CookingMenu",
                            "ProfileMenu", "MasteryMenu", "SpecialtyMenu", "ChallengesMenu", "QualityMenu", "MortarMenu", "BagMenu",
                            "GreenhouseMenu", "PantryMenu", "TrustMenu", "PickMenu", "KitchenMenu", "ChainMenu", "RestaurantMenu", "CardMenu", "OrderMenu", "PriceMenu",
                            "ContestMenu", "ContestNewMenu"),
                    files.map(f -> f.getFileName().toString().replace(".java", "")).filter(n -> n.endsWith("Menu"))
                            .collect(Collectors.toSet()));
        }
    }
}
