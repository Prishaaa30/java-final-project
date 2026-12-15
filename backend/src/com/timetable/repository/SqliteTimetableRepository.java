package com.timetable.repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Embedded SQLite JDBC repository ({@code org.sqlite.JDBC}).
 */
public class SqliteTimetableRepository extends AbstractJdbcRepository {

    private final Path dbPath;
    private final String jdbcUrl;

    public SqliteTimetableRepository(Path dataDir) {
        try {
            Files.createDirectories(dataDir);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create data directory: " + dataDir, e);
        }
        this.dbPath = dataDir.resolve("timetable.db").toAbsolutePath().normalize();
        this.jdbcUrl = "jdbc:sqlite:" + this.dbPath;
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("SQLite JDBC driver not found on classpath.", e);
        }
        initializeSchema();
    }

    @Override
    protected Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA busy_timeout = 5000");
        }
        return conn;
    }

    @Override
    protected void initializeSchema() {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA journal_mode = WAL");
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS timetables (
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      teacher TEXT NOT NULL,
                      subject TEXT NOT NULL,
                      day_of_week TEXT NOT NULL,
                      start_time TEXT NOT NULL,
                      end_time TEXT NOT NULL,
                      room TEXT NOT NULL,
                      section TEXT NOT NULL,
                      course_type TEXT NOT NULL DEFAULT 'LECTURE',
                      notes TEXT DEFAULT '',
                      created_at TEXT DEFAULT CURRENT_TIMESTAMP,
                      updated_at TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_timetables_day ON timetables(day_of_week)");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_timetables_teacher ON timetables(teacher)");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_timetables_room ON timetables(room)");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_timetables_section ON timetables(section)");
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS conflict_statuses (
                      conflict_key TEXT PRIMARY KEY,
                      status TEXT NOT NULL,
                      resolution_note TEXT DEFAULT '',
                      updated_at TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS activity_logs (
                      id INTEGER PRIMARY KEY AUTOINCREMENT,
                      action TEXT NOT NULL,
                      details TEXT NOT NULL,
                      created_at TEXT DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize SQLite schema via JDBC.", e);
        }
    }

    @Override
    protected String getUpsertConflictSql() {
        return """
                INSERT INTO conflict_statuses (conflict_key, status, resolution_note, updated_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(conflict_key) DO UPDATE SET
                  status = excluded.status,
                  resolution_note = excluded.resolution_note,
                  updated_at = excluded.updated_at
                """;
    }

    @Override
    protected String getLocationLabel() {
        return dbPath.toString();
    }

    @Override
    public String getDatabaseEngineName() {
        return "SQLite";
    }
}
