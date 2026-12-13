import { useState } from 'react';
import { Wand2, CheckCircle2, RotateCcw, RefreshCw, Clock, Sparkles } from 'lucide-react';
import { suggestFreeSlots, rescheduleEntry } from '../services/conflictService.js';

export default function ConflictDetection({ conflicts, onToggleStatus, onRefresh, onRescheduled }) {
  const [type, setType] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [notesByKey, setNotesByKey] = useState({});
  const [suggestionsState, setSuggestionsState] = useState({});
  const [busyEntryId, setBusyEntryId] = useState(null);

  const visible = conflicts.filter(c =>
    (type === 'ALL' || c.type === type) &&
    (statusFilter === 'ALL' || c.status === statusFilter)
  );

  const time = e => `${e.startTime}–${e.endTime}`;

  const loadSuggestions = async (conflictKey, entryId) => {
    setSuggestionsState(prev => ({
      ...prev,
      [conflictKey]: { loading: true, entryId, slots: [] }
    }));
    try {
      const slots = await suggestFreeSlots(entryId);
      setSuggestionsState(prev => ({
        ...prev,
        [conflictKey]: { loading: false, entryId, slots }
      }));
    } catch (err) {
      setSuggestionsState(prev => ({
        ...prev,
        [conflictKey]: { loading: false, entryId, slots: [], error: err.message }
      }));
    }
  };

  const applySuggestion = async (conflictKey, entryId, slot) => {
    try {
      setBusyEntryId(entryId);
      await rescheduleEntry(entryId, slot);
      setSuggestionsState(prev => {
        const next = { ...prev };
        delete next[conflictKey];
        return next;
      });
      await onRescheduled();
    } finally {
      setBusyEntryId(null);
    }
  };

  return (
    <section className="panel conflict-panel">
      <div className="conflict-controls">
        <div>
          <h3>Detected Conflicts</h3>
          <p>View overlapping classes and find free time slots</p>
        </div>
        <div className="toolbar-controls">
          <select value={type} onChange={e => setType(e.target.value)}>
            <option value="ALL">All Types</option>
            <option value="ROOM">Room</option>
            <option value="TEACHER">Teacher</option>
            <option value="SECTION">Section</option>
            <option value="DUPLICATE">Duplicate</option>
          </select>
          <select value={statusFilter} onChange={e => setStatusFilter(e.target.value)}>
            <option value="ALL">All Statuses</option>
            <option value="UNRESOLVED">Unresolved</option>
            <option value="RESOLVED">Resolved</option>
          </select>
          <button className="secondary-btn" onClick={onRefresh}>
            <RefreshCw size={15} /> Refresh Scan
          </button>
        </div>
      </div>

      {!visible.length ? (
        <div className="empty-state">
          <CheckCircle2 size={38} />
          <b>No matching conflicts found</b>
          <span>Your current timetable has no overlaps matching these filters.</span>
        </div>
      ) : (
        <div className="conflict-list">
          {visible.map(c => {
            const activeSuggestion = suggestionsState[c.key];
            const noteValue = notesByKey[c.key] ?? c.resolutionNote ?? '';
            return (
              <article className={`conflict-card ${c.status.toLowerCase()}`} key={c.key}>
                <div className="conflict-head">
                  <div className="conflict-badges">
                    <span className={`conflict-tag ${c.type.toLowerCase()}`}>{c.type}</span>
                    {c.severity && (
                      <span className={`severity-tag ${c.severity.toLowerCase()}`}>{c.severity}</span>
                    )}
                    {c.overlapMinutes > 0 && (
                      <span className="overlap-pill"><Clock size={12} /> {c.overlapMinutes} min overlap</span>
                    )}
                  </div>
                  <span className={`conflict-status ${c.status.toLowerCase()}`}>{c.status}</span>
                </div>

                <p className="conflict-desc">{c.description}</p>

                <div className="conflict-entries-grid">
                  {[c.entry1, c.entry2].map((e, i) => (
                    <div className="conflict-entry-box" key={e.id || i}>
                      <div className="entry-box-head">
                        <b>Entry {i + 1} · #{e.id}</b>
                        <button
                          type="button"
                          className="mini-magic-btn"
                          onClick={() => loadSuggestions(c.key, e.id)}
                          title="Find conflict-free slot for this class"
                        >
                          <Wand2 size={13} /> Find Free Slot
                        </button>
                      </div>
                      <div className="entry-box-title">{e.subject}</div>
                      <div className="entry-box-meta">
                        {e.teacher} · {e.room} · {e.section}
                      </div>
                      <div className="entry-box-time">
                        {e.day} {time(e)}
                      </div>
                    </div>
                  ))}
                </div>

                {activeSuggestion && (
                  <div className="suggestions-drawer">
                    <div className="suggestions-head">
                      <Sparkles size={15} />
                      <strong>
                        Free Slots for Entry #{activeSuggestion.entryId}
                      </strong>
                    </div>
                    {activeSuggestion.loading ? (
                      <div className="muted">Scanning for free slots...</div>
                    ) : activeSuggestion.slots.length === 0 ? (
                      <div className="muted">No automatic open slots found between 08:00 and 19:00.</div>
                    ) : (
                      <div className="suggestions-grid">
                        {activeSuggestion.slots.map((slot, idx) => (
                          <div className="suggestion-chip" key={idx}>
                            <div>
                              <b>{slot.day} · {slot.startTime}–{slot.endTime}</b>
                              <span>{slot.room} {slot.sameDay ? '(Same day)' : ''}</span>
                            </div>
                            <button
                              type="button"
                              className="primary-btn xs-btn"
                              disabled={busyEntryId === activeSuggestion.entryId}
                              onClick={() => applySuggestion(c.key, activeSuggestion.entryId, slot)}
                            >
                              Apply Fix
                            </button>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                )}

                <div className="conflict-footer-actions">
                  <input
                    className="resolution-note-input"
                    placeholder="Add a note (optional)..."
                    value={noteValue}
                    onChange={e => setNotesByKey(prev => ({ ...prev, [c.key]: e.target.value }))}
                  />
                  <button
                    className={c.status === 'RESOLVED' ? 'secondary-btn' : 'primary-btn'}
                    onClick={() => onToggleStatus(c, noteValue)}
                  >
                    {c.status === 'RESOLVED' ? (
                      <><RotateCcw size={15} /> Mark Unresolved</>
                    ) : (
                      <><CheckCircle2 size={15} /> Mark Resolved</>
                    )}
                  </button>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </section>
  );
}
