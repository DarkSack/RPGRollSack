package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.condition.ConditionType;
import com.sack.rpgroll.crafting.condition.RecipeCondition;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.ingredient.IngredientType;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatFormatsTest {

    private static void rejects(Function<String, ?> parser, String... lines) {
        for (String line : lines) {
            assertThrows(IllegalArgumentException.class, () -> parser.apply(line), line);
        }
    }

    private static IngredientSpec ingredient(String line) {
        return ChatFormats.ingredient(line, material -> true, "minecraft:planks"::equals);
    }

    private static RecipeCondition condition(String line) {
        return ChatFormats.condition(line, "PLAINS"::equals);
    }

    @Test
    void anIdIsAlsoAFileName() {
        assertEquals("espada_ígnea", ChatFormats.id(" Espada ígnea "));
        rejects(ChatFormats::id, "", "../x", "a.b", "_oculta");
        assertEquals("espada_ignea", ChatFormats.recipeKey("Espada ignea"));
        rejects(ChatFormats::recipeKey, "espada_ígnea", "ñ");
        rejects(ChatFormats::text, "", "  ");
    }

    @Test
    void onlyWhatExists() {
        assertEquals("Forja", ChatFormats.known(" Forja ", "Forja"::equals));
        assertEquals("forja", ChatFormats.known("FORJA", "forja"::equals));
        rejects(line -> ChatFormats.known(line, "forja"::equals), "horno", "");
        assertEquals("IRON_INGOT", ChatFormats.material("iron_ingot", material -> true));
        rejects(line -> ChatFormats.material(line, material -> true), "hierro", "");
        rejects(line -> ChatFormats.material(line, material -> false), "WATER");
        assertEquals(List.of("PAPER", "STICK"), ChatFormats.materials("paper, stick", material -> true));
        assertEquals(List.of(), ChatFormats.materials("", material -> true));
        rejects(line -> ChatFormats.materials(line, material -> true), "paper,", "paper,palo");
    }

    @Test
    void aShapeIsARectangleOfThreeByThreeAtMost() {
        assertEquals(List.of("III", "IWI", " I "), ChatFormats.shape("III,IWI,_I_"));
        assertEquals(List.of("I  ", "III"), ChatFormats.shape("I,III")); // el chat se come los espacios del final
        assertEquals(List.of(), ChatFormats.shape(""));
        rejects(ChatFormats::shape, "IIII", "I,I,I,I", "_,_", ",");
    }

    @Test
    void theKeyIsReadWholeOrNotAtAll() {
        assertEquals(Map.of("I", "IRON_INGOT", "W", "OAK_PLANKS"),
                ChatFormats.key("I=iron_ingot, W = oak_planks", material -> true));
        assertEquals(Map.of(), ChatFormats.key("", material -> true));
        rejects(line -> ChatFormats.key(line, material -> true), "I=IRON_INGOT,W", "II=STICK", "I=hierro", ".=STICK",
                "_=STICK", "=STICK");
    }

    @Test
    void anIngredientSaysWhatItIsAndHowMany() {
        assertEquals(new IngredientSpec(IngredientType.MATERIAL, "IRON_INGOT", 2, null), ingredient("material iron_ingot 2"));
        assertEquals(new IngredientSpec(IngredientType.TAG, "minecraft:planks", 4, null), ingredient("TAG minecraft:planks 4"));
        assertEquals(new IngredientSpec(IngredientType.ITEM_ID, "gema", 1, "FINE"), ingredient("ITEM_ID gema 1 fine"));
        assertEquals(new IngredientSpec(IngredientType.ANY, null, 3, null), ingredient("ANY 3"));
        rejects(ChatFormatsTest::ingredient, "", "MATERIAL", "MATERIAL IRON_INGOT", "MATERIAL hierro 1", "MATERIAL STICK 0",
                "MATERIAL STICK -3", "MATERIAL STICK dos", "TAG minecraft:nada 1", "ITEM_ID gema 1 BONITA", "COSA x 1",
                "ANY 1 FINE extra");
    }

    @Test
    void aConditionHasWhatItCompares() {
        assertEquals(new RecipeCondition(ConditionType.LEVEL_MIN, null, 5), condition("level_min 5"));
        assertEquals(new RecipeCondition(ConditionType.JOB_MIN, "blacksmith", 3), condition("JOB_MIN blacksmith 3"));
        assertEquals(new RecipeCondition(ConditionType.GUILD_MEMBER, null, 0), condition("GUILD_MEMBER"));
        assertEquals(new RecipeCondition(ConditionType.HOUR_RANGE, "22-6", 0), condition("HOUR_RANGE 22-6"));
        assertEquals(new RecipeCondition(ConditionType.WEATHER, "RAIN", 0), condition("WEATHER rain"));
        assertEquals(new RecipeCondition(ConditionType.BIOME, "PLAINS", 0), condition("BIOME plains"));
        rejects(ChatFormatsTest::condition, "RACE", "CLASS", "JOB_MIN", "PERMISSION", "WORLD", "SEASON", "LEVEL_MIN",
                "LEVEL_MIN cinco", "LEVEL_MIN -1", "HOUR_RANGE 6", "HOUR_RANGE 6-30", "WEATHER niebla", "BIOME luna",
                "GUILD_MEMBER x", "NADA 1", "");
    }

    @Test
    void aResultCanAlwaysBeMade() {
        RecipeResult gem = new RecipeResult(RecipeResultType.ITEM_ID, "gema_encantada", 64);
        assertEquals(new RecipeResult(RecipeResultType.MATERIAL, "PAPER", 64), ResultFields.toggled(gem));
        RecipeResult iron = new RecipeResult(RecipeResultType.MATERIAL, Material.IRON_INGOT.name(), 1);
        assertEquals(iron, ResultFields.toggled(ResultFields.toggled(iron)));
        assertEquals(64, ResultFields.amount(gem, 1).amount());
        assertEquals(1, ResultFields.amount(iron, -1).amount());
    }

    @Test
    void stepsHaveNoBinaryTail() {
        assertEquals(0.15, ChatFormats.step(ChatFormats.step(0.05, 0.05), 0.05));
    }
}
