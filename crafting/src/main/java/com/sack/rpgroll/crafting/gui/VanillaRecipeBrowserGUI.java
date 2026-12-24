package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.crafting.vanilla.VanillaRecipeBridge;
import com.sack.rpgroll.crafting.vanilla.VanillaRecipeDefinition;
import com.sack.rpgroll.crafting.vanilla.VanillaRecipeManager;
import com.sack.rpgroll.crafting.vanilla.VanillaStationType;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public class VanillaRecipeBrowserGUI extends ContentBrowser<VanillaRecipeDefinition> {

    static final String BACKGROUND = "vanilla_admin";

    private final VanillaRecipeManager recipeManager;
    private final VanillaRecipeBridge recipeBridge;

    public VanillaRecipeBrowserGUI(Player player, VanillaRecipeManager recipeManager, VanillaRecipeBridge recipeBridge,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "gui.vanilla_recipe", chatPromptManager, recipeManager::getAll, onBack);
        this.recipeManager = recipeManager;
        this.recipeBridge = recipeBridge;
    }

    @Override
    String name(VanillaRecipeDefinition recipe) {
        return recipe.id();
    }

    @Override
    Material icon(VanillaRecipeDefinition recipe) {
        return Material.CRAFTING_TABLE;
    }

    @Override
    List<String> summary(VanillaRecipeDefinition recipe) {
        return List.of(lang.raw("gui.vanilla_recipe.type_lore", "value", recipe.type()),
                lang.raw("gui.vanilla_recipe.result_lore", "value", recipe.result().value()));
    }

    @Override
    void edit(VanillaRecipeDefinition recipe) {
        new VanillaRecipeEditorGUI(player, recipe, recipeManager, recipeBridge, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        VanillaRecipeDefinition created = new VanillaRecipeDefinition(id, VanillaStationType.CRAFTING_TABLE_SHAPELESS,
                List.of(), Map.of(), List.of("PAPER"), null, null, 200, 0,
                new RecipeResult(RecipeResultType.MATERIAL, "PAPER", 1), List.of());
        recipeManager.save(created);
        recipeBridge.reregister(created);
    }

    @Override
    String newId(String line) {
        return ChatFormats.recipeKey(line);
    }
}
