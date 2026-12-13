package com.sack.rpgroll.traders.storage;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.logging.Logger;

/**
 * Migraciones numeradas. Una que ya salió no se edita: se añade otra. Cada sentencia se puede repetir (el DDL de
 * MySQL no es transaccional). El camino de MySQL no tiene prueba contra un servidor real.
 */
// shortcut: sin copia de seguridad antes de migrar (Structures la hace); añadirla con la primera v2.
final class Migrations {

    static final int LATEST = 1;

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

    static void run(Connection c, Dialect d, Logger log) throws SQLException {
        int current = currentVersion(c, d);
        if (current >= LATEST) {
            return;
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
