import { api, showError } from './api.js';

let employees = [];
let timeoffs = [];

const selectEmp = document.getElementById('select-employee');
const tableBody = document.getElementById('timeoff-table-body');
const form = document.getElementById('add-timeoff-form');

async function load() {
  try {
    employees = await api.employees();
    timeoffs = await api.listTimeOff();

    // Populate dropdown
    selectEmp.innerHTML = '<option value="">Select employee…</option>' + 
      employees.map(e => `<option value="${e.id}">${e.name} (${e.roleTitle})</option>`).join('');

    renderTable();
  } catch (err) {
    showError(err.message);
  }
}

function renderTable() {
  if (!timeoffs.length) {
    tableBody.innerHTML = '<tr><td colspan="5" class="muted" style="text-align:center;">No time-off requests registered.</td></tr>';
    return;
  }

  const empMap = Object.fromEntries(employees.map(e => [e.id, e.name]));

  tableBody.innerHTML = timeoffs.map(t => `
    <tr>
      <td><strong>${empMap[t.employeeId] || `Employee #${t.employeeId}`}</strong></td>
      <td>${t.requestDate}</td>
      <td>${t.reason || '<span class="muted">—</span>'}</td>
      <td><span class="badge ok">${t.status}</span></td>
      <td>
        <button type="button" class="btn small danger delete-btn" data-id="${t.id}">Remove</button>
      </td>
    </tr>
  `).join('');

  tableBody.querySelectorAll('.delete-btn').forEach(btn => {
    btn.addEventListener('click', async () => {
      if (!confirm('Remove this time-off request?')) return;
      try {
        await api.deleteTimeOff(Number(btn.dataset.id));
        timeoffs = await api.listTimeOff();
        renderTable();
      } catch (err) {
        showError(err.message);
      }
    });
  });
}

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  const fd = new FormData(e.target);
  try {
    await api.addTimeOff({
      employeeId: Number(fd.get('employeeId')),
      requestDate: fd.get('requestDate'),
      reason: fd.get('reason'),
      status: 'APPROVED'
    });
    form.reset();
    timeoffs = await api.listTimeOff();
    renderTable();
  } catch (err) {
    showError(err.message);
  }
});

load();
