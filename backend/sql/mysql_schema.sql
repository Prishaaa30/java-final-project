-- MySQL 8+ Schema for Timetable Conflict Detector
-- Run manually in MySQL Workbench / CLI, or let MySqlTimetableRepository auto-create it via JDBC.

CREATE DATABASE IF NOT EXISTS timetable_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE timetable_db;

CREATE TABLE IF NOT EXISTS timetables (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  teacher VARCHAR(120) NOT NULL,
  subject VARCHAR(160) NOT NULL,
  day_of_week VARCHAR(20) NOT NULL,
  start_time VARCHAR(10) NOT NULL,
  end_time VARCHAR(10) NOT NULL,
  room VARCHAR(80) NOT NULL,
  section VARCHAR(80) NOT NULL,
  course_type VARCHAR(32) NOT NULL DEFAULT 'LECTURE',
  notes TEXT,
  created_at VARCHAR(64) NOT NULL,
  updated_at VARCHAR(64) NOT NULL,
  INDEX idx_timetables_day (day_of_week),
  INDEX idx_timetables_teacher (teacher),
  INDEX idx_timetables_room (room),
  INDEX idx_timetables_section (section)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS conflict_statuses (
  conflict_key VARCHAR(120) PRIMARY KEY,
  status VARCHAR(32) NOT NULL,
  resolution_note TEXT,
  updated_at VARCHAR(64) NOT NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS activity_logs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  action VARCHAR(64) NOT NULL,
  details TEXT NOT NULL,
  created_at VARCHAR(64) NOT NULL
) ENGINE=InnoDB;
