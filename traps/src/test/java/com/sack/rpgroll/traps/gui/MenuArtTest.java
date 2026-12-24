package com.sack.rpgroll.traps.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.traps.gui.turret.CameraMonitorGUI;
import com.sack.rpgroll.traps.gui.turret.TurretAmmoGUI;
import com.sack.rpgroll.traps.gui.turret.TurretBrowserGUI;
import com.sack.rpgroll.traps.gui.turret.TurretCatalogGUI;
import com.sack.rpgroll.traps.gui.turret.TurretEditorGUI;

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

/** Los fondos (tools/traps/menus.py) viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static final String BASE = "/resourcepack/assets/rpgroll_traps/";
    private static final int RIM = 0xFFF6AA4E;

    @Test
    void theTrapEditorsDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(TrapBrowserGUI.BACKGROUND, TrapBrowserGUI.SIZE, 36, TrapBrowserGUI.NEW_SLOT,
                TrapBrowserGUI.BACK_SLOT);
        assertMenu(TrapActionsEditorGUI.BACKGROUND, TrapActionsEditorGUI.SIZE, 36, TrapActionsEditorGUI.ADD_SLOT,
                TrapActionsEditorGUI.BACK_SLOT);
        assertMenu(StringListEditorGUI.BACKGROUND, StringListEditorGUI.SIZE, 36, StringListEditorGUI.ADD_SLOT,
                StringListEditorGUI.BACK_SLOT);
        assertMenu(TrapEditorHubGUI.BACKGROUND, TrapEditorHubGUI.SIZE, 0, TrapEditorHubGUI.INFO_SLOT,
                TrapEditorHubGUI.ACTIONS_SLOT, TrapEditorHubGUI.CONDITIONS_SLOT, TrapEditorHubGUI.BLOCK_SLOT,
                TrapEditorHubGUI.DISGUISE_SLOT, TrapEditorHubGUI.CHAIN_SLOT, TrapEditorHubGUI.BACK_SLOT);
        assertMenu(TrapInfoEditorGUI.BACKGROUND, TrapInfoEditorGUI.SIZE, 0, TrapInfoEditorGUI.NAME_SLOT,
                TrapInfoEditorGUI.ICON_SLOT, TrapInfoEditorGUI.TRIGGER_SLOT, TrapInfoEditorGUI.RADIUS_SLOT,
                TrapInfoEditorGUI.COOLDOWN_SLOT, TrapInfoEditorGUI.CHARGES_SLOT, TrapInfoEditorGUI.BACK_SLOT);
        assertMenu(TrapBlockKeyEditorGUI.BACKGROUND, TrapBlockKeyEditorGUI.SIZE, 0,
                TrapBlockKeyEditorGUI.MATERIAL_SLOT, TrapBlockKeyEditorGUI.BREAKABLE_SLOT,
                TrapBlockKeyEditorGUI.KEY_SLOT, TrapBlockKeyEditorGUI.BREAK_TIME_SLOT,
                TrapBlockKeyEditorGUI.EXPLOSION_IMMUNE_SLOT, TrapBlockKeyEditorGUI.PISTON_IMMUNE_SLOT,
                TrapBlockKeyEditorGUI.BACK_SLOT);
        assertMenu(TrapDisguiseEditorGUI.BACKGROUND, TrapDisguiseEditorGUI.SIZE, 0, TrapDisguiseEditorGUI.MODE_SLOT,
                TrapDisguiseEditorGUI.VISIBLE_SLOT, TrapDisguiseEditorGUI.REVEALED_SLOT,
                TrapDisguiseEditorGUI.BACK_SLOT);
        assertMenu(TrapZoneEditorGUI.BACKGROUND, TrapZoneEditorGUI.SIZE, 0, TrapZoneEditorGUI.CORNER_A_SLOT,
                TrapZoneEditorGUI.CORNER_B_SLOT, TrapZoneEditorGUI.CONFIRM_SLOT, TrapZoneEditorGUI.BACK_SLOT);
    }

    @Test
    void theTurretMenusDrawTheirButtonsAndHoles() throws IOException {
        assertMenu(TurretBrowserGUI.BACKGROUND, TurretBrowserGUI.SIZE, 36, TurretBrowserGUI.NEW_SLOT,
                TurretBrowserGUI.BACK_SLOT);
        assertMenu(TurretEditorGUI.BACKGROUND, TurretEditorGUI.SIZE, 0, TurretEditorGUI.NAME_SLOT,
                TurretEditorGUI.MODEL_SLOT, TurretEditorGUI.RADIUS_SLOT, TurretEditorGUI.TARGET_PLAYERS_SLOT,
                TurretEditorGUI.TARGET_MOBS_SLOT, TurretEditorGUI.FIRE_INTERVAL_SLOT, TurretEditorGUI.IMPACT_SLOT,
                TurretEditorGUI.CONDITIONS_SLOT, TurretEditorGUI.BACK_SLOT);
        assertMenu(TurretCatalogGUI.BACKGROUND, TurretCatalogGUI.SIZE, 27, TurretCatalogGUI.DIVIDER_LABEL_SLOT,
                TurretCatalogGUI.CLOSE_SLOT);
        assertMenu(TurretAmmoGUI.BACKGROUND, TurretAmmoGUI.SIZE, TurretAmmoGUI.AMMO_SLOTS, TurretAmmoGUI.SLOT_ALLIES,
                TurretAmmoGUI.SLOT_ENEMIES, TurretAmmoGUI.SLOT_HOSTILE, TurretAmmoGUI.SLOT_PASSIVE);
        assertMenu(CameraMonitorGUI.BACKGROUND, CameraMonitorGUI.SIZE, CameraMonitorGUI.SIZE);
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
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/traps"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith("GUI.java"))
                    .toList();
            assertEquals(13, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("TrapMenus.title(BACKGROUND,"), menu + ": sin fondo dibujado");
            }
        }
    }

    @Test
    void everythingElseThePackNeedsIsInTheJar() {
        for (String model : List.of("invisible", "on", "off", "aliados_on", "aliados_off", "enemigos_on",
                "enemigos_off", "hostiles_on", "hostiles_off", "pasivos_on", "pasivos_off", "jugadores_on",
                "jugadores_off")) {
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
