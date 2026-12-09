package com.sack.rpgroll.dungeons.instance;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

/** Los registros de {@code instances/sessions/}, uno por corrida instanciada viva o suspendida. */
public final class SessionRecordStore {

    private final Path dir;

    public SessionRecordStore(Path dir) {
        this.dir = dir;
    }

    public void save(SessionRecord record) {
        try {
            Files.createDirectories(dir);
            record.save(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar la corrida " + record.sessionId(), e);
        }
    }

    public void delete(UUID sessionId) {
        try {
            Files.deleteIfExists(dir.resolve(sessionId + ".yml"));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo borrar la corrida " + sessionId, e);
        }
    }

    /** Los que se pueden leer, ordenados por nombre de archivo; los rotos se ignoran. */
    public List<SessionRecord> loadAll() {

        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<SessionRecord> records = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(f -> f.getFileName().toString().endsWith(".yml")).sorted()
                    .forEach(f -> SessionRecord.load(f).ifPresent(records::add));
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo leer " + dir, e);
        }
        return records;
    }
}
