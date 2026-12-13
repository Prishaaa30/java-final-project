import fs from 'node:fs';
import path from 'node:path';
import { DatabaseSync } from 'node:sqlite';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const dataDir = path.resolve(__dirname, '../data');
fs.mkdirSync(dataDir, { recursive: true });

export const dbPath = path.join(dataDir, 'timetable.db');
const db = new DatabaseSync(dbPath);

db.exec(`
  PRAGMA journal_mode = WAL;

  CREATE TABLE IF NOT EXISTS timetables (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    teacher TEXT NOT NULL,
    subject TEXT NOT NULL,
    day_of_week TEXT NOT NULL,
    start_time TEXT NOT NULL,
    end_time TEXT NOT NULL,
    room TEXT NOT NULL,
    section TEXT NOT NULL,
    course_type TEXT NOT NULL DEFAULT 'LECTURE',
    notes TEXT DEFAULT '',
    created_at TEXT DEFAULT CURRENT_TIMESTAMP,
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP
  );

  CREATE INDEX IF NOT EXISTS idx_timetables_day ON timetables(day_of_week);
  CREATE INDEX IF NOT EXISTS idx_timetables_teacher ON timetables(teacher);
  CREATE INDEX IF NOT EXISTS idx_timetables_room ON timetables(room);
  CREATE INDEX IF NOT EXISTS idx_timetables_section ON timetables(section);

  CREATE TABLE IF NOT EXISTS conflict_statuses (
    conflict_key TEXT PRIMARY KEY,
    status TEXT NOT NULL,
    resolution_note TEXT DEFAULT '',
    updated_at TEXT DEFAULT CURRENT_TIMESTAMP
  );

  CREATE TABLE IF NOT EXISTS activity_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    action TEXT NOT NULL,
    details TEXT NOT NULL,
    created_at TEXT DEFAULT CURRENT_TIMESTAMP
  );
`);

function mapEntry(row) {
  if (!row) return null;
  return {
    id: Number(row.id),
    teacher: row.teacher,
    subject: row.subject,
    day: row.day_of_week,
    startTime: row.start_time,
    endTime: row.end_time,
    room: row.room,
    section: row.section,
    courseType: row.course_type,
    notes: row.notes ?? '',
    createdAt: row.created_at,
    updatedAt: row.updated_at
  };
}

function normalizeCourseType(courseType) {
  if (!courseType || !String(courseType).trim()) return 'LECTURE';
  return String(courseType).trim().toUpperCase();
}

const SELECT_ALL_SQL = `
  SELECT id, teacher, subject, day_of_week, start_time, end_time,
         room, section, course_type, notes, created_at, updated_at
  FROM timetables
  ORDER BY CASE day_of_week
    WHEN 'Monday' THEN 1
    WHEN 'Tuesday' THEN 2
    WHEN 'Wednesday' THEN 3
    WHEN 'Thursday' THEN 4
    WHEN 'Friday' THEN 5
    WHEN 'Saturday' THEN 6
    ELSE 7
  END, start_time, id
`;

const INSERT_SQL = `
  INSERT INTO timetables
    (teacher, subject, day_of_week, start_time, end_time, room, section, course_type, notes, created_at, updated_at)
  VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
`;

const FILTER_COLUMNS = {
  teacher: 'teacher',
  subject: 'subject',
  room: 'room',
  section: 'section',
  day: 'day_of_week'
};

const DISTINCT_COLUMNS = {
  subject: 'subject',
  teacher: 'teacher',
  room: 'room',
  section: 'section'
};

export function runInTransaction(fn) {
  db.exec('BEGIN');
  try {
    const result = fn();
    db.exec('COMMIT');
    return result;
  } catch (err) {
    db.exec('ROLLBACK');
    throw err;
  }
}

export function findAllTimetables() {
  return db.prepare(SELECT_ALL_SQL).all().map(mapEntry);
}

export function findTimetableById(id) {
  const row = db.prepare(`
    SELECT id, teacher, subject, day_of_week, start_time, end_time,
           room, section, course_type, notes, created_at, updated_at
    FROM timetables WHERE id = ?
  `).get(id);
  return mapEntry(row);
}

export function insertTimetable(entry) {
  const now = new Date().toISOString();
  const info = db.prepare(INSERT_SQL).run(
    entry.teacher.trim(),
    entry.subject.trim(),
    entry.day.trim(),
    entry.startTime.trim(),
    entry.endTime.trim(),
    entry.room.trim(),
    entry.section.trim(),
    normalizeCourseType(entry.courseType),
    entry.notes == null ? '' : String(entry.notes).trim(),
    now,
    now
  );
  return findTimetableById(Number(info.lastInsertRowid));
}

export function batchInsertTimetables(entries) {
  const now = new Date().toISOString();
  const stmt = db.prepare(INSERT_SQL);
  runInTransaction(() => {
    for (const entry of entries) {
      stmt.run(
        entry.teacher.trim(),
        entry.subject.trim(),
        entry.day.trim(),
        entry.startTime.trim(),
        entry.endTime.trim(),
        entry.room.trim(),
        entry.section.trim(),
        normalizeCourseType(entry.courseType),
        entry.notes == null ? '' : String(entry.notes).trim(),
        now,
        now
      );
    }
  });
}

