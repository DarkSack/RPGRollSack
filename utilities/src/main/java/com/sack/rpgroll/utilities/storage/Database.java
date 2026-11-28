package com.sack.rpgroll.utilities.storage;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Una conexión, un hilo («RPGRoll-Utilities-DB»): todo el trabajo pasa por {@link #submit} y nunca
 * corre en el hilo principal ni dos a la vez.
 * <p>
 * Con MySQL, antes de un trabajo tras más de {@link #IDLE_CHECK_NANOS} sin usar la conexión se comprueba con
 * {@code isValid} y, si el servidor la cortó, se reabre con la misma configuración. shortcut: una sola conexión sin
 * pool; subir a un pool si llega a hacer falta.
 */
public final class Database implements AutoCloseable {

    private final ExecutorService executor;
    /** Solo la toca el hilo de la base (y el cierre, cuando ese hilo ya terminó). */
    private volatile Connection connection;
    /** Reabre la conexión de MySQL; null en SQLite, que no se reconecta. */
    private final Reconnect reconnect;
    private final Path sqliteFile;
    private final Logger log;
    private final Dialect dialect;
    private final Path backups;
    /**
     * Espera de {@link #close} en cada una de sus dos fases (como mucho 10 s de apagado en total); las pruebas la
     * acortan.
     */
    long closeTimeoutMillis = 5_000;

    /** Inactividad tras la que se comprueba la conexión de MySQL antes de usarla. */
    static final long IDLE_CHECK_NANOS = 60_000_000_000L;
    /** Reloj de la inactividad; las pruebas lo cambian. */
    java.util.function.LongSupplier clock = System::nanoTime;
    private long lastUsed;

    /** Abre otra conexión con la misma configuración. */
    @FunctionalInterface
    interface Reconnect {
        Connection open() throws SQLException;
    }

    /** Plazo de lectura del socket de MySQL/MariaDB: sin él, una consulta a un servidor mudo cuelga el hilo. */
    static final int MYSQL_SOCKET_TIMEOUT_MS = 30_000;

    Database(ExecutorService executor, Connection connection, Logger log, Dialect dialect, Path backups,
            Reconnect reconnect, Path sqliteFile) {
        this.executor = executor;
        this.connection = connection;
        this.log = log;
        this.dialect = dialect;
        this.backups = backups;
        this.reconnect = reconnect;
        this.sqliteFile = sqliteFile;
        this.lastUsed = clock.getAsLong();
    }

    /** URL JDBC de MariaDB/MySQL con {@code socketTimeout}. */
    public static String mysqlUrl(String host, int port, String database) {
        return "jdbc:mariadb://" + host + ":" + port + "/" + database + "?socketTimeout=" + MYSQL_SOCKET_TIMEOUT_MS;
    }

    /** Abre, migra y devuelve la base. Bloquea: llamar al arrancar, antes de que haya jugadores. */
    public static Database open(Dialect dialect, String url, String user, String password, Logger log,
            List<ModuleMigrations> migrations)
            throws SQLException {
        ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "RPGRoll-Utilities-DB");
            t.setDaemon(true);
            return t;
        });
        try {
            Connection c = executor.submit(() -> connect(dialect, url, user, password, log, migrations)).get();
            Path backups = dialect == Dialect.SQLITE ? backupsDir(url) : null;
            Reconnect reconnect = dialect == Dialect.MYSQL ? () -> DriverManager.getConnection(url, user, password) : null;
            Path file = dialect == Dialect.SQLITE
                    ? Path.of(url.substring("jdbc:sqlite:".length())).toAbsolutePath().normalize() : null;
            return new Database(executor, c, log, dialect, backups, reconnect, file);
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            throw new SQLException("Interrumpido al abrir la base de datos", e);
        } catch (ExecutionException e) {
            executor.shutdownNow();
            if (e.getCause() instanceof SQLException sql) {
                throw sql;
            }
            throw new SQLException("No se pudo abrir la base de datos: " + e.getCause(), e.getCause());
        }
    }

    private static Path backupsDir(String url) {
        return Path.of(url.substring("jdbc:sqlite:".length())).toAbsolutePath().getParent().resolve("backups");
    }

    private static Connection connect(Dialect dialect, String url, String user, String password, Logger log,
            List<ModuleMigrations> migrations)
            throws SQLException {
        if (dialect == Dialect.MYSQL) {
            // El driver de plugin.yml `libraries:` vive en el cargador del plugin: DriverManager no lo descubre solo.
            try {
                Class.forName("org.mariadb.jdbc.Driver", true, Database.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new SQLException("Falta el driver de MariaDB", e);
            }
        }
        Connection c = dialect == Dialect.SQLITE
                ? DriverManager.getConnection(url)
                : DriverManager.getConnection(url, user, password);
        try {
            Path backups = null;
            if (dialect == Dialect.SQLITE) {
                try (Statement s = c.createStatement()) {
                    s.execute("PRAGMA busy_timeout = 5000");
                    s.execute("PRAGMA journal_mode = WAL");
                    s.execute("PRAGMA foreign_keys = ON");
                }
                backups = backupsDir(url);
            }
            MigrationRunner.run(c, dialect, backups, log, migrations);
            return c;
        } catch (SQLException | RuntimeException e) {
            try {
                c.close();
            } catch (SQLException ignored) {
                // ya falló al abrir; se informa el error original
            }
            throw e;
        }
    }

    /** Tras {@link #close} devuelve un futuro fallido (SQLException) en vez de lanzar. */
    public <T> CompletableFuture<T> submit(SqlWork<T> work) {
        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return work.run(ready());
                } catch (SQLException e) {
                    throw new CompletionException(e);
                }
            }, executor);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.failedFuture(new SQLException("La base de datos ya está cerrada", e));
        }
    }

    /**
     * Hilo de la base: la conexión lista para un trabajo. Con MySQL y más de {@link #IDLE_CHECK_NANOS} sin usarla,
     * {@code isValid(2)}; si no es válida (el servidor la cortó por inactividad), se reabre. SQLite no cambia.
     */
    Connection ready() throws SQLException {
        long now = clock.getAsLong();
        if (reconnect != null && now - lastUsed > IDLE_CHECK_NANOS && !connection.isValid(2)) {
            log.warning("La conexión con MySQL se perdió tras " + (now - lastUsed) / 1_000_000_000L
                    + " s sin uso; se reabre con la misma configuración.");
            try {
                connection.close();
            } catch (SQLException ignored) {
                // ya estaba rota; lo que importa es la nueva
            }
            connection = reconnect.open();
        }
        lastUsed = now;
        return connection;
    }

    /** La base SQLite abierta (ruta absoluta); null con MySQL. */
    public Path sqliteFile() {
        return sqliteFile;
    }

    /** Migra un módulo registrado después de abrir (una expansión); corre en el hilo de la base. */
    public CompletableFuture<Void> migrate(ModuleMigrations m) {
        return submit(c -> {
            MigrationRunner.runModule(c, dialect, backups, log, m);
            return null;
        });
    }

    /** Todo o nada: commit si {@code work} termina, rollback ante cualquier excepción. */
    public <T> CompletableFuture<T> transaction(SqlWork<T> work) {
        return submit(c -> runTransaction(c, work));
    }

    /**
     * Síncrona, para usar dentro de un trabajo de la base (varias transacciones en el mismo trabajo). Aparte también
     * para poder probarlo con una conexión simulada.
     */
    public static <T> T runTransaction(Connection c, SqlWork<T> work) throws SQLException {
        c.setAutoCommit(false);
        try {
            T result = work.run(c);
            c.commit();
            return result;
        } catch (Throwable e) {
            try {
                c.rollback();
            } catch (SQLException re) {
                e.addSuppressed(re); // el fallo original no se pierde
            }
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
    }

    public Dialect dialect() {
        return dialect;
    }

    /**
     * Espera las tareas pendientes; si siguen tras el plazo, las interrumpe y espera otra vez. La conexión nunca
     * se cierra con una tarea aún corriendo: si ni así termina, se cierra en segundo plano cuando acabe.
     */
    @Override
    public void close() {
        executor.shutdown();
        if (!await()) {
            log.warning("La base de datos tenía tareas sin terminar tras " + closeTimeoutMillis + " ms; se interrumpen.");
            executor.shutdownNow();
            if (!await()) {
                log.warning("Una tarea de la base de datos no responde; la conexión se cerrará cuando termine.");
                Thread t = new Thread(() -> {
                    while (!executor.isTerminated()) {
                        try {
                            executor.awaitTermination(1, TimeUnit.MINUTES);
                        } catch (InterruptedException e) {
                            return; // apagando la JVM: no se cierra sobre una tarea viva
                        }
                    }
                    closeConnection();
                }, "RPGRoll-Utilities-DB-close");
                t.setDaemon(true);
                t.start();
                return;
            }
        }
        closeConnection();
    }

    private boolean await() {
        try {
            return executor.awaitTermination(closeTimeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return executor.isTerminated();
        }
    }

    private void closeConnection() {
        try {
            connection.close();
        } catch (SQLException e) {
            log.log(Level.WARNING, "No se pudo cerrar la base de datos", e);
        }
    }
}
