// LIFE COACHING CENTRE — Parent Portal Web App Controller
// Real-time Firestore sync with the Android app, zero mock data.

import {
  INSTITUTE_CONFIG,
  DEFAULT_BATCHES,
  AVAILABLE_MONTHS,
  escapeHtml,
  sanitizeExternalUrl,
  formatMarkNumber,
  formatPercent,
  formatFriendlyDate,
  formatYearMonthTitle,
  formatYearMonthShort,
  monthLabel,
  monthShortCode,
  getBatchDisplayName,
  getBatchClassName,
  computeStudentMonthlyPerformance,
  computeStudentBarChartSeries,
  computeMonthlyComparisonSeries,
  computeStudentAttendanceSummary,
  computeWeeklyAttendanceStrip,
  buildMonthCalendarCells,
  getAvailableAttendanceMonths,
  filterAccessibleMaterials,
  filterVisibleNotifications,
  currentYearMonth
} from './calculations.js';

import {
  onAuthChange,
  handleRedirectResult,
  signInWithGoogle,
  signOutUser,
  resolveAndClaimParentStudent,
  loadSavedParentGrant,
  subscribeParentBundle
} from './firebase-client.js';

// ---------------------------------------------------------------------------
// Application State
// ---------------------------------------------------------------------------

const state = {
  view: 'splash', // 'splash' | 'auth' | 'login' | 'app'
  activeTab: 'dashboard', // 'dashboard' | 'notes'
  user: null,
  grant: null, // { academyId, studentDocId, batchId, className }

  // Live Firestore data
  student: null,
  batches: [...DEFAULT_BATCHES],
  scores: [],
  attendance: [],
  materials: [],
  notifications: [],
  allReady: false,
  lastSyncMs: 0,
  syncError: '',
  unsubscribeBundle: null,

  // Pending login state for disambiguation
  pendingLogin: null, // { batchId, firstName, password }

  // Dashboard interactive filters & UI state
  subjectFilter: INSTITUTE_CONFIG.ALL_SUBJECTS_KEY,
  monthFilter: INSTITUTE_CONFIG.ALL_MONTHS_KEY,
  weekOffset: 0,
  selectedBarIdx: null,
  selectedProgressIdx: null,
  compareMode: false,
  comparedMonthIndices: new Set(),
  calendarMonth: '',
  selectedCalendarIso: null,

  // Notes interactive filters
  noteSubjectFilter: 'ALL',
  noteWeekFilter: 'ALL',
  noteMonthFilter: INSTITUTE_CONFIG.ALL_MONTHS_KEY,

  // Active Blob URL for PDF preview cleanup
  activePdfBlobUrl: null,

  // Connectivity
  online: navigator.onLine
};

// ---------------------------------------------------------------------------
// Per-UID LocalStorage Notification Read/Clear Tracking
// ---------------------------------------------------------------------------

function storageKey(prefix) {
  const uid = state.user?.uid || 'anon';
  return `${prefix}_${uid}`;
}

function getNotifReadAtMs() {
  try {
    return Number(localStorage.getItem(storageKey('lcc_notif_read')) || '0') || 0;
  } catch {
    return 0;
  }
}

function setNotifReadAtMs(ms) {
  try {
    localStorage.setItem(storageKey('lcc_notif_read'), String(ms));
  } catch {
    // Ignore storage quota / private mode errors
  }
}

function getNotifClearedAtMs() {
  try {
    return Number(localStorage.getItem(storageKey('lcc_notif_cleared')) || '0') || 0;
  } catch {
    return 0;
  }
}

function setNotifClearedAtMs(ms) {
  try {
    localStorage.setItem(storageKey('lcc_notif_cleared'), String(ms));
  } catch {
    // Ignore storage quota / private mode errors
  }
}

// ---------------------------------------------------------------------------
// DOM Helpers
// ---------------------------------------------------------------------------

const $ = (id) => document.getElementById(id);

function setView(viewName) {
  state.view = viewName;
  ['splash', 'auth', 'login', 'app'].forEach((name) => {
    const el = $(`view-${name}`);
    if (el) el.classList.toggle('hidden', name !== viewName);
  });
}

function showAlert(id, message) {
  const el = $(id);
  if (!el) return;
  if (!message) {
    el.textContent = '';
    el.classList.add('hidden');
  } else {
    el.textContent = message;
    el.classList.remove('hidden');
  }
}

function openModal(id) {
  const el = $(id);
  if (el) el.classList.remove('hidden');
}

function closeModal(id) {
  const el = $(id);
  if (el) el.classList.add('hidden');
  if (id === 'modal-note-viewer') {
    revokeActivePdfUrl();
  }
}

function revokeActivePdfUrl() {
  if (state.activePdfBlobUrl) {
    URL.revokeObjectURL(state.activePdfBlobUrl);
    state.activePdfBlobUrl = null;
  }
}

function updateConnectivityUI() {
  state.online = navigator.onLine;
  const offlineBanner = $('offline-banner');
  const syncDot = $('sync-dot');
  if (offlineBanner) {
    offlineBanner.classList.toggle('hidden', state.online);
  }
  if (syncDot) {
    syncDot.classList.toggle('offline', !state.online);
    syncDot.classList.toggle('syncing', state.online && !state.allReady && state.view === 'app');
    syncDot.title = !state.online
      ? 'Offline — showing cached data'
      : state.allReady
        ? 'Live synced with Android app'
        : 'Syncing with cloud...';
  }
}

function populateBatchSelect() {
  const select = $('login-batch');
  if (!select) return;
  const previous = select.value;
  select.innerHTML = DEFAULT_BATCHES.map(
    (b) => `<option value="${escapeHtml(b.id)}">${escapeHtml(b.name)} (${escapeHtml(b.className)})</option>`
  ).join('');
  if (previous && DEFAULT_BATCHES.some((b) => b.id === previous)) {
    select.value = previous;
  }
}

function stopBundleListener() {
  if (typeof state.unsubscribeBundle === 'function') {
    state.unsubscribeBundle();
    state.unsubscribeBundle = null;
  }
}

function resetSessionData() {
  stopBundleListener();
  revokeActivePdfUrl();
  state.grant = null;
  state.student = null;
  state.batches = [...DEFAULT_BATCHES];
  state.scores = [];
  state.attendance = [];
  state.materials = [];
  state.notifications = [];
  state.allReady = false;
  state.syncError = '';
  state.subjectFilter = INSTITUTE_CONFIG.ALL_SUBJECTS_KEY;
  state.monthFilter = INSTITUTE_CONFIG.ALL_MONTHS_KEY;
  state.weekOffset = 0;
  state.selectedBarIdx = null;
  state.selectedProgressIdx = null;
  state.compareMode = false;
  state.comparedMonthIndices = new Set();
  state.calendarMonth = '';
  state.selectedCalendarIso = null;
  state.noteSubjectFilter = 'ALL';
  state.noteWeekFilter = 'ALL';
  state.noteMonthFilter = INSTITUTE_CONFIG.ALL_MONTHS_KEY;
  showAlert('sync-error-banner', '');
}

// ---------------------------------------------------------------------------
// Real-time Firestore Subscription
// ---------------------------------------------------------------------------

