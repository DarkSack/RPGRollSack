package com.sack.rpgroll.combat.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sack.rpgroll.combat.gui.CombatText.Move;
import com.sack.rpgroll.combat.mastery.MasterySettings;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Los fondos viajan en el jar, y sus botones están donde los pone cada menú. */
class MenuArtTest {

    private static TreeLayout bundledTree() {
        return TreeLayout.of(MasterySettings.from(YamlConfiguration.loadConfiguration(
                new File("src/main/resources/mastery.yml"))).tree());
    }

    @Test
    void theButtonsAreDrawnWhereTheMenusPutThem() throws IOException {
        MenuArt.assertPlates(HubMenu.ID, HubMenu.SIZE, HubMenu.HELD_SLOT, HubMenu.FAMILIES_SLOT, HubMenu.ARSENAL_SLOT,
                HubMenu.CONTROLS_SLOT, HubMenu.CLOSE_SLOT);
        MenuArt.assertPlates(FamiliesMenu.ID, PagedMenu.SIZE, PagedMenu.BACK_SLOT);
        MenuArt.assertPlates(ArsenalMenu.ID, PagedMenu.SIZE, PagedMenu.BACK_SLOT);
        MenuArt.assertPlates(FamilyMenu.ID, FamilyMenu.SIZE, IntStream.concat(
                FamilyMenu.SLOTS.values().stream().mapToInt(Integer::intValue),
                IntStream.of(FamilyMenu.ICON_SLOT, FamilyMenu.TREE_SLOT, FamilyMenu.BACK_SLOT)).toArray());
        MenuArt.assertPlates(WeaponMenu.ID, WeaponMenu.SIZE, WeaponMenu.STATION_SLOT, WeaponMenu.RESULT_SLOT,
                WeaponMenu.BACK_SLOT);
        MenuArt.assertPlates(ControlsMenu.ID, ControlsMenu.SIZE, IntStream.concat(
                Stream.of(Move.values()).mapToInt(ControlsMenu::slot), IntStream.of(ControlsMenu.BACK_SLOT)).toArray());
    }

    /** El árbol sale de mastery.yml: el dibujo es el del que viene de fábrica. */
    @Test
    void theTreeIsDrawnForTheBundledNodes() throws IOException {
        TreeLayout tree = bundledTree();
        MenuArt.assertPlates(TreeMenu.ID, TreeMenu.SIZE, IntStream.concat(
                Stream.concat(tree.branches().keySet().stream(), tree.nodes().keySet().stream())
                        .mapToInt(Integer::intValue),
                IntStream.of(TreeMenu.POINTS_SLOT, TreeMenu.ICON_SLOT, TreeMenu.BONUSES_SLOT, TreeMenu.RESET_SLOT,
                        TreeMenu.BACK_SLOT)).toArray());
    }

    @Test
    void theContentHasItsHoles() throws IOException {
        MenuArt.assertHoles(FamiliesMenu.ID, PagedMenu.SIZE, 0, PagedMenu.PER_PAGE - 1);
        MenuArt.assertHoles(ArsenalMenu.ID, PagedMenu.SIZE, 0, PagedMenu.PER_PAGE - 1);
        MenuArt.assertHoles(FamilyMenu.ID, FamilyMenu.SIZE, FamilyMenu.WEAPONS_FROM,
                FamilyMenu.WEAPONS_FROM + FamilyMenu.WEAPONS - 1);
        for (int row = 0; row < 3; row++) {
            MenuArt.assertHoles(WeaponMenu.ID, WeaponMenu.SIZE, WeaponMenu.grid(row, 0, 3), WeaponMenu.grid(row, 2, 3));
        }
        assertEquals(List.of(WeaponMenu.TEMPLATE_SLOT, WeaponMenu.BASE_SLOT, WeaponMenu.ADDITION_SLOT),
                List.of(WeaponMenu.grid(1, 0, 3), WeaponMenu.grid(1, 1, 3), WeaponMenu.grid(1, 2, 3)));
    }

    /** Lo que cambia con el jugador es un modelo de ítem; sin él sería un cubo morado. */
    @Test
    void theModelsTheMenusAskForAreInTheJar() {
        Stream.of("invisible", "absent", "locked", "points", "previous", "next").forEach(MenuArtTest::assertModel);
        TreeMenu.DRAWN_BRANCHES.forEach(b -> assertModel("branch_" + b));
        TreeMenu.DRAWN_NODES.forEach(n -> Stream.of("locked", "open", "started", "max").forEach(s -> assertModel(
                "node_" + n + "_" + s)));
        bundledTree().nodes().values().forEach(n -> assertEquals(n.id(), TreeMenu.art(n), "sin dibujo propio"));
        assertTrue(TreeMenu.DRAWN_BRANCHES.containsAll(bundledTree().branches().values()));
        assertNotNull(MenuArtTest.class.getResource("/resourcepack/pack.yml"));
    }

    private static void assertModel(String name) {
        for (String file : List.of("items/menus/" + name + ".json", "models/menus/" + name + ".json",
                "textures/item/menus/" + name + ".png")) {
            assertNotNull(MenuArtTest.class.getResource(MenuArt.BASE + file), file);
        }
    }

    /** Todo menú del módulo lleva fondo dibujado: uno nuevo que no lo tenga no pasa de aquí. */
    @Test
    void everyMenuOfTheModuleHasItsBackground() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/com/sack/rpgroll/combat"))) {
            List<Path> all = files.filter(f -> f.toString().endsWith(".java")).toList();
            assertEquals(1, all.stream().filter(f -> read(f).contains(" extends InventoryGUI")).count(),
                    "los menús extienden CombatMenu, que pide el fondo");
            List<Path> menus = all.stream().filter(f -> read(f).contains("static final String ID = ")).toList();
            assertEquals(7, menus.size(), "menús: " + menus);
            for (Path menu : menus) {
                String id = read(menu).replaceAll("(?s).*static final String ID = \"(\\w+)\".*", "$1");
                assertNotNull(getClass().getResource(MenuArt.BASE + "textures/menus/" + id + ".png"), id);
            }
            for (Path file : all) {
                assertFalse(read(file).contains("GLASS_PANE"), file + ": el cristal taparía el fondo");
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
