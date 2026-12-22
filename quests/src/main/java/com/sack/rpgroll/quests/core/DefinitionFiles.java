package com.sack.rpgroll.quests.core;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.Locale;

/** En qué archivo guarda el editor una misión o una región. */
public final class DefinitionFiles {

    private DefinitionFiles() {
    }

    /**
     * El archivo del que se cargó {@code id}, se llame como se llame, o {@code <id>.yml} si aún no tiene. Guardar en
     * otro dejaba dos con el mismo id. Los que empiezan por «_» no cuentan: YamlLoader no los carga.
     */
    public static File of(File folder, String id) {

        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml")
                && !name.startsWith("_"));

        if (files != null) {
            for (File file : files) {
                if (id.equals(YamlConfiguration.loadConfiguration(file).getString("id"))) {
                    return file;
                }
            }
        }

        return new File(folder, id + ".yml");
    }

}
