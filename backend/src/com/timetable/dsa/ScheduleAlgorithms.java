package com.timetable.dsa;

import com.timetable.model.Conflict;
import com.timetable.model.TimetableEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

/**
 * Data Structures & Algorithms (DSA) utilities used across the timetable engine:
 * <ul>
 *   <li>{@link ArrayList} for dynamic collections and divide-and-conquer buffers</li>
 *   <li>{@link HashMap} for O(1) ID indexing, day/field grouping, and frequency counting</li>
 *   <li>Merge Sort &amp; Quick Sort for O(n log n) sorting of entries and conflicts</li>
 *   <li>Binary Search &amp; Linear Search for fast lookup by ID, time slot, or keyword</li>
 * </ul>
 */
public final class ScheduleAlgorithms {

    private static final HashMap<String, Integer> DAY_RANK = new HashMap<>();

    static {
        DAY_RANK.put("monday", 1);
        DAY_RANK.put("tuesday", 2);
        DAY_RANK.put("wednesday", 3);
        DAY_RANK.put("thursday", 4);
        DAY_RANK.put("friday", 5);
        DAY_RANK.put("saturday", 6);
    }

    private ScheduleAlgorithms() {
    }

    /**
     * Builds an O(1) lookup index from entry ID to {@link TimetableEntry} using {@link HashMap}.
     */
    public static HashMap<Long, TimetableEntry> buildIdIndex(List<TimetableEntry> entries) {
        HashMap<Long, TimetableEntry> index = new HashMap<>();
        if (entries == null) return index;
        for (TimetableEntry entry : entries) {
            index.put(entry.getId(), entry);
        }
        return index;
    }

    /**
     * Groups timetable entries into day-wise buckets using {@link HashMap} and {@link ArrayList}.
     */
    public static HashMap<String, ArrayList<TimetableEntry>> groupByDay(List<TimetableEntry> entries) {
        HashMap<String, ArrayList<TimetableEntry>> buckets = new HashMap<>();
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
        for (String day : days) {
            buckets.put(day, new ArrayList<>());
        }
        if (entries == null) return buckets;
        for (TimetableEntry entry : entries) {
            String day = entry.getDay() == null ? "Other" : entry.getDay();
            buckets.computeIfAbsent(day, k -> new ArrayList<>()).add(entry);
        }
        return buckets;
    }

    /**
     * Groups entries by a chosen field (teacher, room, section, subject, courseType) using {@link HashMap}.
     */
    public static HashMap<String, ArrayList<TimetableEntry>> groupByField(List<TimetableEntry> entries, String field) {
        HashMap<String, ArrayList<TimetableEntry>> grouped = new HashMap<>();
        if (entries == null) return grouped;
        for (TimetableEntry entry : entries) {
            String key = extractField(entry, field);
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
        }
        return grouped;
    }

    /**
     * Counts occurrence frequencies for a field using {@link HashMap}.
     */
    public static HashMap<String, Integer> countFrequencies(List<TimetableEntry> entries, String field) {
        HashMap<String, Integer> counts = new HashMap<>();
        if (entries == null) return counts;
        for (TimetableEntry entry : entries) {
            String key = extractField(entry, field);
            counts.put(key, counts.getOrDefault(key, 0) + 1);
        }
        return counts;
    }

    /**
     * Stable O(n log n) Merge Sort on {@link ArrayList} of timetable entries.
     */
    public static ArrayList<TimetableEntry> mergeSortEntries(
            List<TimetableEntry> entries,
            Comparator<TimetableEntry> comparator
    ) {
        ArrayList<TimetableEntry> copy = new ArrayList<>();
        if (entries == null || entries.isEmpty()) {
            return copy;
        }
        copy.addAll(entries);
        if (copy.size() <= 1) {
            return copy;
        }
        mergeSortRecursive(copy, 0, copy.size() - 1, comparator);
        return copy;
    }

    private static void mergeSortRecursive(
            ArrayList<TimetableEntry> list,
            int left,
            int right,
            Comparator<TimetableEntry> comparator
    ) {
        if (left >= right) {
            return;
        }
        int mid = left + (right - left) / 2;
        mergeSortRecursive(list, left, mid, comparator);
        mergeSortRecursive(list, mid + 1, right, comparator);
        merge(list, left, mid, right, comparator);
    }

