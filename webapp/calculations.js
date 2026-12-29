// Pure academic calculation, hashing, filtering, and formatting utilities.
// Mirrors Android's InstituteConfig.kt and AcademicCalculations.kt 1:1.

export const INSTITUTE_CONFIG = Object.freeze({
  INSTITUTE_NAME: 'LIFE COACHING CENTRE',
  INSTITUTE_SHORT_NAME: 'LIFE COACHING CENTRE',
  INSTITUTE_SUBTITLE: 'Academic Coaching & Analytics Portal',
  ACADEMY_ID: 'thynk_academy',
  ALL_MONTHS_KEY: 'ALL',
  ALL_SUBJECTS_KEY: 'ALL',
  DEFAULT_SUBJECTS: ['Mathematics', 'Physics', 'Chemistry', 'Biology'],
  CLASS_NAMES: ['Class 10 CBSE', 'Class 10 ICSE', 'Class 9 CBSE'],
  WEEKS: [1, 2, 3, 4],
  LEGACY_DEMO_MATERIAL_IDS: new Set(
    Array.from({ length: 12 }, (_, i) => `MAT-${String(i + 1).padStart(3, '0')}`)
  ),
  AVAILABLE_MONTHS: Object.freeze([
    { key: '2026-06', label: 'Month 01 (Jun 2026)', shortCode: 'M01', shortMonth: 'Jun 2026', fullMonth: 'June 2026' },
    { key: '2026-07', label: 'Month 02 (Jul 2026)', shortCode: 'M02', shortMonth: 'Jul 2026', fullMonth: 'July 2026' },
    { key: '2026-08', label: 'Month 03 (Aug 2026)', shortCode: 'M03', shortMonth: 'Aug 2026', fullMonth: 'August 2026' },
    { key: '2026-09', label: 'Month 04 (Sep 2026)', shortCode: 'M04', shortMonth: 'Sep 2026', fullMonth: 'September 2026' },
    { key: '2026-10', label: 'Month 05 (Oct 2026)', shortCode: 'M05', shortMonth: 'Oct 2026', fullMonth: 'October 2026' },
    { key: '2026-11', label: 'Month 06 (Nov 2026)', shortCode: 'M06', shortMonth: 'Nov 2026', fullMonth: 'November 2026' },
    { key: '2026-12', label: 'Month 07 (Dec 2026)', shortCode: 'M07', shortMonth: 'Dec 2026', fullMonth: 'December 2026' }
  ])
});

export const DEFAULT_BATCHES = Object.freeze([
  { id: 'batch-ix-cbse-1', name: 'IX CBSE - I', className: 'Class 9 CBSE', batchCode: 'IX CBSE - I', subjects: ['Mathematics', 'Chemistry', 'Physics', 'Biology'] },
  { id: 'batch-x-cbse-1', name: 'X CBSE - I', className: 'Class 10 CBSE', batchCode: 'X CBSE - I', subjects: ['Mathematics', 'Physics', 'Chemistry', 'Biology'] },
  { id: 'batch-x-cbse-2', name: 'X CBSE - II', className: 'Class 10 CBSE', batchCode: 'X CBSE - II', subjects: ['Mathematics', 'Physics', 'Chemistry', 'Biology'] },
  { id: 'batch-x-cbse-3', name: 'X CBSE - III', className: 'Class 10 CBSE', batchCode: 'X CBSE - III', subjects: ['Mathematics', 'Physics', 'Chemistry', 'Biology'] },
  { id: 'batch-x-icse-1', name: 'X ICSE - I', className: 'Class 10 ICSE', batchCode: 'X ICSE - I', subjects: ['Mathematics', 'Chemistry', 'Physics', 'Biology'] },
  { id: 'batch-x-icse-2', name: 'X ICSE - II', className: 'Class 10 ICSE', batchCode: 'X ICSE - II', subjects: ['Mathematics', 'Chemistry', 'Physics', 'Biology'] }
]);

export const AVAILABLE_MONTHS = INSTITUTE_CONFIG.AVAILABLE_MONTHS;
export const LEGACY_DEMO_MATERIAL_IDS = INSTITUTE_CONFIG.LEGACY_DEMO_MATERIAL_IDS;

// ---------------------------------------------------------------------------
// Safety & Formatting Helpers
// ---------------------------------------------------------------------------