function startParentSession(grant, initialStudent = null) {
  stopBundleListener();
  state.grant = grant;
  if (initialStudent) {
    state.student = initialStudent;
  }
  state.allReady = false;
  state.syncError = '';
  showAlert('sync-error-banner', '');

  setView('app');
  switchTab(state.activeTab || 'dashboard');
  updateConnectivityUI();
  renderAll();

  state.unsubscribeBundle = subscribeParentBundle({
    academyId: grant.academyId || INSTITUTE_CONFIG.ACADEMY_ID,
    studentDocId: grant.studentDocId,
    className: grant.className,
    onUpdate: (bundle) => {
      if (bundle.allReady && !bundle.student) {
        state.student = null;
        state.allReady = true;
        state.syncError = 'This student profile is no longer available. Please sign out and verify your child credentials with Admin.';
        showAlert('sync-error-banner', state.syncError);
        updateConnectivityUI();
        renderAll();
        return;
      }
      state.student = bundle.student || state.student;
      state.batches = bundle.batches;
      state.scores = bundle.scores;
      state.attendance = bundle.attendance;
      state.materials = bundle.materials;
      state.notifications = bundle.notifications;
      state.allReady = bundle.allReady;
      state.lastSyncMs = bundle.lastSyncMs;
      state.syncError = '';
      showAlert('sync-error-banner', '');
      updateConnectivityUI();
      renderAll();
    },
    onError: (label, friendlyMsg) => {
      state.syncError = friendlyMsg;
      showAlert('sync-error-banner', `Sync issue (${label}): ${friendlyMsg}`);
      updateConnectivityUI();
    }
  });
}

// ---------------------------------------------------------------------------
// Navigation
// ---------------------------------------------------------------------------

function switchTab(tabName) {
  state.activeTab = tabName === 'notes' ? 'notes' : 'dashboard';
  const dashEl = $('tab-dashboard');
  const notesEl = $('tab-notes');
  if (dashEl) dashEl.classList.toggle('hidden', state.activeTab !== 'dashboard');
  if (notesEl) notesEl.classList.toggle('hidden', state.activeTab !== 'notes');

  document.querySelectorAll('[data-tab]').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.tab === state.activeTab);
  });

  if (state.activeTab === 'notes') {
    renderNotes();
  } else {
    renderDashboard();
  }
}

// ---------------------------------------------------------------------------
// Notifications
// ---------------------------------------------------------------------------

function getVisibleNotifications() {
  return filterVisibleNotifications(state.notifications, getNotifClearedAtMs());
}

function updateNotificationBadge() {
  const badge = $('notif-badge');
  if (!badge) return;
  const visible = getVisibleNotifications();
  const readAt = getNotifReadAtMs();
  const unread = visible.filter((n) => (Number(n.createdAtMs) || 0) > readAt).length;
  if (unread > 0) {
    badge.textContent = unread > 9 ? '9+' : String(unread);
    badge.classList.remove('hidden');
  } else {
    badge.classList.add('hidden');
  }
}

function renderNotificationsModal() {
  const body = $('notif-modal-body');
  if (!body) return;
  const visible = getVisibleNotifications();
  const prevReadAt = getNotifReadAtMs();

  if (visible.length === 0) {
    body.innerHTML = `<div style="text-align:center; padding:26px 12px; color:var(--ink-secondary); font-size:13px;">No notifications yet. Updates from Admin on attendance, marks, and study notes will appear here automatically.</div>`;
  } else {
    body.innerHTML = visible
      .map((n) => {
        const isUnread = (Number(n.createdAtMs) || 0) > prevReadAt;
        return `
          <article class="notif-item ${isUnread ? 'unread' : ''}">
            <div class="notif-top">
              <span class="notif-type">${escapeHtml(n.typeLabel || 'Update')}</span>
              <span class="notif-date">${escapeHtml(n.createdDateLabel || '')}</span>
            </div>
            <h3 class="notif-title">${escapeHtml(n.title || 'Academy Update')}</h3>
            <p class="notif-msg">${escapeHtml(n.message || '')}</p>
          </article>
        `;
      })
      .join('');
  }

  // Mark as read on open
  const maxMs = visible.reduce((m, n) => Math.max(m, Number(n.createdAtMs) || 0), Date.now());
  setNotifReadAtMs(maxMs);
  updateNotificationBadge();
}

// ---------------------------------------------------------------------------
// Report Card Markup (Shared by Modal Preview & Print/PDF Container)
// ---------------------------------------------------------------------------

function buildReportCardHtml() {
  const st = state.student;
  if (!st) return '';
  const batchName = getBatchDisplayName(state.batches, st.batchId);
  const className = state.grant?.className || getBatchClassName(state.batches, st.batchId);
  const mLabel = monthLabel(state.monthFilter);
  const subjLabel = state.subjectFilter === 'ALL' ? 'All Subjects' : state.subjectFilter;
  const isAllMonths = state.monthFilter === INSTITUTE_CONFIG.ALL_MONTHS_KEY;

  const perf = computeStudentMonthlyPerformance(st, state.subjectFilter, state.monthFilter, state.scores);
  const att = computeStudentAttendanceSummary(st.id, state.monthFilter, state.attendance);

  const sortedRows = [...perf.weeks].sort((a, b) => {
    if (a.monthKey !== b.monthKey) return String(a.monthKey).localeCompare(String(b.monthKey));
    return a.week - b.week;
  });

  const rowsHtml = sortedRows.length === 0
    ? `<tr><td colspan="7" style="text-align:center; padding:18px; color:var(--ink-secondary);">No test scores recorded for ${escapeHtml(mLabel)}.</td></tr>`
    : sortedRows.map((w) => {
        const periodLabel = isAllMonths && w.monthKey
          ? `${monthShortCode(w.monthKey)} · T${w.week}`
          : `Week ${w.week}`;
        const marksText = w.isAbsent ? 'Absent' : w.hasRecord ? formatMarkNumber(w.marksScored) : '—';
        const maxText = w.hasRecord ? formatMarkNumber(w.maxMarks) : '—';
        const pctText = w.isAbsent ? 'Absent' : w.percentage !== null ? formatPercent(w.percentage) : '—';
        const statusText = w.isAbsent ? 'Absent' : w.hasRecord ? 'Present' : 'Pending';
        const statusClass = w.isAbsent ? 'absent' : w.hasRecord ? 'present' : 'pending';
        return `
          <tr class="${w.isAbsent ? 'row-absent' : ''}">
            <td class="col-left"><strong>${escapeHtml(periodLabel)}</strong></td>
            <td>${escapeHtml(w.subject)}</td>
            <td class="col-left">${escapeHtml(w.testTitle)}</td>
            <td class="tabular"><strong>${escapeHtml(marksText)}</strong></td>
            <td class="tabular">${escapeHtml(maxText)}</td>
            <td class="tabular"><strong>${escapeHtml(pctText)}</strong></td>
            <td><span class="status-pill ${statusClass}">${escapeHtml(statusText)}</span></td>
          </tr>
        `;
      }).join('');

  const generatedOn = new Date().toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' });
  const totalScoreLabel = perf.recordedWeeksCount === 0
    ? '—'
    : `${formatMarkNumber(perf.monthlyTotalScored)} / ${formatMarkNumber(perf.monthlyTotalMax)}`;

  return `
    <div class="rc-sheet">
      <div class="rc-header">
        <img src="./assets/logo.png" alt="LIFE COACHING CENTRE Logo" />
        <div>
          <h3 class="rc-inst-name">${escapeHtml(INSTITUTE_CONFIG.INSTITUTE_NAME)}</h3>
          <p class="rc-inst-sub">Official Student Progress Report Card · ${escapeHtml(mLabel)}</p>
        </div>
      </div>

      <div class="rc-meta-grid">
        <div>
          <div class="rc-meta-label">Student Name</div>
          <div class="rc-meta-val">${escapeHtml(st.name)}</div>
        </div>
        <div>
          <div class="rc-meta-label">User ID</div>
          <div class="rc-meta-val tabular">${escapeHtml(st.id)}</div>
        </div>
        <div>
          <div class="rc-meta-label">Batch / Class</div>
          <div class="rc-meta-val">${escapeHtml(batchName)} · ${escapeHtml(className)}</div>
        </div>
        <div>
          <div class="rc-meta-label">Subject Filter</div>
          <div class="rc-meta-val">${escapeHtml(subjLabel)}</div>
        </div>
        <div>
          <div class="rc-meta-label">School</div>
          <div class="rc-meta-val">${escapeHtml(st.schoolName || '—')}</div>
        </div>
        <div>
          <div class="rc-meta-label">Generated On</div>
          <div class="rc-meta-val">${escapeHtml(generatedOn)}</div>
        </div>
      </div>

      <div class="rc-kpi-row">
        <div class="rc-kpi-cell">
          <div class="l">Cumulative Score</div>
          <div class="v tabular">${escapeHtml(totalScoreLabel)}</div>
        </div>
        <div class="rc-kpi-cell">
          <div class="l">Overall Average</div>
          <div class="v tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.overallAverageMarks))}</div>
        </div>
        <div class="rc-kpi-cell">
          <div class="l">Percentage</div>
          <div class="v tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatPercent(perf.monthlyPercentage))}</div>
        </div>
        <div class="rc-kpi-cell">
          <div class="l">Avg (Excl. Absent)</div>
          <div class="v gold tabular">${perf.attendedCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.averageExcludingAbsent))}</div>
        </div>
      </div>

      <div class="table-scroll" style="border-color: var(--border-strong);">
        <table class="report-table">
          <thead>
            <tr>
              <th class="col-left">Period</th>
              <th>Subject</th>
              <th class="col-left">Test Title</th>
              <th>Marks Scored</th>
              <th>Max Marks</th>
              <th>Percentage</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>${rowsHtml}</tbody>
          <tfoot>
            <tr>
              <td class="col-left">TOTAL</td>
              <td>${perf.attendedCount}/${perf.recordedWeeksCount}</td>
              <td class="col-left">${perf.absentCount > 0 ? `${perf.absentCount} absent counted as 0` : 'All recorded tests attended'}</td>
              <td class="tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.monthlyTotalScored))}</td>
              <td class="tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.monthlyTotalMax))}</td>
              <td class="tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatPercent(perf.monthlyPercentage))}</td>
              <td class="tabular">Att ${escapeHtml(formatPercent(att.attendancePercentage))}</td>
            </tr>
          </tfoot>
        </table>
      </div>

      <div style="margin-top:12px; display:flex; justify-content:space-between; flex-wrap:wrap; gap:8px; font-size:11.5px; color:var(--ink-secondary); font-weight:600;">
        <span>Attendance: Present ${att.daysPresent} · Late ${att.daysLate} · Absent ${att.daysAbsent} (${formatPercent(att.attendancePercentage)})</span>
        <span>${escapeHtml(INSTITUTE_CONFIG.INSTITUTE_NAME)} · Verified Digital Copy</span>
      </div>
    </div>
  `;
}

