package com.sack.rpgroll.ranching.core.health;

import com.sack.rpgroll.common.content.ContentLoader;
import com.sack.rpgroll.ranching.core.DefinitionFiles;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class MedicineDefinitionWriter {

    private final File folder;

    public MedicineDefinitionWriter(File dataFolder) {
        this.folder = new File(dataFolder, "medicines");
    }

    public void save(Medicine medicine) {

        File file = DefinitionFiles.of(folder, medicine.id());
        // Se parte del fichero que haya: así se conservan las claves que el editor no toca (model:...).
        YamlConfiguration config = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
        config.set("id", medicine.id());
        config.set("display-name", medicine.displayName());
        config.set("icon", medicine.icon());
        config.set("description", medicine.description());
        config.set("type", medicine.type().name());
        config.set("cures-diseases", List.copyOf(medicine.curesDiseaseIds()));
        config.set("cure-chance", medicine.cureChance());
        config.set("recovery-boost-ticks", medicine.recoveryBoostTicks());
        config.set("health-bonus", medicine.healthBonus());
        config.set("happiness-bonus", medicine.happinessBonus());

        try {
            folder.mkdirs();
            ContentLoader.save(config, file);
        } catch (IOException e) {
            throw new RuntimeException("No se pudo guardar la medicina " + medicine.id(), e);
        }
    }

}
