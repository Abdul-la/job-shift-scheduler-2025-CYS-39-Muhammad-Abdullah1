import { api, showError } from './api.js';

const tbody = document.querySelector('#employees-table tbody');
const form = document.getElementById('employee-form');

async function load() {
  try {
    const list = await api.employees(false);
    tbody.innerHTML = list.map((e) => `
      <tr>
        <td><strong>${e.name}</strong></td>
        <td>${e.roleTitle}</td>
        <td>${e.maxHoursPerWeek}h</td>
        <td>$${(e.hourlyRate || 0).toFixed(2)}/h</td>
        <td>${e.active ? '<span class="badge ok">Active</span>' : '<span class="badge">Inactive</span>'}</td>
        <td><button type="button" class="btn small danger" data-id="${e.id}">Delete</button></td>
      </tr>
    `).join('');
    tbody.querySelectorAll('button.danger').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!confirm('Delete this employee?')) return;
        try {
          await api.deleteEmployee(Number(btn.dataset.id));
          load();
        } catch (err) {
          showError(err.message);
        }
      });
    });
  } catch (e) {
    showError(e.message);
  }
}

form.addEventListener('submit', async (e) => {
  e.preventDefault();
  const fd = new FormData(form);
  try {
    await api.createEmployee({
      name: fd.get('name'),
      email: fd.get('email') || null,
      roleTitle: fd.get('roleTitle'),
      maxHoursPerWeek: Number(fd.get('maxHoursPerWeek')),
      hourlyRate: Number(fd.get('hourlyRate')),
      active: fd.get('active') === 'on',
    });
    form.reset();
    form.querySelector('[name=roleTitle]').value = 'Staff';
    form.querySelector('[name=maxHoursPerWeek]').value = '40';
    form.querySelector('[name=hourlyRate]').value = '15';
    form.querySelector('[name=active]').checked = true;
    load();
  } catch (err) {
    showError(err.message);
  }
});

load();