function openReportCardModal(autoPrint = false) {
  const html = buildReportCardHtml();
  const body = $('rc-modal-body');
  const printArea = $('print-report-card');
  if (body) body.innerHTML = html;
  if (printArea) printArea.innerHTML = html;
  if (autoPrint) {
    window.print();
  } else {
    openModal('modal-report-card');
  }
}

// ---------------------------------------------------------------------------
// Dashboard Rendering
// ---------------------------------------------------------------------------

function renderAll() {
  updateNotificationBadge();
  if (state.activeTab === 'notes') {
    renderNotes();
  } else {
    renderDashboard();
  }
}

function renderDashboard() {
  const container = $('dashboard-content');
  if (!container) return;

  const st = state.student;
  if (!st) {
    container.innerHTML = `
      <div class="matte-card">
        <div class="empty-state">Loading your child’s real-time academic profile...</div>
      </div>
    `;
    return;
  }

  const batchName = getBatchDisplayName(state.batches, st.batchId);
  const className = state.grant?.className || getBatchClassName(state.batches, st.batchId);
  const mLabel = monthLabel(state.monthFilter);
  const isAllMonths = state.monthFilter === INSTITUTE_CONFIG.ALL_MONTHS_KEY;

  const perf = computeStudentMonthlyPerformance(st, state.subjectFilter, state.monthFilter, state.scores);
  const attSummary = computeStudentAttendanceSummary(st.id, state.monthFilter, state.attendance);
  const weekStrip = computeWeeklyAttendanceStrip(st.id, state.attendance, state.monthFilter, state.weekOffset);
  const barSeries = computeStudentBarChartSeries(st, state.subjectFilter, state.monthFilter, state.scores);
  const progressSeries = computeMonthlyComparisonSeries(st, state.subjectFilter, state.scores);

  const availCalMonths = getAvailableAttendanceMonths(state.attendance, state.monthFilter);
  if (!state.calendarMonth || !availCalMonths.includes(state.calendarMonth)) {
    state.calendarMonth =
      state.monthFilter !== INSTITUTE_CONFIG.ALL_MONTHS_KEY
        ? state.monthFilter
        : availCalMonths.includes(currentYearMonth())
          ? currentYearMonth()
          : availCalMonths[availCalMonths.length - 1];
  }

  // Clamp chart selection indices safely
  if (state.selectedBarIdx !== null && state.selectedBarIdx >= barSeries.length) {
    state.selectedBarIdx = null;
  }
  if (state.selectedProgressIdx !== null && state.selectedProgressIdx >= progressSeries.length) {
    state.selectedProgressIdx = null;
  }

  const subjectOptions = [
    { value: 'ALL', label: 'All Subjects (Scheduled)' },
    ...INSTITUTE_CONFIG.DEFAULT_SUBJECTS.map((s) => ({ value: s, label: s }))
  ];
  const monthOptions = [
    { value: 'ALL', label: 'All Months (Cumulative)' },
    ...AVAILABLE_MONTHS.map((m) => ({ value: m.key, label: m.label }))
  ];

  const html = `
    <!-- 1. Student Profile Header Card -->
    <section class="matte-card">
      <div class="profile-header-top">
        <div>
          <h2 class="profile-name">${escapeHtml(st.name)}</h2>
          <div class="profile-meta-row">
            <span class="meta-pill meta-pill-gold tabular">ID: ${escapeHtml(st.id)}</span>
            <span class="meta-pill">${escapeHtml(batchName)}</span>
            <span class="meta-pill">${escapeHtml(className)}</span>
            ${st.schoolName ? `<span class="meta-pill">${escapeHtml(st.schoolName)}</span>` : ''}
          </div>
        </div>
        <span class="meta-pill" style="background: rgba(22, 163, 74, 0.24); border-color: rgba(134, 239, 172, 0.45); color: #DCFCE7;">
          Att: ${escapeHtml(formatPercent(attSummary.attendancePercentage))}
        </span>
      </div>

      <div class="profile-actions">
        <button id="btn-view-report-card" type="button" class="btn btn-cream">
          View Student Report Card
        </button>
        <button id="btn-download-report-card" type="button" class="btn btn-ghost-light">
          Download Report Card (PDF)
        </button>
      </div>
    </section>

    <!-- 2. Uniform Symmetrical Filter Selectors -->
    <section class="matte-card" aria-label="Dashboard filters">
      <div class="filter-grid">
        <div class="field-group">
          <label for="dash-subject-filter" class="field-label">Schedule / Subject</label>
          <select id="dash-subject-filter" class="select-cream">
            ${subjectOptions.map((o) => `<option value="${escapeHtml(o.value)}" ${state.subjectFilter === o.value ? 'selected' : ''}>${escapeHtml(o.label)}</option>`).join('')}
          </select>
        </div>

        <div class="field-group">
          <label for="dash-month-filter" class="field-label">Month</label>
          <select id="dash-month-filter" class="select-cream">
            ${monthOptions.map((o) => `<option value="${escapeHtml(o.value)}" ${state.monthFilter === o.value ? 'selected' : ''}>${escapeHtml(o.label)}</option>`).join('')}
          </select>
        </div>
      </div>
    </section>

    <!-- 3. 2x2 KPI Summary Grid -->
    <section class="kpi-grid" aria-label="Performance KPIs">
      <div class="matte-card kpi-card">
        <div class="kpi-title">${isAllMonths ? 'Cumulative Score' : 'Monthly Total'}</div>
        <div class="kpi-value tabular">
          ${perf.recordedWeeksCount === 0 ? '—' : `${escapeHtml(formatMarkNumber(perf.monthlyTotalScored))}/${escapeHtml(formatMarkNumber(perf.monthlyTotalMax))}`}
        </div>
        <div class="kpi-caption">${perf.recordedWeeksCount} recorded tests</div>
      </div>

      <div class="matte-card kpi-card">
        <div class="kpi-title">Overall Average</div>
        <div class="kpi-value tabular">
          ${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.overallAverageMarks))}
        </div>
        <div class="kpi-caption">Includes absent as 0</div>
      </div>

      <div class="matte-card kpi-card">
        <div class="kpi-title">${isAllMonths ? 'Overall Percentage' : 'Monthly Percentage'}</div>
        <div class="kpi-value tabular">
          ${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatPercent(perf.monthlyPercentage))}
        </div>
        <div class="kpi-caption">${escapeHtml(mLabel)}</div>
      </div>

      <div class="matte-card kpi-card">
        <div class="kpi-title">Overall Average Excluding Absent</div>
        <div class="kpi-value kpi-value-gold tabular">
          ${perf.attendedCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.averageExcludingAbsent))}
        </div>
        <div class="kpi-caption">${perf.attendedCount} attended tests</div>
      </div>
    </section>

    <!-- 4. Weekly Attendance Status Strip -->
    <section class="matte-card" aria-label="Weekly attendance status">
      <div class="card-header">
        <div>
          <h3 class="card-title">Weekly Attendance Status</h3>
          <p class="card-subtitle">7-day rolling status synced daily from Admin</p>
        </div>
      </div>

      <div class="week-nav-row">
        <button id="btn-week-prev" type="button" class="icon-btn" aria-label="Previous week">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><polyline points="15 18 9 12 15 6"/></svg>
        </button>
        <div class="week-range-label tabular">${escapeHtml(weekStrip.weekRangeLabel)}</div>
        <button id="btn-week-next" type="button" class="icon-btn" aria-label="Next week">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 18 15 12 9 6"/></svg>
        </button>
      </div>

      <div class="week-strip-grid">
        ${weekStrip.days.map((d) => {
          const stLower = String(d.statusLabel || '').toLowerCase();
          const statusClass = stLower === 'present' ? 'present' : stLower === 'late' ? 'late' : stLower === 'absent' ? 'absent' : '';
          const code = stLower === 'present' ? 'P' : stLower === 'late' ? 'L' : stLower === 'absent' ? 'A' : '—';
          return `
            <div class="week-day-col" title="${escapeHtml(formatFriendlyDate(d.isoDate))} · ${escapeHtml(d.statusLabel || 'No class / unmarked')}">
              <div class="week-day-badge ${d.isSunday ? 'sunday' : ''}">${escapeHtml(d.dayLabel)}</div>
              <div class="week-day-status ${statusClass}">
                <span class="tabular">${escapeHtml(d.dayOfMonth)}</span>
                <span class="week-day-status-code">${code}</span>
              </div>
            </div>
          `;
        }).join('')}
      </div>

      <div class="legend-row">
        <span class="legend-item"><span class="legend-swatch present"></span>Present</span>
        <span class="legend-item"><span class="legend-swatch late"></span>Late</span>
        <span class="legend-item"><span class="legend-swatch absent"></span>Absent</span>
        <span class="legend-item"><span class="legend-swatch none"></span>No Record</span>
      </div>
    </section>

    <!-- 5. Complete Student Test Report Table Card -->
    <section class="matte-card" aria-label="Student test report table">
      <div class="card-header">
        <div>
          <h3 class="card-title">Complete Student Test Report Table</h3>
          <p class="card-subtitle">${escapeHtml(mLabel)} · ${state.subjectFilter === 'ALL' ? 'All Subjects' : escapeHtml(state.subjectFilter)}</p>
        </div>
      </div>

      ${buildReportTableSection(perf, attSummary, mLabel, isAllMonths)}
    </section>

    <!-- 6. Interactive Charts Grid -->
    <div class="charts-responsive-grid">
      <section class="matte-card" aria-label="Score bar chart">
        <div class="card-header">
          <div>
            <h3 class="card-title">${isAllMonths ? 'Monthly Score Trend' : 'Weekly Test Performance'}</h3>
            <p class="card-subtitle">Tap any bar to inspect marks &amp; percentage</p>
          </div>
        </div>
        ${buildPerformanceBarChartHtml(barSeries)}
      </section>

      <section class="matte-card" aria-label="Monthly progress chart">
        <div class="card-header">
          <div>
            <h3 class="card-title">Monthly Progress Chart</h3>
            <p class="card-subtitle">Net % change vs previous attended month</p>
          </div>
          <button id="btn-toggle-compare" type="button" class="btn btn-sm ${state.compareMode ? 'btn-cream' : 'btn-ghost-light'}">
            ${state.compareMode ? 'Exit Compare' : 'Compare'}
          </button>
        </div>
        ${buildMonthlyProgressChartHtml(progressSeries)}
      </section>
    </div>

    <!-- 7. Monthly Color-Coded Attendance Calendar -->
    <section class="matte-card" aria-label="Monthly attendance calendar">
      ${buildAttendanceCalendarHtml(st.id, state.calendarMonth, availCalMonths)}
    </section>
  `;

  container.innerHTML = html;
  bindDashboardEvents(barSeries, progressSeries);
}

