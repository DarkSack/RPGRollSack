package com.sack.rpgroll.extras;

import com.sack.rpgroll.common.menu.MenuDefinition;
import com.sack.rpgroll.gui.MenuSkin;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtrasMenusTest {

    private static final MenuSkin JAR = MenuSkin.of("auto", "rpgroll_extras:menus", true);

    private static String background(MenuSkin skin, String asked) {
        return ExtrasMenus.background(skin, new MenuDefinition("x", "X", 4, List.of(), null, asked));
    }

    @Test
    void aYamlMenuPicksItsBackground() {
        assertEquals("rpgroll_extras:menus/menu_4", background(JAR, null));
        assertEquals("rpgroll_extras:menus/menu_4", background(JAR, "AUTO"));
        assertEquals("rpgroll_extras:menus/servidor", background(JAR, "servidor"));
        assertEquals("sackito:menus/brujula", background(JAR, "sackito:menus/brujula"));
        assertNull(background(JAR, "none"));
    }

    /** Un nombre suelto sin fondos no puede llegar al título: sería una fuente que no existe. */
    @Test
    void withoutBackgroundsAYamlMenuIsAPlainChest() {
        assertNull(background(MenuSkin.OFF, null));
        assertNull(background(MenuSkin.OFF, "servidor"));
        assertEquals("sackito:menus/brujula", background(MenuSkin.OFF, "sackito:menus/brujula"));
        // Otro paquete puede no traer los fondos por filas: sin pedirlo, no se le suponen.
        assertNull(background(MenuSkin.of("sackito:menus"), null));
    }

    /** Los menús de fábrica piden un fondo hecho para sus casillas. */
    @Test
    void theFactoryMenusMatchTheirBackground() throws IOException {
        for (String id : List.of("servidor", "destinos")) {
            YamlConfiguration menu = YamlConfiguration.loadConfiguration(new File("src/main/resources/menus/" + id + ".yml"));
            assertEquals(id, menu.getString("background"));
            int[] slots = menu.getMapList("items").stream().mapToInt(item -> (int) item.get("slot")).toArray();
            MenuArt.assertPlates(id, menu.getInt("rows") * 9, slots);
        }
    }

    @Test
    void thereIsABackgroundForEveryNumberOfRows() throws IOException {
        for (int rows = 1; rows <= 6; rows++) {
            MenuArt.assertHoles("menu_" + rows, rows * 9, MenuArt.SEA, 0, rows * 9 - 1);
        }
        for (int rows = 2; rows <= 6; rows++) {
            MenuArt.assertHoles("mochila_" + rows, rows * 9, MenuArt.LEATHER, 0, (rows - 1) * 9 - 1);
        }
    }

    @Test
    void theItemModelsAndThePackDescriptorAreInTheJar() {
        List<String> models = new ArrayList<>(List.of("invisible", ExtrasMenus.PREVIOUS, ExtrasMenus.NEXT,
                ExtrasMenus.MINUS, ExtrasMenus.PLUS, "on", "off", "tab", "tab_open", "locked", "hidden", "empty"));
        IntStream.range(0, 10).forEach(n -> models.add("digit_" + n));
        for (String model : models) {
            assertNotNull(getClass().getResource(MenuArt.BASE + "items/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(MenuArt.BASE + "models/menus/" + model + ".json"), model);
            assertNotNull(getClass().getResource(MenuArt.BASE + "textures/item/menus/" + model + ".png"), model);
        }
        assertNotNull(getClass().getResource("/resourcepack/pack.yml"));
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo pida no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleAsksForItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            List<Path> menus = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> !f.endsWith("ExtrasMenus.java"))
                    .filter(f -> read(f).contains(" extends InventoryGUI") || read(f).contains("createInventory(")
                            || read(f).contains("new MenuGUI(")).toList();
            assertEquals(6, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                assertTrue(read(menu).contains("ExtrasMenus.title(") || read(menu).contains("ExtrasMenus.withBackground("),
                        menu + ": sin fondo dibujado");
            }
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
