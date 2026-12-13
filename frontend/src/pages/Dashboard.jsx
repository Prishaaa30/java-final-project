import {
  CalendarDays, BookOpen, Users, DoorOpen, AlertTriangle, Plus,
  ClipboardList, ArrowUpRight, CalendarRange
} from 'lucide-react';

const cards = [
  { key: 'totalEntries', label: 'Total Entries', icon: CalendarDays, tone: 'purple', foot: 'Saved classes' },
  { key: 'totalSubjects', label: 'Unique Subjects', icon: BookOpen, tone: 'blue', foot: 'Total subjects' },
  { key: 'totalTeachers', label: 'Faculty Members', icon: Users, tone: 'green', foot: 'Teachers assigned' },
  { key: 'totalRooms', label: 'Rooms & Labs', icon: DoorOpen, tone: 'orange', foot: 'Rooms used' },
  { key: 'unresolvedConflicts', label: 'Active Conflicts', icon: AlertTriangle, tone: 'red', foot: 'Needs attention' }
];

const DAYS = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];

export default function Dashboard({ stats, entries, onNavigate }) {
  const dayCounts = DAYS.map(day => ({
    day: day.slice(0, 3),
    fullDay: day,
    count: entries.filter(e => e.day === day).length
  }));
  const maxDayCount = Math.max(1, ...dayCounts.map(d => d.count));

  return (
    <div className="dashboard-page">
      <div className="welcome-row">
        <div>
          <h1>Timetable Dashboard</h1>
          <p className="muted">View classes, check weekly schedules, and find timetable conflicts.</p>
        </div>
        <div className="header-actions">
          <button className="primary-btn" onClick={() => onNavigate('add')}>
            <Plus size={18} /> Add Timetable
          </button>
        </div>
      </div>

      <div className="stats-grid">
        {cards.map(({ key, label, icon: Icon, tone, foot }) => (
          <div className="stat-card" key={key}>
            <div className={`stat-icon ${tone}`}><Icon size={21} /></div>
            <div className="stat-label">{label}</div>
            <div className="stat-number">{stats[key] ?? 0}</div>
            <div className="stat-foot">{foot} <ArrowUpRight size={13} /></div>
          </div>
        ))}
      </div>

      <div className="dashboard-lower">
        <section className="panel recent-panel">
          <div className="panel-heading">
            <div>
              <h3>Recent Timetable Entries</h3>
              <p>Recently added classes</p>
            </div>
            <button className="text-btn" onClick={() => onNavigate('manage')}>
              View all <ArrowUpRight size={15} />
            </button>
          </div>
          {entries.length === 0 ? (
            <div className="empty-state">
              <CalendarDays size={36} />
              <b>No timetable entries yet</b>
              <span>Add your first class to see it here.</span>
            </div>
          ) : (
            <div className="recent-list">
              {entries.slice(-5).reverse().map(e => (
                <div className="recent-row" key={e.id}>
                  <div className="subject-badge">{(e.subject || '?').slice(0, 1).toUpperCase()}</div>
                  <div className="recent-main">
                    <b>{e.subject} <span className={`type-chip ${(e.courseType || 'LECTURE').toLowerCase()}`}>{e.courseType || 'LECTURE'}</span></b>
                    <span>{e.teacher} · {e.section} · {e.room}</span>
                  </div>
                  <div className="recent-time">
                    {e.day}
                    <span>{e.startTime} - {e.endTime}</span>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="panel actions-panel">
          <div className="panel-heading">
            <div>
              <h3>Quick Actions</h3>
              <p>Jump to a section</p>
            </div>
          </div>
          <button className="quick-action" onClick={() => onNavigate('weekly')}>
            <span className="quick-icon purple"><CalendarRange size={18} /></span>
            <span><b>Weekly Schedule</b><small>View Mon–Sat class schedule</small></span>
            <ArrowUpRight size={17} />
          </button>
          <button className="quick-action" onClick={() => onNavigate('conflicts')}>
            <span className="quick-icon red-soft"><AlertTriangle size={18} /></span>
            <span><b>Conflict Detection</b><small>{stats.unresolvedConflicts ?? 0} unresolved conflicts</small></span>
            <ArrowUpRight size={17} />
          </button>
          <button className="quick-action" onClick={() => onNavigate('manage')}>
            <span className="quick-icon blue"><ClipboardList size={18} /></span>
            <span><b>Manage Timetable</b><small>Search, filter, and edit entries</small></span>
            <ArrowUpRight size={17} />
          </button>
        </section>
      </div>

      <section className="panel dashboard-single-panel">
        <div className="panel-heading">
          <div>
            <h3>Classes Per Day</h3>
            <p>Total classes scheduled each day</p>
          </div>
          <button className="text-btn" onClick={() => onNavigate('weekly')}>
            View Schedule <ArrowUpRight size={15} />
          </button>
        </div>
        <div className="day-chart">
          {dayCounts.map(d => (
            <div className="day-bar-col" key={d.day} title={`${d.fullDay}: ${d.count} classes`}>
              <span className="day-bar-val">{d.count}</span>
              <div className="day-bar-track">
                <div
                  className="day-bar-fill"
                  style={{ height: `${d.count === 0 ? 6 : Math.max(16, (d.count / maxDayCount) * 100)}%` }}
                />
              </div>
              <span className="day-bar-label">{d.day}</span>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