function buildReportTableSection(perf, attSummary, mLabel, isAllMonths) {
  if (perf.weeks.length === 0) {
    return `<div class="chart-hint-box" style="justify-content:center; padding:18px;">No test scores recorded for ${escapeHtml(mLabel)} yet.</div>`;
  }

  const sorted = [...perf.weeks].sort((a, b) => {
    if (a.monthKey !== b.monthKey) return String(a.monthKey).localeCompare(String(b.monthKey));
    return a.week - b.week;
  });

  const rowsHtml = sorted.map((w) => {
    const periodLabel = isAllMonths && w.monthKey
      ? `${monthShortCode(w.monthKey)} · T${w.week}`
      : `Week ${w.week}`;
    const marksText = w.isAbsent ? 'Absent' : w.hasRecord ? formatMarkNumber(w.marksScored) : '—';
    const maxText = w.hasRecord ? formatMarkNumber(w.maxMarks) : '—';
    const pctText = w.isAbsent ? 'Absent' : w.percentage !== null ? formatPercent(w.percentage) : '—';
    const statusText = w.isAbsent ? 'Absent' : w.hasRecord ? 'Present' : 'Pending';
    const statusClass = w.isAbsent ? 'absent' : w.hasRecord ? 'present' : 'pending';
    return `
      <tr class="${w.isAbsent ? 'row-absent' : ''}">
        <td class="col-left"><strong>${escapeHtml(periodLabel)}</strong></td>
        <td style="font-weight:700; color:var(--indigo);">${escapeHtml(w.subject)}</td>
        <td class="col-left">${escapeHtml(w.testTitle)}</td>
        <td class="tabular" style="font-weight:800; color:${w.isAbsent ? 'var(--absent-dark)' : 'var(--ink-primary)'};">${escapeHtml(marksText)}</td>
        <td class="tabular">${escapeHtml(maxText)}</td>
        <td class="tabular" style="font-weight:800; color:${w.isAbsent ? 'var(--absent-dark)' : 'var(--indigo)'};">${escapeHtml(pctText)}</td>
        <td><span class="status-pill ${statusClass}">${escapeHtml(statusText)}</span></td>
      </tr>
    `;
  }).join('');

  return `
    <div class="table-scroll">
      <table class="report-table">
        <thead>
          <tr>
            <th class="col-left">Period</th>
            <th>Subject</th>
            <th class="col-left">Test Title</th>
            <th>Marks Scored</th>
            <th>Max Marks</th>
            <th>Percentage</th>
            <th>Status</th>
          </tr>
        </thead>
        <tbody>${rowsHtml}</tbody>
        <tfoot>
          <tr>
            <td class="col-left">TOTAL</td>
            <td>${perf.attendedCount}/${perf.recordedWeeksCount}</td>
            <td class="col-left">${perf.absentCount > 0 ? `${perf.absentCount} absent counted as 0` : 'All recorded tests attended'}</td>
            <td class="tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.monthlyTotalScored))}</td>
            <td class="tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatMarkNumber(perf.monthlyTotalMax))}</td>
            <td class="tabular">${perf.recordedWeeksCount === 0 ? '—' : escapeHtml(formatPercent(perf.monthlyPercentage))}</td>
            <td class="tabular" style="color:var(--present-dark);">Att ${escapeHtml(formatPercent(attSummary.attendancePercentage))}</td>
          </tr>
        </tfoot>
      </table>
    </div>

    <div class="dual-avg-grid">
      <div class="dual-avg-box">
        <div class="dual-avg-title">Overall Average</div>
        <div class="dual-avg-val tabular">${perf.recordedWeeksCount === 0 ? '—' : `${escapeHtml(formatMarkNumber(perf.overallAverageMarks))} / test`}</div>
        <div class="dual-avg-cap">Includes absent as 0<br/>(${perf.recordedWeeksCount} tests)</div>
      </div>

      <div class="dual-avg-box">
        <div class="dual-avg-title">Test Average Excluding Absent Days</div>
        <div class="dual-avg-val gold tabular">${perf.attendedCount === 0 ? '—' : `${escapeHtml(formatMarkNumber(perf.averageExcludingAbsent))} / test`}</div>
        <div class="dual-avg-cap">${perf.attendedCount === 0 ? `0 tests attended<br/>(${perf.recordedWeeksCount} total)` : `Across ${perf.attendedCount}<br/>attended tests`}</div>
      </div>
    </div>
  `;
}