export function escapeHtml(value) {
  return String(value ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function sanitizeExternalUrl(rawUrl) {
  const trimmed = String(rawUrl ?? '').trim();
  if (!trimmed) return '';
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'https:' || parsed.protocol === 'http:') {
      return parsed.href;
    }
    return '';
  } catch {
    return '';
  }
}

export function roundTo2(value) {
  const num = Number(value);
  if (!Number.isFinite(num)) return 0;
  return Math.round((num + Number.EPSILON) * 100) / 100;
}

export function formatMarkNumber(value) {
  const rounded = roundTo2(value);
  return Number.isInteger(rounded) ? String(rounded) : String(rounded);
}

export function formatPercent(value) {
  const rounded = roundTo2(value);
  return `${rounded.toFixed(2)}%`;
}

export function monthLabel(monthKey) {
  if (!monthKey || monthKey === INSTITUTE_CONFIG.ALL_MONTHS_KEY) {
    return 'All Months (Cumulative)';
  }
  const found = AVAILABLE_MONTHS.find((m) => m.key === monthKey);
  return found ? found.label : monthKey;
}

export function monthShortCode(monthKey) {
  const found = AVAILABLE_MONTHS.find((m) => m.key === monthKey);
  return found ? found.shortCode : monthKey;
}

export function formatYearMonthTitle(yearMonth) {
  const match = /^(\d{4})-(\d{2})$/.exec(String(yearMonth ?? '').trim());
  if (!match) return String(yearMonth ?? '');
  const year = Number(match[1]);
  const monthIdx = Number(match[2]) - 1;
  if (monthIdx < 0 || monthIdx > 11) return String(yearMonth);
  const d = new Date(year, monthIdx, 1);
  return d.toLocaleDateString('en-US', { month: 'long', year: 'numeric' });
}

export function formatYearMonthShort(yearMonth) {
  const match = /^(\d{4})-(\d{2})$/.exec(String(yearMonth ?? '').trim());
  if (!match) return String(yearMonth ?? '');
  const year = Number(match[1]);
  const monthIdx = Number(match[2]) - 1;
  if (monthIdx < 0 || monthIdx > 11) return String(yearMonth);
  const d = new Date(year, monthIdx, 1);
  return d.toLocaleDateString('en-US', { month: 'short', year: 'numeric' });
}

export function formatFriendlyDate(isoDate) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(isoDate ?? '').trim());
  if (!match) return String(isoDate ?? '');
  const d = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
  return d.toLocaleDateString('en-GB', { weekday: 'short', day: '2-digit', month: 'short', year: 'numeric' });
}

export function weeklySubjectSchedule(batchIdOrClassName) {
  const norm = String(batchIdOrClassName ?? '').toLowerCase();
  const isTenCbse =
    !norm.includes('ix') &&
    !norm.includes('9') &&
    (norm.includes('10 cbse') || norm.includes('x cbse') || norm.includes('x-cbse'));
  if (isTenCbse) {
    return {
      1: 'Mathematics',
      2: 'Physics',
      3: 'Chemistry',
      4: 'Biology'
    };
  }
  return {
    1: 'Mathematics',
    2: 'Chemistry',
    3: 'Physics',
    4: 'Biology'
  };
}

export function getBatchById(batches, batchId) {
  return (batches ?? []).find((b) => b.id === batchId) ||
    DEFAULT_BATCHES.find((b) => b.id === batchId) ||
    null;
}

export function getBatchDisplayName(batches, batchId) {
  const found = getBatchById(batches, batchId);
  return found ? found.name : String(batchId ?? 'Unknown Batch');
}

export function getBatchClassName(batches, batchId, fallback = 'Class 10 CBSE') {
  const found = getBatchById(batches, batchId);
  if (found && INSTITUTE_CONFIG.CLASS_NAMES.includes(found.className)) {
    return found.className;
  }
  return fallback;
}

// ---------------------------------------------------------------------------
// Credential Hashing (matches AcademicCalculations.kt byte-for-byte)
// ---------------------------------------------------------------------------

