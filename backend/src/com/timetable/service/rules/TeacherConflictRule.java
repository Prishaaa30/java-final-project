package com.timetable.service.rules;

import com.timetable.model.TimetableEntry;

/**
 * Detects faculty double-booking conflicts across overlapping time slots.
 */
public class TeacherConflictRule extends AbstractConflictRule {

    public TeacherConflictRule() {
        super("TEACHER", "HIGH");
    }

    @Override
    public boolean matches(TimetableEntry a, TimetableEntry b) {
        return same(a.getTeacher(), b.getTeacher());
    }

    @Override
    protected String buildDescription(TimetableEntry a, TimetableEntry b) {
        return a.getTeacher() + " has overlapping classes: " + a.getSubject() + " and " + b.getSubject();
    }
}
