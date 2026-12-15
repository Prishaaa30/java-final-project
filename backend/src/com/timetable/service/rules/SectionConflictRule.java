package com.timetable.service.rules;

import com.timetable.model.TimetableEntry;

/**
 * Detects student section/batch scheduling clashes.
 */
public class SectionConflictRule extends AbstractConflictRule {

    public SectionConflictRule() {
        super("SECTION", "MEDIUM");
    }

    @Override
    public boolean matches(TimetableEntry a, TimetableEntry b) {
        return !blank(a.getSection()) && same(a.getSection(), b.getSection());
    }

    @Override
    protected String buildDescription(TimetableEntry a, TimetableEntry b) {
        return "Section " + a.getSection() + " has overlapping classes.";
    }
}
