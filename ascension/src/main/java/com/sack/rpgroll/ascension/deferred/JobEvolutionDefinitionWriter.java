package com.sack.rpgroll.ascension.deferred;

import com.sack.rpgroll.common.content.ContentLoader;
import com.sack.rpgroll.ascension.core.DefinitionFiles;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

public class JobEvolutionDefinitionWriter {

    private final File folder;

    public JobEvolutionDefinitionWriter(File dataFolder) {
        this.folder = new File(dataFolder, "job-evolutions");
    }

    public void save(JobEvolution evolution) {

        // Se escribe encima del fichero que ya hay, no se rehace: el editor
        // solo conoce estos campos, y criterios, rangos o recompensas se
        // escriben a mano en el YAML. Rehacerlo los borraba al renombrar.
        File file = DefinitionFiles.of(folder, evolution.id());
        YamlConfiguration config = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
        config.set("id", evolution.id());
        config.set("base-job", evolution.baseJob());
        config.set("display-name", evolution.displayName());
        config.set("required-job-level", evolution.requiredJobLevel());
        config.set("unlocked-recipes", evolution.unlockedRecipes());
        config.set("unlocked-tools", evolution.unlockedTools());
        config.set("unlocked-quests", evolution.unlockedQuests());

        try {
            folder.mkdirs();
            ContentLoader.save(config, file);
        } catch (IOException e) {
            throw new RuntimeException("No se pudo guardar la evolución de job " + evolution.id(), e);
        }
    }

}
