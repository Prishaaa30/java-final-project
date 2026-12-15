package com.timetable.service;

import com.timetable.dsa.ScheduleAlgorithms;
import com.timetable.model.Conflict;
import com.timetable.model.ConflictStatusRecord;
import com.timetable.model.TimetableEntry;
import com.timetable.model.ValidationException;
import com.timetable.repository.TimetableDataStore;
import com.timetable.service.rules.ConflictRule;
import com.timetable.service.rules.DuplicateConflictRule;
import com.timetable.service.rules.RoomConflictRule;
import com.timetable.service.rules.SectionConflictRule;
import com.timetable.service.rules.TeacherConflictRule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Core business logic for timetable CRUD, validation, polymorphic conflict detection,
 * DSA-powered sorting/searching, and slot suggestions.
 */
public class TimetableService {

    private static final List<String> DAYS = List.of(
            "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    );
    private static final Set<String> VALID_COURSE_TYPES = Set.of(
            "LECTURE", "LAB", "TUTORIAL", "SEMINAR"
    );
    private static final Pattern TIME_PATTERN = Pattern.compile("^([01]\\d|2[0-3]):([0-5]\\d)$");

    private final TimetableDataStore repo;
    private final ConflictRule duplicateRule;
    private final List<ConflictRule> conflictRules;

    public TimetableService(TimetableDataStore repo) {
        this.repo = repo;
        this.duplicateRule = new DuplicateConflictRule();
        this.conflictRules = List.of(
                new TeacherConflictRule(),
                new RoomConflictRule(),
                new SectionConflictRule()
        );
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static boolean same(String a, String b) {
        return a != null && b != null
                && a.trim().equalsIgnoreCase(b.trim());
    }

    private static Integer parseTimeMinutes(String value) {
        if (value == null) return null;
        Matcher m = TIME_PATTERN.matcher(value.trim());
        if (!m.matches()) return null;
        return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
    }

    private static String formatMinutes(int total) {
        return String.format("%02d:%02d", total / 60, total % 60);
    }

    private static void validateEntry(TimetableEntry entry) {
        if (entry == null
                || blank(entry.getTeacher())
                || blank(entry.getSubject())
                || blank(entry.getDay())
                || blank(entry.getStartTime())
                || blank(entry.getEndTime())
                || blank(entry.getRoom())
                || blank(entry.getSection())) {
            throw new ValidationException("Please fill in all fields.");
        }

        String matchedDay = null;
        for (String d : DAYS) {
            if (d.equalsIgnoreCase(entry.getDay().trim())) {
                matchedDay = d;
                break;
            }
        }
        if (matchedDay == null) {
            throw new ValidationException("Day must be between Monday and Saturday.");
        }
        entry.setDay(matchedDay);

        if (!blank(entry.getCourseType())
                && !VALID_COURSE_TYPES.contains(entry.getCourseType().trim().toUpperCase(Locale.ROOT))) {
            throw new ValidationException("Course type must be LECTURE, LAB, TUTORIAL, or SEMINAR.");
        }

        Integer start = parseTimeMinutes(entry.getStartTime());
        Integer end = parseTimeMinutes(entry.getEndTime());
        if (start == null || end == null) {
            throw new ValidationException("Please enter a valid start and end time (HH:mm).");
        }
        if (end <= start) {
            throw new ValidationException("End time must be later than start time.");
        }
    }

    private static boolean overlap(TimetableEntry a, TimetableEntry b) {
        int startA = parseTimeMinutes(a.getStartTime());
        int endA = parseTimeMinutes(a.getEndTime());
        int startB = parseTimeMinutes(b.getStartTime());
        int endB = parseTimeMinutes(b.getEndTime());
        return startA < endB && startB < endA;
    }

    private static int overlapMinutes(TimetableEntry a, TimetableEntry b) {
        int startA = parseTimeMinutes(a.getStartTime());
        int endA = parseTimeMinutes(a.getEndTime());
        int startB = parseTimeMinutes(b.getStartTime());
        int endB = parseTimeMinutes(b.getEndTime());
        int overlapStart = Math.max(startA, startB);
        int overlapEnd = Math.min(endA, endB);
        return Math.max(0, overlapEnd - overlapStart);
    }

    private static boolean isSlotFree(
            List<TimetableEntry> others,
            TimetableEntry target,
            String day,
            int startMins,
            int endMins,
            String room
    ) {
        for (TimetableEntry o : others) {
            if (!same(o.getDay(), day)) continue;
            int oStart = parseTimeMinutes(o.getStartTime());
            int oEnd = parseTimeMinutes(o.getEndTime());
            if (!(startMins < oEnd && oStart < endMins)) continue;
            if (same(o.getTeacher(), target.getTeacher())
                    || same(o.getRoom(), room)
                    || same(o.getSection(), target.getSection())) {
                return false;
            }
        }
        return true;
    }

    private static String csvEscape(Object value) {
        if (value == null) return "\"\"";
        return "\"" + String.valueOf(value).replace("\"", "\"\"") + "\"";
    }

    public List<TimetableEntry> getAllTimetables() {
        return repo.findAllTimetables();
    }

    /**
     * Searches entries using linear search and sorts results via Merge Sort.
     */
    public List<TimetableEntry> searchAndSort(String query, String sortBy, String order) {
        ArrayList<TimetableEntry> filtered = ScheduleAlgorithms.linearSearch(repo.findAllTimetables(), query);
        boolean descending = "desc".equalsIgnoreCase(order);
        Comparator<TimetableEntry> comparator = ScheduleAlgorithms.entryComparator(sortBy, descending);
        return ScheduleAlgorithms.mergeSortEntries(filtered, comparator);
    }

    /**
     * Looks up a timetable entry by ID using Binary Search over sorted entries.
     */
    public TimetableEntry findByIdBinarySearch(long id) {
        return ScheduleAlgorithms.binarySearchById(repo.findAllTimetables(), id);
    }

    /**
     * Looks up all entries starting at a specific time (HH:mm) using Binary Search.
     */
    public List<TimetableEntry> findByStartTimeBinarySearch(String startTime) {
        return ScheduleAlgorithms.binarySearchByStartTime(repo.findAllTimetables(), startTime);
    }

    public synchronized TimetableEntry addTimetable(TimetableEntry entry) {
        validateEntry(entry);
        TimetableEntry saved = repo.insertTimetable(entry);
        repo.logActivity(
                "ENTRY_CREATED",
                String.format("Added %s (%s) with %s on %s %s-%s in %s",
                        saved.getSubject(), saved.getSection(), saved.getTeacher(),
                        saved.getDay(), saved.getStartTime(), saved.getEndTime(), saved.getRoom())
        );
        return saved;
    }

    public synchronized TimetableEntry updateTimetable(long id, TimetableEntry updated) {
        validateEntry(updated);
        TimetableEntry saved = repo.updateTimetableById(id, updated);
        if (saved == null) {
            throw new ValidationException("Timetable entry not found.");
        }
        repo.logActivity(
                "ENTRY_UPDATED",
                String.format("Updated #%d: %s (%s) on %s %s-%s in %s",
                        id, saved.getSubject(), saved.getSection(),
                        saved.getDay(), saved.getStartTime(), saved.getEndTime(), saved.getRoom())
        );
        return saved;
    }

    public synchronized boolean deleteTimetable(long id) {
        TimetableEntry existing = repo.findTimetableById(id);
        if (existing == null) return false;
        boolean deleted = repo.deleteTimetableById(id);
        if (deleted) {
            repo.logActivity(
                    "ENTRY_DELETED",
                    String.format("Deleted %s (%s) on %s %s-%s",
                            existing.getSubject(), existing.getSection(),
                            existing.getDay(), existing.getStartTime(), existing.getEndTime())
            );
        }
        return deleted;
    }

    public synchronized int clearAll() {
        int removed = repo.deleteAllTimetables();
        repo.deleteAllConflictStatuses();
        repo.logActivity("DATABASE_CLEARED", "Cleared " + removed + " timetable entries and conflict records");
        return removed;
    }

    public synchronized List<TimetableEntry> bulkImport(List<TimetableEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            throw new ValidationException("No timetable entries provided for import.");
        }
        for (TimetableEntry entry : entries) {
            validateEntry(entry);
        }
        repo.batchInsertTimetables(entries);
        repo.logActivity("BULK_IMPORTED", "Imported " + entries.size() + " timetable entries");
        return repo.findAllTimetables();
    }

    public synchronized List<TimetableEntry> seedSampleData() {
        List<TimetableEntry> samples = List.of(
                sample("Dr. Ananya Sharma", "Data Structures & Algorithms", "Monday", "09:00", "10:00", "Room 101", "CSE-3A", "LECTURE", "Core theory session"),
                sample("Prof. Vikram Mehta", "Database Management Systems", "Monday", "10:00", "11:00", "Room 102", "CSE-3A", "LECTURE", "SQL & Normalization"),
                sample("Dr. Ananya Sharma", "Operating Systems", "Monday", "09:30", "10:30", "Room 204", "CSE-3B", "LECTURE", "Intentional teacher overlap for demo"),
                sample("Ms. Priya Nair", "Java & JDBC Lab", "Tuesday", "11:00", "13:00", "Lab 301", "CSE-3A", "LAB", "Hands-on persistence lab"),
                sample("Prof. Rajesh Verma", "Computer Networks", "Tuesday", "11:30", "12:30", "Lab 301", "CSE-3B", "LECTURE", "Intentional room collision for demo"),
                sample("Dr. Kavita Iyer", "Software Engineering", "Wednesday", "09:00", "10:00", "Room 105", "CSE-3A", "LECTURE", "Agile & Architecture"),
                sample("Prof. Vikram Mehta", "Web Technologies", "Wednesday", "09:15", "10:15", "Room 106", "CSE-3A", "TUTORIAL", "Intentional section clash for demo"),
                sample("Ms. Priya Nair", "Cloud Computing", "Thursday", "14:00", "15:00", "Room 202", "CSE-3B", "SEMINAR", "Microservices overview"),
                sample("Dr. Kavita Iyer", "Artificial Intelligence", "Friday", "10:00", "11:30", "Auditorium A", "CSE-3A", "LECTURE", "Search & heuristics"),
                sample("Prof. Rajesh Verma", "Cyber Security Lab", "Saturday", "09:00", "11:00", "Lab 302", "CSE-3B", "LAB", "Network defense workshop")
        );
        repo.batchInsertTimetables(samples);
        repo.logActivity("SAMPLE_SEEDED", "Inserted " + samples.size() + " sample timetable entries into database");
        return repo.findAllTimetables();
    }

    private static TimetableEntry sample(
            String teacher, String subject, String day, String start, String end,
            String room, String section, String courseType, String notes
    ) {
        return new TimetableEntry(0L, teacher, subject, day, start, end, room, section, courseType, notes, null, null);
    }

    /**
     * Detects scheduling conflicts using HashMap day-bucketing, polymorphic {@link ConflictRule}
     * evaluation, and Quick Sort prioritization.
     */
    public List<Conflict> findConflicts() {
        List<TimetableEntry> entries = repo.findAllTimetables();
        Map<String, ConflictStatusRecord> savedStatuses = repo.findAllConflictStatuses();
        HashMap<String, ArrayList<TimetableEntry>> byDay = ScheduleAlgorithms.groupByDay(entries);
        ArrayList<Conflict> result = new ArrayList<>();
        int id = 1;

        for (ArrayList<TimetableEntry> dayEntries : byDay.values()) {
            ArrayList<TimetableEntry> sortedDay = ScheduleAlgorithms.mergeSortEntries(
                    dayEntries,
                    ScheduleAlgorithms.entryComparator("startTime", false)
            );
            for (int i = 0; i < sortedDay.size(); i++) {
                TimetableEntry a = sortedDay.get(i);
                for (int j = i + 1; j < sortedDay.size(); j++) {
                    TimetableEntry b = sortedDay.get(j);
                    if (!overlap(a, b)) continue;

                    int overlapMins = overlapMinutes(a, b);
                    if (duplicateRule.matches(a, b)) {
                        result.add(duplicateRule.createConflict(id++, overlapMins, a, b, savedStatuses));
                        continue;
                    }
                    for (ConflictRule rule : conflictRules) {
                        if (rule.matches(a, b)) {
                            result.add(rule.createConflict(id++, overlapMins, a, b, savedStatuses));
                        }
                    }
                }
            }
        }
        return ScheduleAlgorithms.quickSortConflicts(result);
    }

    public List<Map<String, Object>> previewConflicts(TimetableEntry candidate, Long excludeId) {
        validateEntry(candidate);
        List<TimetableEntry> entries = repo.findAllTimetables();
        List<Map<String, Object>> warnings = new ArrayList<>();

        for (TimetableEntry existing : entries) {
            if (excludeId != null && existing.getId() == excludeId) continue;
            if (!same(existing.getDay(), candidate.getDay()) || !overlap(candidate, existing)) continue;

            if (same(candidate.getTeacher(), existing.getTeacher())) {
                warnings.add(warning("TEACHER", String.format("%s is already teaching %s (%s-%s)",
                        candidate.getTeacher(), existing.getSubject(), existing.getStartTime(), existing.getEndTime())));
            }
            if (same(candidate.getRoom(), existing.getRoom())) {
                warnings.add(warning("ROOM", String.format("%s is already booked for %s (%s-%s)",
                        candidate.getRoom(), existing.getSubject(), existing.getStartTime(), existing.getEndTime())));
            }
            if (same(candidate.getSection(), existing.getSection())) {
                warnings.add(warning("SECTION", String.format("Section %s already has %s (%s-%s)",
                        candidate.getSection(), existing.getSubject(), existing.getStartTime(), existing.getEndTime())));
            }
        }
        return warnings;
    }

    private static Map<String, Object> warning(String type, String message) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("type", type);
        map.put("message", message);
        return map;
    }

