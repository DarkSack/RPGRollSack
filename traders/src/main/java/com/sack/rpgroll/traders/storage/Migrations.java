package com.sack.rpgroll.traders.storage;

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
import java.util.logging.Logger;

/**
 * Migraciones numeradas. Una que ya salió no se edita: se añade otra. Cada sentencia se puede repetir (el DDL de
 * MySQL no es transaccional). Antes de migrar una base SQLite con datos se guarda una copia en backups/.
 */
final class Migrations {

    static final int LATEST = 7;

    private Migrations() {
    }

    static List<String> v1(Dialect d) {
        String t = d.shortText();
        // MySQL: BLOB llega a 64 KB y una caja de shulker llena serializada puede pasarse.
        String blob = d == Dialect.MYSQL ? "MEDIUMBLOB" : "BLOB";
        return List.of(
                "CREATE TABLE IF NOT EXISTS tx_journal(tx " + t + " PRIMARY KEY, player " + t + " NOT NULL,"
                        + " trader " + t + " NOT NULL, trade " + t + " NOT NULL, state " + t + " NOT NULL,"
                        + " taken " + blob + ", results " + blob + ", currency " + t + ", money DOUBLE NOT NULL,"
                        + " created_at BIGINT NOT NULL, updated_at BIGINT NOT NULL)",
                "CREATE INDEX " + (d == Dialect.SQLITE ? "IF NOT EXISTS " : "") + "tx_journal_player"
                        + " ON tx_journal(player)",
                "CREATE TABLE IF NOT EXISTS mailbox(id " + d.autoId() + ", player " + t + " NOT NULL,"
                        + " items " + blob + ", currency " + t + ", money DOUBLE NOT NULL, reason TEXT,"
                        + " created_at BIGINT NOT NULL)",
                "CREATE INDEX " + (d == Dialect.SQLITE ? "IF NOT EXISTS " : "") + "mailbox_player ON mailbox(player)",
                "CREATE TABLE IF NOT EXISTS stock_usage(scope_key VARCHAR(128) NOT NULL, trade " + t + " NOT NULL,"
                        + " used INTEGER NOT NULL, window_start BIGINT NOT NULL, PRIMARY KEY(scope_key, trade))");
    }

    /** Los comerciantes permanentes. */
    static List<String> v2(Dialect d) {
        String t = d.shortText();
        return List.of("CREATE TABLE IF NOT EXISTS trader_instance(id " + t + " PRIMARY KEY, trader " + t + " NOT NULL,"
                + " world " + t + " NOT NULL, x DOUBLE NOT NULL, y DOUBLE NOT NULL, z DOUBLE NOT NULL,"
                + " yaw DOUBLE NOT NULL, created_at BIGINT NOT NULL)");
    }

    static List<String> v3(Dialect d) {
        String t = d.shortText();
        return List.of("CREATE TABLE IF NOT EXISTS price_demand(trader " + t + " NOT NULL, trade " + t + " NOT NULL,"
                + " value DOUBLE NOT NULL, updated_at BIGINT NOT NULL, window_start BIGINT NOT NULL,"
                + " window_change DOUBLE NOT NULL, PRIMARY KEY(trader, trade))");
    }

    static List<String> v4(Dialect d) {
        String t = d.shortText();
        return List.of("CREATE TABLE IF NOT EXISTS reputation(player " + t + " NOT NULL, target VARCHAR(128) NOT NULL,"
                + " points DOUBLE NOT NULL, updated_at BIGINT NOT NULL, day BIGINT NOT NULL, day_gain DOUBLE NOT NULL,"
                + " greeted_day BIGINT NOT NULL, PRIMARY KEY(player, target))");
    }

    /** Los contratos de cada jugador y las veces que volvió a sortear un tablero. */
    static List<String> v5(Dialect d) {
        String t = d.shortText();
        return List.of("CREATE TABLE IF NOT EXISTS player_contract(player " + t + " NOT NULL, contract VARCHAR(128) NOT NULL,"
                + " board VARCHAR(128) NOT NULL, state " + t + " NOT NULL, accepted_at BIGINT NOT NULL,"
                + " deadline BIGINT NOT NULL, closed_at BIGINT NOT NULL, PRIMARY KEY(player, contract))",
                "CREATE TABLE IF NOT EXISTS board_reroll(player " + t + " NOT NULL, board VARCHAR(128) NOT NULL,"
                + " day BIGINT NOT NULL, times INTEGER NOT NULL, PRIMARY KEY(player, board))");
    }

