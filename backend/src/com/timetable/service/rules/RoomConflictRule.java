package com.timetable.service.rules;

import com.timetable.model.TimetableEntry;

/**
 * Detects classroom or lab double-booking conflicts.
 */
public class RoomConflictRule extends AbstractConflictRule {

    public RoomConflictRule() {
        super("ROOM", "HIGH");
    }

    @Override
    public boolean matches(TimetableEntry a, TimetableEntry b) {
        return same(a.getRoom(), b.getRoom());
    }

    @Override
    protected String buildDescription(TimetableEntry a, TimetableEntry b) {
        return a.getRoom() + " is double-booked for overlapping classes.";
    }
}