function buildPerformanceBarChartHtml(points) {
  if (!points || points.length === 0) {
    return `<div class="empty-state">No test scores recorded yet.</div>`;
  }

  const sel = state.selectedBarIdx !== null ? points[state.selectedBarIdx] : null;
  const calloutHtml = sel
    ? `
      <div class="chart-callout">
        <div>
          <div class="chart-callout-title">${escapeHtml(sel.detailTitle || sel.label)}</div>
          <div class="chart-callout-sub">${escapeHtml(sel.subject)}</div>
        </div>
        <div class="chart-callout-metrics">
          <div class="chart-callout-marks tabular">${sel.isAbsent ? 'Absent (0)' : sel.totalMax > 0 ? `${escapeHtml(formatMarkNumber(sel.totalScored))} / ${escapeHtml(formatMarkNumber(sel.totalMax))}` : 'No Record'}</div>
          <div class="chart-callout-pct tabular ${sel.isAbsent ? 'neg' : ''}">${sel.isAbsent ? 'Absent' : sel.totalMax > 0 ? escapeHtml(formatPercent(sel.avgPercentage)) : '—'}</div>
        </div>
      </div>
    `
    : `<div class="chart-hint-box"><span>Tap any bar below to inspect exact marks and percentage.</span></div>`;

  const barsHtml = points.map((pt, idx) => {
    const isSel = state.selectedBarIdx === idx;
    const pct = pt.isAbsent ? 0 : Math.max(0, Math.min(100, pt.avgPercentage));
    const hasData = pt.totalMax > 0 || pt.isAbsent;
    const topLabel = pt.isAbsent ? 'AB' : hasData ? formatPercent(pt.avgPercentage) : '—';
    return `
      <button type="button" class="bar-slot ${isSel ? 'selected' : ''}" data-bar-idx="${idx}" aria-label="${escapeHtml(pt.detailTitle)}: ${escapeHtml(topLabel)}">
        <span class="bar-val-top tabular ${pt.isAbsent ? 'absent' : ''}">${escapeHtml(topLabel)}</span>
        <span class="bar-track">
          <span class="bar-fill ${pt.isAbsent ? 'absent' : !hasData ? 'empty' : ''}" style="height:${hasData && !pt.isAbsent ? Math.max(6, pct) : 0}%;"></span>
        </span>
        <span class="bar-label">${escapeHtml(pt.label)}</span>
      </button>
    `;
  }).join('');

  return `
    ${calloutHtml}
    <div class="chart-scroll">
      <div class="bar-chart-grid">${barsHtml}</div>
    </div>
    <div class="legend-row" style="justify-content:flex-start; gap:14px;">
      <span class="legend-item"><span class="legend-swatch" style="background:var(--eggshell-light);"></span>Scored %</span>
      <span class="legend-item"><span class="legend-swatch absent"></span>AB = Absent (0)</span>
    </div>
  `;
}

function buildMonthlyProgressChartHtml(points) {
  if (!points || points.length === 0) {
    return `<div class="empty-state">No monthly comparison data available yet.</div>`;
  }

  const maxAbs = Math.max(
    10,
    ...points.filter((p) => !p.isBaseline && !p.isAbsent).map((p) => Math.abs(p.progressDelta))
  );
  const yBound = Math.min(100, Math.ceil(maxAbs / 10) * 10);

  let topBox = '';
  if (state.compareMode) {
    const selectedList = Array.from(state.comparedMonthIndices)
      .sort((a, b) => a - b)
      .map((i) => points[i])
      .filter(Boolean);
    const validAtt = selectedList.filter((p) => !p.isAbsent);
    let diffHtml = '';
    if (validAtt.length >= 2) {
      const first = validAtt[0];
      const last = validAtt[validAtt.length - 1];
      const diff = Number((last.percentage - first.percentage).toFixed(2));
      diffHtml = `
        <div class="compare-diff ${diff >= 0 ? 'pos' : 'neg'}">
          <span>${escapeHtml(first.monthLabel)} (${escapeHtml(formatPercent(first.percentage))}) → ${escapeHtml(last.monthLabel)} (${escapeHtml(formatPercent(last.percentage))})</span>
          <span class="tabular">${diff > 0 ? '+' : ''}${escapeHtml(formatPercent(diff))}</span>
        </div>
      `;
    }
    topBox = `
      <div class="compare-panel">
        <div style="display:flex; justify-content:space-between; align-items:center; font-size:12px; font-weight:800; color:var(--indigo);">
          <span>${selectedList.length < 2 ? `Select 2+ months (${selectedList.length}/2+)` : `Comparing ${selectedList.length} months`}</span>
          ${selectedList.length > 0 ? `<button id="btn-clear-compare" type="button" style="border:none; background:none; color:var(--indigo); font-weight:800; cursor:pointer; min-height:32px;">Clear</button>` : ''}
        </div>
        ${selectedList.length === 0
          ? `<div style="font-size:12px; color:var(--ink-secondary);">Tap any 2 or more month bars below to compare attended marks and percentages.</div>`
          : selectedList.map((pt) => `
              <div class="compare-row">
                <span>${escapeHtml(pt.fullLabel)}</span>
                <span class="tabular">${pt.isAbsent ? 'AB' : `${escapeHtml(formatMarkNumber(pt.totalScored))}/${escapeHtml(formatMarkNumber(pt.totalMax))} · ${escapeHtml(formatPercent(pt.percentage))}`}</span>
              </div>
            `).join('')
        }
        ${diffHtml}
      </div>
    `;
  } else if (state.selectedProgressIdx !== null && points[state.selectedProgressIdx]) {
    const sel = points[state.selectedProgressIdx];
    const deltaLabel = sel.isAbsent
      ? 'All Absent'
      : sel.isBaseline
        ? `Base ${formatPercent(sel.percentage)}`
        : sel.progressDelta > 0
          ? `+${formatPercent(sel.progressDelta)} Improved`
          : sel.progressDelta < 0
            ? `${formatPercent(sel.progressDelta)} Down`
            : '0.00% No Change';
    const sub = sel.isAbsent
      ? 'Excluded from progress calculation'
      : sel.isBaseline
        ? `Baseline month · Attended avg ${formatPercent(sel.percentage)}`
        : `Prev ${formatPercent(sel.previousPercentage ?? 0)} → Now ${formatPercent(sel.percentage)}`;
    topBox = `
      <div class="chart-callout">
        <div>
          <div class="chart-callout-title">${escapeHtml(sel.fullLabel)}</div>
          <div class="chart-callout-sub">${escapeHtml(sub)}</div>
        </div>
        <div class="chart-callout-metrics">
          <div class="chart-callout-marks tabular">${sel.isAbsent ? 'Absent' : `${escapeHtml(formatMarkNumber(sel.totalScored))}/${escapeHtml(formatMarkNumber(sel.totalMax))}`}</div>
          <div class="chart-callout-pct tabular ${sel.progressDelta > 0 ? 'pos' : (sel.progressDelta < 0 || sel.isAbsent) ? 'neg' : ''}">${escapeHtml(deltaLabel)}</div>
        </div>
      </div>
    `;
  } else {
    topBox = `<div class="chart-hint-box"><span>Tap a month bar for progress details, or use Compare.</span></div>`;
  }

  const barsHtml = points.map((pt, idx) => {
    const isSel = state.compareMode
      ? state.comparedMonthIndices.has(idx)
      : state.selectedProgressIdx === idx;
    const label = pt.isAbsent
      ? 'AB'
      : pt.isBaseline
        ? 'Base'
        : pt.progressDelta > 0
          ? `+${formatPercent(pt.progressDelta)}`
          : pt.progressDelta < 0
            ? formatPercent(pt.progressDelta)
            : '0.00%';
    const valClass = pt.isAbsent || pt.progressDelta < 0 ? 'neg' : pt.progressDelta > 0 ? 'pos' : '';
    const frac = Math.min(1, Math.abs(pt.progressDelta) / yBound);
    const halfPx = Math.max(8, Math.round(frac * 78));
    let barEl = '';
    if (pt.isAbsent) {
      barEl = `<span class="progress-bar absent"></span>`;
    } else if (pt.isBaseline) {
      barEl = `<span class="progress-bar base"></span>`;
    } else if (pt.progressDelta > 0) {
      barEl = `<span class="progress-bar pos" style="height:${halfPx}px;"></span>`;
    } else if (pt.progressDelta < 0) {
      barEl = `<span class="progress-bar neg" style="height:${halfPx}px;"></span>`;
    } else {
      barEl = `<span class="progress-bar flat"></span>`;
    }

    return `
      <button type="button" class="bar-slot ${isSel ? 'selected' : ''}" data-prog-idx="${idx}">
        <span class="bar-val-top tabular ${valClass}">${escapeHtml(label)}</span>
        <span class="progress-track">
          <span class="progress-zero-line"></span>
          ${barEl}
        </span>
        <span class="bar-label">${escapeHtml(pt.monthLabel)}<br/><span style="opacity:0.78;">${pt.isAbsent ? 'AB' : escapeHtml(`${pt.percentage.toFixed(1)}%`)}</span></span>
      </button>
    `;
  }).join('');

  return `
    ${topBox}
    <div class="chart-scroll">
      <div class="bar-chart-grid" style="padding-top:16px;">${barsHtml}</div>
    </div>
    <div class="legend-row" style="justify-content:flex-start; gap:14px;">
      <span class="legend-item"><span class="legend-swatch present"></span>Improved (+)</span>
      <span class="legend-item"><span class="legend-swatch absent"></span>Down (-)</span>
      <span class="legend-item"><span class="legend-swatch none"></span>Baseline</span>
    </div>
  `;
}

