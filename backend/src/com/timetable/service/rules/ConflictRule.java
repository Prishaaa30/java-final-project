package com.timetable.service.rules;

import com.timetable.model.Conflict;
import com.timetable.model.ConflictStatusRecord;
import com.timetable.model.TimetableEntry;

import java.util.Map;

/**
 * Abstraction for scheduling conflict rules.
 * Concrete rule classes evaluate pairs of {@link TimetableEntry} objects polymorphically.
 */
public interface ConflictRule {

    String getType();

    String getSeverity();

    boolean matches(TimetableEntry a, TimetableEntry b);

    Conflict createConflict(
            int id,
            int overlapMinutes,
            TimetableEntry a,
            TimetableEntry b,
            Map<String, ConflictStatusRecord> savedStatuses
    );
}
