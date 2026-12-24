package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.cartography.CartographyRecipeDefinition;
import com.sack.rpgroll.crafting.cartography.CartographyRecipeManager;
import com.sack.rpgroll.crafting.ingredient.IngredientSpec;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class CartographyRecipeBrowserGUI extends ContentBrowser<CartographyRecipeDefinition> {

    static final String BACKGROUND = "cartografia_admin";

    private final CartographyRecipeManager recipeManager;

    public CartographyRecipeBrowserGUI(Player player, CartographyRecipeManager recipeManager, ChatPromptManager
            chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "gui.cartography_recipe", chatPromptManager, recipeManager::getAll, onBack);
        this.recipeManager = recipeManager;
    }

    @Override
    String name(CartographyRecipeDefinition recipe) {
        return recipe.id();
    }

    @Override
    Material icon(CartographyRecipeDefinition recipe) {
        return Material.CARTOGRAPHY_TABLE;
    }

    @Override
    List<String> summary(CartographyRecipeDefinition recipe) {
        return List.of(lang.raw("gui.cartography_recipe.map_lore", "value",
                IngredientSpecFormat.format(recipe.mapIngredient())), lang.raw("gui.cartography_recipe.item_lore",
                "value", IngredientSpecFormat.format(recipe.itemIngredient())),
                lang.raw("gui.cartography_recipe.result_lore", "value", recipe.result().value()));
    }

    @Override
    void edit(CartographyRecipeDefinition recipe) {
        new CartographyRecipeEditorGUI(player, recipe, recipeManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        recipeManager.save(new CartographyRecipeDefinition(id, IngredientSpec.material("PAPER", 1),
                IngredientSpec.material("PAPER", 1), new RecipeResult(RecipeResultType.MATERIAL, "PAPER", 1),
                List.of()));
    }
}
