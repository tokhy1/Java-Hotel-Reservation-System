package hotel.repository.jdbc;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Creates SQLite connections and initializes the shared database schema.
 *
 * <p>The database file defaults to {@code data/hotel.db}. Tests and tools can
 * override it with the {@code hotel.db.path} system property before the first
 * connection is requested.</p>
 *
 * <p>Each connection enables SQLite foreign-key enforcement and a short busy
 * timeout. Repositories own their statements and must close connections with
 * try-with-resources.</p>
 */
public final class DBConnection {

    private static final String DEFAULT_DATABASE_PATH = "data/hotel.db";
    private static final String DATABASE_PATH_PROPERTY = "hotel.db.path";
    private static final String SCHEMA_RESOURCE = "/sql/schema.sql";
    private static final String SCHEMA_FILE = "sql/schema.sql";

    private static String initializedPath;

    static {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private DBConnection() {
        // Utility class.
    }

    /**
     * Returns a new connection to the application database, initializing the
     * schema first when necessary.
     *
     * @return an open SQLite connection
     * @throws SQLException when the database cannot be opened or initialized
     */
    public static Connection getConnection() throws SQLException {
        ensureInitialized();

        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + resolveDatabasePath());
        try {
            setPragma(connection, "foreign_keys", "ON");
            setPragma(connection, "busy_timeout", "5000");
            return connection;
        } catch (SQLException exception) {
            connection.close();
            throw exception;
        }
    }

    /**
     * Forces schema initialization for the currently configured database path.
     *
     * @throws SQLException when the schema cannot be loaded or executed
     */
    public static void initialize() throws SQLException {
        ensureInitialized();
    }

    /**
     * Returns the absolute path of the configured database file.
     *
     * @return database file path
     */
    public static String getDatabasePath() {
        return Paths.get(resolveDatabasePath()).toAbsolutePath().toString();
    }

    private static synchronized void ensureInitialized() throws SQLException {
        String path = resolveDatabasePath();
        Path databaseFile = Paths.get(path).toAbsolutePath();

        if (path.equals(initializedPath) && Files.exists(databaseFile)) {
            return;
        }

        try {
            Path parent = databaseFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
        } catch (IOException exception) {
            throw new SQLException("Could not create the database directory.", exception);
        }

        executeSchema();

        initializedPath = path;
    }

    private static String resolveDatabasePath() {
        String value = System.getProperty(DATABASE_PATH_PROPERTY);
        if (value == null || value.isBlank()) {
            return DEFAULT_DATABASE_PATH;
        }
        return value.trim();
    }

    private static void executeSchema() throws SQLException {
        String script;
        try {
            script = readSchema();
        } catch (IOException exception) {
            throw new SQLException("Could not read " + SCHEMA_FILE + ".", exception);
        }

        try (Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + resolveDatabasePath());
             Statement statement = connection.createStatement()) {

            setPragma(connection, "foreign_keys", "ON");

            for (String sql : splitStatements(script)) {
                statement.execute(sql);
            }
        }
    }

    private static String readSchema() throws IOException {
        try (InputStream input = DBConnection.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (input != null) {
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
        }

        Path fallback = Paths.get(SCHEMA_FILE);
        if (Files.exists(fallback)) {
            return Files.readString(fallback, StandardCharsets.UTF_8);
        }

        throw new IOException("Schema not found on the classpath or at " + SCHEMA_FILE + ".");
    }

    private static String[] splitStatements(String script) {
        String withoutComments = script.replaceAll("(?m)--.*$", "");
        return java.util.Arrays.stream(withoutComments.split(";"))
                .map(String::trim)
                .filter(sql -> !sql.isEmpty())
                .toArray(String[]::new);
    }

    private static void setPragma(Connection connection, String name, String value)
            throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA " + name + " = " + value);
        }
    }
}
