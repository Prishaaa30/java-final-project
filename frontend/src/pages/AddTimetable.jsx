import { useEffect, useState } from 'react';
import { CalendarPlus, Save, ArrowLeft, AlertTriangle, CheckCircle2 } from 'lucide-react';
import { previewConflicts } from '../services/timetableService.js';

const empty = {
  teacher: '',
  subject: '',
  day: 'Monday',
  startTime: '09:00',
  endTime: '10:00',
  room: '',
  section: '',
  courseType: 'LECTURE',
  notes: ''
};

function addMinutes(timeStr, mins) {
  if (!timeStr || !timeStr.includes(':')) return '10:00';
  const [h, m] = timeStr.split(':').map(Number);
  const total = Math.min(23 * 60 + 59, h * 60 + m + mins);
  const hh = String(Math.floor(total / 60)).padStart(2, '0');
  const mm = String(total % 60).padStart(2, '0');
  return `${hh}:${mm}`;
}

export default function AddTimetable({ onSubmit, editing, onCancel }) {
  const [form, setForm] = useState(empty);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [liveWarnings, setLiveWarnings] = useState([]);

  useEffect(() => {
    setForm(editing ? { ...empty, ...editing, notes: editing.notes || '', courseType: editing.courseType || 'LECTURE' } : empty);
    setMessage('');
    setLiveWarnings([]);
  }, [editing]);

  // Live pre-save conflict check
  useEffect(() => {
    const ready = form.teacher.trim() && form.subject.trim() && form.room.trim()
      && form.section.trim() && form.startTime && form.endTime && form.endTime > form.startTime;
    if (!ready) {
      setLiveWarnings([]);
      return;
    }
    const timer = setTimeout(async () => {
      try {
        const res = await previewConflicts(form, editing?.id || null);
        setLiveWarnings(res.warnings || []);
      } catch {
        setLiveWarnings([]);
      }
    }, 280);
    return () => clearTimeout(timer);
  }, [form, editing]);

  const change = (e) => setForm({ ...form, [e.target.name]: e.target.value });

  const applyDuration = (mins) => {
    setForm(prev => ({ ...prev, endTime: addMinutes(prev.startTime, mins) }));
  };

  const submit = async (e) => {
    e.preventDefault();
    setMessage('');
    const required = ['teacher', 'subject', 'day', 'startTime', 'endTime', 'room', 'section'];
    if (required.some(k => !String(form[k] || '').trim())) {
      setMessage('Please fill in all required fields.');
      return;
    }
    if (form.endTime <= form.startTime) {
      setMessage('End time must be later than start time.');
      return;
    }
    try {
      setBusy(true);
      await onSubmit(form);
    } catch (err) {
      setMessage(err.message || 'Unable to save entry.');
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="form-page">
      <div className="page-intro">
        <div>
          <h1>{editing ? 'Edit Timetable Entry' : 'Add Timetable'}</h1>
          <p className="muted">Fill in the class details below.</p>
        </div>
        <button className="secondary-btn" onClick={onCancel}><ArrowLeft size={17} /> Back</button>
      </div>

      <form className="panel form-panel" onSubmit={submit}>
        <div className="form-title">
          <div className="form-title-icon"><CalendarPlus /></div>
          <div>
            <h3>Class Details</h3>
            <p>Fields marked with * are required</p>
          </div>
        </div>

        {message && <div className="form-error">{message}</div>}

        {liveWarnings.length > 0 ? (
          <div className="live-warning-box">
            <div className="live-warning-head">
              <AlertTriangle size={17} />
              <strong>Potential Schedule Conflict Detected ({liveWarnings.length})</strong>
            </div>
            <ul>
              {liveWarnings.map((w, idx) => (
                <li key={idx}><span className={`conflict-tag ${w.type.toLowerCase()}`}>{w.type}</span> {w.message}</li>
              ))}
            </ul>
            <small>You can adjust the time/room now or still save to track it in Conflict Detection.</small>
          </div>
        ) : (
          form.teacher.trim() && form.room.trim() && form.section.trim() && form.endTime > form.startTime && (
            <div className="live-clear-box">
              <CheckCircle2 size={16} /> No conflicts detected for this time slot.
            </div>
          )
        )}

        <div className="form-grid">
          <label>
            Teacher Name *
            <input name="teacher" value={form.teacher} onChange={change} placeholder="e.g. Dr. Ananya Sharma" />
          </label>
          <label>
            Subject *
            <input name="subject" value={form.subject} onChange={change} placeholder="e.g. Data Structures" />
          </label>
          <label>
            Day *
            <select name="day" value={form.day} onChange={change}>
              {['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'].map(d => (
                <option key={d}>{d}</option>
              ))}
            </select>
          </label>
          <label>
            Session Type *
            <select name="courseType" value={form.courseType} onChange={change}>
              <option value="LECTURE">Lecture</option>
              <option value="LAB">Lab / Practical</option>
              <option value="TUTORIAL">Tutorial</option>
              <option value="SEMINAR">Seminar</option>
            </select>
          </label>
          <label>
            Start Time *
            <input type="time" name="startTime" value={form.startTime} onChange={change} />
          </label>
          <label>
            End Time *
            <div className="time-with-presets">
              <input type="time" name="endTime" value={form.endTime} onChange={change} />
              <div className="preset-row">
                <button type="button" className="preset-pill" onClick={() => applyDuration(45)}>45m</button>
                <button type="button" className="preset-pill" onClick={() => applyDuration(60)}>1h</button>
                <button type="button" className="preset-pill" onClick={() => applyDuration(90)}>1.5h</button>
                <button type="button" className="preset-pill" onClick={() => applyDuration(120)}>2h</button>
              </div>
            </div>
          </label>
          <label>
            Room / Lab *
            <input name="room" value={form.room} onChange={change} placeholder="e.g. Lab 301 / Room 102" />
          </label>
          <label>
            Section / Class *
            <input name="section" value={form.section} onChange={change} placeholder="e.g. CSE-3A" />
          </label>
          <label className="full-width">
            Notes (Optional)
            <input name="notes" value={form.notes} onChange={change} placeholder="Optional syllabus topic, equipment, or room notes" />
          </label>
        </div>

        <div className="form-actions">
          <button type="button" className="secondary-btn" onClick={onCancel}>Cancel</button>
          <button className="primary-btn" disabled={busy}>
            <Save size={17} /> {busy ? 'Saving...' : editing ? 'Update Entry' : 'Save Timetable'}
          </button>
        </div>
      </form>
    </div>
  );
}
