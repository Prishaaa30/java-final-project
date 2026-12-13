import * as repo from './db.js';

const DAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const VALID_COURSE_TYPES = new Set(['LECTURE', 'LAB', 'TUTORIAL', 'SEMINAR']);

export class ValidationError extends Error {
  constructor(message) {
    super(message);
    this.name = 'ValidationError';
  }
}

function blank(value) {
  return value == null || String(value).trim() === '';
}

function same(a, b) {
  return a != null && b != null && String(a).trim().toLowerCase() === String(b).trim().toLowerCase();
}

function parseTimeMinutes(value) {
  const str = String(value ?? '').trim();
  const match = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(str);
  if (!match) return null;
  return Number(match[1]) * 60 + Number(match[2]);
}

function formatMinutes(total) {
  const hh = String(Math.floor(total / 60)).padStart(2, '0');
  const mm = String(total % 60).padStart(2, '0');
  return `${hh}:${mm}`;
}

function validateEntry(entry) {
  if (
    !entry ||
    blank(entry.teacher) ||
    blank(entry.subject) ||
    blank(entry.day) ||
    blank(entry.startTime) ||
    blank(entry.endTime) ||
    blank(entry.room) ||
    blank(entry.section)
  ) {
    throw new ValidationError('Please fill in all fields.');
  }

  const matchedDay = DAYS.find((d) => d.toLowerCase() === String(entry.day).trim().toLowerCase());
  if (!matchedDay) {
    throw new ValidationError('Day must be between Monday and Saturday.');
  }
  entry.day = matchedDay;

  if (!blank(entry.courseType) && !VALID_COURSE_TYPES.has(String(entry.courseType).trim().toUpperCase())) {
    throw new ValidationError('Course type must be LECTURE, LAB, TUTORIAL, or SEMINAR.');
  }

  const start = parseTimeMinutes(entry.startTime);
  const end = parseTimeMinutes(entry.endTime);
  if (start === null || end === null) {
    throw new ValidationError('Please enter a valid start and end time (HH:mm).');
  }
  if (end <= start) {
    throw new ValidationError('End time must be later than start time.');
  }
}

function overlap(a, b) {
  const startA = parseTimeMinutes(a.startTime);
  const endA = parseTimeMinutes(a.endTime);
  const startB = parseTimeMinutes(b.startTime);
  const endB = parseTimeMinutes(b.endTime);
  return startA < endB && startB < endA;
}

function overlapMinutes(a, b) {
  const startA = parseTimeMinutes(a.startTime);
  const endA = parseTimeMinutes(a.endTime);
  const startB = parseTimeMinutes(b.startTime);
  const endB = parseTimeMinutes(b.endTime);
  const overlapStart = Math.max(startA, startB);
  const overlapEnd = Math.min(endA, endB);
  return Math.max(0, overlapEnd - overlapStart);
}

function buildConflict(id, type, severity, overlapMins, a, b, description, savedStatuses) {
  const minId = Math.min(a.id, b.id);
  const maxId = Math.max(a.id, b.id);
  const key = `${type}-${minId}-${maxId}`;
  const resolution = savedStatuses.get(key);
  return {
    id,
    key,
    type,
    severity,
    overlapMinutes: overlapMins,
    entry1: a,
    entry2: b,
    description,
    status: resolution ? resolution.status : 'UNRESOLVED',
    resolutionNote: resolution ? resolution.note : ''
  };
}

function isSlotFree(others, target, day, startMins, endMins, room) {
  for (const o of others) {
    if (!same(o.day, day)) continue;
    const oStart = parseTimeMinutes(o.startTime);
    const oEnd = parseTimeMinutes(o.endTime);
    if (!(startMins < oEnd && oStart < endMins)) continue;
    if (same(o.teacher, target.teacher) || same(o.room, room) || same(o.section, target.section)) {
      return false;
    }
  }
  return true;
}

function csvEscape(value) {
  if (value == null) return '""';
  return `"${String(value).replace(/"/g, '""')}"`;
}

export function getAllTimetables() {
  return repo.findAllTimetables();
}

export function addTimetable(entry) {
  validateEntry(entry);
  return repo.runInTransaction(() => {
    const saved = repo.insertTimetable(entry);
    repo.logActivity(
      'ENTRY_CREATED',
      `Added ${saved.subject} (${saved.section}) with ${saved.teacher} on ${saved.day} ${saved.startTime}-${saved.endTime} in ${saved.room}`
    );
    return saved;
  });
}

