package com.sack.rpgroll.utilities.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Logger;

/** Aplica las migraciones de cada módulo y apunta su versión en {@code u_schema}. */
public final class MigrationRunner {

    private MigrationRunner() {
    }

    /** @param backups carpeta de copias (solo SQLite; null en MySQL) */
    public static void run(Connection c, Dialect d, Path backups, Logger log, List<ModuleMigrations> modules)
            throws SQLException {
        for (ModuleMigrations m : modules) {
            runModule(c, d, backups, log, m);
        }
    }

    /** Migra un solo módulo; también lo usa una expansión que se registra después de abrir la base. */
    public static void runModule(Connection c, Dialect d, Path backups, Logger log, ModuleMigrations m)
            throws SQLException {
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS u_schema(module VARCHAR(64) PRIMARY KEY, version INTEGER NOT NULL)");
        }
        List<List<String>> versions = m.versions(d);
        int current = currentVersion(c, m.module());
        if (current > versions.size()) {
            throw new SQLException("La base de datos es de una versión más nueva que el plugin: módulo '"
                    + m.module() + "' en v" + current + ", el plugin solo conoce hasta v" + versions.size()
                    + " (base más nueva que el plugin).");
        }
        if (current == versions.size()) {
            return;
        }
        if (backups != null && hasTables(c)) {
            backup(c, backups, m.module(), current + 1);
        }
        for (int v = current + 1; v <= versions.size(); v++) {
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                for (String sql : versions.get(v - 1)) {
                    s.execute(sql);
                }
                try (PreparedStatement del = c.prepareStatement("DELETE FROM u_schema WHERE module = ?");
                     PreparedStatement ins = c.prepareStatement("INSERT INTO u_schema(module, version) VALUES (?, ?)")) {
                    del.setString(1, m.module());
                    del.executeUpdate();
                    ins.setString(1, m.module());
                    ins.setInt(2, v);
                    ins.executeUpdate();
                }
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
            log.info("Módulo '" + m.module() + "' migrado a la versión " + v + ".");
        }
    }

    private static int currentVersion(Connection c, String module) throws SQLException {
        try (PreparedStatement s = c.prepareStatement("SELECT version FROM u_schema WHERE module = ?")) {
            s.setString(1, module);
            try (ResultSet rs = s.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** ¿Hay tablas de datos (aparte de la de versiones)? Solo SQLite. */
    private static boolean hasTables(Connection c) throws SQLException {
        try (Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite\\_%'"
                     + " ESCAPE '\\' AND name <> 'u_schema' LIMIT 1")) {
            return rs.next();
        }
    }

    /** VACUUM INTO da una copia consistente aunque el archivo esté en modo WAL. */
    private static void backup(Connection c, Path dir, String module, int version) throws SQLException {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new SQLException("No se pudo crear " + dir, e);
        }
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        Path target = dir.resolve("pre-migracion-" + module + "-v" + version + "-" + stamp + ".db");
        try (Statement s = c.createStatement()) {
            s.execute("VACUUM INTO '" + target.toString().replace("'", "''") + "'");
        }
    }
}
