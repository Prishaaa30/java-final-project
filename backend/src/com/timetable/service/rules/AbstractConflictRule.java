package com.timetable.service.rules;

import com.timetable.model.Conflict;
import com.timetable.model.ConflictStatusRecord;
import com.timetable.model.TimetableEntry;

import java.util.Map;

/**
 * Abstract base implementation of {@link ConflictRule} holding shared helper logic.
 */
public abstract class AbstractConflictRule implements ConflictRule {

    private final String type;
    private final String severity;

    protected AbstractConflictRule(String type, String severity) {
        this.type = type;
        this.severity = severity;
    }

    @Override
    public String getType() {
        return type;
    }

    @Override
    public String getSeverity() {
        return severity;
    }

    protected static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    protected static boolean same(String a, String b) {
        return a != null && b != null && a.trim().equalsIgnoreCase(b.trim());
    }

    protected abstract String buildDescription(TimetableEntry a, TimetableEntry b);

    @Override
    public Conflict createConflict(
            int id,
            int overlapMinutes,
            TimetableEntry a,
            TimetableEntry b,
            Map<String, ConflictStatusRecord> savedStatuses
    ) {
        long minId = Math.min(a.getId(), b.getId());
        long maxId = Math.max(a.getId(), b.getId());
        String key = type + "-" + minId + "-" + maxId;
        ConflictStatusRecord resolution = savedStatuses.get(key);
        String status = resolution != null ? resolution.getStatus() : "UNRESOLVED";
        String note = resolution != null ? resolution.getNote() : "";
        return new Conflict(
                id,
                key,
                type,
                severity,
                overlapMinutes,
                a,
                b,
                buildDescription(a, b),
                status,
                note
        );
    }
}
