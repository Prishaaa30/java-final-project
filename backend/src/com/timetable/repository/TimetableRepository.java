package com.timetable.repository;

import java.nio.file.Path;

/**
 * Default concrete repository entry point kept for backwards compatibility.
 */
public class TimetableRepository extends SqliteTimetableRepository {

    public TimetableRepository(Path dataDir) {
        super(dataDir);
    }
}
