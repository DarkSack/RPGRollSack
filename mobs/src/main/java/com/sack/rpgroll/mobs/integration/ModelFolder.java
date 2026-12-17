package com.sack.rpgroll.mobs.integration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Los modelos de las criaturas están en {@code plugins/RPGRoll-Mobs/models/}, junto a sus YAML:
 * los del jar y los que ponga el dueño u otro plugin. Aquí se copian a la carpeta de
 * FreeMinecraftModels, que es quien los convierte y los pinta.
 */
public final class ModelFolder {

    private ModelFolder() {
    }

    /**
     * Copia los {@code .bbmodel} nuevos o cambiados, también de subcarpetas. Hay que llamarlo antes de
     * que FMM lea su carpeta (en onLoad), cuando FMM aún puede no estar cargado: por eso se busca su
     * carpeta o su jar, no el plugin. Sin FMM no hace nada.
     *
     * @return cuántos modelos se han escrito
     */
    public static int sync(Path models, Path plugins) throws IOException {

        if (!Files.isDirectory(models) || !fmmInstalled(plugins)) {
            return 0;
        }

        List<Path> sources;
        try (Stream<Path> files = Files.walk(models)) {
            sources = files.filter(file -> file.getFileName().toString().endsWith(".bbmodel")).toList();
        }

        Path target = plugins.resolve("FreeMinecraftModels").resolve("models");
        Files.createDirectories(target);

        int copied = 0;
        for (Path source : sources) {
            Path copy = target.resolve(source.getFileName().toString());
            byte[] content = Files.readAllBytes(source);
            if (!Files.exists(copy) || !Arrays.equals(content, Files.readAllBytes(copy))) {
                Files.write(copy, content);
                copied++;
            }
        }
        return copied;
    }

    private static boolean fmmInstalled(Path plugins) throws IOException {
        if (Files.isDirectory(plugins.resolve("FreeMinecraftModels"))) {
            return true;
        }
        try (Stream<Path> files = Files.list(plugins)) {
            return files.map(file -> file.getFileName().toString().toLowerCase(Locale.ROOT))
                    .anyMatch(name -> name.startsWith("freeminecraftmodels") && name.endsWith(".jar"));
        }
    }

}