export function updateTimetable(id, updated) {
  validateEntry(updated);
  return repo.runInTransaction(() => {
    const saved = repo.updateTimetableById(id, updated);
    if (!saved) {
      throw new ValidationError('Timetable entry not found.');
    }
    repo.logActivity(
      'ENTRY_UPDATED',
      `Updated #${id}: ${saved.subject} (${saved.section}) on ${saved.day} ${saved.startTime}-${saved.endTime} in ${saved.room}`
    );
    return saved;
  });
}

export function deleteTimetable(id) {
  return repo.runInTransaction(() => {
    const existing = repo.findTimetableById(id);
    if (!existing) return false;
    const deleted = repo.deleteTimetableById(id);
    if (deleted) {
      repo.logActivity(
        'ENTRY_DELETED',
        `Deleted ${existing.subject} (${existing.section}) on ${existing.day} ${existing.startTime}-${existing.endTime}`
      );
    }
    return deleted;
  });
}

export function clearAll() {
  return repo.runInTransaction(() => {
    const removed = repo.deleteAllTimetables();
    repo.deleteAllConflictStatuses();
    repo.logActivity('DATABASE_CLEARED', `Cleared ${removed} timetable entries and conflict records`);
    return removed;
  });
}

export function bulkImport(entries) {
  if (!Array.isArray(entries) || entries.length === 0) {
    throw new ValidationError('No timetable entries provided for import.');
  }
  entries.forEach(validateEntry);
  repo.batchInsertTimetables(entries);
  repo.logActivity('BULK_IMPORTED', `Imported ${entries.length} timetable entries`);
  return repo.findAllTimetables();
}

export function seedSampleData() {
  const samples = [
    { teacher: 'Dr. Ananya Sharma', subject: 'Data Structures & Algorithms', day: 'Monday', startTime: '09:00', endTime: '10:00', room: 'Room 101', section: 'CSE-3A', courseType: 'LECTURE', notes: 'Core theory session' },
    { teacher: 'Prof. Vikram Mehta', subject: 'Database Management Systems', day: 'Monday', startTime: '10:00', endTime: '11:00', room: 'Room 102', section: 'CSE-3A', courseType: 'LECTURE', notes: 'SQL & Normalization' },
    { teacher: 'Dr. Ananya Sharma', subject: 'Operating Systems', day: 'Monday', startTime: '09:30', endTime: '10:30', room: 'Room 204', section: 'CSE-3B', courseType: 'LECTURE', notes: 'Intentional teacher overlap for demo' },
    { teacher: 'Ms. Priya Nair', subject: 'Java & JDBC Lab', day: 'Tuesday', startTime: '11:00', endTime: '13:00', room: 'Lab 301', section: 'CSE-3A', courseType: 'LAB', notes: 'Hands-on persistence lab' },
    { teacher: 'Prof. Rajesh Verma', subject: 'Computer Networks', day: 'Tuesday', startTime: '11:30', endTime: '12:30', room: 'Lab 301', section: 'CSE-3B', courseType: 'LECTURE', notes: 'Intentional room collision for demo' },
    { teacher: 'Dr. Kavita Iyer', subject: 'Software Engineering', day: 'Wednesday', startTime: '09:00', endTime: '10:00', room: 'Room 105', section: 'CSE-3A', courseType: 'LECTURE', notes: 'Agile & Architecture' },
    { teacher: 'Prof. Vikram Mehta', subject: 'Web Technologies', day: 'Wednesday', startTime: '09:15', endTime: '10:15', room: 'Room 106', section: 'CSE-3A', courseType: 'TUTORIAL', notes: 'Intentional section clash for demo' },
    { teacher: 'Ms. Priya Nair', subject: 'Cloud Computing', day: 'Thursday', startTime: '14:00', endTime: '15:00', room: 'Room 202', section: 'CSE-3B', courseType: 'SEMINAR', notes: 'Microservices overview' },
    { teacher: 'Dr. Kavita Iyer', subject: 'Artificial Intelligence', day: 'Friday', startTime: '10:00', endTime: '11:30', room: 'Auditorium A', section: 'CSE-3A', courseType: 'LECTURE', notes: 'Search & heuristics' },
    { teacher: 'Prof. Rajesh Verma', subject: 'Cyber Security Lab', day: 'Saturday', startTime: '09:00', endTime: '11:00', room: 'Lab 302', section: 'CSE-3B', courseType: 'LAB', notes: 'Network defense workshop' }
  ];
  repo.batchInsertTimetables(samples);
  repo.logActivity('SAMPLE_SEEDED', `Inserted ${samples.length} sample timetable entries into database`);
  return repo.findAllTimetables();
}

