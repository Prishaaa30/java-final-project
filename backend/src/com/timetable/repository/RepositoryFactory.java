package com.timetable.repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/**
 * Factory creating the active {@link TimetableDataStore} (MySQL or SQLite via JDBC).
 * Configuration can be supplied via {@code backend/db.properties} or environment variables.
 */
public final class RepositoryFactory {

    private RepositoryFactory() {
    }

    public static TimetableDataStore create(Path dataDir) {
        Properties props = loadProperties(dataDir);
        String mode = readSetting(props, "DB_MODE", "db.mode", "auto").toLowerCase(Locale.ROOT);
        String host = readSetting(props, "MYSQL_HOST", "mysql.host", "localhost");
        int port = parseInt(readSetting(props, "MYSQL_PORT", "mysql.port", "3306"), 3306);
        String database = readSetting(props, "MYSQL_DB", "mysql.database", "timetable_db");
        String user = readSetting(props, "MYSQL_USER", "mysql.username", "root");
        String password = readSetting(props, "MYSQL_PASSWORD", "mysql.password", "");
        boolean autoCreate = Boolean.parseBoolean(
                readSetting(props, "MYSQL_AUTO_CREATE", "mysql.autoCreateDatabase", "true")
        );

        if ("sqlite".equals(mode)) {
            System.out.println("[JDBC] Using SQLite database (" + dataDir.resolve("timetable.db") + ")");
            return new SqliteTimetableRepository(dataDir);
        }

        if ("mysql".equals(mode)) {
            System.out.println("[JDBC] Connecting strictly to MySQL at " + host + ":" + port + "/" + database);
            return new MySqlTimetableRepository(host, port, database, user, password, autoCreate);
        }

        try {
            MySqlTimetableRepository mysqlRepo = new MySqlTimetableRepository(
                    host, port, database, user, password, autoCreate
            );
            System.out.println("[JDBC] Connected to MySQL database at " + host + ":" + port + "/" + database);
            return mysqlRepo;
        } catch (RuntimeException ex) {
            System.out.println("[JDBC] MySQL not reachable (" + ex.getMessage() + "). Falling back to embedded SQLite.");
            return new SqliteTimetableRepository(dataDir);
        }
    }

    private static Properties loadProperties(Path dataDir) {
        Properties props = new Properties();
        Path[] candidates = {
                dataDir.getParent() != null ? dataDir.getParent().resolve("db.properties") : dataDir.resolve("db.properties"),
                Path.of("db.properties"),
                Path.of("backend", "db.properties")
        };
        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                try (InputStream is = Files.newInputStream(candidate)) {
                    props.load(is);
                    break;
                } catch (IOException ignored) {
                    // Use defaults if unreadable
                }
            }
        }
        return props;
    }

    private static String readSetting(Properties props, String envKey, String propKey, String fallback) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        String propVal = props.getProperty(propKey);
        if (propVal != null && !propVal.isBlank()) {
            return propVal.trim();
        }
        return fallback;
    }

    private static int parseInt(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
