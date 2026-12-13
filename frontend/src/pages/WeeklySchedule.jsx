import { useMemo, useState } from 'react';
import { CalendarRange, AlertTriangle, Plus, Clock, MapPin, User, Users, Pencil } from 'lucide-react';

const DAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];

export default function WeeklySchedule({ entries, conflicts, onEdit, onAdd, onNavigateConflicts }) {
  const [teacherFilter, setTeacherFilter] = useState('ALL');
  const [sectionFilter, setSectionFilter] = useState('ALL');
  const [roomFilter, setRoomFilter] = useState('ALL');

  const teachers = useMemo(() => [...new Set(entries.map(e => e.teacher).filter(Boolean))].sort(), [entries]);
  const sections = useMemo(() => [...new Set(entries.map(e => e.section).filter(Boolean))].sort(), [entries]);
  const rooms = useMemo(() => [...new Set(entries.map(e => e.room).filter(Boolean))].sort(), [entries]);

  const conflictingEntryIds = useMemo(() => {
    const ids = new Set();
    conflicts.filter(c => c.status === 'UNRESOLVED').forEach(c => {
      if (c.entry1?.id) ids.add(c.entry1.id);
      if (c.entry2?.id) ids.add(c.entry2.id);
    });
    return ids;
  }, [conflicts]);

  const filtered = useMemo(() => entries.filter(e =>
    (teacherFilter === 'ALL' || e.teacher === teacherFilter) &&
    (sectionFilter === 'ALL' || e.section === sectionFilter) &&
    (roomFilter === 'ALL' || e.room === roomFilter)
  ), [entries, teacherFilter, sectionFilter, roomFilter]);

  const byDay = useMemo(() => {
    const map = {};
    DAYS.forEach(d => { map[d] = []; });
    filtered.forEach(e => {
      if (!map[e.day]) map[e.day] = [];
      map[e.day].push(e);
    });
    Object.values(map).forEach(list => list.sort((a, b) => a.startTime.localeCompare(b.startTime)));
    return map;
  }, [filtered]);

  return (
    <div className="weekly-page">
      <div className="page-intro">
        <div>
          <h1>Weekly Schedule</h1>
          <p className="muted">View classes from Monday to Saturday. Click any class to edit it.</p>
        </div>
        <div className="header-actions">
          {conflictingEntryIds.size > 0 && (
            <button className="danger-outline-btn" onClick={onNavigateConflicts}>
              <AlertTriangle size={16} /> View Conflicts
            </button>
          )}
          <button className="primary-btn" onClick={onAdd}>
            <Plus size={18} /> Add Timetable
          </button>
        </div>
      </div>

      <section className="panel filter-bar-panel">
        <div className="weekly-filters">
          <label>
            <span>Teacher</span>
            <select value={teacherFilter} onChange={e => setTeacherFilter(e.target.value)}>
              <option value="ALL">All Teachers</option>
              {teachers.map(t => <option key={t} value={t}>{t}</option>)}
            </select>
          </label>
          <label>
            <span>Section</span>
            <select value={sectionFilter} onChange={e => setSectionFilter(e.target.value)}>
              <option value="ALL">All Sections</option>
              {sections.map(s => <option key={s} value={s}>{s}</option>)}
            </select>
          </label>
          <label>
            <span>Room / Lab</span>
            <select value={roomFilter} onChange={e => setRoomFilter(e.target.value)}>
              <option value="ALL">All Rooms</option>
              {rooms.map(r => <option key={r} value={r}>{r}</option>)}
            </select>
          </label>
          {(teacherFilter !== 'ALL' || sectionFilter !== 'ALL' || roomFilter !== 'ALL') && (
            <button className="secondary-btn" onClick={() => { setTeacherFilter('ALL'); setSectionFilter('ALL'); setRoomFilter('ALL'); }}>
              Reset Filters
            </button>
          )}
        </div>
      </section>

      {entries.length === 0 ? (
        <section className="panel">
          <div className="empty-state">
            <CalendarRange size={36} />
            <b>No classes scheduled yet</b>
            <span>Create timetable entries to see the weekly board.</span>
          </div>
        </section>
      ) : (
        <div className="weekly-grid">
          {DAYS.map(day => (
            <div className="day-column" key={day}>
              <div className="day-column-head">
                <strong>{day}</strong>
                <span>{byDay[day].length} {byDay[day].length === 1 ? 'class' : 'classes'}</span>
              </div>
              <div className="day-column-body">
                {byDay[day].length === 0 ? (
                  <div className="day-empty">Free day</div>
                ) : (
                  byDay[day].map(item => {
                    const hasConflict = conflictingEntryIds.has(item.id);
                    const type = (item.courseType || 'LECTURE').toLowerCase();
                    return (
                      <article
                        key={item.id}
                        className={`slot-card ${type} ${hasConflict ? 'has-conflict' : ''}`}
                        onClick={() => onEdit(item)}
                        title="Click to edit entry"
                      >
                        <div className="slot-card-top">
                          <span className={`type-chip ${type}`}>{item.courseType || 'LECTURE'}</span>
                          {hasConflict ? (
                            <span className="slot-conflict-badge"><AlertTriangle size={12} /> Clash</span>
                          ) : (
                            <Pencil size={13} className="slot-edit-icon" />
                          )}
                        </div>
                        <h4>{item.subject}</h4>
                        <div className="slot-meta">
                          <span><Clock size={12} /> {item.startTime} – {item.endTime}</span>
                          <span><User size={12} /> {item.teacher}</span>
                          <span><MapPin size={12} /> {item.room}</span>
                          <span><Users size={12} /> {item.section}</span>
                        </div>
                      </article>
                    );
                  })
                )}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
