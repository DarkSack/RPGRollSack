package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.StationKind;
import com.sack.rpgroll.cooking.plan.Effort;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El contenido que va en el jar: completo, sin errores y con su arte. */
class BundledContentTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path ASSETS = RESOURCES.resolve("resourcepack/assets/rpgroll_cooking");

    private final ContentRegistry content = ContentRegistry.load(RESOURCES, BundledContentTest::vanilla);

    private static boolean vanilla(ItemRef ref) {
        return ref.type().equals("minecraft") && Material.getMaterial(ref.id().toUpperCase(Locale.ROOT)) != null;
    }

    private long count(ItemKind... kinds) {
        return content.items().stream().filter(i -> List.of(kinds).contains(i.kind())).count();
    }

    @Test
    void everythingLoadsWithoutProblems() {
        assertEquals(List.of(), content.problems());
        assertEquals(76, count(ItemKind.FOOD, ItemKind.DRINK, ItemKind.FEAST));
        content.items().stream().filter(i -> i.kind() == ItemKind.FEAST).forEach(i -> {
            assertTrue(i.portions() >= 6 && i.portions() <= 12, i.id());
            assertEquals(1, i.maxStack(), i.id());
        });
        assertEquals(98, count(ItemKind.PREP));
        assertEquals(4, count(ItemKind.FERTILIZER));
        assertEquals(178, content.recipes().size());
        assertEquals(StationKind.values().length, count(ItemKind.STATION));
        for (StationKind kind : StationKind.values()) {
            assertTrue(content.item(kind.id()).filter(i -> i.kind() == ItemKind.STATION).isPresent(), kind::id);
            assertEquals(!kind.cooks(), content.recipesAt(kind).isEmpty(), kind::id);
        }
    }

    /** Una trepadora o un cruce mal escritos se avisan, y los demás valen. */
    @Test
    void badCrossesAreSkipped(@org.junit.jupiter.api.io.TempDir Path folder) throws Exception {
        assertEquals(6, content.climbers().size());
        assertEquals(9, content.crosses().size());
        Fixture.write(folder, "ingredients/_seeds.yml", "a_seeds: {kind: seed, name: {es: A}, fallback: STICK}\n");
        Fixture.write(folder, "crops/a.yml", "a: {item: \"minecraft:wheat\", seed: \"rpgcooking:a_seeds\", climate: {heat: []}, seed_from: {chance: 0}, stage_ticks: 1200, harvest: {min: 1, max: 2}}\n");
        ContentRegistry bad = Fixture.load(folder, "crops/_garden.yml", """
                climbers: [a, ghost]
                crosses:
                  - {parents: [a, a], gives: a, chance: 0.5}
                  - {parents: [a], gives: a, chance: 0.5}
                  - {parents: [a, a], gives: ghost, chance: 0.5}
                  - {parents: [a, a], gives: a, chance: 2}
                """);
        assertEquals(Set.of("a"), bad.climbers(), () -> bad.problems().toString());
        assertEquals(1, bad.crosses().size());
        assertEquals(4, bad.problems().stream().filter(p -> p.key().equals("cross")).count(), () -> bad.problems().toString());
    }

    @Test
    void itemsHaveNamesAndAFallback() {
        for (CookItem item : content.items()) {
            assertEquals(Set.of("es", "en", "pt_BR"), item.names().keySet(), item::id);
            assertNotNull(Material.getMaterial(item.fallback()), item.id() + ": " + item.fallback());
        }
        for (String language : List.of("es", "en", "pt_BR")) {
            List<String> names = content.items().stream().map(i -> i.name(language)).toList();
            assertEquals(names.size(), Set.copyOf(names).size(), () -> language + " repite: " + names.stream()
                    .filter(n -> names.indexOf(n) != names.lastIndexOf(n)).collect(Collectors.toSet()));
        }
    }

    @Test
    void itemsHaveTheirOwnIcon() throws Exception {
        Map<Integer, String> seen = new HashMap<>();
        assertTrue(Files.exists(ASSETS.resolve("items/recipe_page.json"))); // el de todas las páginas
        for (CookItem item : content.items()) {
            String id = item.id();
            if (item.kind() == ItemKind.PAGE) {
                continue;
            }
            assertTrue(Files.exists(ASSETS.resolve("items/" + id + ".json")), id);
            if (item.kind() == ItemKind.STATION) {
                for (String model : List.of("station/" + id, "station/" + id + "_on")) {
                    assertTrue(Files.exists(ASSETS.resolve("items/" + model + ".json")), model);
                    assertTrue(Files.exists(ASSETS.resolve("models/" + model + ".json")), model);
                }
                continue;
            }
            assertTrue(Files.exists(ASSETS.resolve("models/" + id + ".json")), id);
            BufferedImage icon = ImageIO.read(ASSETS.resolve("textures/item/" + id + ".png").toFile());
            assertEquals(16, icon.getWidth(), id);
            assertEquals(16, icon.getHeight(), id);
            assertNull(seen.put(Arrays.hashCode(icon.getRGB(0, 0, 16, 16, null, 0, 16)), id), id + " repite dibujo");
        }
    }

    @Test
    void hungerStaysInRange() {
        Effort effort = new Effort(content);
        content.items().stream().filter(i -> i.kind().edible()).forEach(i -> {
            int hunger = effort.hunger(i.ref());
            assertTrue(hunger >= 1 && hunger <= 14, () -> i.id() + ": " + hunger);
        });
    }
}
