import { api, mondayOf, formatDate, showError, showMessage } from './api.js';

let currentMonday = mondayOf();
let weekData = null;

const weekInput = document.getElementById('week-start');
const grid = document.getElementById('schedule-grid');
const conflictsEl = document.getElementById('conflicts');
const periodMeta = document.getElementById('period-meta');
const budgetBadge = document.getElementById('budget-badge');
const rosterEl = document.getElementById('draggable-roster');
const tradesEl = document.getElementById('trade-roster');

function addDays(iso, days) {
  const d = new Date(iso + 'T12:00:00');
  d.setDate(d.getDate() + days);
  return d.toISOString().slice(0, 10);
}

function setMonday(iso) {
  currentMonday = iso;
  weekInput.value = iso;
  load();
}

async function load() {
  try {
    weekData = await api.week(currentMonday);
    const p = weekData.period;
    periodMeta.textContent = `${p.weekStart} → ${p.weekEnd} · ${p.status}`;
    budgetBadge.textContent = `Cost: $${(weekData.estimatedCost || 0).toFixed(2)}`;
    
    renderConflicts(weekData.conflicts);
    renderGrid(weekData);
    renderSidebarRoster(weekData.employees);
    await loadTrades();

    document.getElementById('btn-publish').disabled = p.status === 'PUBLISHED';
    document.getElementById('btn-generate').disabled = p.status === 'PUBLISHED';
    const autoBtn = document.getElementById('btn-auto-assign');
    autoBtn.disabled = p.status === 'PUBLISHED';
    autoBtn.title = p.status === 'PUBLISHED'
      ? 'This week is published. Click Reopen week to edit and auto-schedule.'
      : '';
    document.getElementById('btn-unpublish').classList.toggle('hidden', p.status !== 'PUBLISHED');
    
    const dateInput = document.querySelector('#add-shift-form [name=shiftDate]');
    if (dateInput && !dateInput.value) dateInput.value = p.weekStart;
  } catch (e) {
    showError(e.message);
  }
}

