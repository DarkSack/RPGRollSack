package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.common.lang.LangManager;
import com.sack.rpgroll.common.recipe.RecipeEntry;
import com.sack.rpgroll.common.recipe.RecipeStation;
import com.sack.rpgroll.utilities.device.FakeStacks;
import com.sack.rpgroll.utilities.materials.CompressionRecipes;
import com.sack.rpgroll.utilities.materials.MaterialItems;
import com.sack.rpgroll.utilities.materials.MaterialsConfig;
import com.sack.rpgroll.utilities.recipe.UtilRecipe.Part;
import com.sack.rpgroll.utilities.registry.UtilitiesItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UtilitiesRecipeSourceTest {
    private final FakeStacks stacks = new FakeStacks();
    private final Set<String> broken = new HashSet<>(); // ids cuya fábrica lanza
    private final Set<String> brokenStations = new HashSet<>();
    private final List<java.util.logging.LogRecord> log = new ArrayList<>();
    private final java.util.logging.Logger logger = java.util.logging.Logger.getAnonymousLogger();
    private final Set<String> missing = new HashSet<>(); // ids que la fábrica no sabe crear (expansión apagada)
    private final LangManager lang = mock(LangManager.class);
    private final AtomicReference<RecipeRegistry> registry = new AtomicReference<>(new RecipeRegistry(List.of()));
    private final RecipeItems items;
    private final UtilitiesRecipeSource source;

    UtilitiesRecipeSourceTest() {
        // Sin servidor, ItemStack es un mock; RecipeEntry y RecipeSlot piden clone() y getType().isAir(), y el isAir
        // de un Material de verdad necesita los registros del servidor: aquí el tipo es un mock que no es aire
        Material notAir = mock(Material.class);
        stacks.setup = (k, s) -> {
            boolean empty = s.getAmount() <= 0;
            when(s.clone()).thenReturn(s);
            when(s.isEmpty()).thenReturn(empty);
            when(s.getType()).thenReturn(notAir);
        };
        when(lang.raw(anyString(), any(Object[].class))).thenAnswer(i -> Arrays.stream(i.getArguments())
                .map(String::valueOf).collect(Collectors.joining("|")));
        logger.setUseParentHandlers(false);
        logger.addHandler(new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord r) { log.add(r); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        items = new RecipeItems(id -> {
            if (broken.contains(id)) throw new IllegalStateException("fabrica rota " + id);
            return missing.contains(id) ? Optional.empty() : Optional.of(stacks.of("PAPER#" + id, 1));
        },
                new MaterialItems(null, new MaterialsConfig(Map.of(), List.of(), List.of()))::idOf,
                i -> new UtilitiesItems(null).idOf(i).isPresent(), m -> stacks.of(m.name(), 1), stacks);
        source = new UtilitiesRecipeSource(registry::get, items, this::station, lang, logger, r -> List.of(Component.text("nota de " + r.id())));
    }

    private RecipeStation station(String id) {
        if (brokenStations.contains(id)) throw new IllegalStateException("estacion rota " + id);
        return id.equals(UtilRecipe.CRAFTING) ? new RecipeStation(RecipeStation.CRAFTING, null, stacks.of("CRAFTING_TABLE", 1))
                : new RecipeStation("utilities_" + id, "Mesa " + id, stacks.of("PAPER#" + id, 1));
    }

    private static UtilRecipe table(String id, int tier, long energy, Part... in) {
        return new UtilRecipe(id, TableType.id(tier), tier, 0, List.of(in), new Part(id, 1), energy);
    }

    private List<RecipeEntry> publish(UtilRecipe... recipes) {
        registry.set(new RecipeRegistry(List.of(recipes)));
        return new ArrayList<>(source.recipes());
    }

    @Test void nameIsThePluginName() {
        assertEquals("RPGRoll-Utilities", source.name());
    }

    @Test void publishedIdsMatchBukkitKeys() {
        MaterialsConfig m = new MaterialsConfig(Map.of(), List.of(Material.DIRT, Material.STONE), List.of());
        List<UtilRecipe> all = new ArrayList<>(List.of(FirstTableRecipe.recipe()));
        all.addAll(new CompressionRecipes(null, m.bases(), null).recipes());

        List<RecipeEntry> entries = publish(all.toArray(UtilRecipe[]::new));

        assertEquals(21, entries.size());
        List<String> ids = entries.stream().map(RecipeEntry::id).toList();
        assertEquals(ids.size(), new HashSet<>(ids).size(), "ids repetidos");
        assertTrue(ids.contains(CompressionRecipes.compressKey(Material.DIRT).toString()));
        assertTrue(ids.contains(CompressionRecipes.decompressKey(Material.DIRT).toString()));
        assertTrue(ids.contains(FirstTableRecipe.KEY.toString()));
        assertTrue(ids.contains("rpgroll-utilities:compress_dirt/x2"));
        assertTrue(entries.stream().allMatch(e -> e.source().equals("RPGRoll-Utilities")));
        assertTrue(entries.stream().allMatch(e -> e.inputs().size() <= 9));
    }

    @Test void shapedRecipesKeepTheirGridAndOthersListEachPart() {
        UtilRecipe grid = FirstTableRecipe.recipe();
        List<RecipeEntry> entries = publish(grid, table("rod", 1, 0, new Part("IRON_INGOT", 1), new Part("gear", 2)));

        RecipeEntry shaped = entries.get(0);
        assertEquals(3, shaped.width());
        assertEquals(9, shaped.inputs().size());
        assertEquals(RecipeStation.CRAFTING, shaped.station().id());
        assertEquals(1, shaped.outputs().size());
        assertEquals(1, shaped.outputs().get(0).getAmount());

        RecipeEntry loose = entries.get(1);
        assertEquals(0, loose.width());
        assertEquals(2, loose.inputs().size());
        assertEquals(2, loose.inputs().get(1).options().get(0).getAmount());
        assertEquals("utilities_station_tech_basic", loose.station().id()); // el id del dispositivo, con el prefijo
        assertEquals("Mesa station_tech_basic", loose.station().name());
    }

    @Test void gapsInAGridStayEmpty() {
        List<Part> in = new ArrayList<>(List.of(new Part("IRON_INGOT", 1)));
        in.addAll(java.util.Collections.nCopies(8, Part.EMPTY));
        RecipeEntry e = publish(new UtilRecipe("x", UtilRecipe.CRAFTING, 0, 3, in, new Part("x", 1), 0)).get(0);

        assertEquals(9, e.inputs().size());
        assertFalse(e.inputs().get(0).isEmpty());
        assertTrue(e.inputs().subList(1, 9).stream().allMatch(s -> s.isEmpty()));
    }

    @Test void notesShowTheCostAndTheHigherTablesOnlyWhereTheyApply() {
        Part in = new Part("IRON_INGOT", 1);
        List<RecipeEntry> entries = publish(table("t1", 1, 0, in), table("t2", 2, 1000, in), table("t3", 3, 10000, in),
                FirstTableRecipe.recipe());

        assertEquals(List.of("recipe_viewer.higher_tables"), entries.get(0).notes());
        assertEquals(List.of("menu.table.cost|energy|1,000", "recipe_viewer.higher_tables"), entries.get(1).notes());
        assertEquals(List.of("menu.table.cost|energy|10,000"), entries.get(2).notes());
        assertEquals(List.of(), entries.get(3).notes()); // la mesa vanilla no tiene mesas superiores
    }

    @Test void machineRecipesShowTheirTimeAndNoTables() {
        List<RecipeEntry> entries = publish(machine("mill/a", 2, 2000, 100), machine("mill/b", 2, 0, 50));

        assertEquals(List.of("menu.table.cost|energy|2,000", "recipe_viewer.time|seconds|5", "nota de mill/a"),
                entries.get(0).notes());
        assertEquals(List.of("recipe_viewer.time|seconds|2.5", "nota de mill/b"), entries.get(1).notes());
        assertEquals("utilities_mill", entries.get(0).station().id());
        assertEquals("rpgroll-utilities:mill/a", entries.get(0).id());
    }

    /** Un fluido va como un ítem más (su icono); así una receta que solo da líquido también se publica. */
    @Test void fluidsAndExtrasAreShownAsItems() {
        List<RecipeEntry> entries = publish(
                new UtilRecipe("mill/wash", "mill", 3, 0, List.of(new Part("RAW_IRON", 1)), new Part("dust_iron", 2), 100, 20,
                        Map.of("water", 1000L), Map.of("crude", 5L), Map.of("lava", 1000L),
                        List.of(new UtilRecipe.Extra("dust_gold", 1, 0.1), new UtilRecipe.Extra("dust_iron", 1, 0.5))),
                new UtilRecipe("mill/distill", "mill", 2, 0, List.of(), Part.EMPTY, 100, 20,
                        Map.of("water", 1000L), Map.of("distilled", 1000L), Map.of(), List.of()));
        assertEquals(List.of("RAW_IRON", "PAPER#fluid:lava", "PAPER#fluid:water"),
                entries.get(0).inputs().stream().map(s -> stacks.kind(s.options().get(0))).toList());
        assertEquals(List.of("PAPER#dust_iron", "PAPER#fluid:crude", "PAPER#dust_gold"),
                entries.get(0).outputs().stream().map(stacks::kind).toList());
        assertEquals(List.of("PAPER#fluid:distilled"), entries.get(1).outputs().stream().map(stacks::kind).toList());
    }

    private static UtilRecipe machine(String id, int tier, long energy, int ticks) {
        return new UtilRecipe(id, "mill", tier, 0, List.of(new Part("IRON_INGOT", 1)), new Part("x", 1), energy, ticks);
    }

    @Test void aRecipeThatCannotBeDisplayedIsSkippedNotPublishedHalfBuilt() {
        missing.add("ghost");
        List<RecipeEntry> entries = publish(table("ok", 1, 0, new Part("IRON_INGOT", 1)),
                table("ghost", 1, 0, new Part("IRON_INGOT", 1)), // salida sin icono
                table("blind", 1, 0, new Part("ghost", 1))); // ingrediente sin icono

        assertEquals(List.of("rpgroll-utilities:ok"), entries.stream().map(RecipeEntry::id).toList());
    }

    @Test void aRecipeThatThrowsIsSkippedAndWarnedOnceWithoutLosingTheRest() {
        broken.add("bad");
        List<RecipeEntry> entries = publish(table("ok", 1, 0, new Part("IRON_INGOT", 1)),
                table("bad", 1, 0, new Part("IRON_INGOT", 1)));

        assertEquals(List.of("rpgroll-utilities:ok"), entries.stream().map(RecipeEntry::id).toList());
        assertEquals(1, log.size());
        assertEquals(java.util.logging.Level.WARNING, log.get(0).getLevel());
        assertTrue(log.get(0).getMessage().contains("'bad'") && log.get(0).getMessage().contains("fabrica rota bad"));
    }

    @Test void aStationLookupThatThrowsIsSkippedAndWarnedOnceWithoutLosingTheRest() {
        brokenStations.add(TableType.id(2));
        List<RecipeEntry> entries = publish(table("ok", 1, 0, new Part("IRON_INGOT", 1)),
                table("bad", 2, 1000, new Part("IRON_INGOT", 1)));

        assertEquals(List.of("rpgroll-utilities:ok"), entries.stream().map(RecipeEntry::id).toList());
        assertEquals(1, log.size());
        assertTrue(log.get(0).getMessage().contains("'bad'") && log.get(0).getMessage().contains("estacion rota"));
    }

    @Test void theWholeBundledRegistryPublishesUniqueIdsWithAtMostNineInputs() throws Exception {
        var materials = MaterialsConfig.load(org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                new java.io.InputStreamReader(getClass().getResourceAsStream("/materials.yml"),
                        java.nio.charset.StandardCharsets.UTF_8)), m -> true, id -> false);
        List<UtilRecipe> all = new ArrayList<>(List.of(FirstTableRecipe.recipe()));
        all.addAll(new CompressionRecipes(null, materials.bases(), null).recipes());
        Set<String> reserved = all.stream().map(UtilRecipe::id).collect(Collectors.toSet());
        try (var in = getClass().getResourceAsStream("/recipes.yml")) {
            List<RecipesConfig.Source> sources = new ArrayList<>(List.of(new RecipesConfig.Source(RecipesConfig.BASE_FILE,
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                            new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)))));
            sources.addAll(RecipesConfigTest.baseDeviceSources());
            all.addAll(RecipesConfig.load(sources, id -> true, id -> true, reserved, t -> 1_000_000L, m -> true,
                    id -> java.util.Optional.empty(), java.util.Map.of(), List.of()).recipes());
        }

        List<RecipeEntry> entries = publish(all.toArray(UtilRecipe[]::new));

        assertEquals(107, entries.size());
        assertEquals(107, entries.stream().map(RecipeEntry::id).distinct().count());
        assertTrue(entries.stream().allMatch(e -> e.inputs().size() <= 9));
        assertEquals(List.of(), log);
    }

    @Test void aStationThatDoesNotExistSkipsItsRecipes() {
        UtilitiesRecipeSource nobody = new UtilitiesRecipeSource(registry::get, items, id -> null, lang, logger, r -> List.of());
        registry.set(new RecipeRegistry(List.of(table("a", 1, 0, new Part("IRON_INGOT", 1)))));

        assertEquals(List.of(), List.copyOf(nobody.recipes()));
    }

    @Test void sourceReadsTheCurrentRegistry() {
        assertEquals(0, source.recipes().size());
        assertEquals(1, publish(table("a", 1, 0, new Part("IRON_INGOT", 1))).size());
        assertEquals(2, publish(table("a", 1, 0, new Part("IRON_INGOT", 1)),
                table("b", 1, 0, new Part("IRON_INGOT", 1))).size());
    }

    @Test void publishedEntriesFollowPermissions() {
        RecipeEntry e = publish(table("rod", 1, 0, new Part("IRON_INGOT", 1))).get(0);
        Player denied = mock(Player.class);
        when(denied.isPermissionSet("rpgutilities.recipe.rod")).thenReturn(true);
        when(denied.hasPermission("rpgutilities.recipe.rod")).thenReturn(false);
        Player normal = mock(Player.class); // sin el nodo puesto: permitido

        assertFalse(e.isVisibleTo(denied));
        assertTrue(e.isVisibleTo(normal));
    }
}
