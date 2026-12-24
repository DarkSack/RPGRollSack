package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.grindstone.GrindstoneRecipeDefinition;
import com.sack.rpgroll.crafting.grindstone.GrindstoneRecipeManager;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class GrindstoneRecipeBrowserGUI extends ContentBrowser<GrindstoneRecipeDefinition> {

    static final String BACKGROUND = "amoladora_admin";

    private final GrindstoneRecipeManager recipeManager;

    public GrindstoneRecipeBrowserGUI(Player player, GrindstoneRecipeManager recipeManager, ChatPromptManager
            chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "gui.grindstone_recipe", chatPromptManager, recipeManager::getAll, onBack);
        this.recipeManager = recipeManager;
    }

    @Override
    String name(GrindstoneRecipeDefinition recipe) {
        return recipe.id();
    }

    @Override
    Material icon(GrindstoneRecipeDefinition recipe) {
        return Material.GRINDSTONE;
    }

    @Override
    List<String> summary(GrindstoneRecipeDefinition recipe) {
        return List.of(lang.raw("gui.grindstone_recipe.upper_lore", "value",
                IngredientSpecFormat.format(recipe.upperIngredient())), lang.raw("gui.grindstone_recipe.lower_lore",
                "value", IngredientSpecFormat.format(recipe.lowerIngredient())),
                lang.raw("gui.grindstone_recipe.result_lore", "value", recipe.result().value()));
    }

    @Override
    void edit(GrindstoneRecipeDefinition recipe) {
        new GrindstoneRecipeEditorGUI(player, recipe, recipeManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        recipeManager.save(new GrindstoneRecipeDefinition(id, IngredientSpec.material("PAPER", 1),
                IngredientSpec.material("PAPER", 1), new RecipeResult(RecipeResultType.MATERIAL, "PAPER", 1),
                List.of()));
    }
}
