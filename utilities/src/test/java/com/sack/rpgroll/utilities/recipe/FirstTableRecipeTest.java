package com.sack.rpgroll.utilities.recipe;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedConstruction;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class FirstTableRecipeTest {
    @Test void firstTableRecipeIsThreeByThree() {
        UtilRecipe r = FirstTableRecipe.recipe();
        assertEquals("station_tech_basic", r.id());
        assertEquals(UtilRecipe.CRAFTING, r.station());
        assertEquals(0, r.tier());
        assertEquals(3, r.width());
        assertEquals(0, r.energy());
        assertEquals(new UtilRecipe.Part("station_tech_basic", 1), r.output());
        List<String> keys = List.of("COPPER_INGOT", "IRON_INGOT", "COPPER_INGOT", "COPPER_INGOT", "CRAFTING_TABLE",
                "COPPER_INGOT", "STONE", "STONE", "STONE");
        assertEquals(keys, r.inputs().stream().map(UtilRecipe.Part::key).toList());
        assertEquals(9, r.inputs().stream().filter(p -> p.amount() == 1).count());
    }

    @Test void registeringTwiceKeepsOneRecipe() {
        Server server = mock(Server.class);
        ItemStack result = mock(ItemStack.class);
        when(result.clone()).thenReturn(result);
        when(result.getType()).thenReturn(Material.PAPER);
        try (MockedConstruction<RecipeChoice.MaterialChoice> choices = mockConstruction(RecipeChoice.MaterialChoice.class, (c, ctx) -> {
            Material m = (Material) ctx.arguments().get(0);
            when(c.getChoices()).thenReturn(List.of(m));
            when(c.validate(false)).thenReturn(c);
            when(c.clone()).thenReturn(c);
        })) {
            FirstTableRecipe.register(server, result);
            FirstTableRecipe.register(server, result);
        }
        ArgumentCaptor<Recipe> added = ArgumentCaptor.forClass(Recipe.class);
        verify(server, times(2)).addRecipe(added.capture());
        verify(server, times(2)).removeRecipe(FirstTableRecipe.KEY);
        ShapedRecipe shaped = (ShapedRecipe) added.getValue();
        assertEquals(FirstTableRecipe.KEY, shaped.getKey());
        assertEquals(List.of("CIC", "CTC", "SSS"), List.of(shaped.getShape()));
        assertEquals(List.of(Material.CRAFTING_TABLE),
                ((RecipeChoice.MaterialChoice) shaped.getChoiceMap().get('T')).getChoices());
        FirstTableRecipe.unregister(server);
        verify(server, times(3)).removeRecipe(FirstTableRecipe.KEY);
    }
}
