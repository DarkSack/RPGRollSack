package com.sack.rpgroll.fishing.core;

import com.sack.rpgroll.common.content.ContentLoader;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

public class JunkDefinitionWriter {

    private final File folder;

    public JunkDefinitionWriter(File dataFolder) {
        this.folder = new File(dataFolder, "junk");
    }

    public void save(Junk junk) {

        File file = DefinitionFiles.of(folder, junk.id());
        // Se parte del fichero que haya: así se conservan las claves que el editor no toca (model:...).
        YamlConfiguration config = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
        config.set("id", junk.id());
        config.set("display-name", junk.displayName());
        config.set("icon", junk.icon());
        config.set("description", junk.description());
        config.set("weight", junk.weight());

        try {
            folder.mkdirs();
            ContentLoader.save(config, file);
        } catch (IOException e) {
            throw new RuntimeException("No se pudo guardar la basura " + junk.id(), e);
        }
    }

}