async function loadTrades() {
  try {
    const trades = await api.listTrades();
    if (!trades.length) {
      tradesEl.innerHTML = '<p class="muted">No shift trades currently pending.</p>';
      return;
    }
    tradesEl.innerHTML = trades.map(t => `
      <div class="trade-card">
        <div class="trade-info">
          <strong>${t.requesterName}</strong> wants to trade shift on <strong>${t.shiftDate} (${t.startTime} - ${t.endTime})</strong>
          <span class="muted">${t.targetName ? `Targeted to: ${t.targetName}` : 'Open to anyone'}</span>
        </div>
        <div class="trade-actions">
          <button type="button" class="btn small primary claim-trade-btn" data-id="${t.id}">Claim / Approve</button>
        </div>
      </div>
    `).join('');

    tradesEl.querySelectorAll('.claim-trade-btn').forEach(btn => {
      btn.addEventListener('click', async () => {
        const tradeId = Number(btn.dataset.id);
        const nameList = weekData.employees.map(e => `${e.id}: ${e.name} (${e.roleTitle})`).join('\n');
        const accepter = prompt(`Enter your Employee ID to claim this trade:\n\n${nameList}`);
        if (!accepter) return;
        try {
          await api.approveTrade(tradeId, Number(accepter));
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

function renderConflicts(conflicts) {
  if (!conflicts.length) {
    conflictsEl.classList.add('hidden');
    return;
  }
  conflictsEl.classList.remove('hidden');
  conflictsEl.innerHTML = `<h2>Conflicts (${conflicts.length})</h2><ul>${
    conflicts.map((c) => `<li class="tag ${c.type.toLowerCase()}">${c.message}</li>`).join('')
  }</ul>`;
}

function renderSidebarRoster(employees) {
  if (!employees.length) {
    rosterEl.innerHTML = '<p class="muted">No active employees found.</p>';
    return;
  }
  rosterEl.innerHTML = employees.map(e => `
    <div class="draggable-employee" draggable="true" data-id="${e.id}">
      <strong>${e.name}</strong>
      <span class="emp-role">${e.roleTitle} ($${e.hourlyRate}/h)</span>
    </div>
  `).join('');

  rosterEl.querySelectorAll('.draggable-employee').forEach(item => {
    item.addEventListener('dragstart', (e) => {
      e.dataTransfer.setData('text/plain', item.dataset.id);
    });
  });
}

function renderGrid(data) {
  const days = [];
  for (let i = 0; i < 7; i++) days.push(addDays(data.period.weekStart, i));

  const byDay = Object.fromEntries(days.map((d) => [d, []]));
  for (const shift of data.shifts) {
    (byDay[shift.shiftDate] ||= []).push(shift);
  }

  grid.innerHTML = days.map((day) => {
    const shifts = byDay[day] || [];
    return `
      <div class="day-column" data-day="${day}">
        <h3>${formatDate(day)}</h3>
        ${shifts.length ? shifts.map((s) => renderShift(s, data)).join('') : '<p class="muted empty" style="text-align:center; padding:1rem 0;">No shifts</p>'}
        <button type="button" class="btn small add-template" data-day="${day}">+ From template</button>
      </div>
    `;
  }).join('');

  // Drop handlers for columns
  grid.querySelectorAll('.day-column').forEach(col => {
    col.addEventListener('dragover', (e) => e.preventDefault());
    col.addEventListener('drop', async (e) => {
      e.preventDefault();
      // Drop onto empty column could prompt which shift or template, but standard is to drop on specific shift cards
    });
  });

  // Drag and drop handlers for shift cards
  grid.querySelectorAll('.shift-card').forEach(card => {
    card.addEventListener('dragover', (e) => {
      e.preventDefault();
      card.classList.add('drag-over');
    });
    card.addEventListener('dragleave', () => {
      card.classList.remove('drag-over');
    });
    card.addEventListener('drop', async (e) => {
      e.preventDefault();
      card.classList.remove('drag-over');
      const employeeId = Number(e.dataTransfer.getData('text/plain'));
      const shiftId = Number(card.dataset.id);
      if (!employeeId || !shiftId) return;
      try {
        await api.assign(shiftId, employeeId);
        load();
      } catch (err) {
        showError(err.message);
      }
    });
  });

  grid.querySelectorAll('.assign-select').forEach((sel) => {
    sel.addEventListener('change', async (e) => {
      const shiftId = Number(e.target.dataset.shiftId);
      const employeeId = Number(e.target.value);
      if (!employeeId) return;
      try {
        await api.assign(shiftId, employeeId);
        load();
      } catch (err) {
        showError(err.message);
        e.target.value = '';
      }
    });
  });

  grid.querySelectorAll('.unassign').forEach((btn) => {
    btn.addEventListener('click', async () => {
      try {
        await api.unassign(Number(btn.dataset.id));
        load();
      } catch (err) {
        showError(err.message);
      }
    });
  });

  grid.querySelectorAll('.trade-btn').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const shiftId = Number(btn.dataset.shiftId);
      const requesterEmployeeId = Number(btn.dataset.employeeId);
      const nameList = weekData.employees
        .filter(e => e.id !== requesterEmployeeId)
        .map(e => `${e.id}: ${e.name} (${e.roleTitle})`).join('\n');
      
      const targetIdVal = prompt(`Request trade/swap for this shift?\n\nEnter Target Employee ID if you want to trade with a specific person (or leave blank to open it to anyone):\n\n${nameList}`);
      if (targetIdVal === null) return; // cancel
      
      try {
        const body = { shiftId, requesterEmployeeId };
        if (targetIdVal.trim() !== '') {
          body.targetEmployeeId = Number(targetIdVal);
        }
        await api.createTrade(body);
        load();
      } catch (err) {
        showError(err.message);
      }
    });
  });

  grid.querySelectorAll('.delete-shift').forEach((btn) => {
    btn.addEventListener('click', async () => {
      if (!confirm('Delete this shift?')) return;
      try {
        await api.deleteShift(Number(btn.dataset.id));
        load();
      } catch (err) {
        showError(err.message);
      }
    });
  });

  grid.querySelectorAll('.add-template').forEach((btn) => {
    btn.addEventListener('click', async () => {
      const templates = await api.templates();
      if (!templates.length) {
        showError('Add shift templates first');
        return;
      }
      const names = templates.map((t, i) => `${i + 1}. ${t.name} (${t.startTime}-${t.endTime})`).join('\n');
      const pick = prompt(`Template number:\n${names}`, '1');
      if (!pick) return;
      const idx = Number(pick) - 1;
      if (!templates[idx]) return;
      try {
        await api.addShiftFromTemplate({
          periodId: weekData.period.id,
          templateId: templates[idx].id,
          shiftDate: btn.dataset.day,
        });
        load();
      } catch (err) {
        showError(err.message);
      }
    });
  });
}

function renderShift(shift, data) {
  const assigned = shift.assignments || [];
  const options = data.employees
    .map((e) => `<option value="${e.id}">${e.name}</option>`)
    .join('');
  const published = data.period.status === 'PUBLISHED';

  return `
    <div class="shift-card" data-id="${shift.id}">
      <div class="shift-head">
        <strong>${shift.startTime}–${shift.endTime} <span style="font-size:0.65rem; color:var(--muted); font-weight:normal;">(${assigned.length}/${shift.headcount})</span></strong>
        ${shift.roleRequired ? `<span class="role-badge">${shift.roleRequired}</span>` : ''}
        ${published ? '' : `<button type="button" class="delete-shift" data-id="${shift.id}" title="Delete" style="border:none;background:transparent;color:var(--muted);cursor:pointer;font-size:0.85rem;">×</button>`}
      </div>
      <ul class="assignees">
        ${assigned.map((a) => `
          <li>
            <span>${a.employeeName}</span>
            ${published ? '' : `<button type="button" class="trade-btn" data-shift-id="${shift.id}" data-employee-id="${a.employeeId}" title="Offer Shift Swap" style="font-size:0.65rem;">🔄</button>`}
            ${published ? '' : `<button type="button" class="unassign" data-id="${a.id}" title="Unassign">×</button>`}
          </li>`).join('')}
      </ul>
      ${published || assigned.length >= shift.headcount ? '' : `
        <select class="assign-select" data-shift-id="${shift.id}">
          <option value="">+</option>${options}
        </select>
      `}
    </div>
  `;
}

weekInput.value = currentMonday;
weekInput.addEventListener('change', () => setMonday(weekInput.value));

document.getElementById('btn-prev').addEventListener('click', () => setMonday(addDays(currentMonday, -7)));
document.getElementById('btn-next').addEventListener('click', () => setMonday(addDays(currentMonday, 7)));

document.getElementById('btn-generate').addEventListener('click', async () => {
  if (!confirm('Add all templates for each day of this week? Existing shifts stay.')) return;
  try {
    await api.generateWeek(weekData.period.id);
    load();
  } catch (e) {
    showError(e.message);
  }
});

document.getElementById('btn-auto-assign').addEventListener('click', async () => {
  if (weekData?.period?.status === 'PUBLISHED') {
    showError('This week is published. Click Reopen week first.');
    return;
  }
  if (!weekData?.shifts?.length) {
    showError('No shifts yet. Click Fill from templates first.');
    return;
  }
  if (!confirm('Run the auto-schedule algorithm to automatically fill open shifts for this week?')) return;
  try {
    const result = await api.autoAssign(weekData.period.id);
    if (result.assigned === 0 && result.openSlots > 0) {
      showError(`Could not fill any slots (${result.openSlots} still open). Add staff or raise max hours.`);
    } else if (result.assigned === 0) {
      showMessage('All shifts were already filled.');
    } else {
      const tail = result.openSlots > 0 ? ` ${result.openSlots} slot(s) still open.` : ' All slots filled.';
      showMessage(`Auto-scheduled ${result.assigned} assignment(s).${tail}`);
    }
    load();
  } catch (e) {
    showError(e.message);
  }
});

document.getElementById('btn-unpublish').addEventListener('click', async () => {
  if (!confirm('Reopen this week for editing? It will no longer be published.')) return;
  try {
    await api.unpublish(weekData.period.id);
    showMessage('Week reopened — you can now auto-schedule and edit shifts.');
    load();
  } catch (e) {
    showError(e.message);
  }
});

document.getElementById('btn-publish').addEventListener('click', async () => {
  if (!confirm('Publish this week? Overlap/overtime must be fixed first.')) return;
  try {
    await api.publish(weekData.period.id);
    load();
  } catch (e) {
    showError(e.message);
  }
});

document.getElementById('add-shift-form').addEventListener('submit', async (e) => {
  e.preventDefault();
  const fd = new FormData(e.target);
  try {
    await api.addShift({
      periodId: weekData.period.id,
      shiftDate: fd.get('shiftDate'),
      startTime: String(fd.get('startTime')).slice(0, 5),
      endTime: String(fd.get('endTime')).slice(0, 5),
      headcount: Number(fd.get('headcount')),
      roleRequired: fd.get('roleRequired'),
    });
    e.target.reset();
    load();
  } catch (err) {
    showError(err.message);
  }
});

load();
