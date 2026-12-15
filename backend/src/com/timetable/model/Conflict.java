package com.timetable.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Represents a detected scheduling conflict between two timetable entries.
 */
public class Conflict {
    private final int id;
    private final String key;
    private final String type;
    private final String severity;
    private final int overlapMinutes;
    private final TimetableEntry entry1;
    private final TimetableEntry entry2;
    private final String description;
    private final String status;
    private final String resolutionNote;

    public Conflict(
            int id,
            String key,
            String type,
            String severity,
            int overlapMinutes,
            TimetableEntry entry1,
            TimetableEntry entry2,
            String description,
            String status,
            String resolutionNote
    ) {
        this.id = id;
        this.key = key;
        this.type = type;
        this.severity = severity;
        this.overlapMinutes = overlapMinutes;
        this.entry1 = entry1;
        this.entry2 = entry2;
        this.description = description;
        this.status = status;
        this.resolutionNote = resolutionNote == null ? "" : resolutionNote;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("key", key);
        map.put("type", type);
        map.put("severity", severity);
        map.put("overlapMinutes", overlapMinutes);
        map.put("entry1", entry1.toMap());
        map.put("entry2", entry2.toMap());
        map.put("description", description);
        map.put("status", status);
        map.put("resolutionNote", resolutionNote);
        return map;
    }

    public int getId() { return id; }
    public String getKey() { return key; }
    public String getType() { return type; }
    public String getSeverity() { return severity; }
    public int getOverlapMinutes() { return overlapMinutes; }
    public TimetableEntry getEntry1() { return entry1; }
    public TimetableEntry getEntry2() { return entry2; }
    public String getDescription() { return description; }
    public String getStatus() { return status; }
    public String getResolutionNote() { return resolutionNote; }
}
