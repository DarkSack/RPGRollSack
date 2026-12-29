package com.sack.rpgroll.cooking.registry;

import com.sack.rpgroll.cooking.crop.Climate;
import com.sack.rpgroll.cooking.crop.Climate.Damp;
import com.sack.rpgroll.cooking.crop.Climate.Heat;
import com.sack.rpgroll.cooking.crop.Crop;
import com.sack.rpgroll.cooking.model.CookItem;
import com.sack.rpgroll.cooking.model.ItemKind;
import com.sack.rpgroll.cooking.plan.Bundled;
import org.bukkit.Material;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.sack.rpgroll.cooking.registry.Fixture.own;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CropContentTest {

    private static final String TOMATO = """
            tomato:
              item: "rpgcooking:tomato"
              seed: "rpgcooking:tomato_seeds"
              form: plant
              climate: {heat: [temperate, warm], damp: [dry]}
              stage_ticks: 4800
              harvest: {min: 2, max: 3, regrow: 3}
              seed_from: {blocks: [short_grass], heat: [temperate], biomes: [forest], chance: 0.02}
            """;

    @TempDir
    Path folder;

    @BeforeEach
    void items() throws IOException {
        Fixture.write(folder, "ingredients/_raw.yml", """
                tomato: {kind: raw}
                tomato_seeds: {kind: seed}
                """);
    }

    private ContentRegistry load(String yaml) throws IOException {
        return Fixture.load(folder, "crops/tomato.yml", yaml);
    }

    @Test
    void readsACrop() throws IOException {
        ContentRegistry content = load(TOMATO);
        assertEquals(List.of(), content.problems());
        assertEquals(new Crop("tomato", own("tomato"), own("tomato_seeds"), Crop.Form.PLANT, Crop.Bed.FARMLAND, Crop.Light.SUN, Set.of(Heat.TEMPERATE, Heat.WARM),
                Set.of(Damp.DRY), 4800, 0, 2, 3, 3, new Crop.SeedSource(Set.of(Material.SHORT_GRASS), Set.of(Heat.TEMPERATE),
                Set.of(), Set.of("forest"), 0.02, Set.of(), 0), null), content.crop("tomato").orElseThrow());
        assertEquals("tomato", content.cropOf(own("tomato_seeds")).orElseThrow().id());
        assertTrue(content.cropOf(own("tomato")).isEmpty());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "stage_ticks: 4800 | stage_ticks: 0 | crop",
            "min: 2, max: 3 | min: 4, max: 3 | crop",
            "regrow: 3 | regrow: 4 | crop",
            "chance: 0.02 | chance: 2 | crop",
            "form: plant | form: bush | crop",
            "form: plant | form: tree | crop",
            "form: plant | soil: lava | crop",
            "form: plant | light: moon | crop",
            "chance: 0.02 | chest_chance: 2 | crop",
            "tomato_seeds | potato_seeds | seed",
            "seed: \"rpgcooking:tomato_seeds\" | seed: \"rpgcooking:tomato\" | seed",
            "item: \"rpgcooking:tomato\" | item: \"rpgcooking:potato\" | crop",
            "[dry] | [soggy] | climate",
            "[short_grass] | [short_gras] | material"})
    void badCropIsSkipped(String from, String to, String problem) throws IOException {
        Fixture.write(folder, "crops/good.yml", TOMATO.replace("tomato:\n  item", "good:\n  item"));
        ContentRegistry content = load(TOMATO.replace(from, to));
        assertEquals(List.of(problem), content.problems().stream().map(Problem::key).toList());
        assertEquals(Set.of("good"), content.crops().stream().map(Crop::id).collect(Collectors.toSet()));
    }

    @ParameterizedTest
    @CsvSource({"0.29,0.5,COLD,NORMAL", "0.3,0.3,TEMPERATE,DRY", "0.9,0.84,TEMPERATE,NORMAL", "0.95,0.9,WARM,HUMID", "2,0,WARM,DRY"})
    void climateBounds(double temperature, double humidity, Heat heat, Damp damp) {
        assertEquals(new Climate(heat, damp), Climate.of(temperature, humidity));
    }

    @Test
    void bundled() {
        ContentRegistry content = Bundled.get();
        assertEquals(37, content.crops().size());
        Set<String> grown = content.crops().stream().map(c -> c.item().id()).collect(Collectors.toSet());
        Set<String> leftovers = Set.of("bran", "corn_husk", "spoiled_food");
        assertEquals(content.items().stream().filter(i -> i.kind() == ItemKind.RAW).map(CookItem::id)
                .filter(id -> !leftovers.contains(id)).collect(Collectors.toSet()), grown);
        for (Crop crop : content.crops()) {
            assertEquals(ItemKind.SEED, content.item(crop.seed()).orElseThrow().kind(), crop::id);
            assertTrue(crop.source().chance() > 0 && !crop.source().blocks().isEmpty()
                    || crop.source().chestChance() > 0 && !crop.source().chests().isEmpty(), crop::id);
        }
        assertEquals(37, content.crops().stream().map(Crop::seed).distinct().count());
    }

    @Test
    void treesOnlyGrowOnDirt() throws IOException {
        ContentRegistry content = load(TOMATO.replace("form: plant", "form: tree\n  soil: water\n  tree: {log: oak_log, leaves: oak_leaves}")
                .replace("stage_ticks: 4800", "stage_ticks: 4800\n  fruit_ticks: 4800"));
        assertTrue(content.crop("tomato").isEmpty());
        assertTrue(content.problems().getFirst().toString().contains("soil"), content.problems().toString());
    }

    @Test
    void whereEachOneGrows() {
        ContentRegistry content = Bundled.get();
        java.util.Map<String, Crop.Bed> odd = java.util.Map.of("rice", Crop.Bed.WATER, "moon_lotus", Crop.Bed.WATER, "shiitake", Crop.Bed.LOG,
                "ember_root", Crop.Bed.SOUL);
        for (Crop crop : content.crops()) {
            assertEquals(crop.form() == Crop.Form.TREE ? Crop.Bed.DIRT : odd.getOrDefault(crop.id(), Crop.Bed.FARMLAND), crop.bed(), crop::id);
        }
        assertEquals(Crop.Light.DARK, content.crop("shiitake").orElseThrow().light());
        assertEquals(Crop.Light.NIGHT, content.crop("moon_lotus").orElseThrow().light());
        assertEquals(6, content.crops().stream().filter(c -> c.form() == Crop.Form.TREE).count());
        assertEquals(2, content.crops().stream().filter(c -> c.form() == Crop.Form.TALL).count());
    }

    /** Un palo no es un tronco: fallaría al crecer el árbol. */
    @Test
    void treeNeedsRealBlocks() throws IOException {
        ContentRegistry content = load(TOMATO.replace("form: plant", "form: tree\n  tree: {log: stick, leaves: oak_leaves}")
                .replace("stage_ticks: 4800", "stage_ticks: 4800\n  fruit_ticks: 4800"));
        assertTrue(content.crop("tomato").isEmpty());
        assertTrue(content.problems().getFirst().toString().contains("stick"), content.problems().toString());
    }
}
