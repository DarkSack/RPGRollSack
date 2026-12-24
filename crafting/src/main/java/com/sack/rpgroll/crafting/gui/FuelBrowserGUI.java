package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.fuel.FuelDefinition;
import com.sack.rpgroll.crafting.fuel.FuelManager;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public class FuelBrowserGUI extends ContentBrowser<FuelDefinition> {

    static final String BACKGROUND = "combustibles_admin";

    private final FuelManager fuelManager;

    public FuelBrowserGUI(Player player, FuelManager fuelManager, ChatPromptManager chatPromptManager, Runnable onBack)
            {
        super(player, BACKGROUND, "gui.fuel", chatPromptManager, fuelManager::getAll, onBack);
        this.fuelManager = fuelManager;
    }

    @Override
    String name(FuelDefinition fuel) {
        return fuel.displayName();
    }

    @Override
    Material icon(FuelDefinition fuel) {
        return parseMaterial(fuel.icon());
    }

    @Override
    List<String> summary(FuelDefinition fuel) {
        return List.of(lang.raw("gui.fuel.burn_ticks_lore", "value", fuel.burnTicks()));
    }

    @Override
    void edit(FuelDefinition fuel) {
        new FuelEditorGUI(player, fuel, fuelManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        fuelManager.save(new FuelDefinition(id, id, "COAL", "COAL", false, 200, 1));
    }

    static Material parseMaterial(String raw) {
        Material material = Material.getMaterial(raw.trim().toUpperCase(Locale.ROOT));
        return material != null && material.isItem() ? material : Material.COAL;
    }
}
