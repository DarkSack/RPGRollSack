package com.sack.rpgroll.common.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Las migraciones de un módulo: un paso por versión. Antes de migrar una base SQLite con datos se guarda una copia en backups/.
 */
public final class Schema {

    /** Las sentencias de una versión. Se tienen que poder repetir: en MySQL, un corte a mitad deja hechas las primeras. */
    @FunctionalInterface
    public interface Step extends Function<Dialect, List<String>> {
    }

    /** MySQL: «Duplicate column name» y «Duplicate key name», la columna o el índice de un intento anterior que se cortó. */
    private static final Set<Integer> DUPLICATES = Set.of(1060, 1061);

    private Schema() {
    }

    /** @param backups carpeta de copias (solo SQLite; null en MySQL) */
    static void migrate(Connection c, Dialect d, Path backups, List<Step> steps, Logger log) throws SQLException {
        int current = version(c, d);
        if (current > steps.size()) {
            throw new SQLException("La base de datos es de una versión más nueva del plugin (" + current + ", y aquí se conoce hasta la "
                    + steps.size() + "): no se toca.");
        }
        if (current == steps.size()) {
            return;
        }
        if (backups != null && current > 0) {
            backup(c, backups, current, log);
        }
        c.setAutoCommit(false);
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS schema_version(version INTEGER NOT NULL)");
            for (Step step : steps.subList(current, steps.size())) {
                for (String sql : step.apply(d)) {
                    try {
                        s.execute(sql);
                    } catch (SQLException e) {
                        if (d != Dialect.MYSQL || !DUPLICATES.contains(e.getErrorCode())) {
                            throw e;
                        }
                    }
                }
            }
            s.execute("DELETE FROM schema_version");
            s.execute("INSERT INTO schema_version(version) VALUES (" + steps.size() + ")");
            c.commit();
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
        log.info("Base de datos migrada a la versión " + steps.size() + ".");
    }

    /** VACUUM INTO da una copia consistente aunque el archivo esté en modo WAL. */
    private static void backup(Connection c, Path dir, int version, Logger log) throws SQLException {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new SQLException("No se pudo crear " + dir, e);
        }
        Path target = dir.resolve("data-" + version + "-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")) + ".db");
        try (Statement s = c.createStatement()) {
            s.execute("VACUUM INTO '" + target.toString().replace("'", "''") + "'");
        }
        log.info("Copia de la base de datos anterior: " + target);
    }

    static int version(Connection c, Dialect d) throws SQLException {
        String exists = d == Dialect.SQLITE ? "SELECT 1 FROM sqlite_master WHERE type='table' AND name='schema_version'"
                : "SELECT 1 FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'schema_version'";
        try (Statement s = c.createStatement()) {
            try (ResultSet rs = s.executeQuery(exists)) {
                if (!rs.next()) {
                    return 0;
                }
            }
            try (ResultSet rs = s.executeQuery("SELECT MAX(version) FROM schema_version")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }
}
