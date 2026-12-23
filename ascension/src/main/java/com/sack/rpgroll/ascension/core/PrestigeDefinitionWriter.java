package com.sack.rpgroll.ascension.core;

import com.sack.rpgroll.common.content.ContentLoader;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

public class PrestigeDefinitionWriter {

    private final File folder;

    public PrestigeDefinitionWriter(File dataFolder) {
        this.folder = new File(dataFolder, "prestige");
    }

    public void save(PrestigeLevel level) {

        YamlConfiguration config = new YamlConfiguration();
        config.set("id", level.id());
        config.set("required-level", level.requiredLevel());
        config.set("exp-bonus-percent", level.expBonusPercent());
        config.set("skills", level.grantedSkills());

        if (!level.requirements().equals(AscensionRequirements.none())) {
            AscensionRequirementsWriter.write(config, "requirements", level.requirements());
        }

        try {
            folder.mkdirs();
            ContentLoader.save(config, DefinitionFiles.of(folder, level.id()));
        } catch (IOException e) {
            throw new RuntimeException("No se pudo guardar el prestigio " + level.id(), e);
        }
    }

}
