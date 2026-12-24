package com.sack.rpgroll.traders.arbitrage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sack.rpgroll.traders.fakes.Stacks;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class RecipeEdgesTest {

    static RecipeChoice choice(Material... materials) {
        RecipeChoice.MaterialChoice c = mock(RecipeChoice.MaterialChoice.class);
        when(c.getChoices()).thenReturn(List.of(materials));
        return c;
    }

    static Edge recipe(String label, Map<String, Double> in, String out, double amount) {
        return new Edge(label, null, 0, in, out, amount);
    }

    @Test
    void shapedCountsEveryCell() {
        ShapedRecipe r = mock(ShapedRecipe.class);
        when(r.getKey()).thenReturn(new NamespacedKey("minecraft", "iron_pickaxe"));
        when(r.getShape()).thenReturn(new String[]{"###", " s ", " s "});
        RecipeChoice iron = choice(Material.IRON_INGOT);
        RecipeChoice stick = choice(Material.STICK);
        when(r.getChoiceMap()).thenReturn(Map.of('#', iron, 's', stick));
        ItemStack result = Stacks.plain(Material.IRON_PICKAXE, 1);
        when(r.getResult()).thenReturn(result);
        assertEquals(List.of(recipe("minecraft:iron_pickaxe",
                Map.of("minecraft:iron_ingot", 3.0, "minecraft:stick", 2.0), "minecraft:iron_pickaxe", 1)),
                RecipeEdges.of(r));
    }

    /** Paper puede marcar un hueco de la forma con null o con la opción vacía. */
    @Test
    void emptyCellsAreNotIngredients() {
        ShapedRecipe r = mock(ShapedRecipe.class);
        when(r.getKey()).thenReturn(new NamespacedKey("minecraft", "bucket"));
        when(r.getShape()).thenReturn(new String[]{"# #", "a# "});
        RecipeChoice iron = choice(Material.IRON_INGOT);
        when(r.getChoiceMap()).thenReturn(Map.of('#', iron, 'a', RecipeChoice.empty()));
        ItemStack result = Stacks.plain(Material.BUCKET, 1);
        when(r.getResult()).thenReturn(result);
        assertEquals(List.of(recipe("minecraft:bucket", Map.of("minecraft:iron_ingot", 3.0), "minecraft:bucket", 1)),
                RecipeEdges.of(r));
    }

    /** «Cualquiera de estos» es un nodo propio: cada opción da una unidad de él. */
    @Test
    void anyOfSeveralMaterials() {
        FurnaceRecipe r = mock(FurnaceRecipe.class);
        when(r.getKey()).thenReturn(new NamespacedKey("minecraft", "iron"));
        RecipeChoice ores = choice(Material.RAW_IRON, Material.IRON_ORE);
        when(r.getInputChoice()).thenReturn(ores);
        ItemStack result = Stacks.plain(Material.IRON_INGOT, 1);
        when(r.getResult()).thenReturn(result);
        String any = "minecraft:iron_ore|minecraft:raw_iron";
        assertEquals(List.of(recipe(null, Map.of("minecraft:iron_ore", 1.0), any, 1),
                recipe(null, Map.of("minecraft:raw_iron", 1.0), any, 1),
                recipe("minecraft:iron", Map.of(any, 1.0), "minecraft:iron_ingot", 1)), RecipeEdges.of(r));
    }

    /** Un ítem con datos de otro plugin no se sabe cuál es: esa receta no se mira. El de RPGRoll-Items, sí. */
    @Test
    void itemsWithTheirOwnData() {
        assertEquals(List.of(), RecipeEdges.of("r",
                List.of(List.of(Stacks.renamed(Material.STICK, 1))), List.of(Stacks.plain(Material.DIRT, 1))));
        assertEquals(List.of(), RecipeEdges.of("r",
                List.of(List.of(Stacks.plain(Material.DIRT, 1))), List.of(Stacks.renamed(Material.STICK, 1))));
        assertEquals(List.of(recipe("r", Map.of("item:gem", 2.0), "minecraft:dirt", 4)), RecipeEdges.of("r",
                List.of(List.of(Stacks.rpgItem(Material.EMERALD, "gem", 2)), List.of()),
                List.of(Stacks.plain(Material.DIRT, 4))));
    }

    /** Con su marca: si no se reconocieran, la auditoría se saltaría todas las recetas de esos módulos. */
    @Test
    void itemsOfOtherModules() {
        ItemStack gear = Stacks.blank(Material.PAPER);
        gear.getItemMeta().getPersistentDataContainer()
                .set(new NamespacedKey("rpgroll_utilities", "id"), PersistentDataType.STRING, "gear");
        ItemStack flour = Stacks.blank(Material.PAPER);
        flour.getItemMeta().getPersistentDataContainer()
                .set(new NamespacedKey("rpgroll_cooking", "id"), PersistentDataType.STRING, "flour");
        assertEquals(List.of(recipe("r", Map.of("rpgcooking:flour", 1.0), "utilities:gear", 1)),
                RecipeEdges.of("r", List.of(List.of(flour)), List.of(gear)));
    }
}