export function findConflicts() {
  const entries = repo.findAllTimetables();
  const savedStatuses = repo.findAllConflictStatuses();
  const result = [];
  let id = 1;

  for (let i = 0; i < entries.length; i++) {
    for (let j = i + 1; j < entries.length; j++) {
      const a = entries[i];
      const b = entries[j];
      if (!same(a.day, b.day) || !overlap(a, b)) continue;

      const overlapMins = overlapMinutes(a, b);
      const duplicate =
        same(a.subject, b.subject) &&
        same(a.teacher, b.teacher) &&
        same(a.room, b.room) &&
        same(a.section, b.section) &&
        same(a.startTime, b.startTime) &&
        same(a.endTime, b.endTime);

      if (duplicate) {
        result.push(
          buildConflict(id++, 'DUPLICATE', 'HIGH', overlapMins, a, b, `Duplicate timetable entry for ${a.subject}`, savedStatuses)
        );
        continue;
      }
      if (same(a.teacher, b.teacher)) {
        result.push(
          buildConflict(
            id++,
            'TEACHER',
            'HIGH',
            overlapMins,
            a,
            b,
            `${a.teacher} has overlapping classes: ${a.subject} and ${b.subject}`,
            savedStatuses
          )
        );
      }
      if (same(a.room, b.room)) {
        result.push(
          buildConflict(
            id++,
            'ROOM',
            'HIGH',
            overlapMins,
            a,
            b,
            `${a.room} is double-booked for overlapping classes.`,
            savedStatuses
          )
        );
      }
      if (!blank(a.section) && same(a.section, b.section)) {
        result.push(
          buildConflict(
            id++,
            'SECTION',
            'MEDIUM',
            overlapMins,
            a,
            b,
            `Section ${a.section} has overlapping classes.`,
            savedStatuses
          )
        );
      }
    }
  }
  return result;
}

export function previewConflicts(candidate, excludeId = null) {
  validateEntry(candidate);
  const entries = repo.findAllTimetables();
  const warnings = [];

  for (const existing of entries) {
    if (excludeId !== null && existing.id === excludeId) continue;
    if (!same(existing.day, candidate.day) || !overlap(candidate, existing)) continue;

    if (same(candidate.teacher, existing.teacher)) {
      warnings.push({
        type: 'TEACHER',
        message: `${candidate.teacher} is already teaching ${existing.subject} (${existing.startTime}-${existing.endTime})`
      });
    }
    if (same(candidate.room, existing.room)) {
      warnings.push({
        type: 'ROOM',
        message: `${candidate.room} is already booked for ${existing.subject} (${existing.startTime}-${existing.endTime})`
      });
    }
    if (same(candidate.section, existing.section)) {
      warnings.push({
        type: 'SECTION',
        message: `Section ${candidate.section} already has ${existing.subject} (${existing.startTime}-${existing.endTime})`
      });
    }
  }
  return warnings;
}

export function getStats() {
  const conflicts = findConflicts();
  const unresolved = conflicts.filter((c) => c.status === 'UNRESOLVED').length;
  return {
    totalEntries: repo.countTotalTimetables(),
    totalSubjects: repo.countDistinctField('subject'),
    totalTeachers: repo.countDistinctField('teacher'),
    totalRooms: repo.countDistinctField('room'),
    totalSections: repo.countDistinctField('section'),
    conflicts: conflicts.length,
    unresolvedConflicts: unresolved
  };
}

export function conflictSummary() {
  const conflicts = findConflicts();
  const resolved = conflicts.filter((c) => c.status === 'RESOLVED').length;
  return {
    total: conflicts.length,
    resolved,
    unresolved: conflicts.length - resolved,
    conflicts
  };
}

export function updateConflictStatus(key, status, resolutionNote = '') {
  if (status !== 'RESOLVED' && status !== 'UNRESOLVED') {
    throw new ValidationError('Invalid status. Must be RESOLVED or UNRESOLVED.');
  }
  const exists = findConflicts().some((c) => c.key === key);
  if (!exists) {
    throw new ValidationError('Conflict not found.');
  }
  return repo.runInTransaction(() => {
    repo.upsertConflictStatus(key, status, resolutionNote);
    const trimmedNote = blank(resolutionNote) ? '' : ` (${String(resolutionNote).trim()})`;
    repo.logActivity(
      status === 'RESOLVED' ? 'CONFLICT_RESOLVED' : 'CONFLICT_REOPENED',
      `Marked conflict ${key} as ${status}${trimmedNote}`
    );
    return {
      key,
      status,
      resolutionNote: resolutionNote == null ? '' : String(resolutionNote).trim()
    };
  });
}

