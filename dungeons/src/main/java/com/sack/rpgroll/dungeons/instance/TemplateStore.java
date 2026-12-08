package com.sack.rpgroll.dungeons.instance;

import com.sack.rpgroll.common.structure.BlockSource;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Plantillas de {@code instances/templates/}, leídas una vez y guardadas en memoria: leer una grande tarda casi dos
 * segundos en el hilo principal. Se vuelve a leer si el archivo cambia.
 */
public final class TemplateStore {

    @FunctionalInterface
    public interface Reader {
        BlockSource read(File file) throws IOException;
    }

    private record Cached(long modified, BlockSource source) {
    }

    private final Path dir;
    private final Reader reader;
    private final Map<String, Cached> cache = new HashMap<>();

    public TemplateStore(Path dir, Reader reader) {
        this.dir = dir.toAbsolutePath().normalize();
        this.reader = reader;
    }

    /** El archivo dentro de la carpeta de plantillas; nulo si el nombre intenta salir de ella. */
    public Path file(String name) {
        Path file = dir.resolve(name).normalize();
        return file.startsWith(dir) ? file : null;
    }

    public Optional<BlockSource> get(String name) {

        Path file = file(name);
        if (file == null || !Files.isRegularFile(file)) {
            cache.remove(name);
            return Optional.empty();
        }

        try {
            long modified = Files.getLastModifiedTime(file).toMillis();
            Cached cached = cache.get(name);
            if (cached == null || cached.modified() != modified) {
                cached = new Cached(modified, reader.read(file.toFile()));
                cache.put(name, cached);
            }
            return Optional.of(cached.source());
        } catch (IOException | RuntimeException e) {
            cache.remove(name);
            return Optional.empty();
        }
    }

    /** Ancho, alto y largo; vacío si no existe o no se puede leer. */
    public Optional<int[]> size(String name) {
        return get(name).map(s -> new int[] { s.width(), s.height(), s.length() });
    }
}
