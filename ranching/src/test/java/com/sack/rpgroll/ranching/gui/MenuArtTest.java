package com.sack.rpgroll.ranching.gui;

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

/** Los fondos (tools/ranching/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_ranching/";
    private static final int RIM = 0xFFB0EC70;

    @Test
    void theAnimalMenusDrawTheirButtons() throws IOException {
        // Las flechas y el mercado son ítems: no siempre están.
        assertMenu(RanchHubGUI.BACKGROUND, RanchHubGUI.SIZE, 0, RanchHubGUI.SPECIES_SLOT, RanchHubGUI.BREEDS_SLOT,
                RanchHubGUI.GENES_SLOT, RanchHubGUI.FEEDS_SLOT, RanchHubGUI.DISEASES_SLOT, RanchHubGUI.VACCINES_SLOT,
                RanchHubGUI.MEDICINES_SLOT, RanchHubGUI.ANIMALS_SLOT, RanchHubGUI.BREEDING_SLOT,
                RanchHubGUI.VETERINARY_SLOT, RanchHubGUI.CLOSE_SLOT);
        assertMenu(MyAnimalsGUI.BACKGROUND, MyAnimalsGUI.SIZE, 45, MyAnimalsGUI.CALL_ALL, MyAnimalsGUI.PEN_ALL,
                MyAnimalsGUI.PEN);
        assertMenu(AnimalDetailGUI.BACKGROUND, AnimalDetailGUI.SIZE, 0, AnimalDetailGUI.IDENTITY_SLOT,
                AnimalDetailGUI.GENETICS_SLOT, AnimalDetailGUI.LINEAGE_SLOT, AnimalDetailGUI.STATUS_SLOT,
                AnimalDetailGUI.BACK_SLOT);
        assertMenu(AnimalMarketGUI.BACKGROUND, AnimalMarketGUI.SIZE, 45, AnimalMarketGUI.TAB_PLAYERS,
                AnimalMarketGUI.TAB_SERVER, AnimalMarketGUI.TAB_SELL, AnimalMarketGUI.MY_ANIMALS);
        assertMenu(BreedingPlannerGUI.BACKGROUND, BreedingPlannerGUI.SIZE, 0, BreedingPlannerGUI.SLOT_A,
                BreedingPlannerGUI.SLOT_B, BreedingPlannerGUI.PREVIEW_SLOT, BreedingPlannerGUI.FORCE_BREED_SLOT,
                BreedingPlannerGUI.BACK_SLOT);
        assertMenu(ConfirmGUI.BACKGROUND, 27, 0, ConfirmGUI.CONFIRM, ConfirmGUI.SUBJECT, ConfirmGUI.CANCEL);
        assertMenu(VeterinaryGUI.BACKGROUND, VeterinaryGUI.SIZE, 36, VeterinaryGUI.BACK_SLOT);
        assertMenu(AnimalBrowserGUI.BACKGROUND, AnimalBrowserGUI.SIZE, 36, AnimalBrowserGUI.BACK_SLOT);
    }

    @Test
    void theListsAndEditorsDrawTheirButtons() throws IOException {
        for (String list : List.of(SpeciesBrowserGUI.BACKGROUND, BreedBrowserGUI.BACKGROUND, GeneBrowserGUI.BACKGROUND,
                FeedBrowserGUI.BACKGROUND, DiseaseBrowserGUI.BACKGROUND, VaccineBrowserGUI.BACKGROUND,
                MedicineBrowserGUI.BACKGROUND)) {
            assertMenu(list, ContentBrowser.SIZE, ContentBrowser.PAGE, ContentBrowser.NEW_SLOT, ContentBrowser.BACK_SLOT);
        }
        assertMenu(SpeciesEditorGUI.BACKGROUND, SpeciesEditorGUI.SIZE, 0, SpeciesEditorGUI.NAME_SLOT,
                SpeciesEditorGUI.ICON_SLOT, SpeciesEditorGUI.ENTITY_TYPE_SLOT, SpeciesEditorGUI.DESCRIPTION_SLOT,
                SpeciesEditorGUI.PRODUCT_TYPES_SLOT, SpeciesEditorGUI.WEIGHT_MIN_SLOT,
                SpeciesEditorGUI.WEIGHT_MAX_SLOT, SpeciesEditorGUI.BABY_DURATION_SLOT,
                SpeciesEditorGUI.JUVENILE_DURATION_SLOT, SpeciesEditorGUI.ELDER_THRESHOLD_SLOT,
                SpeciesEditorGUI.GESTATION_SLOT, SpeciesEditorGUI.MIN_LITTER_SLOT, SpeciesEditorGUI.MAX_LITTER_SLOT,
                SpeciesEditorGUI.FERTILITY_SLOT, SpeciesEditorGUI.DIET_TAGS_SLOT,
                SpeciesEditorGUI.BASE_PRODUCTION_SLOT, SpeciesEditorGUI.BACK_SLOT);
        assertMenu(BreedEditorGUI.BACKGROUND, BreedEditorGUI.SIZE, 0, BreedEditorGUI.NAME_SLOT,
                BreedEditorGUI.SPECIES_SLOT, BreedEditorGUI.DESCRIPTION_SLOT, BreedEditorGUI.PRODUCTION_SLOT,
                BreedEditorGUI.WEIGHT_SLOT, BreedEditorGUI.FERTILITY_SLOT, BreedEditorGUI.RESISTANCE_SLOT,
                BreedEditorGUI.TEMPERAMENT_SLOT, BreedEditorGUI.RESKIN_MATERIAL_SLOT, BreedEditorGUI.RESKIN_CMD_SLOT,
                BreedEditorGUI.RESKIN_SCALE_SLOT, BreedEditorGUI.BACK_SLOT);
        assertMenu(GeneEditorGUI.BACKGROUND, GeneEditorGUI.SIZE, 0, GeneEditorGUI.NAME_SLOT,
                GeneEditorGUI.ATTRIBUTE_KEY_SLOT, GeneEditorGUI.DESCRIPTION_SLOT, GeneEditorGUI.DOMINANCE_SLOT,
                GeneEditorGUI.MIN_VALUE_SLOT, GeneEditorGUI.MAX_VALUE_SLOT, GeneEditorGUI.SPECIES_SLOT,
                GeneEditorGUI.MUTATIONS_SLOT, GeneEditorGUI.CLEAR_MUTATIONS_SLOT, GeneEditorGUI.BACK_SLOT);
        assertMenu(FeedEditorGUI.BACKGROUND, FeedEditorGUI.SIZE, 0, FeedEditorGUI.NAME_SLOT, FeedEditorGUI.ICON_SLOT,
                FeedEditorGUI.DESCRIPTION_SLOT, FeedEditorGUI.QUALITY_SLOT, FeedEditorGUI.TAGS_SLOT,
                FeedEditorGUI.NUTRITION_SLOT, FeedEditorGUI.HEALTH_SLOT, FeedEditorGUI.HAPPINESS_SLOT,
                FeedEditorGUI.PRODUCTION_SLOT, FeedEditorGUI.GIVE_SLOT, FeedEditorGUI.BACK_SLOT);
        assertMenu(DiseaseEditorGUI.BACKGROUND, DiseaseEditorGUI.SIZE, 0, DiseaseEditorGUI.NAME_SLOT,
                DiseaseEditorGUI.DESCRIPTION_SLOT, DiseaseEditorGUI.SYMPTOMS_SLOT, DiseaseEditorGUI.DURATION_SLOT,
                DiseaseEditorGUI.CONTAGION_SLOT, DiseaseEditorGUI.HEALTH_PENALTY_SLOT,
                DiseaseEditorGUI.HAPPINESS_PENALTY_SLOT, DiseaseEditorGUI.PRODUCTION_PENALTY_SLOT,
                DiseaseEditorGUI.BACK_SLOT);
        assertMenu(VaccineEditorGUI.BACKGROUND, VaccineEditorGUI.SIZE, 0, VaccineEditorGUI.NAME_SLOT,
                VaccineEditorGUI.ICON_SLOT, VaccineEditorGUI.DESCRIPTION_SLOT, VaccineEditorGUI.DISEASES_SLOT,
                VaccineEditorGUI.RISK_REDUCTION_SLOT, VaccineEditorGUI.DURATION_SLOT, VaccineEditorGUI.GIVE_SLOT,
                VaccineEditorGUI.BACK_SLOT);
        assertMenu(MedicineEditorGUI.BACKGROUND, MedicineEditorGUI.SIZE, 0, MedicineEditorGUI.NAME_SLOT,
                MedicineEditorGUI.ICON_SLOT, MedicineEditorGUI.DESCRIPTION_SLOT, MedicineEditorGUI.TYPE_SLOT,
                MedicineEditorGUI.DISEASES_SLOT, MedicineEditorGUI.CURE_CHANCE_SLOT,
                MedicineEditorGUI.RECOVERY_BOOST_SLOT, MedicineEditorGUI.HEALTH_SLOT,
                MedicineEditorGUI.HAPPINESS_SLOT, MedicineEditorGUI.GIVE_SLOT, MedicineEditorGUI.BACK_SLOT);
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
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/ranching"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .toList();
            assertEquals(22, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("RanchMenus.title(")
                        || read(menu).contains("super(player, BACKGROUND, "), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String item : List.of("invisible", "previous", "next", "elegida", "mercado")) {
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
