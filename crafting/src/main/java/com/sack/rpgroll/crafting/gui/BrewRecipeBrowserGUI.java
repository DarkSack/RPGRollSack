package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.brewing.BrewRecipeDefinition;
import com.sack.rpgroll.crafting.brewing.BrewRecipeManager;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class BrewRecipeBrowserGUI extends ContentBrowser<BrewRecipeDefinition> {

    static final String BACKGROUND = "pociones_admin";

    private final BrewRecipeManager recipeManager;

    public BrewRecipeBrowserGUI(Player player, BrewRecipeManager recipeManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, BACKGROUND, "gui.brew_recipe", chatPromptManager, recipeManager::getAll, onBack);
        this.recipeManager = recipeManager;
    }

    @Override
    String name(BrewRecipeDefinition recipe) {
        return recipe.id();
    }

    @Override
    Material icon(BrewRecipeDefinition recipe) {
        return Material.BREWING_STAND;
    }

    @Override
    List<String> summary(BrewRecipeDefinition recipe) {
        return List.of(lang.raw("gui.brew_recipe.ingredient_lore", "value",
                IngredientSpecFormat.format(recipe.ingredient())), lang.raw("gui.brew_recipe.result_lore", "value",
                recipe.result().value()));
    }

    @Override
    void edit(BrewRecipeDefinition recipe) {
        new BrewRecipeEditorGUI(player, recipe, recipeManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        recipeManager.save(new BrewRecipeDefinition(id, IngredientSpec.material("PAPER", 1),
                new RecipeResult(RecipeResultType.MATERIAL, "POTION", 1), List.of()));
    }
}
