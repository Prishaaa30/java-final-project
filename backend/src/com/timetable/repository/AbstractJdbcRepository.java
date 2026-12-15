package com.timetable.repository;

import com.timetable.model.ConflictStatusRecord;
import com.timetable.model.TimetableEntry;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Abstract JDBC repository implementing shared SQL operations over {@link Connection},
 * {@link PreparedStatement}, and {@link ResultSet}.
 * Subclasses provide database-specific connection, schema DDL, and UPSERT syntax.
 */
public abstract class AbstractJdbcRepository implements TimetableDataStore {

    private static final Map<String, String> FILTER_COLUMNS = Map.of(
            "teacher", "teacher",
            "subject", "subject",
            "room", "room",
            "section", "section",
            "day", "day_of_week"
    );

    private static final Map<String, String> DISTINCT_COLUMNS = Map.of(
            "subject", "subject",
            "teacher", "teacher",
            "room", "room",
            "section", "section"
    );

    private static final Map<String, String> GROUP_COLUMNS = Map.of(
            "day_of_week", "day_of_week",
            "teacher", "teacher",
            "room", "room",
            "course_type", "course_type"
    );

    private static final String SELECT_ALL_SQL = """
            SELECT id, teacher, subject, day_of_week, start_time, end_time,
                   room, section, course_type, notes, created_at, updated_at
            FROM timetables
            ORDER BY CASE day_of_week
              WHEN 'Monday' THEN 1
              WHEN 'Tuesday' THEN 2
              WHEN 'Wednesday' THEN 3
              WHEN 'Thursday' THEN 4
              WHEN 'Friday' THEN 5
              WHEN 'Saturday' THEN 6
              ELSE 7
            END, start_time, id
            """;

