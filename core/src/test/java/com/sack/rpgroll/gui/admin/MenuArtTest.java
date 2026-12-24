package com.sack.rpgroll.gui.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.gui.character.ClassSelectionGUI;
import com.sack.rpgroll.gui.character.RaceSelectionGUI;
import com.sack.rpgroll.gui.confirm.ConfirmGUI;
import com.sack.rpgroll.gui.job.JobAbandonGUI;
import com.sack.rpgroll.gui.job.JobsGUI;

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

/** Los fondos (tools/core/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_core/";
    private static final int RIM = 0xFF8CE8A0;

    @Test
    void thePlayerMenusDrawTheirButtonsAndHoles() throws IOException {
        // La 31 de raza y clase la pone un ítem: no siempre hay botón.
        assertMenu(RaceSelectionGUI.BACKGROUND, 36, 0);
        assertMenu(ClassSelectionGUI.BACKGROUND, 36, 0, ClassSelectionGUI.INFO_SLOT);
        assertMenu(JobsGUI.BACKGROUND, 45, 0, JobsGUI.INFO_SLOT);
        assertMenu(JobAbandonGUI.BACKGROUND, 27, 0, JobAbandonGUI.INFO_SLOT, JobAbandonGUI.CANCEL_SLOT);
        for (boolean destructive : new boolean[] { false, true }) {
            assertMenu(ConfirmGUI.background(destructive), 27, 0, ConfirmGUI.CONFIRM_SLOT, ConfirmGUI.SUBJECT_SLOT,
                    ConfirmGUI.CANCEL_SLOT);
        }
        assertHoles(RaceSelectionGUI.BACKGROUND, 36, RaceSelectionGUI.CONTENT_SLOTS);
        assertHoles(ClassSelectionGUI.BACKGROUND, 36, ClassSelectionGUI.CONTENT_SLOTS);
        assertHoles(JobsGUI.BACKGROUND, 45, JobsGUI.CONTENT_SLOTS);
        assertHoles(JobAbandonGUI.BACKGROUND, 27, 10, 11, 12);
    }

    private static void assertHoles(String id, int size, int... slots) throws IOException {
        BufferedImage image = ImageIO.read(MenuArtTest.class.getResource(BASE + "textures/menus/" + id + ".png"));
        for (int slot : slots) {
            assertEquals(image.getRGB(12, 30 + size * 2 + 12), image.getRGB(12 + slot % 9 * 18, 29 + slot / 9 * 18),
                    id + ", hueco en la casilla " + slot);
        }
    }

    @Test
    void theEditorsDrawTheirButtons() throws IOException {
        assertMenu(RaceEditorGUI.BACKGROUND, RaceEditorGUI.SIZE, 0, RaceEditorGUI.NAME_SLOT,
                RaceEditorGUI.DESCRIPTION_SLOT, RaceEditorGUI.ATTRIBUTES_SLOT, RaceEditorGUI.PASSIVE_TRAITS_SLOT,
                RaceEditorGUI.LORE_SLOT, RaceEditorGUI.SCALE_SLOT, RaceEditorGUI.SPEED_SLOT,
                RaceEditorGUI.BACK_SLOT);
        assertMenu(ClassEditorGUI.BACKGROUND, ClassEditorGUI.SIZE, 0, ClassEditorGUI.NAME_SLOT,
                ClassEditorGUI.DESCRIPTION_SLOT, ClassEditorGUI.ATTRIBUTES_SLOT, ClassEditorGUI.PASSIVE_TRAITS_SLOT,
                ClassEditorGUI.LORE_SLOT, ClassEditorGUI.BACK_SLOT);
        assertMenu(JobEditorGUI.BACKGROUND, JobEditorGUI.SIZE, 0, JobEditorGUI.NAME_SLOT,
                JobEditorGUI.DESCRIPTION_SLOT, JobEditorGUI.MAX_LEVEL_SLOT, JobEditorGUI.EXP_BASE_SLOT,
                JobEditorGUI.EXP_MULT_SLOT, JobEditorGUI.REWARDS_SLOT, JobEditorGUI.EXPLORATION_SLOT,
                JobEditorGUI.BACK_SLOT);
        assertMenu(SkillEditorGUI.BACKGROUND, SkillEditorGUI.SIZE, 0, SkillEditorGUI.NAME_SLOT,
                SkillEditorGUI.DESCRIPTION_SLOT, SkillEditorGUI.LEVEL_SLOT, SkillEditorGUI.MANA_SLOT,
                SkillEditorGUI.COOLDOWN_SLOT, SkillEditorGUI.DAMAGE_SLOT, SkillEditorGUI.BACK_SLOT);
        assertMenu(TraitEditorGUI.BACKGROUND, TraitEditorGUI.SIZE, 0, TraitEditorGUI.NAME_SLOT,
                TraitEditorGUI.DESCRIPTION_SLOT, TraitEditorGUI.LEVEL_SLOT, TraitEditorGUI.EFFECT_SLOT,
                TraitEditorGUI.BACK_SLOT);
    }

    @Test
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(RaceBrowserGUI.BACKGROUND, ContentBrowser.SIZE, ContentBrowser.PAGE, ContentBrowser.NEW_SLOT,
                ContentBrowser.BACK_SLOT);
        assertMenu(ClassBrowserGUI.BACKGROUND, ContentBrowser.SIZE, ContentBrowser.PAGE, ContentBrowser.NEW_SLOT,
                ContentBrowser.BACK_SLOT);
        assertMenu(JobBrowserGUI.BACKGROUND, ContentBrowser.SIZE, ContentBrowser.PAGE, ContentBrowser.NEW_SLOT,
                ContentBrowser.BACK_SLOT);
        assertMenu(SkillBrowserGUI.BACKGROUND, ContentBrowser.SIZE, ContentBrowser.PAGE, ContentBrowser.NEW_SLOT,
                ContentBrowser.BACK_SLOT);
        assertMenu(TraitBrowserGUI.BACKGROUND, ContentBrowser.SIZE, ContentBrowser.PAGE, ContentBrowser.NEW_SLOT,
                ContentBrowser.BACK_SLOT);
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
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/gui"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .toList();
            assertEquals(15, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("CoreMenus.title(")
                        || read(menu).contains("super(player, BACKGROUND, "), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String item : List.of("invisible", "previous", "next", "paso", "volver", "cancelar")) {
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