export async function sha256Hex(input) {
  const encoder = new TextEncoder();
  const data = encoder.encode(String(input ?? ''));
  const digest = await globalThis.crypto.subtle.digest('SHA-256', data);
  const bytes = new Uint8Array(digest);
  let hex = '';
  for (let i = 0; i < bytes.length; i += 1) {
    hex += bytes[i].toString(16).padStart(2, '0');
  }
  return hex;
}

export function studentNameSlug(name) {
  const matches = String(name ?? '').trim().match(/[A-Za-z0-9]+/g) || [];
  const tokens = matches.map((t) => t.toUpperCase());
  const multi = tokens.find((t) => t.length > 1);
  return multi || tokens[0] || 'STUDENT';
}

export async function credentialHash(userId, password) {
  const normUser = String(userId ?? '').trim().toLowerCase();
  const normPwd = String(password ?? '').trim().toUpperCase();
  return sha256Hex(`${normUser}:${normPwd}`);
}

export async function batchFirstNameCredentialHash(batchId, firstName, password) {
  const normBatch = String(batchId ?? '').trim().toLowerCase();
  const normFirst = studentNameSlug(firstName).toLowerCase();
  const normPwd = String(password ?? '').trim().toUpperCase();
  return sha256Hex(`batch:${normBatch}:${normFirst}:${normPwd}`);
}

// ---------------------------------------------------------------------------
// Date Utilities (local calendar, zero UTC off-by-one bugs)
// ---------------------------------------------------------------------------

export function parseIsoDate(iso) {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(iso ?? '').trim());
  if (!match) return null;
  const year = Number(match[1]);
  const month = Number(match[2]) - 1;
  const day = Number(match[3]);
  const d = new Date(year, month, day);
  if (d.getFullYear() !== year || d.getMonth() !== month || d.getDate() !== day) {
    return null;
  }
  return d;
}

