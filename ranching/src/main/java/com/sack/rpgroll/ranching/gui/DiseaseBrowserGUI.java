package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ranching.core.health.Disease;
import com.sack.rpgroll.ranching.core.health.DiseaseManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

public class DiseaseBrowserGUI extends ContentBrowser<Disease> {

    static final String BACKGROUND = "enfermedades_admin";

    private final DiseaseManager diseaseManager;

    public DiseaseBrowserGUI(Player player, DiseaseManager diseaseManager, ChatPromptManager chatPromptManager,
            Runnable onBack) {
        super(player, BACKGROUND, "disease", "diseases", chatPromptManager, diseaseManager::getAll, onBack);
        this.diseaseManager = diseaseManager;
    }

    @Override
    String name(Disease disease) {
        return disease.displayName();
    }

    @Override
    Material icon(Disease disease) {
        return Material.ROTTEN_FLESH;
    }

    @Override
    List<String> summary(Disease disease) {
        return List.of();
    }

    @Override
    void edit(Disease disease) {
        new DiseaseEditorGUI(player, disease, diseaseManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        diseaseManager.save(new Disease(id, id, "", Set.of(), 6000, 0.05, 2, 2, 0.5));
    }
}