    public Map<String, Object> getStats() {
        List<Conflict> conflicts = findConflicts();
        long unresolved = conflicts.stream().filter(c -> "UNRESOLVED".equals(c.getStatus())).count();
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("totalEntries", repo.countTotalTimetables());
        stats.put("totalSubjects", repo.countDistinctField("subject"));
        stats.put("totalTeachers", repo.countDistinctField("teacher"));
        stats.put("totalRooms", repo.countDistinctField("room"));
        stats.put("totalSections", repo.countDistinctField("section"));
        stats.put("conflicts", conflicts.size());
        stats.put("unresolvedConflicts", unresolved);
        return stats;
    }

    public Map<String, Object> conflictSummary() {
        List<Conflict> conflicts = findConflicts();
        int resolved = (int) conflicts.stream().filter(c -> "RESOLVED".equals(c.getStatus())).count();
        List<Map<String, Object>> conflictMaps = new ArrayList<>(conflicts.size());
        for (Conflict c : conflicts) {
            conflictMaps.add(c.toMap());
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", conflicts.size());
        summary.put("resolved", resolved);
        summary.put("unresolved", conflicts.size() - resolved);
        summary.put("conflicts", conflictMaps);
        return summary;
    }

    public synchronized Map<String, Object> updateConflictStatus(String key, String status, String resolutionNote) {
        if (!"RESOLVED".equals(status) && !"UNRESOLVED".equals(status)) {
            throw new ValidationException("Invalid status. Must be RESOLVED or UNRESOLVED.");
        }
        boolean exists = findConflicts().stream().anyMatch(c -> c.getKey().equals(key));
        if (!exists) {
            throw new ValidationException("Conflict not found.");
        }
        repo.upsertConflictStatus(key, status, resolutionNote);
        String trimmedNote = blank(resolutionNote) ? "" : " (" + resolutionNote.trim() + ")";
        repo.logActivity(
                "RESOLVED".equals(status) ? "CONFLICT_RESOLVED" : "CONFLICT_REOPENED",
                "Marked conflict " + key + " as " + status + trimmedNote
        );
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("key", key);
        result.put("status", status);
        result.put("resolutionNote", resolutionNote == null ? "" : resolutionNote.trim());
        return result;
    }

    public List<Map<String, Object>> suggestFreeSlots(long entryId) {
        TimetableEntry target = findByIdBinarySearch(entryId);
        if (target == null) {
            throw new ValidationException("Timetable entry not found.");
        }
        List<TimetableEntry> others = new ArrayList<>();
        for (TimetableEntry e : repo.findAllTimetables()) {
            if (e.getId() != entryId) {
                others.add(e);
            }
        }
        int durationMinutes = Math.max(
                30,
                parseTimeMinutes(target.getEndTime()) - parseTimeMinutes(target.getStartTime())
        );

        Set<String> candidateRooms = new LinkedHashSet<>();
        candidateRooms.add(target.getRoom());
        for (TimetableEntry o : others) {
            if (!blank(o.getRoom())) {
                candidateRooms.add(o.getRoom());
            }
        }

        List<String> orderedDays = new ArrayList<>();
        orderedDays.add(target.getDay());
        for (String d : DAYS) {
            if (!same(d, target.getDay())) {
                orderedDays.add(d);
            }
        }

        List<Map<String, Object>> suggestions = new ArrayList<>();
        for (String day : orderedDays) {
            for (int hour = 8; hour <= 17; hour++) {
                int startMins = hour * 60;
                int endMins = startMins + durationMinutes;
                if (endMins > 19 * 60) continue;

                for (String room : candidateRooms) {
                    if (isSlotFree(others, target, day, startMins, endMins, room)) {
                        Map<String, Object> slot = new LinkedHashMap<>();
                        slot.put("day", day);
                        slot.put("startTime", formatMinutes(startMins));
                        slot.put("endTime", formatMinutes(endMins));
                        slot.put("room", room);
                        slot.put("sameDay", same(day, target.getDay()));
                        slot.put("sameRoom", same(room, target.getRoom()));
                        suggestions.add(slot);
                        if (suggestions.size() >= 6) {
                            return suggestions;
                        }
                        break;
                    }
                }
            }
        }
        return suggestions;
    }

    public synchronized TimetableEntry rescheduleEntry(long entryId, String day, String startTime, String endTime, String room) {
        TimetableEntry existing = repo.findTimetableById(entryId);
        if (existing == null) {
            throw new ValidationException("Timetable entry not found.");
        }
        TimetableEntry next = existing.copy();
        next.setDay(day);
        next.setStartTime(startTime);
        next.setEndTime(endTime);
        next.setRoom(blank(room) ? existing.getRoom() : room);
        validateEntry(next);

        TimetableEntry updated = repo.updateTimetableById(entryId, next);
        if (updated == null) {
            throw new ValidationException("Timetable entry not found.");
        }
        repo.logActivity(
                "ENTRY_RESCHEDULED",
                String.format("Rescheduled %s (%s) to %s %s-%s in %s",
                        updated.getSubject(), updated.getSection(), updated.getDay(),
                        updated.getStartTime(), updated.getEndTime(), updated.getRoom())
        );
        return updated;
    }

    public List<TimetableEntry> filterTimetables(String field, String value) {
        return repo.filterTimetablesByField(field, value);
    }

    public Map<String, List<Map<String, Object>>> weeklyIndex() {
        HashMap<String, ArrayList<TimetableEntry>> grouped = ScheduleAlgorithms.groupByDay(repo.findAllTimetables());
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        for (String day : DAYS) {
            ArrayList<TimetableEntry> list = grouped.getOrDefault(day, new ArrayList<>());
            ArrayList<TimetableEntry> sorted = ScheduleAlgorithms.mergeSortEntries(
                    list,
                    ScheduleAlgorithms.entryComparator("startTime", false)
            );
            List<Map<String, Object>> maps = new ArrayList<>(sorted.size());
            for (TimetableEntry t : sorted) {
                maps.add(t.toMap());
            }
            result.put(day, maps);
        }
        return result;
    }

    public Map<String, Object> getAnalytics() {
        List<Conflict> conflicts = findConflicts();
        Map<String, Integer> conflictsByType = new LinkedHashMap<>();
        conflictsByType.put("TEACHER", 0);
        conflictsByType.put("ROOM", 0);
        conflictsByType.put("SECTION", 0);
        conflictsByType.put("DUPLICATE", 0);
        for (Conflict c : conflicts) {
            conflictsByType.merge(c.getType(), 1, Integer::sum);
        }

        Map<String, Object> analytics = new LinkedHashMap<>();
        analytics.put("byDay", repo.countGroupedBy("day_of_week", "day"));
        analytics.put("byTeacher", repo.countGroupedBy("teacher", "teacher"));
        analytics.put("byRoom", repo.countGroupedBy("room", "room"));
        analytics.put("byCourseType", repo.countGroupedBy("course_type", "courseType"));
        analytics.put("conflictsByType", conflictsByType);
        analytics.put("recentActivity", repo.findRecentActivity(15));
        return analytics;
    }

    public List<Map<String, Object>> getRecentActivity(int limit) {
        return repo.findRecentActivity(limit);
    }

    public Map<String, Object> getDatabaseInfo() {
        return repo.getDatabaseMetadata();
    }

    public String exportCsv() {
        StringBuilder sb = new StringBuilder("ID,Subject,Teacher,Day,Start Time,End Time,Room,Section,Course Type,Notes\n");
        List<TimetableEntry> entries = repo.findAllTimetables();
        for (TimetableEntry e : entries) {
            sb.append(e.getId()).append(',')
                    .append(csvEscape(e.getSubject())).append(',')
                    .append(csvEscape(e.getTeacher())).append(',')
                    .append(csvEscape(e.getDay())).append(',')
                    .append(csvEscape(e.getStartTime())).append(',')
                    .append(csvEscape(e.getEndTime())).append(',')
                    .append(csvEscape(e.getRoom())).append(',')
                    .append(csvEscape(e.getSection())).append(',')
                    .append(csvEscape(e.getCourseType())).append(',')
                    .append(csvEscape(e.getNotes())).append('\n');
        }
        return sb.toString();
    }
}
