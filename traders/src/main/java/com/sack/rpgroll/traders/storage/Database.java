package com.sack.rpgroll.traders.storage;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * shortcut: copia de Structures; subir a la Lib si un cuarto módulo la necesita.
 * <p>
 * Una conexión, un hilo («RPGRoll-Traders-DB»): todo el trabajo pasa por {@link #submit} y nunca
 * corre en el hilo principal ni dos a la vez.
 * <p>
 * Con MySQL, antes de cada trabajo se reabre la conexión si está cerrada, o si tras un error de conexión o más de
 * {@link #IDLE_CHECK_NANOS} sin usarla {@code isValid} dice que no vale (como en Utilities). shortcut: una sola
 * conexión sin pool; subir a un pool si llega a hacer falta.
 */
public final class Database implements AutoCloseable {

    private final ExecutorService executor;
    /** Solo la toca el hilo de la base (y el cierre, cuando ese hilo ya terminó). */
    private volatile Connection connection;
    /** Reabre la conexión de MySQL; null en SQLite, que no se reconecta. */
    private final Reconnect reconnect;
    private final Logger log;
    /**
     * Espera de {@link #close} en cada una de sus dos fases (como mucho 10 s de apagado en total); las pruebas la
     * acortan.
     */
    long closeTimeoutMillis = 5_000;

    /** Plazo de lectura del socket de MySQL/MariaDB: sin él, una consulta a un servidor mudo cuelga el hilo. */
    static final int MYSQL_SOCKET_TIMEOUT_MS = 30_000;

    /** Inactividad tras la que se comprueba la conexión de MySQL antes de usarla. */
    static final long IDLE_CHECK_NANOS = 60_000_000_000L;
    /** Reloj de la inactividad; las pruebas lo cambian. */
    LongSupplier clock = System::nanoTime;
    private long lastUsed;
    /** El último trabajo falló por la conexión: el siguiente la comprueba antes de usarla. */
    private volatile boolean down;

    /** Abre otra conexión con la misma configuración. */
    @FunctionalInterface
    interface Reconnect {
        Connection open() throws SQLException;
    }

    Database(ExecutorService executor, Connection connection, Logger log, Reconnect reconnect) {
        this.executor = executor;
        this.connection = connection;
        this.log = log;
        this.reconnect = reconnect;
        this.lastUsed = clock.getAsLong();
    }

    /** ¿Falló el último trabajo por la conexión? */
    boolean down() {
        return down;
    }

    /**
     * URL JDBC de MariaDB/MySQL con {@code socketTimeout} y {@code allowPublicKeyRetrieval}: sin esta, MySQL 8 de
     * fábrica (usuarios con caching_sha2_password y el driver sin SSL) rechaza el primer inicio de sesión tras arrancar.
     */
    public static String mysqlUrl(String host, int port, String database) {
        return "jdbc:mariadb://" + host + ":" + port + "/" + database + "?socketTimeout=" + MYSQL_SOCKET_TIMEOUT_MS
                + "&connectTimeout=5000&allowPublicKeyRetrieval=true";
    }

    /** Abre, migra y devuelve la base. Bloquea: llamar al arrancar, antes de que haya jugadores. */
    public static Database open(Dialect dialect, String url, String user, String password, Logger log)
            throws SQLException {
        ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "RPGRoll-Traders-DB");
            t.setDaemon(true);
            return t;
        });
        try {
            Connection c = executor.submit(() -> connect(dialect, url, user, password, log)).get();
            return new Database(executor, c, log,
                    dialect == Dialect.MYSQL ? () -> DriverManager.getConnection(url, user, password) : null);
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

    private static Connection connect(Dialect dialect, String url, String user, String password, Logger log)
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
            if (dialect == Dialect.SQLITE) {
                try (Statement s = c.createStatement()) {
                    s.execute("PRAGMA busy_timeout = 5000");
                    s.execute("PRAGMA journal_mode = WAL");
                    s.execute("PRAGMA foreign_keys = ON");
                }
            }
            Path backups = dialect == Dialect.SQLITE
                    ? Path.of(url.substring("jdbc:sqlite:".length())).toAbsolutePath().resolveSibling("backups") : null;
            Migrations.run(c, dialect, backups, log);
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
                    if (isConnectionError(e, connection)) {
                        if (!down) {
                            log.warning("Se perdió la conexión con MySQL; se reabrirá en cuanto responda.");
                        }
                        down = true;
                    }
                    throw new CompletionException(e);
                }
            }, executor);
        } catch (RejectedExecutionException e) {
            return CompletableFuture.failedFuture(new SQLException("La base de datos ya está cerrada", e));
        }
    }

    /** Hilo de la base: la conexión lista para un trabajo. SQLite no cambia. */
    private Connection ready() throws SQLException {
        long now = clock.getAsLong();
        if (reconnect != null && (connection.isClosed()
                || (down || now - lastUsed > IDLE_CHECK_NANOS) && !connection.isValid(2))) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // ya estaba rota; lo que importa es la nueva
            }
            connection = reconnect.open(); // si lanza, el próximo trabajo reintenta
            log.info("Conexión con MySQL reabierta.");
        }
        down = false;
        lastUsed = now;
        return connection;
    }

    /** Errores que dejan en duda la conexión: la dejan cerrada, SQLState de clase 08 o excepciones de conexión. */
    static boolean isConnectionError(SQLException e, Connection c) {
        try {
            if (c.isClosed()) {
                return true;
            }
        } catch (SQLException broken) {
            return true;
        }
        return e instanceof SQLNonTransientConnectionException || e instanceof SQLTransientConnectionException
                || e.getSQLState() != null && e.getSQLState().startsWith("08");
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
                }, "RPGRoll-Traders-DB-close");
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
