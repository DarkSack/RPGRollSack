package com.sack.rpgroll.structures.catalog;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Estructuras de fábrica: van en el jar ({@code fabrica/structures/<id>.yml} y {@code fabrica/schematics/<id>.nbt})
 * y se copian a la carpeta del plugin. Cada id se ofrece UNA vez: la marca {@link #MARKER} (en {@code structures/})
 * guarda los ya ofrecidos, así que una que el admin borró no vuelve, y un archivo que ya existe nunca se pisa.
 */
public final class DefaultContent {

    public static final List<String> IDS = List.of("casa_madera", "granja_cultivos", "parcela", "granja_zombis",
            "torre_piedra");
    public static final String MARKER = ".fabrica.txt";

    private DefaultContent() {
    }

    /**
     * Copia los ids de {@code ids} que la marca aún no tiene y los apunta en ella.
     *
     * @param resource abre un recurso del jar por su ruta ({@code fabrica/...}); null si no está
     * @return los ids cuyo YAML se copió ahora
     * @throws IllegalStateException si al jar le falta el YAML o el esquemático de un id (fallo del jar)
     */
    public static List<String> install(File dataFolder, List<String> ids, Function<String, InputStream> resource) {
        File structures = new File(dataFolder, "structures");
        File schematics = new File(dataFolder, "schematics");
        structures.mkdirs();
        schematics.mkdirs();
        File marker = new File(structures, MARKER);
        try {
            Set<String> offered = marker.isFile()
                    ? new HashSet<>(Files.readAllLines(marker.toPath(), StandardCharsets.UTF_8)) : new HashSet<>();
            List<String> copied = new ArrayList<>();
            for (String id : ids) {
                if (offered.contains(id)) {
                    continue;
                }
                File yml = new File(structures, id + ".yml");
                boolean ymlNew = copy(resource, "fabrica/structures/" + id + ".yml", yml);
                copy(resource, "fabrica/schematics/" + id + ".nbt", new File(schematics, id + ".nbt"));
                if (ymlNew) {
                    copied.add(id);
                }
                Files.writeString(marker.toPath(), id + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND);
            }
            return copied;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Copia {@code path} a {@code dest} si {@code dest} no existe; true si lo copió. */
    private static boolean copy(Function<String, InputStream> resource, String path, File dest) throws IOException {
        try (InputStream in = resource.apply(path)) {
            if (in == null) {
                throw new IllegalStateException("Falta en el jar: " + path);
            }
            if (dest.exists()) {
                return false;
            }
            Files.copy(in, dest.toPath());
            return true;
        }
    }
}
