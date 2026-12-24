package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.recipe.RecipeResult;
import com.sack.rpgroll.crafting.recipe.RecipeResultType;
import com.sack.rpgroll.crafting.villager.VillagerTradeDefinition;
import com.sack.rpgroll.crafting.villager.VillagerTradeManager;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

public class VillagerTradeBrowserGUI extends ContentBrowser<VillagerTradeDefinition> {

    static final String BACKGROUND = "aldeanos_admin";

    private final VillagerTradeManager tradeManager;

    public VillagerTradeBrowserGUI(Player player, VillagerTradeManager tradeManager, ChatPromptManager
            chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "gui.villager_trade", chatPromptManager, tradeManager::getAll, onBack);
        this.tradeManager = tradeManager;
    }

    @Override
    String name(VillagerTradeDefinition trade) {
        return trade.displayName();
    }

    @Override
    Material icon(VillagerTradeDefinition trade) {
        return CustomStationBrowserGUI.parseMaterial(trade.icon());
    }

    @Override
    List<String> summary(VillagerTradeDefinition trade) {
        return List.of(lang.raw("gui.villager_trade.cost_lore", "value", trade.costs().getFirst().value()),
                lang.raw("gui.villager_trade.result_lore", "value", trade.result().value()));
    }

    @Override
    void edit(VillagerTradeDefinition trade) {
        new VillagerTradeEditorGUI(player, trade, tradeManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        tradeManager.save(new VillagerTradeDefinition(id, id, "EMERALD",
                List.of(new RecipeResult(RecipeResultType.MATERIAL, "EMERALD", 1)),
                new RecipeResult(RecipeResultType.MATERIAL, "PAPER", 1), 12, 1, true, List.of(), 0, null, 0, false));
    }
}
