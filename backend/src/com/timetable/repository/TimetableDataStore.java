package com.timetable.repository;

import com.timetable.model.ConflictStatusRecord;
import com.timetable.model.TimetableEntry;

import java.util.List;
import java.util.Map;

/**
 * Persistence abstraction for timetable schedules, conflict resolutions, and activity logs.
 * Concrete JDBC implementations (MySQL and SQLite) are used polymorphically by {@code TimetableService}.
 */
public interface TimetableDataStore {

    List<TimetableEntry> findAllTimetables();

    TimetableEntry findTimetableById(long id);

    TimetableEntry insertTimetable(TimetableEntry input);

    void batchInsertTimetables(List<TimetableEntry> batch);

    TimetableEntry updateTimetableById(long id, TimetableEntry updated);

    boolean deleteTimetableById(long id);

    int deleteAllTimetables();

    List<TimetableEntry> filterTimetablesByField(String field, String value);

    int countTotalTimetables();

    int countDistinctField(String field);

    List<Map<String, Object>> countGroupedBy(String field, String alias);

    Map<String, ConflictStatusRecord> findAllConflictStatuses();

    void upsertConflictStatus(String key, String status, String resolutionNote);

    void deleteAllConflictStatuses();

    void logActivity(String action, String details);

    List<Map<String, Object>> findRecentActivity(int limit);

    Map<String, Object> getDatabaseMetadata();

    String getDatabaseEngineName();
}
