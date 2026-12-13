const BASE = 'http://localhost:8080/api/timetables/conflicts';
const API = 'http://localhost:8080/api/timetables';

async function request(url, options = {}) {
  const res = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.message || 'Request failed');
  return data;
}

export const fetchConflicts = () => request(BASE);

export const changeConflictStatus = (key, status, resolutionNote = '') =>
  request(`${BASE}/${encodeURIComponent(key)}`, {
    method: 'PATCH',
    body: JSON.stringify({ status, resolutionNote })
  });

export const suggestFreeSlots = (entryId) => request(`${BASE}/suggestions/${entryId}`);

export const rescheduleEntry = (entryId, slot) =>
  request(`${API}/${entryId}/reschedule`, {
    method: 'POST',
    body: JSON.stringify(slot)
  });
