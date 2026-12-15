package com.timetable.service.rules;

import com.timetable.model.TimetableEntry;

/**
 * Detects exact duplicate timetable entries.
 */
public class DuplicateConflictRule extends AbstractConflictRule {

    public DuplicateConflictRule() {
        super("DUPLICATE", "HIGH");
    }

    @Override
    public boolean matches(TimetableEntry a, TimetableEntry b) {
        return same(a.getSubject(), b.getSubject())
                && same(a.getTeacher(), b.getTeacher())
                && same(a.getRoom(), b.getRoom())
                && same(a.getSection(), b.getSection())
                && same(a.getStartTime(), b.getStartTime())
                && same(a.getEndTime(), b.getEndTime());
    }

    @Override
    protected String buildDescription(TimetableEntry a, TimetableEntry b) {
        return "Duplicate timetable entry for " + a.getSubject();
    }
}
