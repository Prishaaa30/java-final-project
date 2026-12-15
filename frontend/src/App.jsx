import { useCallback, useEffect, useState } from 'react';
import {
  LayoutDashboard, CalendarPlus, ClipboardList, GraduationCap, Menu, X,
  CalendarRange, AlertTriangle, FileText, Sun, Moon, CheckCircle2, XCircle,
  PanelLeftClose, PanelLeftOpen
} from 'lucide-react';
import './App.css';
import Dashboard from './pages/Dashboard.jsx';
import WeeklySchedule from './pages/WeeklySchedule.jsx';
import AddTimetable from './pages/AddTimetable.jsx';
import ManageTimetable from './pages/ManageTimetable.jsx';
import ConflictDetection from './components/ConflictDetection.jsx';
import ConflictReport from './components/ConflictReport.jsx';
import { fetchConflicts, changeConflictStatus } from './services/conflictService.js';
import {
  getAllTimetables, getStats, addTimetable, updateTimetable, deleteTimetable,
  clearAllTimetables, getDbInfo
} from './services/timetableService.js';

const PAGE_TITLES = {
  dashboard: 'Dashboard',
  weekly: 'Weekly Schedule',
  add: 'Add Timetable',
  manage: 'Manage Timetable',
  conflicts: 'Conflict Detection',
  report: 'Conflict Report'
};

