package com.timetable.repository;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * JDBC repository backed by MySQL Server ({@code com.mysql.cj.jdbc.Driver}).
 */
public class MySqlTimetableRepository extends AbstractJdbcRepository {

    private final String host;
    private final int port;
    private final String database;
    private final String username;
    private final String password;
    private final boolean autoCreateDatabase;
    private final String jdbcUrl;

    public MySqlTimetableRepository(
            String host,
            int port,
            String database,
            String username,
            String password,
            boolean autoCreateDatabase
    ) {
        this.host = host;
        this.port = port;
        this.database = database;
        this.username = username;
        this.password = password == null ? "" : password;
        this.autoCreateDatabase = autoCreateDatabase;
        this.jdbcUrl = String.format(
                "jdbc:mysql://%s:%d/%s?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&connectTimeout=2500&socketTimeout=5000",
                host, port, database
        );
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("MySQL JDBC driver (com.mysql.cj.jdbc.Driver) not found on classpath.", e);
        }
        initializeSchema();
    }

    @Override
    protected Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, username, password);
    }

    @Override
    protected void initializeSchema() {
        if (autoCreateDatabase) {
            String serverUrl = String.format(
                    "jdbc:mysql://%s:%d/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&connectTimeout=2500&socketTimeout=5000",
                    host, port
            );
            try (Connection serverConn = DriverManager.getConnection(serverUrl, username, password);
                 Statement stmt = serverConn.createStatement()) {
                stmt.execute("CREATE DATABASE IF NOT EXISTS `" + database.replace("`", "") + "` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to connect to MySQL server at " + host + ":" + port, e);
            }
        }

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS timetables (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      teacher VARCHAR(120) NOT NULL,
                      subject VARCHAR(160) NOT NULL,
                      day_of_week VARCHAR(20) NOT NULL,
                      start_time VARCHAR(10) NOT NULL,
                      end_time VARCHAR(10) NOT NULL,
                      room VARCHAR(80) NOT NULL,
                      section VARCHAR(80) NOT NULL,
                      course_type VARCHAR(32) NOT NULL DEFAULT 'LECTURE',
                      notes TEXT,
                      created_at VARCHAR(64) NOT NULL,
                      updated_at VARCHAR(64) NOT NULL,
                      INDEX idx_timetables_day (day_of_week),
                      INDEX idx_timetables_teacher (teacher),
                      INDEX idx_timetables_room (room),
                      INDEX idx_timetables_section (section)
                    ) ENGINE=InnoDB
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS conflict_statuses (
                      conflict_key VARCHAR(120) PRIMARY KEY,
                      status VARCHAR(32) NOT NULL,
                      resolution_note TEXT,
                      updated_at VARCHAR(64) NOT NULL
                    ) ENGINE=InnoDB
                    """);
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS activity_logs (
                      id BIGINT AUTO_INCREMENT PRIMARY KEY,
                      action VARCHAR(64) NOT NULL,
                      details TEXT NOT NULL,
                      created_at VARCHAR(64) NOT NULL
                    ) ENGINE=InnoDB
                    """);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to initialize MySQL schema via JDBC.", e);
        }
    }

    @Override
    protected String getUpsertConflictSql() {
        return """
                INSERT INTO conflict_statuses (conflict_key, status, resolution_note, updated_at)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  status = VALUES(status),
                  resolution_note = VALUES(resolution_note),
                  updated_at = VALUES(updated_at)
                """;
    }

    @Override
    protected String getLocationLabel() {
        return String.format("mysql://%s:%d/%s", host, port, database);
    }

    @Override
    public String getDatabaseEngineName() {
        return "MySQL";
    }
}
