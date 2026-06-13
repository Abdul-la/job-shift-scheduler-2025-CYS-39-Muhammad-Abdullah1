import { api, showError } from './api.js';

const tbody = document.querySelector('#templates-table tbody');
const form = document.getElementById('template-form');

async function load() {
  try {
    const list = await api.templates();
    tbody.innerHTML = list.map((t) => `
      <tr>
        <td><span class="color-dot" style="background:${t.color}"></span> ${t.name}</td>
        <td>${t.startTime} – ${t.endTime}</td>
        <td>${t.roleRequired || '—'}</td>
        <td><button type="button" class="btn small danger" data-id="${t.id}">Delete</button></td>
      </tr>
    `).join('');
    tbody.querySelectorAll('button.danger').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!confirm('Delete this template?')) return;
        try {
          await api.deleteTemplate(Number(btn.dataset.id));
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
    await api.createTemplate({
      name: fd.get('name'),
      startTime: String(fd.get('startTime')).slice(0, 5),
      endTime: String(fd.get('endTime')).slice(0, 5),
      roleRequired: fd.get('roleRequired') || null,
      color: fd.get('color'),
    });
    form.reset();
    form.querySelector('[name=color]').value = '#3b82f6';
    load();
  } catch (err) {
    showError(err.message);
  }
});

load();