export default function App() {
  const [page, setPage] = useState('dashboard');
  const [entries, setEntries] = useState([]);
  const [stats, setStats] = useState({
    totalEntries: 0, totalSubjects: 0, totalTeachers: 0, totalRooms: 0, conflicts: 0, unresolvedConflicts: 0
  });
  const [conflictData, setConflictData] = useState({ total: 0, unresolved: 0, resolved: 0, conflicts: [] });
  const [dbInfo, setDbInfo] = useState(null);
  const [editing, setEditing] = useState(null);
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const [sidebarCollapsed, setSidebarCollapsed] = useState(() => localStorage.getItem('tt_sidebar_collapsed') === 'true');
  const [error, setError] = useState('');
  const [toasts, setToasts] = useState([]);
  const [confirmModal, setConfirmModal] = useState(null);
  const [darkMode, setDarkMode] = useState(() => localStorage.getItem('tt_theme') === 'dark');

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', darkMode ? 'dark' : 'light');
    localStorage.setItem('tt_theme', darkMode ? 'dark' : 'light');
  }, [darkMode]);

  useEffect(() => {
    localStorage.setItem('tt_sidebar_collapsed', String(sidebarCollapsed));
  }, [sidebarCollapsed]);

  const notify = useCallback((message, kind = 'success') => {
    const id = Date.now() + Math.random();
    setToasts(prev => [...prev, { id, message, kind }]);
    setTimeout(() => {
      setToasts(prev => prev.filter(t => t.id !== id));
    }, 3400);
  }, []);

  const refresh = useCallback(async () => {
    try {
      const [list, numbers, conflictsRes, dbRes] = await Promise.all([
        getAllTimetables(),
        getStats(),
        fetchConflicts(),
        getDbInfo().catch(() => null)
      ]);
      setEntries(list);
      setStats(numbers);
      setConflictData(conflictsRes);
      setDbInfo(dbRes);
      setError('');
    } catch {
      setDbInfo(null);
      setError('Cannot connect to the backend server. Make sure it is running on http://localhost:8080.');
    }
  }, []);

  useEffect(() => { refresh(); }, [refresh]);

  const handleAdd = async (data) => {
    await addTimetable(data);
    await refresh();
    setPage('manage');
    setEditing(null);
    notify(`Saved "${data.subject}".`);
  };

  const handleUpdate = async (data) => {
    await updateTimetable(editing.id, data);
    await refresh();
    setEditing(null);
    setPage('manage');
    notify(`Updated "${data.subject}".`);
  };

  const askDelete = (entry) => {
    setConfirmModal({
      title: 'Delete Timetable Entry?',
      message: `Remove "${entry.subject}" (${entry.day} ${entry.startTime}–${entry.endTime})?`,
      confirmLabel: 'Delete Entry',
      onConfirm: async () => {
        await deleteTimetable(entry.id);
        await refresh();
        notify(`Deleted "${entry.subject}".`);
      }
    });
  };

  const askClearAll = () => {
    setConfirmModal({
      title: 'Clear All Entries?',
      message: 'This will delete all saved timetable entries and conflict statuses.',
      confirmLabel: 'Clear Everything',
      onConfirm: async () => {
        await clearAllTimetables();
        await refresh();
        notify('All timetable records cleared.');
      }
    });
  };

  const startEdit = (entry) => {
    setEditing(entry);
    setPage('add');
  };

  const navigate = (target) => {
    setPage(target);
    setEditing(null);
    setSidebarOpen(false);
  };

  const headerTitle = page === 'add' && editing ? 'Edit Timetable' : PAGE_TITLES[page];

  return (
    <div className={`app-shell ${sidebarCollapsed ? 'sidebar-collapsed' : ''}`}>
      <aside className={`sidebar ${sidebarOpen ? 'open' : ''}`} aria-hidden={sidebarCollapsed && !sidebarOpen ? true : undefined}>
        <div className="brand">
          <div className="brand-mark"><GraduationCap size={23} /></div>
          <div>
            <strong>TimeTable</strong>
            <span>Chitkara University</span>
          </div>
          <button
            className="sidebar-collapse-btn"
            onClick={() => setSidebarCollapsed(true)}
            title="Collapse sidebar"
            aria-label="Collapse sidebar"
          >
            <PanelLeftClose size={17} />
          </button>
          <button className="close-menu" onClick={() => setSidebarOpen(false)} aria-label="Close menu"><X /></button>
        </div>

        <div className="nav-label">WORKSPACE</div>
        <button className={`nav-item ${page === 'dashboard' ? 'active' : ''}`} onClick={() => navigate('dashboard')}>
          <LayoutDashboard size={18} /> Dashboard
        </button>
        <button className={`nav-item ${page === 'weekly' ? 'active' : ''}`} onClick={() => navigate('weekly')}>
          <CalendarRange size={18} /> Weekly Schedule
        </button>
        <button className={`nav-item ${page === 'add' ? 'active' : ''}`} onClick={() => navigate('add')}>
          <CalendarPlus size={18} /> {editing ? 'Edit Timetable' : 'Add Timetable'}
        </button>
        <button className={`nav-item ${page === 'manage' ? 'active' : ''}`} onClick={() => navigate('manage')}>
          <ClipboardList size={18} /> Manage Timetable
        </button>

        <div className="nav-label nav-label-spaced">CONFLICTS</div>
        <button className={`nav-item ${page === 'conflicts' ? 'active' : ''}`} onClick={() => navigate('conflicts')}>
          <AlertTriangle size={18} /> Conflict Detection
          {conflictData.unresolved > 0 && <span className="nav-badge">{conflictData.unresolved}</span>}
        </button>
        <button className={`nav-item ${page === 'report' ? 'active' : ''}`} onClick={() => navigate('report')}>
          <FileText size={18} /> Conflict Report
        </button>

        <div className="sidebar-bottom">
          <div className="profile-dot">CU</div>
          <div className="sidebar-meta">
            <b>Server Status</b>
            <span>{dbInfo?.connected ? 'Online' : 'Offline'}</span>
          </div>
          <button
            className="theme-toggle"
            onClick={() => setDarkMode(d => !d)}
            title={darkMode ? 'Switch to light mode' : 'Switch to dark mode'}
          >
            {darkMode ? <Sun size={16} /> : <Moon size={16} />}
          </button>
        </div>
      </aside>

      {sidebarOpen && <div className="scrim" onClick={() => setSidebarOpen(false)} />}

      <main className="main-area">
        <header className="topbar">
          <button className="menu-button" onClick={() => setSidebarOpen(true)} aria-label="Open menu"><Menu /></button>
          <button
            className="sidebar-toggle-btn"
            onClick={() => setSidebarCollapsed(c => !c)}
            title={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-label={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            aria-expanded={!sidebarCollapsed}
          >
            {sidebarCollapsed ? <PanelLeftOpen size={18} /> : <PanelLeftClose size={18} />}
          </button>
          <div>
            <h2>{headerTitle}</h2>
          </div>
          <div className="top-right">
            <div className="db-status-pill" title={dbInfo?.databaseProduct || 'JDBC Database'}>
              <span className={`online-dot ${dbInfo?.connected ? '' : 'offline'}`} />
              {dbInfo?.connected ? `${dbInfo.engine || 'JDBC'} Online (${stats.totalEntries} classes)` : 'Backend Offline'}
            </div>
          </div>
        </header>

        {error && <div className="error-banner">{error}</div>}

        <div className="page-content">
          {page === 'dashboard' && (
            <Dashboard
              stats={stats}
              entries={entries}
              onNavigate={navigate}
            />
          )}
          {page === 'weekly' && (
            <WeeklySchedule
              entries={entries}
              conflicts={conflictData.conflicts}
              onEdit={startEdit}
              onAdd={() => navigate('add')}
              onNavigateConflicts={() => navigate('conflicts')}
            />
          )}
          {page === 'add' && (
            <AddTimetable
              onSubmit={editing ? handleUpdate : handleAdd}
              editing={editing}
              onCancel={() => navigate('dashboard')}
            />
          )}
          {page === 'manage' && (
            <ManageTimetable
              entries={entries}
              conflicts={conflictData.conflicts}
              onEdit={startEdit}
              onDelete={askDelete}
              onAdd={() => navigate('add')}
              onClearAll={askClearAll}
            />
          )}
          {page === 'conflicts' && (
            <>
              <div className="stats-grid conflict-stats">
                <div className="stat-card">
                  <div className="stat-label">Total Conflicts</div>
                  <div className="stat-number">{conflictData.total}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Unresolved</div>
                  <div className="stat-number text-danger">{conflictData.unresolved}</div>
                </div>
                <div className="stat-card">
                  <div className="stat-label">Resolved</div>
                  <div className="stat-number text-success">{conflictData.resolved}</div>
                </div>
              </div>
              <ConflictDetection
                conflicts={conflictData.conflicts}
                onRefresh={refresh}
                onRescheduled={async () => {
                  await refresh();
                  notify('Entry rescheduled to conflict-free slot!');
                }}
                onToggleStatus={async (item, note) => {
                  const nextStatus = item.status === 'RESOLVED' ? 'UNRESOLVED' : 'RESOLVED';
                  await changeConflictStatus(item.key, nextStatus, note);
                  await refresh();
                  notify(`Conflict marked ${nextStatus.toLowerCase()}.`);
                }}
              />
            </>
          )}
          {page === 'report' && (
            <ConflictReport conflicts={conflictData.conflicts} conflictData={conflictData} />
          )}
        </div>

        <footer className="footer">
          Timetable Conflict Detector <span>•</span> Chitkara University
        </footer>
      </main>

      {confirmModal && (
        <div className="modal-backdrop" onClick={() => setConfirmModal(null)}>
          <div className="modal-box" onClick={e => e.stopPropagation()}>
            <h3>{confirmModal.title}</h3>
            <p>{confirmModal.message}</p>
            <div className="modal-actions">
              <button className="secondary-btn" onClick={() => setConfirmModal(null)}>Cancel</button>
              <button
                className="danger-btn"
                onClick={async () => {
                  const fn = confirmModal.onConfirm;
                  setConfirmModal(null);
                  await fn();
                }}
              >
                {confirmModal.confirmLabel}
              </button>
            </div>
          </div>
        </div>
      )}

      <div className="toast-stack">
        {toasts.map(t => (
          <div className={`toast-item ${t.kind}`} key={t.id}>
            {t.kind === 'error' ? <XCircle size={16} /> : <CheckCircle2 size={16} />}
            <span>{t.message}</span>
          </div>
        ))}
      </div>
    </div>
  );
}
