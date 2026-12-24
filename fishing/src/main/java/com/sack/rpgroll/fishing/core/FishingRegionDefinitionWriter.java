package com.sack.rpgroll.fishing.core;

import com.sack.rpgroll.common.content.ContentLoader;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;

public class FishingRegionDefinitionWriter {

    private final File folder;

    public FishingRegionDefinitionWriter(File dataFolder) {
        this.folder = new File(dataFolder, "regions");
    }

    public void save(FishingRegion region) {

        File file = DefinitionFiles.of(folder, region.id());
        // Se parte del fichero que haya: así se conservan las claves que el editor no toca (model:...).
        YamlConfiguration config = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
        config.set("id", region.id());
        config.set("world", region.world());
        config.set("min-x", region.minX());
        config.set("min-y", region.minY());
        config.set("min-z", region.minZ());
        config.set("max-x", region.maxX());
        config.set("max-y", region.maxY());
        config.set("max-z", region.maxZ());
        config.set("forced-water-type", region.forcedWaterType().name());

        try {
            folder.mkdirs();
            ContentLoader.save(config, file);
        } catch (IOException e) {
            throw new RuntimeException("No se pudo guardar la región " + region.id(), e);
        }
    }

}