export function updateTimetableById(id, updated) {
  const now = new Date().toISOString();
  const info = db.prepare(`
    UPDATE timetables
    SET teacher = ?, subject = ?, day_of_week = ?, start_time = ?,
        end_time = ?, room = ?, section = ?, course_type = ?, notes = ?, updated_at = ?
    WHERE id = ?
  `).run(
    updated.teacher.trim(),
    updated.subject.trim(),
    updated.day.trim(),
    updated.startTime.trim(),
    updated.endTime.trim(),
    updated.room.trim(),
    updated.section.trim(),
    normalizeCourseType(updated.courseType),
    updated.notes == null ? '' : String(updated.notes).trim(),
    now,
    id
  );
  if (info.changes === 0) return null;
  return findTimetableById(id);
}

export function deleteTimetableById(id) {
  return db.prepare('DELETE FROM timetables WHERE id = ?').run(id).changes > 0;
}

export function deleteAllTimetables() {
  return db.prepare('DELETE FROM timetables').run().changes;
}

export function filterTimetablesByField(field, value) {
  const column = FILTER_COLUMNS[field];
  if (!column) {
    throw new Error(`Unsupported filter field: ${field}`);
  }
  return db.prepare(`
    SELECT id, teacher, subject, day_of_week, start_time, end_time,
           room, section, course_type, notes, created_at, updated_at
    FROM timetables
    WHERE LOWER(${column}) = LOWER(?)
    ORDER BY day_of_week, start_time
  `).all(String(value).trim()).map(mapEntry);
}

export function countTotalTimetables() {
  const row = db.prepare('SELECT COUNT(*) AS total FROM timetables').get();
  return Number(row?.total ?? 0);
}

export function countDistinctField(field) {
  const column = DISTINCT_COLUMNS[field];
  if (!column) {
    throw new Error(`Unsupported count field: ${field}`);
  }
  const row = db.prepare(
    `SELECT COUNT(DISTINCT LOWER(TRIM(${column}))) AS total FROM timetables WHERE TRIM(${column}) <> ''`
  ).get();
  return Number(row?.total ?? 0);
}

export function countGroupedBy(column, alias) {
  const allowed = new Set(['day_of_week', 'teacher', 'room', 'course_type']);
  if (!allowed.has(column)) {
    throw new Error(`Unsupported group column: ${column}`);
  }
  return db.prepare(`
    SELECT ${column} AS label, COUNT(*) AS total
    FROM timetables
    GROUP BY ${column}
    ORDER BY total DESC, label ASC
  `).all().map((r) => ({ [alias]: r.label, count: Number(r.total) }));
}

export function findAllConflictStatuses() {
  const rows = db.prepare(
    'SELECT conflict_key, status, resolution_note, updated_at FROM conflict_statuses'
  ).all();
  const map = new Map();
  for (const r of rows) {
    map.set(r.conflict_key, {
      status: r.status,
      note: r.resolution_note ?? '',
      updatedAt: r.updated_at
    });
  }
  return map;
}

export function upsertConflictStatus(key, status, resolutionNote) {
  const now = new Date().toISOString();
  const note = resolutionNote == null ? '' : String(resolutionNote).trim();
  const updated = db.prepare(
    'UPDATE conflict_statuses SET status = ?, resolution_note = ?, updated_at = ? WHERE conflict_key = ?'
  ).run(status, note, now, key);
  if (updated.changes === 0) {
    db.prepare(
      'INSERT INTO conflict_statuses (conflict_key, status, resolution_note, updated_at) VALUES (?, ?, ?, ?)'
    ).run(key, status, note, now);
  }
}

export function deleteAllConflictStatuses() {
  db.prepare('DELETE FROM conflict_statuses').run();
}

export function logActivity(action, details) {
  db.prepare(
    'INSERT INTO activity_logs (action, details, created_at) VALUES (?, ?, ?)'
  ).run(action, details, new Date().toISOString());
}

export function findRecentActivity(limit = 15) {
  const safeLimit = Math.max(1, Math.min(Number(limit) || 15, 100));
  return db.prepare(
    'SELECT id, action, details, created_at FROM activity_logs ORDER BY created_at DESC, id DESC LIMIT ?'
  ).all(safeLimit).map((r) => ({
    id: Number(r.id),
    action: r.action,
    details: r.details,
    createdAt: r.created_at
  }));
}

export function getDatabaseMetadata() {
  const sqliteVersion = db.prepare('SELECT sqlite_version() AS v').get()?.v ?? 'unknown';
  const timetableRows = countTotalTimetables();
  const conflictStatusRows = Number(db.prepare('SELECT COUNT(*) AS c FROM conflict_statuses').get()?.c ?? 0);
  const activityLogRows = Number(db.prepare('SELECT COUNT(*) AS c FROM activity_logs').get()?.c ?? 0);
  return {
    connected: true,
    databaseProduct: 'SQLite (node:sqlite)',
    databaseVersion: sqliteVersion,
    driverName: 'Node.js Built-in SQLite',
    driverVersion: process.version,
    dbFile: dbPath,
    timetableRows,
    conflictStatusRows,
    activityLogRows
  };
}
