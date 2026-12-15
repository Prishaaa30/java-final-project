package com.timetable.model;

import com.timetable.util.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Audit trail record for timetable and conflict actions.
 * Extends {@link BaseEntity} to inherit identity and timestamp encapsulation.
 */
public class ActivityLog extends BaseEntity {
    private final String action;
    private final String details;

    public ActivityLog(long id, String action, String details, String createdAt) {
        super(id, createdAt, createdAt);
        this.action = action;
        this.details = details;
    }

    @Override
    public String getEntityType() {
        return "ActivityLog";
    }

    @Override
    public String getSummary() {
        return action + ": " + details;
    }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", getId());
        map.put("action", action);
        map.put("details", details);
        map.put("createdAt", getCreatedAt());
        return map;
    }

    public static ActivityLog fromMap(Map<String, Object> map) {
        Long parsedId = JsonUtil.asLong(map.get("id"));
        return new ActivityLog(
                parsedId != null ? parsedId : 0L,
                JsonUtil.asString(map.get("action")),
                JsonUtil.asString(map.get("details")),
                JsonUtil.asString(map.get("createdAt"))
        );
    }

    public String getAction() { return action; }
    public String getDetails() { return details; }
}
