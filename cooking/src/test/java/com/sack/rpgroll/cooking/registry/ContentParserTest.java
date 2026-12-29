package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.model.Heat;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.model.ItemRef;
import com.sack.rpgroll.cooking.model.Recipe;
import com.sack.rpgroll.cooking.model.Shape;
import com.sack.rpgroll.cooking.model.StationKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentParserTest {

    private static final String RAW = """
            cilantro: {kind: raw}
            red_salsa: {kind: raw}
            adobo: {kind: raw}
            corn_tortilla: {kind: raw}
            grilled_steak: {kind: raw}
            chopped_onion: {kind: raw}
            """;

    @TempDir
    Path folder;

    @Test
    void readsReference() throws IOException {
        Fixture.write(folder, "ingredients/_raw.yml", RAW);
        ContentRegistry content = Fixture.load(folder, "foods/beef_taco.yml", """
                beef_taco:
                  name: {es: "Tacos de carne", en: "Beef tacos", pt_BR: "Tacos de carne"}
                  fallback: BREAD
                  recipe:
                    station: prep
                    ingredients:
                      - {item: "rpgcooking:corn_tortilla", amount: 2}
                      - {item: "rpgcooking:grilled_steak"}
                      - {item: "rpgcooking:chopped_onion"}
                      - {item: "rpgcooking:cilantro"}
                      - {any: ["rpgcooking:red_salsa", "rpgcooking:adobo"]}
                    amount: 2
                    duration_ticks: 80
                """);

        Recipe taco = content.recipe("beef_taco").orElseThrow();
        assertEquals(StationKind.PREP, taco.station());
        assertEquals(5, taco.parts().size());
        assertEquals(2, taco.parts().get(0).amount());
        assertEquals(List.of(own("red_salsa"), own("adobo")), taco.parts().get(4).options());
        assertEquals(2, taco.amount());
        assertEquals(80, taco.ticks());
        assertEquals(Heat.NONE, taco.heat());
        assertEquals(ItemKind.FOOD, content.item("beef_taco").orElseThrow().kind());
        assertEquals("Beef tacos", content.item("beef_taco").orElseThrow().names().get("en"));
    }

    /** Cada caso cambia una línea de una receta válida: se omite ella, y su vecina carga. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "amount: 1|amount: 0|amount",
            "duration_ticks: 20|duration_ticks: 0|ticks",
            "station: board|station: laboratory|station",
            "water: 1|water: 13|liquid",
            "utensil: null|utensil: chainsaw|utensil",
            "ingredients: [{item: 'minecraft:egg'}]|ingredients: egg|ingredients",
            "ingredients: [{item: 'minecraft:egg'}]|ingredients: [{item: 'egg'}]|ingredients",
            "ingredients: [{item: 'minecraft:egg'}]|ingredients: [{item: 'minecraft:egg', amount: 65}]|ingredients",
            "bad:|Bad:|id"
    })
    void rejects(String good, String broken, String key) throws IOException {
        String yaml = """
                bad:
                  kind: food
                  recipe:
                    station: board
                    ingredients: [{item: 'minecraft:egg'}]
                    water: 1
                    amount: 1
                    duration_ticks: 20
                    utensil: null
                """;
        assertTrue(yaml.contains(good), good);
        ContentRegistry content = Fixture.load(folder, "foods/all.yml", yaml.replace(good, broken) + """
                neighbour:
                  kind: food
                  recipe: {station: board, ingredients: [{item: 'minecraft:egg'}], duration_ticks: 20}
                """);

        assertEquals(List.of("neighbour"), content.recipes().stream().map(Recipe::id).toList());
        assertEquals(List.of(key), content.problems().stream().filter(p -> p.level() == Problem.Level.ERROR)
                .map(Problem::key).toList());
    }

    @Test
    void sevenIngredientsAreTooMany() throws IOException {
        ContentRegistry content = Fixture.load(folder, "foods/a.yml", """
                stew:
                  recipe:
                    station: pot
                    ingredients: [{item: 'minecraft:egg'}, {item: 'minecraft:beef'}, {item: 'minecraft:bone'},
                      {item: 'minecraft:kelp'}, {item: 'minecraft:cod'}, {item: 'minecraft:ice'}, {item: 'minecraft:sugar'}]
                    duration_ticks: 20
                """);
        assertTrue(content.recipes().isEmpty());
        assertEquals("ingredients", content.problems().get(0).key());
    }

    @Test
    void tagsAndStationHeat() throws IOException {
        Fixture.write(folder, "ingredients/_tags.yml", "fish: ['minecraft:cod', 'minecraft:salmon']\n");
        ContentRegistry content = Fixture.load(folder, "foods/a.yml", """
                fried: {recipe: {station: pan, ingredients: [{tag: fish}], duration_ticks: 20}}
                boiled: {recipe: {station: pot, ingredients: [{tag: fish}], duration_ticks: 20}}
                """);
        assertEquals(2, content.recipe("fried").orElseThrow().parts().get(0).options().size());
        assertEquals(Heat.MEDIUM, content.recipe("fried").orElseThrow().heat());
        assertEquals(Heat.LOW, content.recipe("boiled").orElseThrow().heat());
    }

    /** El recipiente del plato es el que gasta su receta. */
    @Test
    void vesselComesFromTheOutput() throws IOException {
        ContentRegistry content = Fixture.load(folder, "foods/a.yml", """
                soup:
                  vessel: "minecraft:bowl"
                  recipe: {station: pot, ingredients: [{item: 'minecraft:kelp'}], duration_ticks: 20}
                """);
        assertEquals(new ItemRef("minecraft", "bowl"), content.recipe("soup").orElseThrow().vessel());
    }

    @Test
    void brokenYamlDoesNotStopTheRest() throws IOException {
        Fixture.write(folder, "foods/broken.yml", "a: [\n");
        ContentRegistry content = Fixture.load(folder, "foods/good.yml",
                "good: {recipe: {station: board, ingredients: [{item: 'minecraft:egg'}], duration_ticks: 20}}\n");
        assertEquals(1, content.recipes().size());
        assertEquals("yaml", content.problems().get(0).key());
    }

    /** La referencia que se entrega documenta cada clave: tiene que ser válida, y no cargarse. */
    @Test
    void bundledReferenceIsValidButSkipped() throws IOException {
        String reference = Files.readString(Path.of("src/main/resources/recipes/_reference_full.yml"));
        assertTrue(Fixture.load(folder, "recipes/_reference_full.yml", reference).recipes().isEmpty());
        assertTrue(ContentRegistry.load(folder, ref -> true).problems().isEmpty());
        ContentRegistry content = ContentRegistry.load(
                Files.createDirectories(folder.resolve("x")), ref -> true);
        assertTrue(content.recipes().isEmpty());
        Fixture.write(folder.resolve("x"), "utensils/u.yml", "knife_iron: {kind: utensil, utensil: knife}\n");
        Fixture.write(folder.resolve("x"), "recipes/reference.yml", reference);
        content = ContentRegistry.load(folder.resolve("x"), ref -> true);
        assertEquals(1, content.recipes().size(), content.problems()::toString);
    }

    @Test
    void refsNeedAType() {
        assertThrows(IllegalArgumentException.class, () -> ItemRef.parse("egg"));
        assertEquals(new ItemRef("minecraft", "egg"), ItemRef.parse("minecraft:egg"));
    }

    /** Un _tags.yml editado antes de que saliera una lista nueva: vale la del jar, y se avisa. */
    @Test
    void missingTagIsReported() throws IOException {
        Fixture.write(folder, "ingredients/_tags.yml", "fruit: [\"minecraft:apple\"]\n");
        ContentRegistry c = Fixture.load(folder, "ingredients/a.yml", """
                bran: {kind: raw}
                corn_husk: {kind: raw}
                mulch: {kind: fertilizer, recipe: {station: prep, ingredients: [{tag: compostable, amount: 2}], duration_ticks: 20}}
                """);
        assertTrue(c.recipe("mulch").isPresent());
        assertEquals(1, c.problems().stream().filter(p -> p.key().equals("tag_default") && p.args().equals(List.of("compostable"))).count(),
                c.problems().toString());
        assertTrue(c.problems().stream().noneMatch(p -> p.args().contains("fish")), "las que nadie usa no se nombran");
    }

    private List<String> problems(String file, String yaml) throws IOException {
        return Fixture.load(folder, file, yaml).problems().stream().map(p -> p.where() + " " + p.key()).toList();
    }

    /** Una receta de mesa mal escrita se salta y se dice; el ítem y las demás cargan. */
    @ParameterizedTest
    @ValueSource(strings = {
            "{shape: [\"AB\"], keys: {A: \"minecraft:stick\"}}",
            "{shape: [\"A\"], keys: {A: \"minecraft:stick\", B: \"minecraft:stick\"}}",
            "{shape: [\"A \"], keys: {A: \"minecraft:stick\", \" \": \"minecraft:stick\"}}",
            "{shape: [\"A\"], keys: {AA: \"minecraft:stick\"}}",
            "{shape: [\"A\"], keys: {A: \"palo de madera\"}}",
            "{shape: [\"A\", \"AA\"], keys: {A: \"minecraft:stick\"}}",
            "{shape: [\"AAAA\"], keys: {A: \"minecraft:stick\"}}",
            "{shape: [\"A\", \"A\", \"A\", \"A\"], keys: {A: \"minecraft:stick\"}}",
            "{shape: [\" \"], keys: {}}", "{shape: [\"A\"]}", "si"})
    void badCraftIsReportedAndSkipped(String craft) throws IOException {
        Fixture.write(folder, "utensils/a.yml", "book: {kind: book, craft: " + craft + "}\n"
                + "book2: {kind: book, craft: {shape: [\"A\"], keys: {A: \"minecraft:stick\"}}}\n");
        ContentRegistry content = ContentRegistry.load(folder, ref -> ref.type().equals("minecraft"));
        assertEquals(List.of("book craft"), content.problems().stream().map(p -> p.where() + " " + p.key()).toList());
        assertEquals(List.of("book2"), content.crafts().stream().map(Shape::item).toList());
        assertEquals(2, content.items().size());
    }

    @Test
    void craftWithAnUnknownItemOrARepeatedOne() throws IOException {
        Fixture.write(folder, "utensils/a.yml", "book: {kind: book, craft: {shape: [\"A\"], keys: {A: \"rpgcooking:nada\"}}}\n");
        assertEquals(List.of("book missing"), problems("ingredients/_raw.yml", "x: {kind: raw}\n"));
        String good = "book: {kind: book, craft: {shape: [\"A\"], keys: {A: \"minecraft:stick\"}}}\n";
        Fixture.write(folder, "utensils/a.yml", good);
        ContentRegistry content = Fixture.load(folder, "utensils/b.yml", good);
        assertEquals(1, content.crafts().size());
        assertEquals("duplicate", content.problems().getFirst().key());
    }

    @Test
    void misspelledHeatAndFuelAreReported() throws IOException {
        assertEquals(List.of("stations/_heat.yml material", "stations/_heat.yml heat"),
                problems("stations/_heat.yml", "low: [campfire, camfire]\nhot: [lava]\n"));
        Fixture.write(folder, "stations/_heat.yml", "");
        assertEquals(List.of("stations/_fuel.yml material", "stations/_fuel.yml material"),
                problems("stations/_fuel.yml", "coal: 1600\ncoall: 1600\ncharcoal: 0\n\"#logs\": 300\n"));
    }

    /** El lector de Bukkit no admite una clave vacía: es un archivo ilegible, no un error al arrancar. */
    @Test
    void emptyKeyIsAnUnreadableFile() throws IOException {
        assertEquals(List.of("foods/a.yml yaml"), problems("foods/a.yml", "a: {\"\": 1}\n"));
    }

    @Test
    void negativeHungerIsRefused() throws IOException {
        assertEquals(List.of("a item_numbers"), problems("foods/a.yml", "a: {hunger: -1}\n"));
    }

    @Test
    void feastPortions() throws IOException {
        for (int wrong : new int[]{0, 1, 17}) {
            assertEquals(List.of("a item_numbers"), problems("foods/a.yml", "a: {kind: feast, portions: " + wrong + "}\n"));
        }
        assertEquals(List.of(), problems("foods/a.yml", "a: {kind: feast, portions: 16}\n"));
    }

    @Test
    void howLongItKeeps() throws IOException {
        for (String wrong : List.of("0", "-1", "siempre", "2.5", "10000")) {
            assertEquals(List.of("a item_numbers"), problems("foods/a.yml", "a: {keeps: " + wrong + "}\n"), wrong);
        }
        assertEquals(List.of(), problems("foods/a.yml", "a: {keeps: always}\nb: {keeps: 3}\n"));
    }

    /** Un subproducto que, con una receta del servidor, da más de lo que gasta. */
    @Test
    void warnsAboutLoopsThatGiveItemsAway() throws IOException {
        Fixture.write(folder, "ingredients/a.yml", """
                flour:
                  recipe:
                    station: mill
                    ingredients: [{item: "minecraft:wheat", amount: 2}]
                    byproduct: {item: "minecraft:hay_block"}
                    duration_ticks: 20
                """);
        ContentRegistry content = ContentRegistry.load(folder, ref -> ref.type().equals("minecraft"),
                List.of(new GainCheck.Edge("minecraft:hay_block", "minecraft:wheat", 9)));
        Problem gain = content.problems().stream().filter(p -> p.key().equals("gain")).findFirst().orElseThrow();
        assertEquals(Problem.Level.WARNING, gain.level());
        assertEquals(List.of("minecraft:hay_block → minecraft:wheat → minecraft:hay_block"), gain.args());
        assertEquals(1, content.recipes().size());
    }

    private static final String LOCKED = """
            beef_taco:
              fallback: BREAD
              recipe:
                station: prep
                ingredients: [{item: "rpgcooking:corn_tortilla"}]
                duration_ticks: 80
                specialty: grill
                unlock: %s
            """;

    @Test
    void readsSpecialtyUnlockAndItsPage() throws IOException {
        Fixture.write(folder, "ingredients/_raw.yml", RAW);
        ContentRegistry content = Fixture.load(folder, "foods/a.yml", LOCKED.formatted("{level: 12}"));
        Recipe taco = content.recipe("beef_taco").orElseThrow();
        assertEquals(com.sack.rpgroll.cooking.model.Specialty.GRILL, taco.specialty());
        assertEquals(12, taco.unlock().level());
        assertEquals(taco, content.item("page_beef_taco").flatMap(content::taughtBy).orElseThrow());
        assertEquals(List.of(), content.problems());
    }

    /** Un cierre que nadie puede abrir se avisa y la receta queda abierta. */
    @Test
    void anImpossibleUnlockIsLeftOpen() throws IOException {
        for (String unlock : List.of("{dish: nothing}", "{challenge: nothing}", "{level: 99}", "{dish: beef_taco}")) {
            Fixture.write(folder, "ingredients/_raw.yml", RAW);
            ContentRegistry content = Fixture.load(folder, "foods/a.yml", LOCKED.formatted(unlock));
            assertEquals(null, content.recipe("beef_taco").orElseThrow().unlock(), unlock);
            assertEquals(List.of("unlock"), content.problems().stream().map(Problem::key).toList(), unlock);
        }
    }
}
