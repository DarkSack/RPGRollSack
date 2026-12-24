package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.anvil.AnvilRecipeDefinition;
import com.sack.rpgroll.crafting.anvil.AnvilRecipeManager;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class AnvilRecipeBrowserGUI extends ContentBrowser<AnvilRecipeDefinition> {

    static final String BACKGROUND = "yunque_admin";

    private final AnvilRecipeManager recipeManager;

    public AnvilRecipeBrowserGUI(Player player, AnvilRecipeManager recipeManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, BACKGROUND, "gui.anvil_recipe", chatPromptManager, recipeManager::getAll, onBack);
        this.recipeManager = recipeManager;
    }

    @Override
    String name(AnvilRecipeDefinition recipe) {
        return recipe.id();
    }

    @Override
    Material icon(AnvilRecipeDefinition recipe) {
        return Material.ANVIL;
    }

    @Override
    List<String> summary(AnvilRecipeDefinition recipe) {
        return List.of(lang.raw("gui.anvil_recipe.base_lore", "value",
                IngredientSpecFormat.format(recipe.baseIngredient())), lang.raw("gui.anvil_recipe.addition_lore",
                "value", IngredientSpecFormat.format(recipe.additionIngredient())),
                lang.raw("gui.anvil_recipe.result_lore", "value", recipe.result().value()));
    }

    @Override
    void edit(AnvilRecipeDefinition recipe) {
        new AnvilRecipeEditorGUI(player, recipe, recipeManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        recipeManager.save(new AnvilRecipeDefinition(id, IngredientSpec.material("PAPER", 1),
                IngredientSpec.material("PAPER", 1), new RecipeResult(RecipeResultType.MATERIAL, "PAPER", 1), 1,
                List.of()));
    }
}
