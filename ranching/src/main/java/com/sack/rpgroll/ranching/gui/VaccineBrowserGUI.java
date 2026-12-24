package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ranching.core.health.DiseaseManager;
import com.sack.rpgroll.ranching.core.health.Vaccine;
import com.sack.rpgroll.ranching.core.health.VaccineManager;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

public class VaccineBrowserGUI extends ContentBrowser<Vaccine> {

    static final String BACKGROUND = "vacunas_admin";

    private final VaccineManager vaccineManager;
    private final DiseaseManager diseaseManager;

    public VaccineBrowserGUI(Player player, VaccineManager vaccineManager, DiseaseManager diseaseManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "vaccine", "vaccines", chatPromptManager, vaccineManager::getAll, onBack);
        this.vaccineManager = vaccineManager;
        this.diseaseManager = diseaseManager;
    }

    @Override
    String name(Vaccine vaccine) {
        return vaccine.displayName();
    }

    @Override
    Material icon(Vaccine vaccine) {
        return SpeciesBrowserGUI.parseMaterial(vaccine.icon(), Material.POTION);
    }

    @Override
    List<String> summary(Vaccine vaccine) {
        return List.of();
    }

    @Override
    void edit(Vaccine vaccine) {
        new VaccineEditorGUI(player, vaccine, vaccineManager, diseaseManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        vaccineManager.save(new Vaccine(id, id, "POTION", "", Set.of(), 0.8, 0));
    }
}