export function toIsoDate(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function todayIso() {
  return toIsoDate(new Date());
}

export function currentYearMonth() {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
}

// ---------------------------------------------------------------------------
// Performance Calculations
// ---------------------------------------------------------------------------

function buildSlotsAndMetrics(student, subject, month, studentScores, batchMonthWeeks) {
  const isAllSubjects = subject === INSTITUTE_CONFIG.ALL_SUBJECTS_KEY;
  const isAllMonths = month === INSTITUTE_CONFIG.ALL_MONTHS_KEY;
  const schedule = weeklySubjectSchedule(student.batchId);

  let slots = [];

  if (isAllMonths) {
    const sorted = [...studentScores].sort((a, b) => {
      const mA = String(a.month ?? '');
      const mB = String(b.month ?? '');
      if (mA !== mB) return mA.localeCompare(mB);
      if ((Number(a.week) || 0) !== (Number(b.week) || 0)) return (Number(a.week) || 0) - (Number(b.week) || 0);
      return String(a.subject ?? '').localeCompare(String(b.subject ?? ''));
    });

    slots = sorted.map((rec) => {
      const maxM = Number(rec.maxMarks) > 0 ? Number(rec.maxMarks) : 20;
      const isAbsent = Boolean(rec.isAbsent);
      const scored = isAbsent ? 0 : Math.max(0, Math.min(maxM, Number(rec.marksScored ?? 0)));
      const percentage = !isAbsent && maxM > 0 ? roundTo2((scored / maxM) * 100) : null;
      return {
        week: Number(rec.week) || 1,
        subject: rec.subject || 'Mathematics',
        hasRecord: true,
        isAbsent,
        marksScored: scored,
        maxMarks: maxM,
        testTitle: (rec.testTitle || '').trim() || `Week ${rec.week} Test`,
        displayText: isAbsent ? 'Absent' : `${formatMarkNumber(scored)}/${formatMarkNumber(maxM)}`,
        monthKey: rec.month || '',
        percentage
      };
    });
  } else {
    const weekSet = new Set();
    if (Array.isArray(batchMonthWeeks) && batchMonthWeeks.length > 0) {
      batchMonthWeeks.forEach((w) => weekSet.add(Number(w)));
    } else {
      INSTITUTE_CONFIG.WEEKS.forEach((w) => weekSet.add(w));
    }
    studentScores.forEach((s) => weekSet.add(Number(s.week)));
    const weeks = Array.from(weekSet).filter((w) => Number.isFinite(w)).sort((a, b) => a - b);

    slots = weeks.map((week) => {
      const scheduledSubject = schedule[week] || 'Mathematics';
      const match = studentScores.find((s) => Number(s.week) === week);
      if (!match) {
        const subj = isAllSubjects ? scheduledSubject : subject;
        return {
          week,
          subject: subj,
          hasRecord: false,
          isAbsent: false,
          marksScored: 0,
          maxMarks: 20,
          testTitle: `${subj} · Week ${week} Test`,
          displayText: '—',
          monthKey: month,
          percentage: null
        };
      }
      const maxM = Number(match.maxMarks) > 0 ? Number(match.maxMarks) : 20;
      const isAbsent = Boolean(match.isAbsent);
      const scored = isAbsent ? 0 : Math.max(0, Math.min(maxM, Number(match.marksScored ?? 0)));
      const percentage = !isAbsent && maxM > 0 ? roundTo2((scored / maxM) * 100) : null;
      return {
        week,
        subject: match.subject || scheduledSubject,
        hasRecord: true,
        isAbsent,
        marksScored: scored,
        maxMarks: maxM,
        testTitle: (match.testTitle || '').trim() || `Week ${week} Test`,
        displayText: isAbsent ? 'Absent' : `${formatMarkNumber(scored)}/${formatMarkNumber(maxM)}`,
        monthKey: month,
        percentage
      };
    });
  }

  const recordedSlots = slots.filter((s) => s.hasRecord);
  const attendedSlots = recordedSlots.filter((s) => !s.isAbsent);
  const absentCount = recordedSlots.length - attendedSlots.length;

  const monthlyTotalScored = roundTo2(
    recordedSlots.reduce((acc, s) => acc + (s.isAbsent ? 0 : s.marksScored), 0)
  );
  const monthlyTotalMax = roundTo2(
    recordedSlots.reduce((acc, s) => acc + s.maxMarks, 0)
  );
  const overallAverageMarks = recordedSlots.length > 0
    ? roundTo2(monthlyTotalScored / recordedSlots.length)
    : 0;
  const averageExcludingAbsent = attendedSlots.length > 0
    ? roundTo2(monthlyTotalScored / attendedSlots.length)
    : 0;
  const monthlyPercentage = monthlyTotalMax > 0
    ? roundTo2((monthlyTotalScored / monthlyTotalMax) * 100)
    : 0;

  return {
    studentId: student.id,
    studentName: student.name,
    batchId: student.batchId,
    subject,
    month,
    weeks: slots,
    monthlyTotalScored,
    monthlyTotalMax,
    monthlyAverageMarks: overallAverageMarks,
    monthlyPercentage,
    recordedWeeksCount: recordedSlots.length,
    absentCount,
    attendedCount: attendedSlots.length,
    overallAverageMarks,
    averageExcludingAbsent,
    isAllAbsent: recordedSlots.length > 0 && attendedSlots.length === 0
  };
}

export function computeStudentMonthlyPerformance(student, subject, month, allScores) {
  if (!student) {
    return buildSlotsAndMetrics(
      { id: '', name: '', batchId: '' },
      subject,
      month,
      [],
      []
    );
  }
  const isAllSubjects = subject === INSTITUTE_CONFIG.ALL_SUBJECTS_KEY;
  const isAllMonths = month === INSTITUTE_CONFIG.ALL_MONTHS_KEY;

  const filteredScores = (allScores ?? []).filter((s) =>
    (s.batchId === student.batchId || s.studentDocId === student.id || s.studentId === student.id) &&
    (isAllMonths || s.month === month) &&
    (isAllSubjects || s.subject === subject)
  );

  const studentScores = filteredScores.filter(
    (s) => s.studentId === student.id || s.studentDocId === student.id
  );
  const batchMonthWeeks = isAllMonths
    ? []
    : Array.from(new Set(studentScores.map((s) => Number(s.week)))).sort((a, b) => a - b);

  return buildSlotsAndMetrics(student, subject, month, studentScores, batchMonthWeeks);
}

export function computeStudentBarChartSeries(student, subject, month, allScores) {
  if (!student) return [];
  const isAllSubjects = subject === INSTITUTE_CONFIG.ALL_SUBJECTS_KEY;
  const isAllMonths = month === INSTITUTE_CONFIG.ALL_MONTHS_KEY;
  const schedule = weeklySubjectSchedule(student.batchId);

  const studentScores = (allScores ?? []).filter((s) =>
    (s.studentId === student.id || s.studentDocId === student.id) &&
    (isAllSubjects || s.subject === subject)
  );

  if (isAllMonths) {
    return AVAILABLE_MONTHS.map((mOpt) => {
      const mRecords = studentScores.filter((s) => s.month === mOpt.key);
      if (mRecords.length === 0) return null;
      const allAbsent = mRecords.every((s) => s.isAbsent);
      const totalScored = roundTo2(
        mRecords.reduce((acc, s) => acc + (s.isAbsent ? 0 : Math.max(0, Number(s.marksScored ?? 0))), 0)
      );
      const totalMax = roundTo2(
        mRecords.reduce((acc, s) => acc + (Number(s.maxMarks) > 0 ? Number(s.maxMarks) : 20), 0)
      );
      return {
        label: mOpt.shortCode,
        subject: isAllSubjects ? 'All Subjects' : subject,
        avgPercentage: totalMax > 0 ? roundTo2((totalScored / totalMax) * 100) : 0,
        avgMarks: roundTo2(totalScored / mRecords.length),
        maxMarks: Number(mRecords[0].maxMarks) || 20,
        isAbsent: allAbsent,
        totalScored,
        totalMax,
        detailTitle: `${mOpt.label} (${isAllSubjects ? 'All Subjects' : subject})`
      };
    }).filter(Boolean);
  }

  const mRecords = studentScores.filter((s) => s.month === month);
  const weeks = Array.from(new Set(mRecords.map((s) => Number(s.week)))).sort((a, b) => a - b);
  const targetWeeks = weeks.length > 0 ? weeks : INSTITUTE_CONFIG.WEEKS;

  return targetWeeks.map((week) => {
    const scheduledSubject = schedule[week] || 'Mathematics';
    const weekRecords = mRecords.filter((s) => Number(s.week) === week);
    const actualSubject = weekRecords[0]?.subject || scheduledSubject;
    const shortSubj = actualSubject.slice(0, 4);
    const label = isAllSubjects ? `W${week} (${shortSubj})` : `Week ${week}`;

    if (weekRecords.length === 0) {
      return {
        label,
        subject: actualSubject,
        avgPercentage: 0,
        avgMarks: 0,
        maxMarks: 0,
        isAbsent: false,
        hasRecord: false,
        totalScored: 0,
        totalMax: 0,
        detailTitle: `Week ${week} · ${actualSubject}`
      };
    }
    const allAbsent = weekRecords.every((s) => s.isAbsent);
    const totalScored = roundTo2(
      weekRecords.reduce((acc, s) => acc + (s.isAbsent ? 0 : Math.max(0, Number(s.marksScored ?? 0))), 0)
    );
    const totalMax = roundTo2(
      weekRecords.reduce((acc, s) => acc + (Number(s.maxMarks) > 0 ? Number(s.maxMarks) : 20), 0)
    );
    return {
      label,
      subject: actualSubject,
      avgPercentage: totalMax > 0 ? roundTo2((totalScored / totalMax) * 100) : 0,
      avgMarks: roundTo2(totalScored / weekRecords.length),
      maxMarks: Number(weekRecords[0].maxMarks) || 20,
      isAbsent: allAbsent,
      hasRecord: true,
      totalScored,
      totalMax,
      detailTitle: (weekRecords[0].testTitle || '').trim() || `Week ${week} · ${actualSubject}`
    };
  });
}

export function computeMonthlyComparisonSeries(student, subject, allScores) {
  if (!student) return [];
  const isAllSubjects = subject === INSTITUTE_CONFIG.ALL_SUBJECTS_KEY;
  const studentScores = (allScores ?? []).filter((s) =>
    (s.studentId === student.id || s.studentDocId === student.id) &&
    (isAllSubjects || s.subject === subject)
  );

  const rawPoints = AVAILABLE_MONTHS.map((m) => {
    const mScores = studentScores.filter((s) => s.month === m.key);
    if (mScores.length === 0) return null;

    const perf = buildSlotsAndMetrics(student, subject, m.key, mScores, []);
    if (perf.recordedWeeksCount === 0) return null;

    if (perf.attendedCount === 0) {
      return {
        monthKey: m.key,
        monthLabel: m.shortCode,
        fullLabel: m.label,
        percentage: 0,
        averageMarks: 0,
        totalScored: 0,
        totalMax: 0,
        isAbsent: true,
        previousPercentage: null,
        progressDelta: 0,
        isBaseline: false
      };
    }

    // Strictly attended tests for monthly comparison & improvement delta
    const attendedSlots = perf.weeks.filter((w) => w.hasRecord && !w.isAbsent);
    const scored = roundTo2(attendedSlots.reduce((acc, w) => acc + w.marksScored, 0));
    const maxM = roundTo2(attendedSlots.reduce((acc, w) => acc + w.maxMarks, 0));
    const pct = maxM > 0 ? roundTo2((scored / maxM) * 100) : 0;
    const avg = attendedSlots.length > 0 ? roundTo2(scored / attendedSlots.length) : 0;

    return {
      monthKey: m.key,
      monthLabel: m.shortCode,
      fullLabel: m.label,
      percentage: pct,
      averageMarks: avg,
      totalScored: scored,
      totalMax: maxM,
      isAbsent: false,
      previousPercentage: null,
      progressDelta: 0,
      isBaseline: false
    };
  }).filter(Boolean);

  let lastAttendedPct = null;
  return rawPoints.map((pt) => {
    if (pt.isAbsent) {
      return { ...pt, previousPercentage: null, progressDelta: 0, isBaseline: false };
    }
    const prevPct = lastAttendedPct;
    const delta = prevPct !== null ? roundTo2(pt.percentage - prevPct) : 0;
    lastAttendedPct = pt.percentage;
    return {
      ...pt,
      previousPercentage: prevPct,
      progressDelta: delta,
      isBaseline: prevPct === null
    };
  });
}

// ---------------------------------------------------------------------------
// Attendance Calculations
// ---------------------------------------------------------------------------

export function computeStudentAttendanceSummary(studentId, month, records) {
  const monthRecords = (records ?? []).filter((r) => {
    const matchesStudent = r.studentId === studentId || r.studentDocId === studentId;
    if (!matchesStudent) return false;
    return month === INSTITUTE_CONFIG.ALL_MONTHS_KEY || String(r.date ?? '').startsWith(month);
  });

  let daysPresent = 0;
  let daysLate = 0;
  let daysAbsent = 0;

  monthRecords.forEach((r) => {
    const st = String(r.statusLabel ?? '').trim().toLowerCase();
    if (st === 'present') daysPresent += 1;
    else if (st === 'late') daysLate += 1;
    else if (st === 'absent') daysAbsent += 1;
  });

  const totalWorkingDays = monthRecords.length;
  const attended = daysPresent + daysLate;
  const attendancePercentage = totalWorkingDays > 0
    ? roundTo2((attended / totalWorkingDays) * 100)
    : 0;

  return {
    studentId,
    month,
    daysPresent,
    daysLate,
    daysAbsent,
    totalWorkingDays,
    attendancePercentage
  };
}

export function computeWeeklyAttendanceStrip(
  studentId,
  records,
  selectedMonthKey = INSTITUTE_CONFIG.ALL_MONTHS_KEY,
  weekOffset = 0
) {
  const studentRecords = (records ?? []).filter(
    (r) => r.studentId === studentId || r.studentDocId === studentId
  );
  const filteredByMonth = selectedMonthKey !== INSTITUTE_CONFIG.ALL_MONTHS_KEY
    ? studentRecords.filter((r) => String(r.date ?? '').startsWith(selectedMonthKey))
    : studentRecords;

  const sortIsoDesc = (arr) => [...arr].sort((a, b) => String(b.date ?? '').localeCompare(String(a.date ?? '')));
  const anchorIso =
    sortIsoDesc(filteredByMonth)[0]?.date ||
    sortIsoDesc(studentRecords)[0]?.date ||
    (selectedMonthKey !== INSTITUTE_CONFIG.ALL_MONTHS_KEY ? `${selectedMonthKey}-15` : todayIso());

  const anchorDate = parseIsoDate(anchorIso) || new Date();
  const baseSunday = new Date(anchorDate.getFullYear(), anchorDate.getMonth(), anchorDate.getDate() - anchorDate.getDay());
  const targetSunday = new Date(baseSunday.getFullYear(), baseSunday.getMonth(), baseSunday.getDate() + (weekOffset * 7));
  const targetSaturday = new Date(targetSunday.getFullYear(), targetSunday.getMonth(), targetSunday.getDate() + 6);

  const recordMap = new Map();
  studentRecords.forEach((r) => {
    if (r.date) recordMap.set(r.date, r.statusLabel);
  });

  const dayLabels = ['S', 'M', 'T', 'W', 'TH', 'F', 'S'];
  const days = dayLabels.map((label, offset) => {
    const d = new Date(targetSunday.getFullYear(), targetSunday.getMonth(), targetSunday.getDate() + offset);
    const iso = toIsoDate(d);
    return {
      dayLabel: label,
      isSunday: offset === 0,
      isoDate: iso,
      dayOfMonth: String(d.getDate()),
      statusLabel: recordMap.get(iso) || null
    };
  });

  const fmtShort = (d) => d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short' });
  return {
    weekRangeLabel: `${fmtShort(targetSunday)} – ${fmtShort(targetSaturday)} ${targetSaturday.getFullYear()}`,
    sundayIso: toIsoDate(targetSunday),
    days
  };
}

export function buildMonthCalendarCells(yearMonth) {
  const match = /^(\d{4})-(\d{2})$/.exec(String(yearMonth ?? '').trim());
  const now = new Date();
  const year = match ? Number(match[1]) : now.getFullYear();
  const monthIdx = match ? Number(match[2]) - 1 : now.getMonth();
  const firstDay = new Date(year, monthIdx, 1);
  const leadingBlanks = firstDay.getDay(); // 0 = Sun
  const daysInMonth = new Date(year, monthIdx + 1, 0).getDate();

  const cells = [];
  for (let i = 0; i < leadingBlanks; i += 1) {
    cells.push(null);
  }
  for (let day = 1; day <= daysInMonth; day += 1) {
    const d = new Date(year, monthIdx, day);
    cells.push({
      dayNumber: day,
      isoDate: toIsoDate(d),
      isSunday: d.getDay() === 0
    });
  }
  while (cells.length % 7 !== 0) {
    cells.push(null);
  }
  return cells;
}

export function getAvailableAttendanceMonths(records, selectedMonthKey) {
  const monthSet = new Set();
  (records ?? []).forEach((r) => {
    const d = String(r.date ?? '').trim();
    if (/^\d{4}-\d{2}/.test(d)) {
      monthSet.add(d.slice(0, 7));
    }
  });
  AVAILABLE_MONTHS.forEach((m) => monthSet.add(m.key));
  if (selectedMonthKey && selectedMonthKey !== INSTITUTE_CONFIG.ALL_MONTHS_KEY) {
    monthSet.add(selectedMonthKey);
  }
  return Array.from(monthSet).sort();
}

// ---------------------------------------------------------------------------
// Materials & Notifications Filtering
// ---------------------------------------------------------------------------

export function filterAccessibleMaterials(materials, studentClassName, filters = {}) {
  const { subject = 'ALL', week = 'ALL', month = 'ALL' } = filters;
  return (materials ?? [])
    .filter((m) => {
      if (!m || !m.id) return false;
      if (LEGACY_DEMO_MATERIAL_IDS.has(m.id)) return false;
      if (studentClassName && m.className !== studentClassName) return false;
      if (subject !== 'ALL' && m.subject !== subject) return false;
      if (week !== 'ALL' && Number(m.week) !== Number(week)) return false;
      if (month !== 'ALL' && m.month && m.month !== month) return false;
      return true;
    })
    .sort((a, b) => {
      const dateCmp = String(b.uploadDate ?? '').localeCompare(String(a.uploadDate ?? ''));
      if (dateCmp !== 0) return dateCmp;
      return String(b.id ?? '').localeCompare(String(a.id ?? ''));
    });
}

export function filterVisibleNotifications(notifications, clearedAtMs = 0) {
  const byId = new Map();
  (notifications ?? []).forEach((n) => {
    if (!n || !n.id) return;
    if ((Number(n.createdAtMs) || 0) <= clearedAtMs) return;
    byId.set(n.id, n);
  });
  return Array.from(byId.values()).sort(
    (a, b) => (Number(b.createdAtMs) || 0) - (Number(a.createdAtMs) || 0)
  );
}