    private static final String INSERT_SQL = """
            INSERT INTO timetables
              (teacher, subject, day_of_week, start_time, end_time, room, section, course_type, notes, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    protected abstract Connection getConnection() throws SQLException;

    protected abstract void initializeSchema();

    protected abstract String getUpsertConflictSql();

    protected abstract String getLocationLabel();

    protected static String normalizeCourseType(String courseType) {
        if (courseType == null || courseType.trim().isEmpty()) {
            return "LECTURE";
        }
        return courseType.trim().toUpperCase(Locale.ROOT);
    }

    protected static TimetableEntry mapEntry(ResultSet rs) throws SQLException {
        String notes = rs.getString("notes");
        return new TimetableEntry(
                rs.getLong("id"),
                rs.getString("teacher"),
                rs.getString("subject"),
                rs.getString("day_of_week"),
                rs.getString("start_time"),
                rs.getString("end_time"),
                rs.getString("room"),
                rs.getString("section"),
                rs.getString("course_type"),
                notes == null ? "" : notes,
                rs.getString("created_at"),
                rs.getString("updated_at")
        );
    }

    protected static void bindInsertParams(PreparedStatement ps, TimetableEntry entry, String now) throws SQLException {
        ps.setString(1, entry.getTeacher().trim());
        ps.setString(2, entry.getSubject().trim());
        ps.setString(3, entry.getDay().trim());
        ps.setString(4, entry.getStartTime().trim());
        ps.setString(5, entry.getEndTime().trim());
        ps.setString(6, entry.getRoom().trim());
        ps.setString(7, entry.getSection().trim());
        ps.setString(8, normalizeCourseType(entry.getCourseType()));
        ps.setString(9, entry.getNotes() == null ? "" : entry.getNotes().trim());
        ps.setString(10, now);
        ps.setString(11, now);
    }

    @Override
    public synchronized List<TimetableEntry> findAllTimetables() {
        List<TimetableEntry> result = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapEntry(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to fetch timetables from " + getDatabaseEngineName(), e);
        }
    }

    @Override
    public synchronized TimetableEntry findTimetableById(long id) {
        String sql = """
                SELECT id, teacher, subject, day_of_week, start_time, end_time,
                       room, section, course_type, notes, created_at, updated_at
                FROM timetables WHERE id = ?
                """;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapEntry(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to fetch timetable #" + id, e);
        }
    }

    @Override
    public synchronized TimetableEntry insertTimetable(TimetableEntry input) {
        String now = Instant.now().toString();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindInsertParams(ps, input, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return findTimetableById(keys.getLong(1));
                }
            }
            throw new IllegalStateException("Failed to retrieve generated timetable ID.");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to insert timetable entry.", e);
        }
    }

    @Override
    public synchronized void batchInsertTimetables(List<TimetableEntry> batch) {
        String now = Instant.now().toString();
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
                for (TimetableEntry input : batch) {
                    bindInsertParams(ps, input, now);
                    ps.addBatch();
                }
                ps.executeBatch();
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to batch insert timetables.", e);
        }
    }

    @Override
    public synchronized TimetableEntry updateTimetableById(long id, TimetableEntry updated) {
        String now = Instant.now().toString();
        String sql = """
                UPDATE timetables
                SET teacher = ?, subject = ?, day_of_week = ?, start_time = ?,
                    end_time = ?, room = ?, section = ?, course_type = ?, notes = ?, updated_at = ?
                WHERE id = ?
                """;
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, updated.getTeacher().trim());
            ps.setString(2, updated.getSubject().trim());
            ps.setString(3, updated.getDay().trim());
            ps.setString(4, updated.getStartTime().trim());
            ps.setString(5, updated.getEndTime().trim());
            ps.setString(6, updated.getRoom().trim());
            ps.setString(7, updated.getSection().trim());
            ps.setString(8, normalizeCourseType(updated.getCourseType()));
            ps.setString(9, updated.getNotes() == null ? "" : updated.getNotes().trim());
            ps.setString(10, now);
            ps.setLong(11, id);
            int changes = ps.executeUpdate();
            if (changes == 0) {
                return null;
            }
            return findTimetableById(id);
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update timetable #" + id, e);
        }
    }

    @Override
    public synchronized boolean deleteTimetableById(long id) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM timetables WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to delete timetable #" + id, e);
        }
    }

    @Override
    public synchronized int deleteAllTimetables() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            return stmt.executeUpdate("DELETE FROM timetables");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to clear timetables.", e);
        }
    }

    @Override
    public synchronized List<TimetableEntry> filterTimetablesByField(String field, String value) {
        String column = FILTER_COLUMNS.get(field);
        if (column == null) {
            throw new IllegalArgumentException("Unsupported filter field: " + field);
        }
        String sql = """
                SELECT id, teacher, subject, day_of_week, start_time, end_time,
                       room, section, course_type, notes, created_at, updated_at
                FROM timetables
                WHERE LOWER(%s) = LOWER(?)
                ORDER BY day_of_week, start_time
                """.formatted(column);
        List<TimetableEntry> result = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, value == null ? "" : value.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapEntry(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to filter timetables by " + field, e);
        }
    }

    @Override
    public synchronized int countTotalTimetables() {
        return queryCount("SELECT COUNT(*) FROM timetables");
    }

    @Override
    public synchronized int countDistinctField(String field) {
        String column = DISTINCT_COLUMNS.get(field);
        if (column == null) {
            throw new IllegalArgumentException("Unsupported count field: " + field);
        }
        String sql = "SELECT COUNT(DISTINCT LOWER(TRIM(%s))) FROM timetables WHERE TRIM(%s) <> ''"
                .formatted(column, column);
        return queryCount(sql);
    }

    @Override
    public synchronized List<Map<String, Object>> countGroupedBy(String field, String alias) {
        String column = GROUP_COLUMNS.get(field);
        if (column == null) {
            throw new IllegalArgumentException("Unsupported group column: " + field);
        }
        String sql = """
                SELECT %s AS label, COUNT(*) AS total
                FROM timetables
                GROUP BY %s
                ORDER BY total DESC, label ASC
                """.formatted(column, column);
        List<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put(alias, rs.getString("label"));
                row.put("count", rs.getInt("total"));
                result.add(row);
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to group timetables by " + field, e);
        }
    }

    @Override
    public synchronized Map<String, ConflictStatusRecord> findAllConflictStatuses() {
        Map<String, ConflictStatusRecord> map = new LinkedHashMap<>();
        String sql = "SELECT conflict_key, status, resolution_note, updated_at FROM conflict_statuses";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String key = rs.getString("conflict_key");
                String note = rs.getString("resolution_note");
                map.put(key, new ConflictStatusRecord(
                        key,
                        rs.getString("status"),
                        note == null ? "" : note,
                        rs.getString("updated_at")
                ));
            }
            return map;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to load conflict statuses.", e);
        }
    }

    @Override
    public synchronized void upsertConflictStatus(String key, String status, String resolutionNote) {
        String now = Instant.now().toString();
        String note = resolutionNote == null ? "" : resolutionNote.trim();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(getUpsertConflictSql())) {
            ps.setString(1, key);
            ps.setString(2, status);
            ps.setString(3, note);
            ps.setString(4, now);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to update conflict status.", e);
        }
    }

    @Override
    public synchronized void deleteAllConflictStatuses() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("DELETE FROM conflict_statuses");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to clear conflict statuses.", e);
        }
    }

    @Override
    public synchronized void logActivity(String action, String details) {
        String sql = "INSERT INTO activity_logs (action, details, created_at) VALUES (?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, action);
            ps.setString(2, details);
            ps.setString(3, Instant.now().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to write activity log.", e);
        }
    }

    @Override
    public synchronized List<Map<String, Object>> findRecentActivity(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        String sql = "SELECT id, action, details, created_at FROM activity_logs ORDER BY created_at DESC, id DESC LIMIT ?";
        List<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, safeLimit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", rs.getLong("id"));
                    row.put("action", rs.getString("action"));
                    row.put("details", rs.getString("details"));
                    row.put("createdAt", rs.getString("created_at"));
                    result.add(row);
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to read activity logs.", e);
        }
    }

    @Override
    public synchronized Map<String, Object> getDatabaseMetadata() {
        try (Connection conn = getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            Map<String, Object> info = new LinkedHashMap<>();
            info.put("connected", true);
            info.put("engine", getDatabaseEngineName());
            info.put("databaseProduct", meta.getDatabaseProductName() + " (JDBC)");
            info.put("databaseVersion", meta.getDatabaseProductVersion());
            info.put("driverName", meta.getDriverName());
            info.put("driverVersion", meta.getDriverVersion());
            info.put("dbLocation", getLocationLabel());
            info.put("timetableRows", countTotalTimetables());
            info.put("conflictStatusRows", queryCount("SELECT COUNT(*) FROM conflict_statuses"));
            info.put("activityLogRows", queryCount("SELECT COUNT(*) FROM activity_logs"));
            return info;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to read JDBC metadata.", e);
        }
    }

    protected int queryCount(String sql) {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to execute count query.", e);
        }
    }
}
