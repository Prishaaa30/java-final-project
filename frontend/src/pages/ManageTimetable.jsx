import {
  ClipboardList, Plus, Pencil, Trash2, Search, AlertTriangle
} from 'lucide-react';
import { useMemo, useState } from 'react';

const DAY_RANK = {
  Monday: 1, Tuesday: 2, Wednesday: 3, Thursday: 4, Friday: 5, Saturday: 6
};

export default function ManageTimetable({
  entries, conflicts, onEdit, onDelete, onAdd, onClearAll
}) {
  const [search, setSearch] = useState('');
  const [dayFilter, setDayFilter] = useState('ALL');
  const [typeFilter, setTypeFilter] = useState('ALL');
  const [sortBy, setSortBy] = useState('schedule');

  const conflictIds = useMemo(() => {
    const set = new Set();
    conflicts.filter(c => c.status === 'UNRESOLVED').forEach(c => {
      if (c.entry1?.id) set.add(c.entry1.id);
      if (c.entry2?.id) set.add(c.entry2.id);
    });
    return set;
  }, [conflicts]);

  const filtered = useMemo(() => {
    const list = entries.filter(e => {
      const text = [e.teacher, e.subject, e.day, e.room, e.section, e.courseType, e.notes]
        .join(' ').toLowerCase();
      const matchesSearch = text.includes(search.toLowerCase());
      const matchesDay = dayFilter === 'ALL' || e.day === dayFilter;
      const matchesType = typeFilter === 'ALL' || (e.courseType || 'LECTURE') === typeFilter;
      return matchesSearch && matchesDay && matchesType;
    });
    return [...list].sort((a, b) => {
      if (sortBy === 'subject') return (a.subject || '').localeCompare(b.subject || '');
      if (sortBy === 'teacher') return (a.teacher || '').localeCompare(b.teacher || '');
      if (sortBy === 'room') return (a.room || '').localeCompare(b.room || '');
      if (sortBy === 'id') return (a.id || 0) - (b.id || 0);
      const dayDiff = (DAY_RANK[a.day] || 99) - (DAY_RANK[b.day] || 99);
      if (dayDiff !== 0) return dayDiff;
      return (a.startTime || '').localeCompare(b.startTime || '');
    });
  }, [entries, search, dayFilter, typeFilter, sortBy]);

  return (
    <div className="manage-page">
      <div className="page-intro">
        <div>
          <h1>Manage Timetable</h1>
          <p className="muted">Search, filter, edit, or delete timetable entries.</p>
        </div>
        <div className="header-actions">
          {entries.length > 0 && (
            <button className="danger-outline-btn" onClick={onClearAll}>
              <Trash2 size={15} /> Clear All
            </button>
          )}
          <button className="primary-btn" onClick={onAdd}>
            <Plus size={18} /> Add Timetable
          </button>
        </div>
      </div>

      <section className="panel table-panel">
        <div className="table-toolbar">
          <div>
            <h3>All Timetable Entries</h3>
            <p>Showing {filtered.length} of {entries.length} entries</p>
          </div>
          <div className="toolbar-controls">
            <select value={dayFilter} onChange={e => setDayFilter(e.target.value)} className="compact-select">
              <option value="ALL">All Days</option>
              {['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'].map(d => (
                <option key={d} value={d}>{d}</option>
              ))}
            </select>
            <select value={typeFilter} onChange={e => setTypeFilter(e.target.value)} className="compact-select">
              <option value="ALL">All Types</option>
              <option value="LECTURE">Lecture</option>
              <option value="LAB">Lab</option>
              <option value="TUTORIAL">Tutorial</option>
              <option value="SEMINAR">Seminar</option>
            </select>
            <select value={sortBy} onChange={e => setSortBy(e.target.value)} className="compact-select" aria-label="Sort entries">
              <option value="schedule">Sort: Schedule</option>
              <option value="subject">Sort: Subject</option>
              <option value="teacher">Sort: Teacher</option>
              <option value="room">Sort: Room</option>
              <option value="id">Sort: ID</option>
            </select>
            <div className="search-box">
              <Search size={17} />
              <input value={search} onChange={e => setSearch(e.target.value)} placeholder="Search subject, teacher, room..." />
            </div>
          </div>
        </div>

        {filtered.length === 0 ? (
          <div className="empty-state">
            <ClipboardList size={36} />
            <b>{entries.length ? 'No matching entries' : 'No timetable entries yet'}</b>
            <span>{entries.length ? 'Try clearing filters or changing your search.' : 'Add a timetable entry to get started.'}</span>
          </div>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>ID</th>
                  <th>SUBJECT</th>
                  <th>TYPE</th>
                  <th>TEACHER</th>
                  <th>DAY</th>
                  <th>TIME</th>
                  <th>ROOM / LAB</th>
                  <th>SECTION</th>
                  <th>STATUS</th>
                  <th>ACTIONS</th>
                </tr>
              </thead>
              <tbody>
                {filtered.map(e => {
                  const hasClash = conflictIds.has(e.id);
                  const type = (e.courseType || 'LECTURE').toUpperCase();
                  return (
                    <tr key={e.id} className={hasClash ? 'row-conflict' : ''}>
                      <td className="mono-cell">#{e.id}</td>
                      <td>
                        <b className="table-subject">{e.subject}</b>
                        {e.notes && <div className="table-note">{e.notes}</div>}
                      </td>
                      <td><span className={`type-chip ${type.toLowerCase()}`}>{type}</span></td>
                      <td>{e.teacher}</td>
                      <td><span className="day-pill">{e.day}</span></td>
                      <td className="mono-cell">{e.startTime} – {e.endTime}</td>
                      <td>{e.room}</td>
                      <td>{e.section}</td>
                      <td>
                        {hasClash ? (
                          <span className="status-pill clash"><AlertTriangle size={12} /> Conflict</span>
                        ) : (
                          <span className="status-pill ok">Clear</span>
                        )}
                      </td>
                      <td>
                        <div className="row-actions">
                          <button className="icon-btn edit" title="Edit" onClick={() => onEdit(e)}>
                            <Pencil size={15} />
                          </button>
                          <button className="icon-btn delete" title="Delete" onClick={() => onDelete(e)}>
                            <Trash2 size={15} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