function buildAttendanceCalendarHtml(studentId, yearMonth, availableMonths) {
  const cells = buildMonthCalendarCells(yearMonth);
  const studentMap = new Map();
  state.attendance.forEach((r) => {
    if ((r.studentId === studentId || r.studentDocId === studentId) && r.date) {
      studentMap.set(r.date, r.statusLabel);
    }
  });
  const monthAtt = computeStudentAttendanceSummary(studentId, yearMonth, state.attendance);
  const monthTitle = formatYearMonthTitle(yearMonth);

  const chipsHtml = availableMonths.map((ym) => `
    <button type="button" class="cal-chip ${ym === yearMonth ? 'active' : ''}" data-cal-month="${escapeHtml(ym)}">
      ${escapeHtml(formatYearMonthShort(ym))}
    </button>
  `).join('');

  const dowHeaders = ['S', 'M', 'T', 'W', 'T', 'F', 'S']
    .map((d, i) => `<div class="cal-dow ${i === 0 ? 'sunday' : ''}">${d}</div>`)
    .join('');

  const gridHtml = cells.map((cell) => {
    if (!cell) return `<div class="cal-day-cell blank"></div>`;
    const stLabel = studentMap.get(cell.isoDate) || '';
    const stClass = stLabel.toLowerCase();
    const isSel = state.selectedCalendarIso === cell.isoDate;
    return `
      <button type="button" class="cal-day-cell ${stClass} ${cell.isSunday ? 'sunday' : ''} ${isSel ? 'selected' : ''}" data-cal-iso="${escapeHtml(cell.isoDate)}" aria-label="${escapeHtml(formatFriendlyDate(cell.isoDate))}: ${escapeHtml(stLabel || 'No record')}">
        <span class="tabular">${cell.dayNumber}</span>
      </button>
    `;
  }).join('');

  let detailHtml = '';
  if (state.selectedCalendarIso && state.selectedCalendarIso.startsWith(yearMonth)) {
    const status = studentMap.get(state.selectedCalendarIso) || 'No record / Holiday';
    detailHtml = `
      <div class="cal-detail-banner">
        <span>${escapeHtml(formatFriendlyDate(state.selectedCalendarIso))}</span>
        <span class="status-pill ${status.toLowerCase() === 'present' ? 'present' : status.toLowerCase() === 'absent' ? 'absent' : 'pending'}">${escapeHtml(status)}</span>
      </div>
    `;
  }

  return `
    <div class="cal-month-chips" role="tablist" aria-label="Select calendar month">${chipsHtml}</div>
    <div class="cal-title-line">${escapeHtml(monthTitle)}:</div>
    <div class="cal-summary-line tabular">Present: ${monthAtt.daysPresent} · Late: ${monthAtt.daysLate} · Absent: ${monthAtt.daysAbsent} (${escapeHtml(formatPercent(monthAtt.attendancePercentage))})</div>

    <div class="cal-header-grid">${dowHeaders}</div>
    <div class="cal-days-grid">${gridHtml}</div>

    <div class="legend-row">
      <span class="legend-item"><span class="legend-swatch present"></span>Present</span>
      <span class="legend-item"><span class="legend-swatch late"></span>Late</span>
      <span class="legend-item"><span class="legend-swatch absent"></span>Absent</span>
      <span class="legend-item"><span class="legend-swatch none"></span>No Record</span>
    </div>

    ${detailHtml}
  `;
}