    private static void merge(
            ArrayList<TimetableEntry> list,
            int left,
            int mid,
            int right,
            Comparator<TimetableEntry> comparator
    ) {
        ArrayList<TimetableEntry> leftPart = new ArrayList<>(list.subList(left, mid + 1));
        ArrayList<TimetableEntry> rightPart = new ArrayList<>(list.subList(mid + 1, right + 1));

        int i = 0;
        int j = 0;
        int k = left;
        while (i < leftPart.size() && j < rightPart.size()) {
            if (comparator.compare(leftPart.get(i), rightPart.get(j)) <= 0) {
                list.set(k++, leftPart.get(i++));
            } else {
                list.set(k++, rightPart.get(j++));
            }
        }
        while (i < leftPart.size()) {
            list.set(k++, leftPart.get(i++));
        }
        while (j < rightPart.size()) {
            list.set(k++, rightPart.get(j++));
        }
    }

    /**
     * Quick Sort for detected conflicts: sorts HIGH severity first, then higher overlapMinutes first.
     */
    public static ArrayList<Conflict> quickSortConflicts(List<Conflict> conflicts) {
        ArrayList<Conflict> sorted = new ArrayList<>();
        if (conflicts == null || conflicts.isEmpty()) {
            return sorted;
        }
        sorted.addAll(conflicts);
        quickSortConflictsRecursive(sorted, 0, sorted.size() - 1);
        return sorted;
    }

    private static void quickSortConflictsRecursive(ArrayList<Conflict> list, int low, int high) {
        if (low >= high) {
            return;
        }
        int pivotIndex = partitionConflicts(list, low, high);
        quickSortConflictsRecursive(list, low, pivotIndex - 1);
        quickSortConflictsRecursive(list, pivotIndex + 1, high);
    }

    private static int partitionConflicts(ArrayList<Conflict> list, int low, int high) {
        Conflict pivot = list.get(high);
        int i = low - 1;
        for (int j = low; j < high; j++) {
            if (compareConflicts(list.get(j), pivot) <= 0) {
                i++;
                swap(list, i, j);
            }
        }
        swap(list, i + 1, high);
        return i + 1;
    }

    private static int compareConflicts(Conflict a, Conflict b) {
        int sevCompare = Integer.compare(severityRank(b.getSeverity()), severityRank(a.getSeverity()));
        if (sevCompare != 0) return sevCompare;
        int overlapCompare = Integer.compare(b.getOverlapMinutes(), a.getOverlapMinutes());
        if (overlapCompare != 0) return overlapCompare;
        return Integer.compare(a.getId(), b.getId());
    }

    private static int severityRank(String severity) {
        if ("HIGH".equalsIgnoreCase(severity)) return 3;
        if ("MEDIUM".equalsIgnoreCase(severity)) return 2;
        return 1;
    }

    private static <T> void swap(ArrayList<T> list, int i, int j) {
        T temp = list.get(i);
        list.set(i, list.get(j));
        list.set(j, temp);
    }

