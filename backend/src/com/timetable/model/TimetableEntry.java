package com.timetable.model;

import com.timetable.util.JsonUtil;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Represents a single scheduled class entry in the timetable.
 * Demonstrates Inheritance (extends BaseEntity), Encapsulation, and Polymorphism.
 */
public class TimetableEntry extends BaseEntity {
    private String teacher;
    private String subject;
    private String day;
    private String startTime;
    private String endTime;
    private String room;
    private String section;
    private String courseType;
    private String notes;

    public TimetableEntry() {
        super();
    }

    public TimetableEntry(
            long id,
            String teacher,
            String subject,
            String day,
            String startTime,
            String endTime,
            String room,
            String section,
            String courseType,
            String notes,
            String createdAt,
            String updatedAt
    ) {
        super(id, createdAt, updatedAt);
        this.teacher = teacher;
        this.subject = subject;
        this.day = day;
        this.startTime = startTime;
        this.endTime = endTime;
        this.room = room;
        this.section = section;
        this.courseType = courseType;
        this.notes = notes == null ? "" : notes;
    }

    public TimetableEntry copy() {
        return new TimetableEntry(
                getId(), teacher, subject, day, startTime, endTime,
                room, section, courseType, notes, getCreatedAt(), getUpdatedAt()
        );
    }

    @Override
    public String getEntityType() {
        return "TimetableEntry";
    }

    @Override
    public String getSummary() {
        return String.format("%s (%s) - %s %s-%s in %s",
                subject, section, day, startTime, endTime, room);
    }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", getId());
        map.put("teacher", teacher);
        map.put("subject", subject);
        map.put("day", day);
        map.put("startTime", startTime);
        map.put("endTime", endTime);
        map.put("room", room);
        map.put("section", section);
        map.put("courseType", courseType);
        map.put("notes", notes == null ? "" : notes);
        map.put("createdAt", getCreatedAt());
        map.put("updatedAt", getUpdatedAt());
        return map;
    }

    public static TimetableEntry fromMap(Map<String, Object> map) {
        TimetableEntry entry = new TimetableEntry();
        Long parsedId = JsonUtil.asLong(map.get("id"));
        entry.setId(parsedId != null ? parsedId : 0L);
        entry.setTeacher(JsonUtil.asString(map.get("teacher")));
        entry.setSubject(JsonUtil.asString(map.get("subject")));
        entry.setDay(JsonUtil.asString(map.get("day")));
        entry.setStartTime(JsonUtil.asString(map.get("startTime")));
        entry.setEndTime(JsonUtil.asString(map.get("endTime")));
        entry.setRoom(JsonUtil.asString(map.get("room")));
        entry.setSection(JsonUtil.asString(map.get("section")));
        entry.setCourseType(JsonUtil.asString(map.get("courseType")));
        String notesVal = JsonUtil.asString(map.get("notes"));
        entry.setNotes(notesVal == null ? "" : notesVal);
        entry.setCreatedAt(JsonUtil.asString(map.get("createdAt")));
        entry.setUpdatedAt(JsonUtil.asString(map.get("updatedAt")));
        return entry;
    }

    public String getTeacher() { return teacher; }
    public void setTeacher(String teacher) { this.teacher = teacher; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getDay() { return day; }
    public void setDay(String day) { this.day = day; }

    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime; }

    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime; }

    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }

    public String getSection() { return section; }
    public void setSection(String section) { this.section = section; }

    public String getCourseType() { return courseType; }
    public void setCourseType(String courseType) { this.courseType = courseType; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes; }
}