function bindDashboardEvents() {
  const subjSel = $('dash-subject-filter');
  if (subjSel) {
    subjSel.addEventListener('change', (e) => {
      state.subjectFilter = e.target.value;
      state.selectedBarIdx = null;
      state.selectedProgressIdx = null;
      state.comparedMonthIndices = new Set();
      renderDashboard();
    });
  }

  const monthSel = $('dash-month-filter');
  if (monthSel) {
    monthSel.addEventListener('change', (e) => {
      state.monthFilter = e.target.value;
      state.weekOffset = 0;
      state.selectedBarIdx = null;
      if (state.monthFilter !== INSTITUTE_CONFIG.ALL_MONTHS_KEY) {
        state.calendarMonth = state.monthFilter;
      }
      renderDashboard();
    });
  }

  $('btn-view-report-card')?.addEventListener('click', () => openReportCardModal(false));
  $('btn-download-report-card')?.addEventListener('click', () => openReportCardModal(true));

  $('btn-week-prev')?.addEventListener('click', () => {
    state.weekOffset -= 1;
    renderDashboard();
  });
  $('btn-week-next')?.addEventListener('click', () => {
    state.weekOffset += 1;
    renderDashboard();
  });

  document.querySelectorAll('[data-bar-idx]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const idx = Number(btn.dataset.barIdx);
      state.selectedBarIdx = state.selectedBarIdx === idx ? null : idx;
      renderDashboard();
    });
  });

  $('btn-toggle-compare')?.addEventListener('click', () => {
    state.compareMode = !state.compareMode;
    state.selectedProgressIdx = null;
    if (!state.compareMode) state.comparedMonthIndices = new Set();
    renderDashboard();
  });

  $('btn-clear-compare')?.addEventListener('click', () => {
    state.comparedMonthIndices = new Set();
    renderDashboard();
  });

  document.querySelectorAll('[data-prog-idx]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const idx = Number(btn.dataset.progIdx);
      if (state.compareMode) {
        if (state.comparedMonthIndices.has(idx)) {
          state.comparedMonthIndices.delete(idx);
        } else {
          state.comparedMonthIndices.add(idx);
        }
      } else {
        state.selectedProgressIdx = state.selectedProgressIdx === idx ? null : idx;
      }
      renderDashboard();
    });
  });

  document.querySelectorAll('[data-cal-month]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.calendarMonth = btn.dataset.calMonth;
      state.selectedCalendarIso = null;
      renderDashboard();
    });
  });

  document.querySelectorAll('[data-cal-iso]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const iso = btn.dataset.calIso;
      state.selectedCalendarIso = state.selectedCalendarIso === iso ? null : iso;
      renderDashboard();
    });
  });
}

// ---------------------------------------------------------------------------
// Notes Screen Rendering & Protected Viewer
// ---------------------------------------------------------------------------

function renderNotes() {
  const container = $('notes-content');
  if (!container) return;

  const className = state.grant?.className || getBatchClassName(state.batches, state.student?.batchId || '');
  const filtered = filterAccessibleMaterials(state.materials, className, {
    subject: state.noteSubjectFilter,
    week: state.noteWeekFilter,
    month: state.noteMonthFilter
  });

  const subjectOpts = ['ALL', ...INSTITUTE_CONFIG.DEFAULT_SUBJECTS]
    .map((s) => `<option value="${escapeHtml(s)}" ${state.noteSubjectFilter === s ? 'selected' : ''}>${s === 'ALL' ? 'All Subjects' : escapeHtml(s)}</option>`)
    .join('');
  const weekOpts = ['ALL', ...INSTITUTE_CONFIG.WEEKS]
    .map((w) => `<option value="${escapeHtml(w)}" ${String(state.noteWeekFilter) === String(w) ? 'selected' : ''}>${w === 'ALL' ? 'All Weeks' : `Week ${w}`}</option>`)
    .join('');
  const monthOpts = [
    `<option value="ALL" ${state.noteMonthFilter === 'ALL' ? 'selected' : ''}>All Months</option>`,
    ...AVAILABLE_MONTHS.map((m) => `<option value="${escapeHtml(m.key)}" ${state.noteMonthFilter === m.key ? 'selected' : ''}>${escapeHtml(m.shortCode)} (${escapeHtml(m.shortMonth)})</option>`)
  ].join('');

  const cardsHtml = filtered.length === 0
    ? `
      <div class="matte-card">
        <div class="empty-state">No study materials found for ${escapeHtml(className)} with the selected filters yet.</div>
      </div>
    `
    : filtered.map((m) => `
      <article class="matte-card note-card" data-note-id="${escapeHtml(m.id)}" role="button" tabindex="0">
        <div class="note-card-top">
          <h3 class="note-title">${escapeHtml(m.title)}</h3>
          <span class="meta-pill meta-pill-gold">${escapeHtml(m.fileTypeLabel || 'Note')}</span>
        </div>
        <p class="note-summary">${escapeHtml(m.summary || '')}</p>
        <div class="note-meta-row">
          <span class="meta-pill">${escapeHtml(m.subject)}</span>
          <span class="meta-pill">Week ${escapeHtml(m.week)}</span>
          ${m.month ? `<span class="meta-pill">${escapeHtml(monthShortCode(m.month))}</span>` : ''}
          ${m.uploadDate ? `<span class="meta-pill">${escapeHtml(m.uploadDate)}</span>` : ''}
          ${m.attachmentBase64 ? `<span class="meta-pill" style="background:rgba(22,163,74,0.22); border-color:rgba(134,239,172,0.4);">PDF Attached</span>` : ''}
        </div>
      </article>
    `).join('');

  container.innerHTML = `
    <section class="matte-card">
      <div class="card-header">
        <div>
          <h2 class="card-title">Study Notes &amp; Resources</h2>
          <p class="card-subtitle">Protected in-app viewer · ${escapeHtml(className)}</p>
        </div>
        <span class="meta-pill">${filtered.length} ${filtered.length === 1 ? 'item' : 'items'}</span>
      </div>

      <div class="filter-grid-3">
        <div class="field-group">
          <label for="note-subject-filter" class="field-label">Subject</label>
          <select id="note-subject-filter" class="select-cream">${subjectOpts}</select>
        </div>
        <div class="field-group">
          <label for="note-week-filter" class="field-label">Week</label>
          <select id="note-week-filter" class="select-cream">${weekOpts}</select>
        </div>
        <div class="field-group">
          <label for="note-month-filter" class="field-label">Month</label>
          <select id="note-month-filter" class="select-cream">${monthOpts}</select>
        </div>
      </div>
    </section>

    <div class="notes-list">${cardsHtml}</div>
  `;

  $('note-subject-filter')?.addEventListener('change', (e) => {
    state.noteSubjectFilter = e.target.value;
    renderNotes();
  });
  $('note-week-filter')?.addEventListener('change', (e) => {
    state.noteWeekFilter = e.target.value;
    renderNotes();
  });
  $('note-month-filter')?.addEventListener('change', (e) => {
    state.noteMonthFilter = e.target.value;
    renderNotes();
  });

  document.querySelectorAll('[data-note-id]').forEach((card) => {
    const openHandler = () => {
      const mat = filtered.find((x) => x.id === card.dataset.noteId);
      if (mat) openNoteViewer(mat);
    };
    card.addEventListener('click', openHandler);
    card.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        openHandler();
      }
    });
  });
}

function base64ToPdfBlobUrl(base64Str) {
  try {
    const cleaned = String(base64Str || '').replace(/^data:application\/pdf;base64,/, '').replace(/\s+/g, '');
    if (!cleaned) return null;
    const byteChars = atob(cleaned);
    const bytes = new Uint8Array(byteChars.length);
    for (let i = 0; i < byteChars.length; i += 1) {
      bytes[i] = byteChars.charCodeAt(i);
    }
    const blob = new Blob([bytes], { type: 'application/pdf' });
    return URL.createObjectURL(blob);
  } catch {
    return null;
  }
}

