package com.sack.rpgroll.ranching.gui;

import com.sack.rpgroll.gui.ChatPromptManager;
import com.sack.rpgroll.ranching.core.health.DiseaseManager;
import com.sack.rpgroll.ranching.core.health.Medicine;
import com.sack.rpgroll.ranching.core.health.MedicineManager;
import com.sack.rpgroll.ranching.core.health.MedicineType;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Set;

public class MedicineBrowserGUI extends ContentBrowser<Medicine> {

    static final String BACKGROUND = "medicinas_admin";

    private final MedicineManager medicineManager;
    private final DiseaseManager diseaseManager;

    public MedicineBrowserGUI(Player player, MedicineManager medicineManager, DiseaseManager diseaseManager,
            ChatPromptManager chatPromptManager, Runnable onBack) {
        super(player, BACKGROUND, "medicine", "medicines", chatPromptManager, medicineManager::getAll, onBack);
        this.medicineManager = medicineManager;
        this.diseaseManager = diseaseManager;
    }

    @Override
    String name(Medicine medicine) {
        return medicine.displayName();
    }

    @Override
    Material icon(Medicine medicine) {
        return SpeciesBrowserGUI.parseMaterial(medicine.icon(), Material.POTION);
    }

    @Override
    List<String> summary(Medicine medicine) {
        return List.of(lang.raw("gui.medicine.browser.type_line", "type", medicine.type()));
    }

    @Override
    void edit(Medicine medicine) {
        new MedicineEditorGUI(player, medicine, medicineManager, diseaseManager, chatPromptManager, this::open).open();
    }

    @Override
    void create(String id) {
        medicineManager.save(new Medicine(id, id, "POTION", "", MedicineType.VITAMIN, Set.of(), 0.5, 0, 0, 0));
    }
}
