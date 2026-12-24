package com.sack.rpgroll.magic.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


import com.sack.rpgroll.magic.runtime.PlayerSpellbook;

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

/** Los fondos (tools/magic/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_magic/";
    private static final int RIM = 0xFFCA9CF8;

    @Test
    void theStudioAndItsEditorsDrawTheirButtons() throws IOException {
        assertMenu(MagicBrowserGUI.BACKGROUND, MagicBrowserGUI.SIZE, 0, MagicBrowserGUI.SCHOOLS_SLOT,
                MagicBrowserGUI.SPELLS_SLOT, MagicBrowserGUI.GRIMOIRES_SLOT, MagicBrowserGUI.RUNES_SLOT,
                MagicBrowserGUI.CATALYSTS_SLOT, MagicBrowserGUI.CLOSE_SLOT);
        assertMenu(SchoolEditorGUI.BACKGROUND, SchoolEditorGUI.SIZE, 0, SchoolEditorGUI.NAME_SLOT,
                SchoolEditorGUI.COLOR_SLOT, SchoolEditorGUI.ICON_SLOT, SchoolEditorGUI.DESCRIPTION_SLOT,
                SchoolEditorGUI.CAST_SOUND_SLOT, SchoolEditorGUI.CAST_EFFECT_SLOT,
                SchoolEditorGUI.RACE_AFFINITIES_SLOT, SchoolEditorGUI.CLASS_AFFINITIES_SLOT,
                SchoolEditorGUI.BACK_SLOT);
        assertMenu(SpellEditorHubGUI.BACKGROUND, SpellEditorHubGUI.SIZE, 0, SpellEditorHubGUI.NAME_SLOT,
                SpellEditorHubGUI.ICON_SLOT, SpellEditorHubGUI.COLOR_SLOT, SpellEditorHubGUI.SCHOOL_SLOT,
                SpellEditorHubGUI.RARITY_SLOT, SpellEditorHubGUI.LEVEL_SLOT, SpellEditorHubGUI.DESCRIPTION_SLOT,
                SpellEditorHubGUI.MANA_SLOT, SpellEditorHubGUI.HEALTH_COST_SLOT, SpellEditorHubGUI.XP_COST_SLOT,
                SpellEditorHubGUI.REAGENT_SLOT, SpellEditorHubGUI.CAST_TIME_SLOT, SpellEditorHubGUI.COOLDOWN_SLOT,
                SpellEditorHubGUI.TRIGGER_SLOT, SpellEditorHubGUI.TREE_PARENT_SLOT, SpellEditorHubGUI.TREE_TIER_SLOT,
                SpellEditorHubGUI.COMPONENTS_SLOT, SpellEditorHubGUI.BACK_SLOT);
        assertMenu(RuneEditorGUI.BACKGROUND, RuneEditorGUI.SIZE, 0, RuneEditorGUI.NAME_SLOT, RuneEditorGUI.ICON_SLOT,
                RuneEditorGUI.DESCRIPTION_SLOT, RuneEditorGUI.TYPE_SLOT, RuneEditorGUI.PARAMS_SLOT,
                RuneEditorGUI.BACK_SLOT);
        assertMenu(CatalystEditorGUI.BACKGROUND, CatalystEditorGUI.SIZE, 0, CatalystEditorGUI.NAME_SLOT,
                CatalystEditorGUI.MATERIAL_SLOT, CatalystEditorGUI.DESCRIPTION_SLOT, CatalystEditorGUI.POWER_SLOT,
                CatalystEditorGUI.COST_SLOT, CatalystEditorGUI.RANGE_SLOT, CatalystEditorGUI.GIVE_SLOT,
                CatalystEditorGUI.BACK_SLOT);
        assertMenu(GrimoireEditorGUI.BACKGROUND, GrimoireEditorGUI.SIZE, 0, GrimoireEditorGUI.NAME_SLOT,
                GrimoireEditorGUI.ICON_SLOT, GrimoireEditorGUI.DESCRIPTION_SLOT, GrimoireEditorGUI.SCHOOL_SLOT,
                GrimoireEditorGUI.LEVEL_SLOT, GrimoireEditorGUI.GIVE_SLOT, GrimoireEditorGUI.ADD_SPELL_SLOT,
                GrimoireEditorGUI.BACK_SLOT);
    }

    @Test
    void theListsDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(SchoolBrowserGUI.BACKGROUND, SchoolBrowserGUI.SIZE, 36, SchoolBrowserGUI.NEW_SLOT,
                SchoolBrowserGUI.BACK_SLOT);
        assertMenu(SpellBrowserGUI.BACKGROUND, SpellBrowserGUI.SIZE, 36, SpellBrowserGUI.NEW_SLOT,
                SpellBrowserGUI.BACK_SLOT);
        assertMenu(RuneBrowserGUI.BACKGROUND, RuneBrowserGUI.SIZE, 36, RuneBrowserGUI.NEW_SLOT,
                RuneBrowserGUI.BACK_SLOT);
        assertMenu(CatalystBrowserGUI.BACKGROUND, CatalystBrowserGUI.SIZE, 36, CatalystBrowserGUI.NEW_SLOT,
                CatalystBrowserGUI.BACK_SLOT);
        assertMenu(GrimoireBrowserGUI.BACKGROUND, GrimoireBrowserGUI.SIZE, 36, GrimoireBrowserGUI.NEW_SLOT,
                GrimoireBrowserGUI.BACK_SLOT);
        assertMenu(SpellComponentsEditorGUI.BACKGROUND, SpellComponentsEditorGUI.SIZE, 45,
                SpellComponentsEditorGUI.ADD_SLOT, SpellComponentsEditorGUI.BACK_SLOT);
        assertMenu(SpellbookGUI.BACKGROUND, SpellbookGUI.SIZE, 45, SpellbookGUI.BACK_SLOT);
    }

    @Test
    void theRuneSocketsAreDrawn() throws IOException {
        int runes = RuneSocketGUI.RUNES_START;
        assertMenu(RuneSocketGUI.BACKGROUND, RuneSocketGUI.SIZE, 0, runes, runes + 1, runes + 2,
                RuneSocketGUI.ADD_SLOT, RuneSocketGUI.BACK_SLOT);
        assertEquals(3, PlayerSpellbook.MAX_RUNES_PER_SPELL, "un engarce más necesita otro hueco dibujado");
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
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/magic"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .toList();
            assertEquals(14, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("MagicMenus.title(BACKGROUND,"), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        assertNotNull(getClass().getResource(BASE + "items/menus/invisible.json"));
        assertNotNull(getClass().getResource(BASE + "models/menus/invisible.json"));
        assertNotNull(getClass().getResource(BASE + "textures/item/menus/invisible.png"));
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
