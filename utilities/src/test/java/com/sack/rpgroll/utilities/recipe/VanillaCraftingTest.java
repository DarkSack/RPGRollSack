package com.sack.rpgroll.utilities.recipe;

import com.sack.rpgroll.utilities.order.Way;
import com.sack.rpgroll.utilities.order.Way.Need;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ComplexRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VanillaCraftingTest {
    private static RecipeChoice of(Material... in) {
        RecipeChoice.MaterialChoice choice = mock(RecipeChoice.MaterialChoice.class);
        when(choice.getChoices()).thenReturn(List.of(in));
        return choice;
    }

    private static ItemStack result(Material out, int amount) {
        ItemStack s = mock(ItemStack.class);
        when(s.getType()).thenReturn(out);
        when(s.getAmount()).thenReturn(amount);
        return s;
    }

    private static Recipe shaped(String key, ItemStack out, Map<Character, RecipeChoice> choices, String... shape) {
        ShapedRecipe r = mock(ShapedRecipe.class);
        when(r.getKey()).thenReturn(NamespacedKey.fromString(key));
        when(r.getShape()).thenReturn(shape);
        when(r.getChoiceMap()).thenReturn(choices);
        when(r.getResult()).thenReturn(out);
        return r;
    }

    private static Recipe shapeless(String key, ItemStack out, RecipeChoice... choices) {
        ShapelessRecipe r = mock(ShapelessRecipe.class);
        when(r.getKey()).thenReturn(NamespacedKey.fromString(key));
        when(r.getChoiceList()).thenReturn(Arrays.asList(choices));
        when(r.getResult()).thenReturn(out);
        return r;
    }

    private static List<Way> read(Set<String> namespaces, Recipe... all) {
        return VanillaCrafting.read(List.of(all).iterator(), namespaces, s -> s.getType() == Material.POTION ? null : s.getType().name(),
                m -> m == Material.MILK_BUCKET ? Material.BUCKET : null);
    }

    @Test void aChestIsEightOfTheSamePlank() {
        Map<Character, RecipeChoice> planks = Map.of('#', of(Material.OAK_PLANKS, Material.BIRCH_PLANKS));

        Way w = read(Set.of(), shaped("minecraft:chest", result(Material.CHEST, 1), planks, "###", "# #", "###")).getFirst();

        assertEquals("minecraft:chest", w.id());
        assertEquals(Way.Kind.CRAFT, w.kind());
        assertEquals(List.of(new Need(List.of("OAK_PLANKS", "BIRCH_PLANKS"), 8)), w.needs());
        assertEquals(Map.of("CHEST", 1), w.gives());
        assertEquals(List.of(0, 0, 0, 0, -1, 0, 0, 0, 0), w.grid());
    }

    @Test void aSmallShapeSitsInTheCorner() {
        Map<Character, RecipeChoice> in = new HashMap<>(Map.of('a', of(Material.COAL), 'b', of(Material.STICK)));
        in.put(' ', null); // el juego lo da así

        Way w = read(Set.of(), shaped("minecraft:torch", result(Material.TORCH, 4), in, "a ", "b ")).getFirst();

        assertEquals(List.of(new Need(List.of("COAL"), 1), new Need(List.of("STICK"), 1)), w.needs());
        assertEquals(List.of(0, -1, -1, 1, -1, -1, -1, -1, -1), w.grid());
        assertEquals(Map.of("TORCH", 4), w.gives());
    }

    /** Dos letras con lo mismo son lo mismo: si no, medio cofre podría ser de roble. */
    @Test void twoGroupsWithTheSameOptionsAreOne() {
        Way w = read(Set.of(), shapeless("minecraft:x", result(Material.CRAFTING_TABLE, 1), of(Material.OAK_PLANKS, Material.BIRCH_PLANKS),
                of(Material.OAK_PLANKS, Material.BIRCH_PLANKS), of(Material.STICK))).getFirst();

        assertEquals(List.of(new Need(List.of("OAK_PLANKS", "BIRCH_PLANKS"), 2), new Need(List.of("STICK"), 1)), w.needs());
        assertEquals(List.of(0, 0, 1, -1, -1, -1, -1, -1, -1), w.grid());
    }

    @Test void aCakeGivesItsBucketsBack() {
        Way w = read(Set.of(), shaped("minecraft:cake", result(Material.CAKE, 1), Map.of('m', of(Material.MILK_BUCKET), 'w', of(Material.WHEAT)), "mmm", "www")).getFirst();

        assertEquals(Map.of("CAKE", 1, "BUCKET", 3), w.gives());
    }

    @Test void onlyPlainRecipesOfTheGameOrOfAListedPlugin() {
        Recipe other = shapeless("otro:torch", result(Material.TORCH, 1), of(Material.COAL));
        ComplexRecipe special = mock(ComplexRecipe.class);
        Recipe[] all = {other, special, mock(FurnaceRecipe.class),
                shapeless("minecraft:exacta", result(Material.TORCH, 1), mock(RecipeChoice.ExactChoice.class)),
                shapeless("minecraft:con_datos", result(Material.POTION, 1), of(Material.COAL)),
                shapeless("rpgroll-utilities:compress_dirt", result(Material.DIRT, 1), of(Material.DIRT))};

        assertEquals(List.of(), read(Set.of(), all));
        assertEquals(List.of("otro:torch"), read(Set.of("otro", "rpgroll-utilities"), all).stream().map(Way::id).toList());
    }
}