    /**
     * Iterative Binary Search for a {@link TimetableEntry} by ID in O(log n) after Merge Sort by ID.
     */
    public static TimetableEntry binarySearchById(List<TimetableEntry> entries, long targetId) {
        if (entries == null || entries.isEmpty()) {
            return null;
        }
        ArrayList<TimetableEntry> sorted = mergeSortEntries(entries, Comparator.comparingLong(TimetableEntry::getId));
        int low = 0;
        int high = sorted.size() - 1;
        while (low <= high) {
            int mid = low + (high - low) / 2;
            long midId = sorted.get(mid).getId();
            if (midId == targetId) {
                return sorted.get(mid);
            }
            if (midId < targetId) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return null;
    }

    /**
     * Binary Search for all timetable entries starting at {@code targetStartTime} (HH:mm).
     */
    public static ArrayList<TimetableEntry> binarySearchByStartTime(
            List<TimetableEntry> entries,
            String targetStartTime
    ) {
        ArrayList<TimetableEntry> matches = new ArrayList<>();
        if (entries == null || entries.isEmpty() || targetStartTime == null || targetStartTime.isBlank()) {
            return matches;
        }
        String key = targetStartTime.trim();
        ArrayList<TimetableEntry> sorted = mergeSortEntries(
                entries,
                Comparator.comparing(e -> safeLower(e.getStartTime()))
        );

        int low = 0;
        int high = sorted.size() - 1;
        int found = -1;
        while (low <= high) {
            int mid = low + (high - low) / 2;
            int cmp = safeLower(sorted.get(mid).getStartTime()).compareTo(key.toLowerCase(Locale.ROOT));
            if (cmp == 0) {
                found = mid;
                break;
            } else if (cmp < 0) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        if (found == -1) {
            return matches;
        }
        int left = found;
        while (left > 0 && safeLower(sorted.get(left - 1).getStartTime()).equals(key.toLowerCase(Locale.ROOT))) {
            left--;
        }
        int right = found;
        while (right < sorted.size() - 1 && safeLower(sorted.get(right + 1).getStartTime()).equals(key.toLowerCase(Locale.ROOT))) {
            right++;
        }
        for (int idx = left; idx <= right; idx++) {
            matches.add(sorted.get(idx));
        }
        return matches;
    }

    /**
     * Multi-field keyword search using {@link ArrayList} scanning.
     */
    public static ArrayList<TimetableEntry> linearSearch(List<TimetableEntry> entries, String query) {
        ArrayList<TimetableEntry> matches = new ArrayList<>();
        if (entries == null) return matches;
        if (query == null || query.isBlank()) {
            matches.addAll(entries);
            return matches;
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        for (TimetableEntry entry : entries) {
            if (containsIgnoreCase(entry.getSubject(), needle)
                    || containsIgnoreCase(entry.getTeacher(), needle)
                    || containsIgnoreCase(entry.getDay(), needle)
                    || containsIgnoreCase(entry.getRoom(), needle)
                    || containsIgnoreCase(entry.getSection(), needle)
                    || containsIgnoreCase(entry.getCourseType(), needle)
                    || containsIgnoreCase(entry.getNotes(), needle)
                    || containsIgnoreCase(entry.getStartTime(), needle)
                    || containsIgnoreCase(entry.getEndTime(), needle)
                    || String.valueOf(entry.getId()).equals(needle)) {
                matches.add(entry);
            }
        }
        return matches;
    }

    /**
     * Builds a comparator for sorting entries by {@code sortBy} and {@code order}.
     */
    public static Comparator<TimetableEntry> entryComparator(String sortBy, boolean descending) {
        String key = sortBy == null ? "schedule" : sortBy.trim().toLowerCase(Locale.ROOT);
        Comparator<TimetableEntry> base = switch (key) {
            case "id" -> Comparator.comparingLong(TimetableEntry::getId);
            case "subject" -> Comparator.comparing((TimetableEntry e) -> safeLower(e.getSubject()))
                    .thenComparing(e -> safeLower(e.getStartTime()));
            case "teacher" -> Comparator.comparing((TimetableEntry e) -> safeLower(e.getTeacher()))
                    .thenComparingInt(e -> DAY_RANK.getOrDefault(safeLower(e.getDay()), 99))
                    .thenComparing(e -> safeLower(e.getStartTime()));
            case "room" -> Comparator.comparing((TimetableEntry e) -> safeLower(e.getRoom()))
                    .thenComparingInt(e -> DAY_RANK.getOrDefault(safeLower(e.getDay()), 99))
                    .thenComparing(e -> safeLower(e.getStartTime()));
            case "section" -> Comparator.comparing((TimetableEntry e) -> safeLower(e.getSection()))
                    .thenComparingInt(e -> DAY_RANK.getOrDefault(safeLower(e.getDay()), 99));
            case "starttime", "time" -> Comparator.comparing((TimetableEntry e) -> safeLower(e.getStartTime()))
                    .thenComparingInt(e -> DAY_RANK.getOrDefault(safeLower(e.getDay()), 99));
            default -> Comparator.comparingInt((TimetableEntry e) -> DAY_RANK.getOrDefault(safeLower(e.getDay()), 99))
                    .thenComparing(e -> safeLower(e.getStartTime()))
                    .thenComparingLong(TimetableEntry::getId);
        };
        return descending ? base.reversed() : base;
    }

    private static String extractField(TimetableEntry entry, String field) {
        if (field == null) return "";
        return switch (field.trim().toLowerCase(Locale.ROOT)) {
            case "teacher" -> nonNull(entry.getTeacher());
            case "subject" -> nonNull(entry.getSubject());
            case "room" -> nonNull(entry.getRoom());
            case "section" -> nonNull(entry.getSection());
            case "day" -> nonNull(entry.getDay());
            case "coursetype", "course_type" -> nonNull(entry.getCourseType());
            default -> nonNull(entry.getSubject());
        };
    }

    private static boolean containsIgnoreCase(String text, String needleLower) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(needleLower);
    }

    private static String nonNull(String s) {
        return s == null ? "" : s.trim();
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }
}
