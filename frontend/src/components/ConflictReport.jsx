import { Printer, CheckCircle2 } from 'lucide-react';

export default function ConflictReport({ conflicts, conflictData }) {
  const generatedAt = new Date().toLocaleString();

  return (
    <section className="panel conflict-panel print-report">
      <div className="conflict-controls">
        <div>
          <h3>Conflict Summary Report</h3>
          <p>Printable report generated on {generatedAt}</p>
        </div>
        <button className="primary-btn no-print" onClick={() => window.print()}>
          <Printer size={16} /> Print Report
        </button>
      </div>

      <div className="report-summary-bar">
        <div><span>Total Conflicts</span><b>{conflictData?.total ?? conflicts.length}</b></div>
        <div><span>Unresolved</span><b className="text-danger">{conflictData?.unresolved ?? 0}</b></div>
        <div><span>Resolved</span><b className="text-success">{conflictData?.resolved ?? 0}</b></div>
      </div>

      {conflicts.length === 0 ? (
        <div className="empty-state">
          <CheckCircle2 size={36} />
          <b>Zero conflicts to report</b>
          <span>All scheduled timetable entries are conflict-free.</span>
        </div>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>TYPE</th>
                <th>SEVERITY</th>
                <th>ENTRY 1</th>
                <th>ENTRY 2</th>
                <th>DESCRIPTION</th>
                <th>STATUS / NOTE</th>
              </tr>
            </thead>
            <tbody>
              {conflicts.map(c => (
                <tr key={c.key}>
                  <td><span className={`conflict-tag ${c.type.toLowerCase()}`}>{c.type}</span></td>
                  <td>{c.severity || 'HIGH'}</td>
                  <td>
                    <b>{c.entry1.subject}</b>
                    <div className="table-note">{c.entry1.teacher} · {c.entry1.day} {c.entry1.startTime}–{c.entry1.endTime} · {c.entry1.room}</div>
                  </td>
                  <td>
                    <b>{c.entry2.subject}</b>
                    <div className="table-note">{c.entry2.teacher} · {c.entry2.day} {c.entry2.startTime}–{c.entry2.endTime} · {c.entry2.room}</div>
                  </td>
                  <td>{c.description}</td>
                  <td>
                    <span className={`conflict-status ${c.status.toLowerCase()}`}>{c.status}</span>
                    {c.resolutionNote && <div className="table-note">{c.resolutionNote}</div>}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
