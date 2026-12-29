package com.sack.rpgroll.common.storage;

import org.bukkit.configuration.ConfigurationSection;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLNonTransientConnectionException;
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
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
 * La base de datos de un módulo: SQLite o MySQL, con sus migraciones. Structures, Utilities y Traders llevan aún su copia.
 * <p>
 * Una conexión, un hilo («&lt;módulo&gt;-DB»): todo el trabajo pasa por {@link #submit} y nunca
 * corre en el hilo principal ni dos a la vez.
 * <p>
 * Con MySQL, antes de cada trabajo se reabre la conexión si está cerrada, o si tras un error de conexión o más de
 * {@link #IDLE_CHECK_NANOS} sin usarla {@code isValid} dice que no vale. shortcut: una sola
 * conexión sin pool; subir a un pool si llega a hacer falta.
 */
public final class Database implements AutoCloseable {

    private final ExecutorService executor;
    /** Solo la toca el hilo de la base (y el cierre, cuando ese hilo ya terminó). */
    private volatile Connection connection;
    /** Reabre la conexión de MySQL; null en SQLite, que no se reconecta. */
    private final Reconnect reconnect;
    private final Logger log;
    private final String name;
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

    Database(String name, ExecutorService executor, Connection connection, Logger log, Reconnect reconnect) {
        this.name = name;
        this.executor = executor;
        this.connection = connection;
        this.log = log;
        this.reconnect = reconnect;
        this.lastUsed = clock.getAsLong();
    }

    /** ¿Falló el último trabajo por la conexión? */
    public boolean down() {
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

    /**
     * La que dice un bloque {@code storage:} ({@code type}, {@code sqlite.file} y {@code mysql.host, port, database, user, password}).
     * Bloquea: llamar al arrancar, antes de que haya jugadores.
     *
     * @param folder  la carpeta del plugin
     * @param storage puede ser null: SQLite en data.db
     * @param driver  el cargador del plugin, que es quien trae el driver de MariaDB en sus {@code libraries:}
     * @param schema  un paso por versión; uno que ya salió no se edita, se añade otro
     */
    public static Database open(String name, Path folder, ConfigurationSection storage, ClassLoader driver, List<Schema.Step> schema, Logger log)
            throws SQLException {
        String type = storage == null ? "sqlite" : storage.getString("type", "sqlite").toLowerCase(Locale.ROOT);
        if (type.equals("mysql") || type.equals("mariadb")) {
            return open(name, Dialect.MYSQL, mysqlUrl(storage.getString("mysql.host", "localhost"), storage.getInt("mysql.port", 3306),
                    storage.getString("mysql.database", name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""))),
                    storage.getString("mysql.user", "root"), storage.getString("mysql.password", ""), driver, schema, log);
        }
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new SQLException("No se pudo crear " + folder, e);
        }
        String file = storage == null ? "data.db" : storage.getString("sqlite.file", "data.db");
        return open(name, Dialect.SQLITE, "jdbc:sqlite:" + folder.resolve(file).toAbsolutePath(), "", "", driver, schema, log);
    }

    static Database open(String name, Dialect dialect, String url, String user, String password, ClassLoader driver, List<Schema.Step> schema,
            Logger log) throws SQLException {
        ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, name + "-DB");
            t.setDaemon(true);
            return t;
        });
        try {
            Connection c = executor.submit(() -> {
                Connection first = connect(dialect, url, user, password, driver);
                try {
                    Schema.migrate(first, dialect, backups(dialect, url), schema, log);
                    return first;
                } catch (SQLException | RuntimeException e) {
                    first.close();
                    throw e;
                }
            }).get();
            return new Database(name, executor, c, log,
                    dialect == Dialect.MYSQL ? () -> connect(dialect, url, user, password, driver) : null);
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

    private static Path backups(Dialect dialect, String url) {
        return dialect == Dialect.SQLITE ? Path.of(url.substring("jdbc:sqlite:".length())).resolveSibling("backups") : null;
    }

    private static Connection connect(Dialect dialect, String url, String user, String password, ClassLoader driver) throws SQLException {
        if (dialect == Dialect.MYSQL) {
            return mariadb(driver).connect(url, login(user, password));
        }
        Connection c = DriverManager.getConnection(url);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA busy_timeout = 5000");
            s.execute("PRAGMA journal_mode = WAL");
            s.execute("PRAGMA foreign_keys = ON");
            return c;
        } catch (SQLException e) {
            c.close();
            throw e;
        }
    }

    /** DriverManager no deja a la Lib usar un driver que solo ve el cargador del plugin: se crea a mano. */
    private static Driver mariadb(ClassLoader driver) throws SQLException {
        try {
            return (Driver) Class.forName("org.mariadb.jdbc.Driver", true, driver).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new SQLException("Falta el driver de MariaDB", e);
        }
    }

    private static Properties login(String user, String password) {
        Properties login = new Properties();
        login.setProperty("user", user);
        login.setProperty("password", password);
        return login;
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
                }, name + "-DB-close");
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
