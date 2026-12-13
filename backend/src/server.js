import express from 'express';
import cors from 'cors';
import * as service from './timetableService.js';

const app = express();
const PORT = Number(process.env.PORT) || 8080;

app.use(cors());
app.use(express.json());

function handleError(res, err) {
  if (err instanceof service.ValidationError) {
    return res.status(400).json({ message: err.message });
  }
  console.error(err);
  return res.status(500).json({ message: 'Internal server error.' });
}

app.get('/api/timetables', (_req, res) => {
  res.json(service.getAllTimetables());
});

app.post('/api/timetables', (req, res) => {
  try {
    res.json(service.addTimetable(req.body));
  } catch (err) {
    handleError(res, err);
  }
});

app.delete('/api/timetables/all', (_req, res) => {
  const removed = service.clearAll();
  res.json({ message: `Cleared ${removed} entries`, removed });
});

app.post('/api/timetables/seed', (_req, res) => {
  res.json(service.seedSampleData());
});

app.post('/api/timetables/import', (req, res) => {
  try {
    res.json(service.bulkImport(req.body));
  } catch (err) {
    handleError(res, err);
  }
});

app.get('/api/timetables/export/csv', (_req, res) => {
  res.setHeader('Content-Disposition', 'attachment; filename="timetable-export.csv"');
  res.type('text/csv').send(service.exportCsv());
});

app.get('/api/timetables/stats', (_req, res) => {
  res.json(service.getStats());
});

app.get('/api/timetables/analytics', (_req, res) => {
  res.json(service.getAnalytics());
});

app.get('/api/timetables/activity', (req, res) => {
  res.json(service.getRecentActivity(req.query.limit ?? 15));
});

app.get('/api/timetables/db-info', (_req, res) => {
  res.json(service.getDatabaseInfo());
});

app.get('/api/timetables/conflicts', (_req, res) => {
  res.json(service.conflictSummary());
});

app.post('/api/timetables/check-conflicts', (req, res) => {
  try {
    const excludeId = req.query.excludeId ? Number(req.query.excludeId) : null;
    const warnings = service.previewConflicts(req.body, Number.isFinite(excludeId) ? excludeId : null);
    res.json({ hasConflicts: warnings.length > 0, warnings });
  } catch (err) {
    handleError(res, err);
  }
});

app.get('/api/timetables/conflicts/suggestions/:entryId', (req, res) => {
  try {
    res.json(service.suggestFreeSlots(Number(req.params.entryId)));
  } catch (err) {
    handleError(res, err);
  }
});

app.patch('/api/timetables/conflicts/:key', (req, res) => {
  try {
    const key = decodeURIComponent(req.params.key);
    res.json(service.updateConflictStatus(key, req.body?.status, req.body?.resolutionNote ?? ''));
  } catch (err) {
    handleError(res, err);
  }
});

app.get('/api/timetables/weekly', (_req, res) => {
  res.json(service.weeklyIndex());
});

app.get('/api/timetables/filter/:field/:value', (req, res) => {
  const { field, value } = req.params;
  if (!['teacher', 'subject', 'room', 'section', 'day'].includes(field)) {
    return res.status(400).json({ message: 'Use teacher, subject, room, section, or day' });
  }
  return res.json(service.filterTimetables(field, value));
});

app.put('/api/timetables/:id', (req, res) => {
  try {
    res.json(service.updateTimetable(Number(req.params.id), req.body));
  } catch (err) {
    handleError(res, err);
  }
});

app.delete('/api/timetables/:id', (req, res) => {
  if (service.deleteTimetable(Number(req.params.id))) {
    return res.json({ message: 'Deleted successfully' });
  }
  return res.status(404).end();
});

app.post('/api/timetables/:id/reschedule', (req, res) => {
  try {
    res.json(service.rescheduleEntry(Number(req.params.id), req.body ?? {}));
  } catch (err) {
    handleError(res, err);
  }
});

app.listen(PORT, () => {
  console.log(`Timetable backend running on http://localhost:${PORT}`);
});
