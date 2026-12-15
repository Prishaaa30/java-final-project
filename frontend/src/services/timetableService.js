const API = 'http://localhost:8080/api/timetables';

async function request(url, options = {}) {
  const response = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  });
  if (!response.ok) {
    let message = 'Something went wrong.';
    try {
      const data = await response.json();
      message = data.message || message;
    } catch {}
    throw new Error(message);
  }
  if (response.status === 204) return null;
  return response.json();
}

export const getAllTimetables = () => request(API);
export const searchTimetables = (q = '', sortBy = 'schedule', order = 'asc') => {
  const params = new URLSearchParams({ q, sortBy, order });
  return request(`${API}/search?${params.toString()}`);
};
export const getStats = () => request(`${API}/stats`);
export const addTimetable = (data) => request(API, { method: 'POST', body: JSON.stringify(data) });
export const updateTimetable = (id, data) => request(`${API}/${id}`, { method: 'PUT', body: JSON.stringify(data) });
export const deleteTimetable = (id) => request(`${API}/${id}`, { method: 'DELETE' });
export const clearAllTimetables = () => request(`${API}/all`, { method: 'DELETE' });
export const getWeeklyTimetable = () => request(`${API}/weekly`);
export const getDbInfo = () => request(`${API}/db-info`);
export const previewConflicts = (candidate, excludeId = null) => {
  const qs = excludeId ? `?excludeId=${excludeId}` : '';
  return request(`${API}/check-conflicts${qs}`, { method: 'POST', body: JSON.stringify(candidate) });
};