export function suggestFreeSlots(entryId) {
  const target = repo.findTimetableById(entryId);
  if (!target) {
    throw new ValidationError('Timetable entry not found.');
  }
  const others = repo.findAllTimetables().filter((e) => e.id !== entryId);
  const durationMinutes = Math.max(
    30,
    parseTimeMinutes(target.endTime) - parseTimeMinutes(target.startTime)
  );

  const candidateRooms = new Set([target.room]);
  for (const o of others) {
    if (!blank(o.room)) candidateRooms.add(o.room);
  }

  const orderedDays = [
    target.day,
    ...DAYS.filter((d) => !same(d, target.day))
  ];

  const suggestions = [];
  for (const day of orderedDays) {
    for (let hour = 8; hour <= 17; hour++) {
      const startMins = hour * 60;
      const endMins = startMins + durationMinutes;
      if (endMins > 19 * 60) continue;

      for (const room of candidateRooms) {
        if (isSlotFree(others, target, day, startMins, endMins, room)) {
          suggestions.push({
            day,
            startTime: formatMinutes(startMins),
            endTime: formatMinutes(endMins),
            room,
            sameDay: same(day, target.day),
            sameRoom: same(room, target.room)
          });
          if (suggestions.length >= 6) return suggestions;
          break;
        }
      }
    }
  }
  return suggestions;
}

export function rescheduleEntry(entryId, { day, startTime, endTime, room }) {
  return repo.runInTransaction(() => {
    const existing = repo.findTimetableById(entryId);
    if (!existing) {
      throw new ValidationError('Timetable entry not found.');
    }
    const next = {
      ...existing,
      day,
      startTime,
      endTime,
      room: blank(room) ? existing.room : room
    };
    validateEntry(next);
    const updated = repo.updateTimetableById(entryId, next);
    if (!updated) {
      throw new ValidationError('Timetable entry not found.');
    }
    repo.logActivity(
      'ENTRY_RESCHEDULED',
      `Rescheduled ${updated.subject} (${updated.section}) to ${updated.day} ${updated.startTime}-${updated.endTime} in ${updated.room}`
    );
    return updated;
  });
}

export function filterTimetables(field, value) {
  return repo.filterTimetablesByField(field, value);
}

export function weeklyIndex() {
  const result = {};
  for (const day of DAYS) result[day] = [];
  for (const e of repo.findAllTimetables()) {
    if (!result[e.day]) result[e.day] = [];
    result[e.day].push(e);
  }
  for (const list of Object.values(result)) {
    list.sort((a, b) => a.startTime.localeCompare(b.startTime));
  }
  return result;
}

export function getAnalytics() {
  const conflicts = findConflicts();
  const conflictsByType = { TEACHER: 0, ROOM: 0, SECTION: 0, DUPLICATE: 0 };
  for (const c of conflicts) {
    conflictsByType[c.type] = (conflictsByType[c.type] ?? 0) + 1;
  }
  return {
    byDay: repo.countGroupedBy('day_of_week', 'day'),
    byTeacher: repo.countGroupedBy('teacher', 'teacher'),
    byRoom: repo.countGroupedBy('room', 'room'),
    byCourseType: repo.countGroupedBy('course_type', 'courseType'),
    conflictsByType,
    recentActivity: repo.findRecentActivity(15)
  };
}

export function getRecentActivity(limit) {
  return repo.findRecentActivity(limit);
}

export function getDatabaseInfo() {
  return repo.getDatabaseMetadata();
}

export function exportCsv() {
  const header = 'ID,Subject,Teacher,Day,Start Time,End Time,Room,Section,Course Type,Notes\n';
  const rows = repo.findAllTimetables().map((e) =>
    [
      e.id,
      csvEscape(e.subject),
      csvEscape(e.teacher),
      csvEscape(e.day),
      csvEscape(e.startTime),
      csvEscape(e.endTime),
      csvEscape(e.room),
      csvEscape(e.section),
      csvEscape(e.courseType),
      csvEscape(e.notes)
    ].join(',')
  );
  return header + rows.join('\n') + (rows.length ? '\n' : '');
}
