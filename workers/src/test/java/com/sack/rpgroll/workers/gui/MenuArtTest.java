package com.sack.rpgroll.workers.gui;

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

/** Los fondos (tools/workers/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_workers/";
    private static final int RIM = 0xFFFAD468;

    @Test
    void theStudioAndTheWorkersDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(WorkerHubGUI.BACKGROUND, WorkerHubGUI.SIZE, 0, WorkerHubGUI.PROFESSIONS_SLOT,
                WorkerHubGUI.SKILLS_SLOT, WorkerHubGUI.SCHEDULES_SLOT, WorkerHubGUI.EVENTS_SLOT,
                WorkerHubGUI.WORKERS_SLOT, WorkerHubGUI.CLOSE_SLOT);
        assertMenu(WorkerBrowserGUI.BACKGROUND, WorkerBrowserGUI.SIZE, WorkerBrowserGUI.PER_PAGE,
                WorkerBrowserGUI.BACK_SLOT);
        assertMenu(WorkerDetailGUI.BACKGROUND, WorkerDetailGUI.SIZE, 0, WorkerDetailGUI.IDENTITY_SLOT,
                WorkerDetailGUI.NEEDS_SLOT, WorkerDetailGUI.SKILLS_SLOT, WorkerDetailGUI.CONTRACT_SLOT,
                WorkerDetailGUI.RENAME_SLOT, WorkerDetailGUI.HIRE_SLOT, WorkerDetailGUI.FIRE_SLOT,
                WorkerDetailGUI.SET_HOME_SLOT, WorkerDetailGUI.BACK_SLOT);
    }

    @Test
    void theEditorsDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(ProfessionBrowserGUI.BACKGROUND, ProfessionBrowserGUI.SIZE, 36, ProfessionBrowserGUI.NEW_SLOT,
                ProfessionBrowserGUI.BACK_SLOT);
        assertMenu(ProfessionEditorGUI.BACKGROUND, ProfessionEditorGUI.SIZE, 0, ProfessionEditorGUI.NAME_SLOT,
                ProfessionEditorGUI.ICON_SLOT, ProfessionEditorGUI.ENTITY_TYPE_SLOT,
                ProfessionEditorGUI.DESCRIPTION_SLOT, ProfessionEditorGUI.SKILLS_SLOT,
                ProfessionEditorGUI.AI_RULES_SLOT, ProfessionEditorGUI.CLEAR_RULES_SLOT,
                ProfessionEditorGUI.SCHEDULE_SLOT, ProfessionEditorGUI.WAGE_AMOUNT_SLOT,
                ProfessionEditorGUI.WAGE_TYPE_SLOT, ProfessionEditorGUI.TOOL_SLOT,
                ProfessionEditorGUI.RESKIN_MATERIAL_SLOT, ProfessionEditorGUI.RESKIN_CMD_SLOT,
                ProfessionEditorGUI.RESKIN_SCALE_SLOT, ProfessionEditorGUI.BACK_SLOT);
        assertMenu(SkillBrowserGUI.BACKGROUND, SkillBrowserGUI.SIZE, 36, SkillBrowserGUI.NEW_SLOT,
                SkillBrowserGUI.BACK_SLOT);
        assertMenu(SkillEditorGUI.BACKGROUND, SkillEditorGUI.SIZE, 0, SkillEditorGUI.NAME_SLOT,
                SkillEditorGUI.PROFESSION_SLOT, SkillEditorGUI.DESCRIPTION_SLOT, SkillEditorGUI.ATTRIBUTE_KEY_SLOT,
                SkillEditorGUI.MAX_LEVEL_SLOT, SkillEditorGUI.VALUE_PER_LEVEL_SLOT, SkillEditorGUI.BACK_SLOT);
        assertMenu(ScheduleBrowserGUI.BACKGROUND, ScheduleBrowserGUI.SIZE, 36, ScheduleBrowserGUI.NEW_SLOT,
                ScheduleBrowserGUI.BACK_SLOT);
        assertMenu(ScheduleEditorGUI.BACKGROUND, ScheduleEditorGUI.SIZE, 0, ScheduleEditorGUI.NAME_SLOT,
                ScheduleEditorGUI.DESCRIPTION_SLOT, ScheduleEditorGUI.ENTRIES_SLOT, ScheduleEditorGUI.CLEAR_SLOT,
                ScheduleEditorGUI.BACK_SLOT);
        assertMenu(WorkerEventBrowserGUI.BACKGROUND, WorkerEventBrowserGUI.SIZE, 36, WorkerEventBrowserGUI.NEW_SLOT,
                WorkerEventBrowserGUI.BACK_SLOT);
        assertMenu(WorkerEventEditorGUI.BACKGROUND, WorkerEventEditorGUI.SIZE, 0, WorkerEventEditorGUI.NAME_SLOT,
                WorkerEventEditorGUI.DESCRIPTION_SLOT, WorkerEventEditorGUI.TYPE_SLOT,
                WorkerEventEditorGUI.CHANCE_SLOT, WorkerEventEditorGUI.DURATION_SLOT,
                WorkerEventEditorGUI.HAPPINESS_SLOT, WorkerEventEditorGUI.ENERGY_SLOT,
                WorkerEventEditorGUI.HEALTH_SLOT, WorkerEventEditorGUI.SPEED_SLOT, WorkerEventEditorGUI.BACK_SLOT);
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
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/workers"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .toList();
            assertEquals(11, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("WorkerMenus.title(BACKGROUND,"), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String model : List.of("invisible", WorkerMenus.PREVIOUS, WorkerMenus.NEXT, "aspecto")) {
            assertNotNull(getClass().getResource(BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "models/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(BASE + "textures/item/menus/" + model + ".png"), model);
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
