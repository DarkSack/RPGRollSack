package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.loom.LoomRecipeDefinition;
import com.sack.rpgroll.crafting.loom.LoomRecipeManager;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class LoomRecipeBrowserGUI extends ContentBrowser<LoomRecipeDefinition> {

    static final String BACKGROUND = "telar_admin";

    private final LoomRecipeManager recipeManager;

    public LoomRecipeBrowserGUI(Player player, LoomRecipeManager recipeManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, BACKGROUND, "gui.loom_recipe", chatPromptManager, recipeManager::getAll, onBack);
        this.recipeManager = recipeManager;
    }

    @Override
    String name(LoomRecipeDefinition recipe) {
        return recipe.id();
    }

    @Override
    Material icon(LoomRecipeDefinition recipe) {
        return Material.LOOM;
    }

    @Override
    List<String> summary(LoomRecipeDefinition recipe) {
        return List.of(lang.raw("gui.loom_recipe.banner_lore", "value",
                IngredientSpecFormat.format(recipe.bannerIngredient())), lang.raw("gui.loom_recipe.dye_lore", "value",
                IngredientSpecFormat.format(recipe.dyeIngredient())), lang.raw("gui.loom_recipe.result_lore", "value",
                recipe.result().value()));
    }

    @Override
    void edit(LoomRecipeDefinition recipe) {
        new LoomRecipeEditorGUI(player, recipe, recipeManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        recipeManager.save(new LoomRecipeDefinition(id, IngredientSpec.material("WHITE_BANNER", 1),
                IngredientSpec.material("WHITE_DYE", 1), null, new RecipeResult(RecipeResultType.MATERIAL,
                "WHITE_BANNER", 1), List.of()));
    }
}
