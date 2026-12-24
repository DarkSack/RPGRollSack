package com.sack.rpgroll.crafting.gui;

import com.sack.rpgroll.crafting.station.CustomStation;
import com.sack.rpgroll.crafting.station.CustomStationManager;
import com.sack.rpgroll.gui.ChatPromptManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public class CustomStationBrowserGUI extends ContentBrowser<CustomStation> {

    static final String BACKGROUND = "estaciones_admin";

    private final CustomStationManager stationManager;

    public CustomStationBrowserGUI(Player player, CustomStationManager stationManager, ChatPromptManager
            chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "gui.station", chatPromptManager, stationManager::getAll, onBack);
        this.stationManager = stationManager;
    }

    @Override
    String name(CustomStation station) {
        return station.displayName();
    }

    @Override
    Material icon(CustomStation station) {
        return parseMaterial(station.icon());
    }

    @Override
    List<String> summary(CustomStation station) {
        return List.of(lang.raw("gui.station.block_lore", "block", station.triggerBlockMaterial()));
    }

    @Override
    void edit(CustomStation station) {
        new CustomStationEditorGUI(player, station, stationManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        stationManager.save(new CustomStation(id, id, "SMITHING_TABLE", "SMITHING_TABLE", 27, List.of(0, 1, 2, 3), 4,
                8, false, id, Set.of(), List.of(), 1, List.of(), 0, 0, id, false));
    }

    static Material parseMaterial(String raw) {
        Material material = Material.getMaterial(raw.trim().toUpperCase(Locale.ROOT));
        return material != null && material.isItem() ? material : Material.SMITHING_TABLE;
    }
}