    /** Los puestos de jugador. */
    static List<String> v6(Dialect d) {
        String t = d.shortText();
        return List.of("CREATE TABLE IF NOT EXISTS stall(id " + t + " PRIMARY KEY, owner " + t + " NOT NULL, shop " + t + ","
                + " world " + t + " NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL,"
                + " yaw DOUBLE NOT NULL, chest " + t + ")");
    }

    /**
     * Cuántas veces se hizo el intercambio en cada fila del diario: hasta ahora, siempre una. Y el índice del monitor,
     * con todas las columnas de {@link SqlTradeStore#TOTALS}: solo con created_at, MariaDB no lo usa.
     */
    static List<String> v7(Dialect d) {
        return List.of("ALTER TABLE tx_journal ADD COLUMN times INTEGER NOT NULL DEFAULT 1",
                "CREATE INDEX tx_journal_totals"
                        + " ON tx_journal(created_at, state, trader, trade, currency, money, times)");
    }

    /** MySQL: «Duplicate column name» y «Duplicate key name», la columna o el índice de un intento anterior que se cortó. */
    private static final Set<Integer> DUPLICATES = Set.of(1060, 1061);

    /** @param backups carpeta de copias (solo SQLite; null en MySQL) */
    static void run(Connection c, Dialect d, Path backups, Logger log) throws SQLException {
        int current = currentVersion(c, d);
        if (current >= LATEST) {
            return;
        }
        if (backups != null && current > 0) {
            backup(c, backups, current, log);
        }
        c.setAutoCommit(false);
        try (Statement s = c.createStatement()) {
            if (current == 0) {
                s.execute("CREATE TABLE IF NOT EXISTS schema_version(version INTEGER NOT NULL)");
                for (String sql : v1(d)) {
                    try {
                        s.execute(sql);
                    } catch (SQLException e) {
                        // MySQL no tiene CREATE INDEX IF NOT EXISTS: un índice repetido de un intento anterior se ignora.
                        if (d != Dialect.MYSQL || !sql.startsWith("CREATE INDEX")) {
                            throw e;
                        }
                    }
                }
            }
            if (current < 2) {
                for (String sql : v2(d)) {
                    s.execute(sql);
                }
            }
            if (current < 3) {
                for (String sql : v3(d)) {
                    s.execute(sql);
                }
            }
            if (current < 4) {
                for (String sql : v4(d)) {
                    s.execute(sql);
                }
            }
            if (current < 5) {
                for (String sql : v5(d)) {
                    s.execute(sql);
                }
            }
            if (current < 6) {
                for (String sql : v6(d)) {
                    s.execute(sql);
                }
            }
            if (current < 7) {
                for (String sql : v7(d)) {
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
            s.execute("INSERT INTO schema_version(version) VALUES (" + LATEST + ")");
            c.commit();
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
        log.info("Base de datos migrada a la versión " + LATEST + ".");
    }

    /** VACUUM INTO da una copia consistente aunque el archivo esté en modo WAL. */
    private static void backup(Connection c, Path dir, int version, Logger log) throws SQLException {
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new SQLException("No se pudo crear " + dir, e);
        }
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
        Path target = dir.resolve("data-" + version + "-" + stamp + ".db");
        try (Statement s = c.createStatement()) {
            s.execute("VACUUM INTO '" + target.toString().replace("'", "''") + "'");
        }
        log.info("Copia de la base de datos anterior: " + target);
    }

    static int currentVersion(Connection c, Dialect d) throws SQLException {
        String exists = d == Dialect.SQLITE
                ? "SELECT 1 FROM sqlite_master WHERE type='table' AND name='schema_version'"
                : "SELECT 1 FROM information_schema.tables WHERE table_schema = DATABASE()"
                        + " AND table_name = 'schema_version'";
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
