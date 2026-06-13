/** API base: works when served from Java server or when HTML is opened from disk. */
const API = (() => {
  if (window.location.protocol === 'file:') {
    return 'http://localhost:8080/api';
  }
  return `${window.location.origin}/api`;
})();

async function request(path, options = {}) {
  const response = await fetch(API + path, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  if (response.status === 204) return null;
  const data = await response.json();
  if (!response.ok) {
    throw new Error(data.error || response.statusText);
  }
  return data;
}

export const api = {
  dashboard: () => request('/dashboard'),
  week: (start) => request('/schedule/week' + (start ? `?start=${start}` : '')),
  publish: (periodId) => request('/schedule/publish', { method: 'POST', body: JSON.stringify({ periodId }) }),
  unpublish: (periodId) => request('/schedule/unpublish', { method: 'POST', body: JSON.stringify({ periodId }) }),
  generateWeek: (periodId) => request('/schedule/generate', { method: 'POST', body: JSON.stringify({ periodId }) }),
  autoAssign: (periodId) => request('/schedule/auto-assign', { method: 'POST', body: JSON.stringify({ periodId }) }),
  employees: (activeOnly = true) => request('/employees?activeOnly=' + activeOnly),
  createEmployee: (body) => request('/employees', { method: 'POST', body: JSON.stringify(body) }),
  updateEmployee: (id, body) => request(`/employees/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  deleteEmployee: (id) => request(`/employees/${id}`, { method: 'DELETE' }),
  templates: () => request('/templates'),
  createTemplate: (body) => request('/templates', { method: 'POST', body: JSON.stringify(body) }),
  updateTemplate: (id, body) => request(`/templates/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  deleteTemplate: (id) => request(`/templates/${id}`, { method: 'DELETE' }),
  addShift: (body) => request('/shifts', { method: 'POST', body: JSON.stringify(body) }),
  addShiftFromTemplate: (body) => request('/shifts/from-template', { method: 'POST', body: JSON.stringify(body) }),
  deleteShift: (id) => request(`/shifts/${id}`, { method: 'DELETE' }),
  assign: (shiftId, employeeId) => request('/assignments', { method: 'POST', body: JSON.stringify({ shiftId, employeeId }) }),
  unassign: (id) => request(`/assignments/${id}`, { method: 'DELETE' }),
  listTimeOff: () => request('/employees/time-off'),
  addTimeOff: (body) => request('/employees/time-off', { method: 'POST', body: JSON.stringify(body) }),
  deleteTimeOff: (id) => request(`/employees/time-off/${id}`, { method: 'DELETE' }),
  listTrades: () => request('/shifts/trades'),
  createTrade: (body) => request('/shifts/trades', { method: 'POST', body: JSON.stringify(body) }),
  approveTrade: (tradeId, accepterEmployeeId) => request('/shifts/trades/approve', { method: 'POST', body: JSON.stringify({ tradeId, accepterEmployeeId }) }),
};

export function mondayOf(date = new Date()) {
  const d = new Date(date);
  const day = d.getDay();
  const diff = d.getDate() - day + (day === 0 ? -6 : 1);
  d.setDate(diff);
  return d.toISOString().slice(0, 10);
}

export function formatDate(iso) {
  return new Date(iso + 'T12:00:00').toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' });
}

export function showError(message) {
  showToast(message, 'error');
}

export function showMessage(message) {
  showToast(message, 'info');
}

function showToast(message, type = 'error') {
  const el = document.getElementById('toast');
  if (!el) {
    alert(message);
    return;
  }
  el.textContent = message;
  el.classList.remove('info');
  if (type === 'info') {
    el.classList.add('info');
  }
  el.classList.add('visible');
  setTimeout(() => el.classList.remove('visible'), 4000);
}