function openNoteViewer(mat) {
  revokeActivePdfUrl();
  const titleEl = $('note-viewer-title');
  const bodyEl = $('note-viewer-body');
  if (!titleEl || !bodyEl) return;

  titleEl.textContent = mat.title || 'Study Material';

  let pdfHtml = '';
  if (mat.attachmentBase64) {
    const blobUrl = base64ToPdfBlobUrl(mat.attachmentBase64);
    if (blobUrl) {
      state.activePdfBlobUrl = blobUrl;
      pdfHtml = `
        <div style="display:flex; flex-direction:column; gap:8px;">
          <div style="display:flex; align-items:center; justify-content:space-between; gap:8px; flex-wrap:wrap;">
            <span style="font-size:12px; font-weight:800; color:var(--indigo);">${escapeHtml(mat.attachmentName || 'Attached PDF Document')}</span>
            <a href="${escapeHtml(blobUrl)}" target="_blank" rel="noopener noreferrer" class="btn btn-outline-dark btn-sm">Open PDF Fullscreen</a>
          </div>
          <p style="margin:0; font-size:11.5px; color:var(--ink-secondary); font-weight:600;">On iPhone or iPad, tap <strong>Open PDF Fullscreen</strong> to scroll all pages smoothly.</p>
          <iframe class="pdf-frame" src="${escapeHtml(blobUrl)}#toolbar=0&navpanes=0" title="${escapeHtml(mat.title)}"></iframe>
        </div>
      `;
    }
  }

  const safeLink = sanitizeExternalUrl(mat.externalLink);
  const linkHtml = safeLink
    ? `<a href="${escapeHtml(safeLink)}" target="_blank" rel="noopener noreferrer" class="btn btn-primary btn-sm" style="align-self:flex-start;">Open Linked Resource</a>`
    : '';

  bodyEl.innerHTML = `
    <div style="display:flex; flex-wrap:wrap; gap:6px;">
      <span class="status-pill pending" style="color:var(--indigo);">${escapeHtml(mat.subject)}</span>
      <span class="status-pill pending">Week ${escapeHtml(mat.week)}</span>
      ${mat.month ? `<span class="status-pill pending">${escapeHtml(monthShortCode(mat.month))}</span>` : ''}
      ${mat.uploadDate ? `<span class="status-pill pending">${escapeHtml(mat.uploadDate)}</span>` : ''}
      <span class="status-pill pending">By ${escapeHtml(mat.uploadedBy || 'Faculty')}</span>
    </div>

    ${mat.summary ? `<p style="margin:0; font-size:13px; color:var(--ink-secondary); line-height:1.5; font-weight:600;">${escapeHtml(mat.summary)}</p>` : ''}
    ${pdfHtml}
    ${mat.contentBody ? `<div class="note-body-pre">${escapeHtml(mat.contentBody)}</div>` : ''}
    ${linkHtml}
  `;

  openModal('modal-note-viewer');
}

// ---------------------------------------------------------------------------
// Login & Disambiguation Flow
// ---------------------------------------------------------------------------

async function handleParentVerify(batchId, firstName, password, selectedStudentDocIdOverride = null) {
  const submitBtn = $('btn-parent-submit');
  showAlert('login-error', '');
  if (submitBtn) {
    submitBtn.disabled = true;
    submitBtn.textContent = 'Verifying...';
  }

  const result = await resolveAndClaimParentStudent({
    batchId,
    firstName,
    password,
    selectedStudentDocIdOverride
  });

  if (submitBtn) {
    submitBtn.disabled = false;
    submitBtn.textContent = 'Verify & Open Portal';
  }

  if (result.status === 'multiple') {
    state.pendingLogin = { batchId, firstName, password };
    const listEl = $('disambig-list');
    if (listEl) {
      listEl.innerHTML = result.candidates.map((c) => `
        <button type="button" class="candidate-btn" data-candidate-id="${escapeHtml(c.studentDocId)}">
          <div>
            <div class="candidate-name">${escapeHtml(c.displayName)}</div>
            <div class="candidate-id tabular">ID: ${escapeHtml(c.studentDocId)}</div>
          </div>
          <span style="font-weight:800; color:var(--indigo);">Select →</span>
        </button>
      `).join('');
      listEl.querySelectorAll('[data-candidate-id]').forEach((btn) => {
        btn.addEventListener('click', () => {
          closeModal('modal-disambiguate');
          const pending = state.pendingLogin;
          if (pending) {
            handleParentVerify(pending.batchId, pending.firstName, pending.password, btn.dataset.candidateId);
          }
        });
      });
    }
    openModal('modal-disambiguate');
    return;
  }

  if (result.status === 'success') {
    state.pendingLogin = null;
    startParentSession(result.grant, result.student);
    return;
  }

  showAlert('login-error', result.message || 'Unable to verify credentials.');
}

// ---------------------------------------------------------------------------
// Global Event Wiring & Initialization
// ---------------------------------------------------------------------------

function wireGlobalEvents() {
  window.addEventListener('online', updateConnectivityUI);
  window.addEventListener('offline', updateConnectivityUI);

  // Close modal buttons & backdrop tap
  document.querySelectorAll('[data-close-modal]').forEach((btn) => {
    btn.addEventListener('click', () => closeModal(btn.dataset.closeModal));
  });
  document.querySelectorAll('.modal-backdrop').forEach((backdrop) => {
    backdrop.addEventListener('click', (e) => {
      if (e.target === backdrop) closeModal(backdrop.id);
    });
  });

  // Google Sign-In
  $('btn-google-signin')?.addEventListener('click', async () => {
    const btn = $('btn-google-signin');
    showAlert('auth-error', '');
    btn.disabled = true;
    const res = await signInWithGoogle();
    btn.disabled = false;
    if (!res.ok) {
      showAlert('auth-error', res.error || 'Google Sign-In failed.');
    }
  });

  // Switch Google Account on Login screen
  $('btn-switch-google')?.addEventListener('click', async () => {
    resetSessionData();
    await signOutUser();
  });

  // Password visibility toggle
  $('btn-toggle-password')?.addEventListener('click', () => {
    const input = $('login-password');
    const eyeOpen = $('icon-eye-open');
    const eyeClosed = $('icon-eye-closed');
    if (!input) return;
    const isHidden = input.type === 'password';
    input.type = isHidden ? 'text' : 'password';
    eyeOpen?.classList.toggle('hidden', isHidden);
    eyeClosed?.classList.toggle('hidden', !isHidden);
    $('btn-toggle-password')?.setAttribute('aria-label', isHidden ? 'Hide password' : 'Show password');
  });

  // Parent credential form submit
  $('parent-login-form')?.addEventListener('submit', (e) => {
    e.preventDefault();
    const batchId = $('login-batch')?.value || '';
    const firstName = $('login-firstname')?.value || '';
    const password = $('login-password')?.value || '';
    handleParentVerify(batchId, firstName, password);
  });

  // Tab navigation (mobile bottom nav + desktop/tablet side rail)
  document.querySelectorAll('[data-tab]').forEach((btn) => {
    btn.addEventListener('click', () => switchTab(btn.dataset.tab));
  });

  // Notifications modal
  $('btn-notifications')?.addEventListener('click', () => {
    renderNotificationsModal();
    openModal('modal-notifications');
  });

  $('btn-clear-notifs')?.addEventListener('click', () => {
    const visible = getVisibleNotifications();
    const maxMs = visible.reduce((m, n) => Math.max(m, Number(n.createdAtMs) || 0), Date.now());
    setNotifClearedAtMs(maxMs);
    setNotifReadAtMs(maxMs);
    renderNotificationsModal();
  });

  // Print / Save PDF inside Report Card modal
  $('btn-rc-print')?.addEventListener('click', () => {
    const printArea = $('print-report-card');
    if (printArea) printArea.innerHTML = buildReportCardHtml();
    window.print();
  });

  // Logout
  $('btn-logout')?.addEventListener('click', async () => {
    resetSessionData();
    await signOutUser();
  });
}

async function init() {
  populateBatchSelect();
  wireGlobalEvents();
  updateConnectivityUI();

  // Handle redirect result (used on iOS Safari when popup is blocked)
  const redirectRes = await handleRedirectResult();
  if (redirectRes.error) {
    showAlert('auth-error', redirectRes.error);
  }

  let authSeq = 0;
  onAuthChange(async (user) => {
    const seq = ++authSeq;
    state.user = user || null;
    if (!user) {
      resetSessionData();
      setView('auth');
      return;
    }

    const emailEl = $('login-google-email');
    if (emailEl) {
      emailEl.textContent = user.email || user.displayName || 'Google Account';
    }

    // Attempt seamless restore of existing parent_grants/{uid}
    const saved = await loadSavedParentGrant();
    if (seq !== authSeq) return;
    if (saved && saved.student) {
      startParentSession(
        {
          academyId: saved.academyId,
          studentDocId: saved.studentDocId,
          batchId: saved.batchId,
          className: saved.className
        },
        saved.student
      );
    } else {
      resetSessionData();
      setView('login');
    }
  });
}

init();
