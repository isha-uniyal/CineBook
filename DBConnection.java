package database;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * DBConnection provides a centralized database connection factory.
 * Loads database configuration from an external 'db.properties' file
 * to avoid hardcoding credentials in the Java source code.
 */
public class DBConnection {
    private static final String CONFIG_FILE = "db.properties";
    private static final Properties properties = new Properties();

    private static String dbUrl;
    private static String dbUser;
    private static String dbPassword;

    static {
        loadConfiguration();
    }

    private DBConnection() {
        // Prevent direct instantiation
    }

    /**
     * Loads database credentials from db.properties or falls back to system properties/environment.
     */
    private static void loadConfiguration() {
        // Try loading from project root, working directory, parent directory, or classpath
        File file = new File(CONFIG_FILE);
        if (!file.exists()) {
            File parentFile = new File("..", CONFIG_FILE);
            if (parentFile.exists()) {
                file = parentFile;
            }
        }

        if (file.exists()) {
            try (InputStream input = new FileInputStream(file)) {
                properties.load(input);
            } catch (IOException e) {
                System.err.println("[DBConnection] Warning: Could not read " + CONFIG_FILE + ": " + e.getMessage());
            }
        } else {
            // Try loading from classpath
            try (InputStream input = DBConnection.class.getClassLoader().getResourceAsStream(CONFIG_FILE)) {
                if (input != null) {
                    properties.load(input);
                }
            } catch (IOException e) {
                System.err.println("[DBConnection] Warning: Could not read classpath " + CONFIG_FILE + ": " + e.getMessage());
            }
        }

        String rawUrl = properties.getProperty("db.url", System.getProperty("db.url", System.getenv("CINEBOOK_DB_URL")));
        String rawUser = properties.getProperty("db.user", System.getProperty("db.user", System.getenv("CINEBOOK_DB_USER")));
        String rawPassword = properties.getProperty("db.password", System.getProperty("db.password", System.getenv("CINEBOOK_DB_PASS")));

        dbUrl = (rawUrl != null) ? rawUrl.trim() : null;
        dbUser = (rawUser != null) ? rawUser.trim() : null;
        dbPassword = (rawPassword != null) ? rawPassword : "";

        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            System.err.println("[DBConnection] MySQL JDBC Driver not found: " + e.getMessage());
        }
    }

    /**
     * Obtains a new database connection.
     */
    public static Connection getConnection() throws SQLException {
        if (dbUrl == null || dbUrl.isEmpty() || dbUser == null || dbUser.isEmpty()) {
            throw new SQLException("Database credentials not configured. Please check " + CONFIG_FILE);
        }
        return DriverManager.getConnection(dbUrl, dbUser, dbPassword);
    }

    /**
     * Diagnostic check for database connectivity.
     */
    public static boolean testConnection() {
        if (dbUrl == null || dbUrl.isEmpty() || dbUser == null || dbUser.isEmpty()) {
            return false;
        }
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed() && conn.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }
}
