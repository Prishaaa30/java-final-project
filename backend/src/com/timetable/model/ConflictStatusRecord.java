package com.timetable.model;

import com.timetable.util.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Persisted resolution state for a specific conflict key.
 */
public class ConflictStatusRecord {
    private final String key;
    private final String status;
    private final String note;
    private final String updatedAt;

    public ConflictStatusRecord(String key, String status, String note, String updatedAt) {
        this.key = key;
        this.status = status;
        this.note = note == null ? "" : note;
        this.updatedAt = updatedAt;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("key", key);
        map.put("status", status);
        map.put("note", note);
        map.put("updatedAt", updatedAt);
        return map;
    }

    public static ConflictStatusRecord fromMap(Map<String, Object> map) {
        return new ConflictStatusRecord(
                JsonUtil.asString(map.get("key")),
                JsonUtil.asString(map.get("status")),
                JsonUtil.asString(map.get("note")),
                JsonUtil.asString(map.get("updatedAt"))
        );
    }

    public String getKey() { return key; }
    public String getStatus() { return status; }
    public String getNote() { return note; }
    public String getUpdatedAt() { return updatedAt; }
}
