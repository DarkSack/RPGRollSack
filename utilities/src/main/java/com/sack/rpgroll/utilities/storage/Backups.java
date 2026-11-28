package com.sack.rpgroll.utilities.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Copias de seguridad de la base SQLite y restauración diferida (se aplica al arrancar, antes de abrir la base). */
public final class Backups {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    static final String PENDING = "restore.pending";
    static final String DB_FILE = "data.db";
    /** Nombre de una copia: sin separadores ni puntos, para que no pueda salirse de {@code backups/}. */
    private static final Pattern SAFE_NAME = Pattern.compile("[0-9A-Za-z_-]+");

    private Backups() {
    }

    public static boolean validName(String name) {
        return name != null && SAFE_NAME.matcher(name).matches();
    }

    /**
     * SQLite: {@code VACUUM INTO <dir>/<fecha>.db} más los YAML de {@code dataFolder} en {@code <dir>/<fecha>/config/}.
     * Corre en el hilo de la base. MySQL: futuro fallido con {@code mysqlMessage} (se usa mysqldump).
     */
    public static CompletableFuture<Path> backup(Database db, Path dir, Path dataFolder, String mysqlMessage) {
        if (db.dialect() != Dialect.SQLITE) {
            return CompletableFuture.failedFuture(new UnsupportedOperationException(mysqlMessage));
        }
        String stamp = LocalDateTime.now().format(STAMP);
        Path target = dir.resolve(stamp + ".db");
        return db.submit(c -> {
            try {
                Files.createDirectories(dir);
                try (Statement s = c.createStatement()) {
                    s.execute("VACUUM INTO '" + target.toAbsolutePath().toString().replace("'", "''") + "'");
                }
                copyYaml(dataFolder, dir.resolve(stamp).resolve("config"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return target;
        });
    }

    private static void copyYaml(Path dataFolder, Path to) throws IOException {
        Files.createDirectories(to);
        for (Path src : List.of(dataFolder, dataFolder.resolve("lang"))) {
            if (!Files.isDirectory(src)) {
                continue;
            }
            Path out = src.equals(dataFolder) ? to : to.resolve("lang");
            Files.createDirectories(out);
            try (Stream<Path> files = Files.list(src)) {
                for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".yml"))::iterator) {
                    Files.copy(f, out.resolve(f.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    /** Anota la copia a restaurar; la aplica {@link #applyPendingRestore} en el próximo arranque. */
    public static void scheduleRestore(Path dataFolder, String name) {
        if (!validName(name)) {
            throw new IllegalArgumentException("Nombre de copia inválido: " + name);
        }
        try {
            Files.writeString(dataFolder.resolve(PENDING), name, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Antes de abrir la base: si hay {@code restore.pending}, copia la copia elegida a {@code data.db.restore-tmp},
     * aparta {@code data.db} (con sus -wal y -shm, que de quedarse se aplicarían sobre la copia) a
     * {@code backups/antes-de-restaurar-<fecha>.db}, renombra el temporal a {@code data.db} y borra el marcador. Si la
     * copia ya no existe se descarta el marcador y no se toca nada.
     *
     * @return false si algo falló a medias: el original vuelve a su sitio, se loguea y el plugin debe desactivarse
     *         (el marcador se queda para el próximo arranque)
     */
    public static boolean applyPendingRestore(Path dataFolder, Logger log) {
        Path marker = dataFolder.resolve(PENDING);
        if (!Files.exists(marker)) {
            return true;
        }
        Path tmp = dataFolder.resolve(DB_FILE + ".restore-tmp");
        List<Path[]> moved = new ArrayList<>(); // {origen, destino} de lo ya apartado, para devolverlo
        try {
            String name = Files.readString(marker, StandardCharsets.UTF_8).trim();
            Path backups = dataFolder.resolve("backups");
            Path copy = backups.resolve(name + ".db");
            if (!validName(name) || !Files.isRegularFile(copy)) {
                log.warning("Restauración pendiente descartada: no existe la copia '" + name + "'.");
                Files.deleteIfExists(marker); // sin copia no hay nada que reintentar
                return true;
            }
            Files.createDirectories(backups);
            Files.copy(copy, tmp, StandardCopyOption.REPLACE_EXISTING);
            String old = backups.resolve("antes-de-restaurar-" + LocalDateTime.now().format(STAMP)).toString();
            for (String suffix : List.of("", "-wal", "-shm")) {
                Path f = dataFolder.resolve(DB_FILE + suffix);
                if (Files.exists(f)) {
                    Path to = Path.of(old + ".db" + suffix);
                    Files.move(f, to, StandardCopyOption.REPLACE_EXISTING);
                    moved.add(new Path[]{f, to});
                }
            }
            Files.move(tmp, dataFolder.resolve(DB_FILE));
            log.info("Base restaurada desde la copia '" + name + "'; la anterior quedó en " + old + ".db");
        } catch (IOException | RuntimeException e) {
            log.log(Level.SEVERE, "No se pudo aplicar la restauración pendiente; se deja la base como estaba y"
                    + " RPGRoll-Utilities se desactiva.", e);
            undo(moved, tmp, log);
            return false;
        }
        try {
            Files.deleteIfExists(marker);
        } catch (IOException e) {
            log.log(Level.WARNING, "No se pudo borrar restore.pending", e);
        }
        return true;
    }

    /** Devuelve a su sitio lo apartado y borra el temporal; lo que no se pueda, solo se loguea. */
    private static void undo(List<Path[]> moved, Path tmp, Logger log) {
        for (Path[] m : moved) {
            try {
                Files.move(m[1], m[0], StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                log.log(Level.SEVERE, "No se pudo devolver " + m[1] + " a " + m[0] + "; muévelo a mano.", e);
            }
        }
        try {
            Files.deleteIfExists(tmp);
        } catch (IOException e) {
            log.log(Level.WARNING, "No se pudo borrar " + tmp, e);
        }
    }

    /**
     * La restauración integrada solo sirve para SQLite con la base en {@code <dataFolder>/data.db}: es lo que
     * {@link #applyPendingRestore} sustituye.
     */
    public static boolean restorable(Database db, Path dataFolder) {
        Path file = db.sqliteFile();
        return db.dialect() == Dialect.SQLITE && file != null
                && file.equals(dataFolder.resolve(DB_FILE).toAbsolutePath().normalize());
    }
}
