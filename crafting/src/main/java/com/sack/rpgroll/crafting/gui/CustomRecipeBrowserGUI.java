package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.recipe.CustomRecipe;
import com.sack.rpgroll.crafting.recipe.CustomRecipeManager;
import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.crafting.station.CustomStationManager;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public class CustomRecipeBrowserGUI extends ContentBrowser<CustomRecipe> {

    static final String BACKGROUND = "recetas_admin";

    private final CustomRecipeManager recipeManager;
    private final CustomStationManager stationManager;

    public CustomRecipeBrowserGUI(Player player, CustomRecipeManager recipeManager, CustomStationManager
            stationManager, ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "gui.recipe", chatPromptManager, recipeManager::getAll, onBack);
        this.recipeManager = recipeManager;
        this.stationManager = stationManager;
    }

    @Override
    String name(CustomRecipe recipe) {
        return recipe.displayName();
    }

    @Override
    Material icon(CustomRecipe recipe) {
        return parseMaterial(recipe.icon());
    }

    @Override
    List<String> summary(CustomRecipe recipe) {
        return List.of(lang.raw("gui.recipe.station_lore", "station", recipe.stationId()));
    }

    @Override
    void edit(CustomRecipe recipe) {
        new CustomRecipeEditorGUI(player, recipe, recipeManager, stationManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        if (stationManager.getAll().isEmpty()) {
            tell("gui.recipe.need_station_first");
            return;
        }
        recipeManager.save(new CustomRecipe(id, id, "CRAFTING_TABLE", stationManager.getAll().iterator().next().id(),
                List.of(), new RecipeResult(RecipeResultType.MATERIAL, "PAPER", 1), List.of(), 100, 0, 0, null, 0, -1,
                false));
    }

    static Material parseMaterial(String raw) {
        Material material = Material.getMaterial(raw.trim().toUpperCase(Locale.ROOT));
        return material != null && material.isItem() ? material : Material.CRAFTING_TABLE;
    }
}
