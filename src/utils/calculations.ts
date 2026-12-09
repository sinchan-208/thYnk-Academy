import { WEEKLY_SUBJECT_SCHEDULE } from '../config/institute';
import type {
  Batch,
  MaxMarksOption,
  StaffAttendanceRecord,
  StaffAttendanceStatus,
  StaffMember,
  Student,
  StudentAttendanceRecord,
  StudentAttendanceStatus,
  WeeklyTestScore,
} from '../types/academic';

export interface WeekScoreSlot {
  week: 1 | 2 | 3 | 4;
  subject: string;
  hasRecord: boolean;
  isAbsent: boolean;
  marksScored: number;
  maxMarks: MaxMarksOption;
  testTitle: string;
  displayText: string;
}

export interface StudentMonthlyPerformance {
  studentId: string;
  studentName: string;
  batchId: string;
  subject: string; // 'ALL' for the 4-test monthly schedule, or a specific subject
  month: string;
  weeks: [WeekScoreSlot, WeekScoreSlot, WeekScoreSlot, WeekScoreSlot];
  monthlyTotalScored: number;
  monthlyTotalMax: number;
  monthlyAverageMarks: number; // average marks scored across the recorded schedule (div by 4 for monthly 4-test schedule, or recorded count for single subject)
  monthlyPercentage: number; // (monthlyTotalScored / monthlyTotalMax) * 100 rounded to 2 decimals
  recordedWeeksCount: number;
  absentCount: number;
}

export interface StudentAttendanceSummary {
  studentId: string;
  month: string;
  daysPresent: number;
  daysAbsent: number;
  daysLate: number;
  totalWorkingDays: number;
  attendancePercentage: number;
}

export interface StaffAttendanceSummary {
  date: string;
  presentCount: number;
  absentCount: number;
  halfDayCount: number;
  unmarkedCount: number;
  totalStaff: number;
}

export function roundTo2(value: number): number {
  return Math.round((value + Number.EPSILON) * 100) / 100;
}

/**
 * Computes weekly & monthly score metrics across the 4 weekly tests of a month:
 * Week 1: Mathematics, Week 2: Chemistry, Week 3: Physics, Week 4: Biology.
 * When subject === 'ALL', combines all 4 weekly tests of the month and computes
 * Monthly Total, 4-Test Average (Monthly Total / 4), and Monthly Percentage.
 * When filtered to a single subject, evaluates only that subject's test(s) for the month.
 */
export function computeStudentMonthlyPerformance(
  student: Pick<Student, 'id' | 'name' | 'batchId'>,
  subject: string,
  month: string,
  allScores: WeeklyTestScore[]
): StudentMonthlyPerformance {
  const weekNumbers: Array<1 | 2 | 3 | 4> = [1, 2, 3, 4];
  const isAllSubjects = subject === 'ALL';

  const slots = weekNumbers.map((week): WeekScoreSlot => {
    const scheduledSubject = WEEKLY_SUBJECT_SCHEDULE[week];
    const match = allScores.find(
      (s) =>
        s.studentId === student.id &&
        s.batchId === student.batchId &&
        s.month === month &&
        s.week === week &&
        (isAllSubjects ? true : s.subject === subject)
    );

    if (!match) {
      return {
        week,
        subject: isAllSubjects ? scheduledSubject : subject,
        hasRecord: false,
        isAbsent: false,
        marksScored: 0,
        maxMarks: 25,
        testTitle: `${isAllSubjects ? scheduledSubject : subject} · Week ${week} Test`,
        displayText: '—',
      };
    }

    const scored = match.isAbsent ? 0 : Math.max(0, Math.min(match.maxMarks, match.marksScored ?? 0));
    return {
      week,
      subject: match.subject,
      hasRecord: true,
      isAbsent: match.isAbsent,
      marksScored: scored,
      maxMarks: match.maxMarks,
      testTitle: match.testTitle || `Week ${week} Test`,
      displayText: match.isAbsent ? `AB/${match.maxMarks}` : `${scored}/${match.maxMarks}`,
    };
  }) as [WeekScoreSlot, WeekScoreSlot, WeekScoreSlot, WeekScoreSlot];

  const recordedSlots = slots.filter((s) => s.hasRecord);
  const monthlyTotalScored = roundTo2(
    recordedSlots.reduce((sum, slot) => sum + slot.marksScored, 0)
  );
  const monthlyTotalMax = roundTo2(
    recordedSlots.reduce((sum, slot) => sum + slot.maxMarks, 0)
  );

  // For the 4-test monthly schedule, divide by 4 weekly tests; for single-subject view, divide by recorded tests
  const divisor = isAllSubjects ? 4 : Math.max(1, recordedSlots.length);
  const monthlyAverageMarks = recordedSlots.length > 0 ? roundTo2(monthlyTotalScored / divisor) : 0;
  const monthlyPercentage =
    monthlyTotalMax > 0 ? roundTo2((monthlyTotalScored / monthlyTotalMax) * 100) : 0;

  return {
    studentId: student.id,
    studentName: student.name,
    batchId: student.batchId,
    subject,
    month,
    weeks: slots,
    monthlyTotalScored,
    monthlyTotalMax,
    monthlyAverageMarks,
    monthlyPercentage,
    recordedWeeksCount: recordedSlots.length,
    absentCount: recordedSlots.filter((s) => s.isAbsent).length,
  };
}

export function computeBatchSubjectSummary(
  students: Student[],
  batchId: string,
  subject: string,
  month: string,
  allScores: WeeklyTestScore[]
) {
  const batchStudents = students.filter((s) => s.batchId === batchId);
  const performances = batchStudents.map((st) =>
    computeStudentMonthlyPerformance(st, subject, month, allScores)
  );

  const active = performances.filter((p) => p.recordedWeeksCount > 0);
  const avgPercentage =
    active.length > 0
      ? roundTo2(active.reduce((sum, p) => sum + p.monthlyPercentage, 0) / active.length)
      : 0;
  const avgMonthlyScore =
    active.length > 0
      ? roundTo2(active.reduce((sum, p) => sum + p.monthlyTotalScored, 0) / active.length)
      : 0;

  const topPerformer =
    active.length > 0
      ? [...active].sort((a, b) => b.monthlyPercentage - a.monthlyPercentage)[0]
      : null;

  return {
    performances,
    studentCount: batchStudents.length,
    avgPercentage,
    avgMonthlyScore,
    topPerformer,
  };
}

export function computeWeeklyChartSeries(
  students: Student[],
  batchId: string,
  subject: string,
  month: string,
  allScores: WeeklyTestScore[]
) {
  const batchStudents = students.filter((s) => s.batchId === batchId);
  const weekNumbers: Array<1 | 2 | 3 | 4> = [1, 2, 3, 4];
  const isAllSubjects = subject === 'ALL';

  return weekNumbers.map((week) => {
    const scheduledSubject = WEEKLY_SUBJECT_SCHEDULE[week];
    const weekRecords = allScores.filter(
      (s) =>
        s.batchId === batchId &&
        s.month === month &&
        s.week === week &&
        (isAllSubjects ? true : s.subject === subject) &&
        batchStudents.some((st) => st.id === s.studentId)
    );

    const shortSubj = scheduledSubject.slice(0, 4);
    const label = isAllSubjects ? `W${week} (${shortSubj})` : `Week ${week}`;

    if (weekRecords.length === 0) {
      return {
        label,
        subject: scheduledSubject,
        avgPercentage: 0,
        avgMarks: 0,
        maxMarks: 0,
      };
    }

    const totalScored = weekRecords.reduce(
      (sum, r) => sum + (r.isAbsent ? 0 : (r.marksScored ?? 0)),
      0
    );
    const totalMax = weekRecords.reduce((sum, r) => sum + r.maxMarks, 0);
    const avgMarks = roundTo2(totalScored / weekRecords.length);
    const avgPercentage = totalMax > 0 ? roundTo2((totalScored / totalMax) * 100) : 0;

    return {
      label,
      subject: weekRecords[0].subject,
      avgPercentage,
      avgMarks,
      maxMarks: weekRecords[0].maxMarks,
    };
  });
}

export function computeMonthlyComparisonSeries(
  students: Student[],
  batchId: string,
  subject: string,
  months: ReadonlyArray<{ key: string; label: string }>,
  allScores: WeeklyTestScore[],
  singleStudentId?: string
) {
  const targetStudents = singleStudentId
    ? students.filter((s) => s.id === singleStudentId)
    : students.filter((s) => s.batchId === batchId);

  return months.map((m) => {
    const perfs = targetStudents.map((st) =>
      computeStudentMonthlyPerformance(st, subject, m.key, allScores)
    );
    const withData = perfs.filter((p) => p.recordedWeeksCount > 0);
    const avgPct =
      withData.length > 0
        ? roundTo2(withData.reduce((s, p) => s + p.monthlyPercentage, 0) / withData.length)
        : 0;
    const avgTestMarks =
      withData.length > 0
        ? roundTo2(withData.reduce((s, p) => s + p.monthlyAverageMarks, 0) / withData.length)
        : 0;

    return {
      monthKey: m.key,
      monthLabel: m.label.replace(' 2026', ''),
      percentage: avgPct,
      averageMarks: avgTestMarks,
    };
  });
}

export function computeStudentAttendanceSummary(
  studentId: string,
  month: string,
  records: StudentAttendanceRecord[]
): StudentAttendanceSummary {
  const monthRecords = records.filter(
    (r) => r.studentId === studentId && r.date.startsWith(month)
  );
  const daysPresent = monthRecords.filter((r) => r.status === 'Present').length;
  const daysLate = monthRecords.filter((r) => r.status === 'Late').length;
  const daysAbsent = monthRecords.filter((r) => r.status === 'Absent').length;
  const totalWorkingDays = monthRecords.length;
  const attended = daysPresent + daysLate;
  const attendancePercentage =
    totalWorkingDays > 0 ? roundTo2((attended / totalWorkingDays) * 100) : 0;

  return {
    studentId,
    month,
    daysPresent,
    daysAbsent,
    daysLate,
    totalWorkingDays,
    attendancePercentage,
  };
}

export function computeStaffAttendanceSummary(
  staffList: StaffMember[],
  date: string,
  records: StaffAttendanceRecord[]
): StaffAttendanceSummary {
  const dayRecords = records.filter((r) => r.date === date);
  const presentCount = dayRecords.filter((r) => r.status === 'Present').length;
  const absentCount = dayRecords.filter((r) => r.status === 'Absent').length;
  const halfDayCount = dayRecords.filter((r) => r.status === 'Half-Day / Leave').length;
  const markedIds = new Set(dayRecords.map((r) => r.staffId));
  const unmarkedCount = staffList.filter((s) => !markedIds.has(s.id)).length;

  return {
    date,
    presentCount,
    absentCount,
    halfDayCount,
    unmarkedCount,
    totalStaff: staffList.length,
  };
}

export function validateMaxMarksInput(
  rawValue: string
): { valid: boolean; value: number | null; error?: string } {
  const trimmed = rawValue.trim();
  if (trimmed === '') {
    return { valid: false, value: null, error: 'Enter maximum marks' };
  }
  const num = Number(trimmed);
  if (Number.isNaN(num) || !Number.isFinite(num)) {
    return { valid: false, value: null, error: 'Must be a valid number' };
  }
  if (num <= 0) {
    return { valid: false, value: null, error: 'Max marks must be greater than 0' };
  }
  if (num > 1000) {
    return { valid: false, value: null, error: 'Max marks cannot exceed 1000' };
  }
  return { valid: true, value: roundTo2(num) };
}

export function validateWeeklyScoreInput(
  rawValue: string,
  maxMarks: MaxMarksOption
): { valid: boolean; value: number | null; error?: string } {
  const trimmed = rawValue.trim();
  if (trimmed === '') {
    return { valid: false, value: null, error: 'Enter marks or mark Absent' };
  }
  const num = Number(trimmed);
  if (Number.isNaN(num) || !Number.isFinite(num)) {
    return { valid: false, value: null, error: 'Marks must be a valid number' };
  }
  if (num < 0) {
    return { valid: false, value: null, error: 'Marks cannot be negative' };
  }
  if (num > maxMarks) {
    return { valid: false, value: null, error: `Cannot exceed max marks (${maxMarks})` };
  }
  return { valid: true, value: roundTo2(num) };
}

export function generateNextStudentId(students: Student[]): {
  id: string;
  password: string;
} {
  let maxNum = 100;
  for (const s of students) {
    const match = /^STU-(\d+)$/i.exec(s.id.trim());
    if (match) {
      const n = parseInt(match[1], 10);
      if (n > maxNum) maxNum = n;
    }
  }
  const nextNum = maxNum + 1;
  return {
    id: `STU-${nextNum}`,
    password: `98450${String(nextNum).padStart(5, '0')}`,
  };
}

export function deriveTenDigitPasswordFromPhone(phone: string, fallbackNum: string): string {
  const digits = phone.replace(/\D/g, '');
  if (digits.length >= 10) {
    return digits.slice(-10);
  }
  return fallbackNum.padStart(10, '9').slice(-10);
}

export function validateSixDigitPin(pin: string): { valid: boolean; error?: string } {
  const trimmed = pin.trim();
  if (!/^\d{6}$/.test(trimmed)) {
    return { valid: false, error: 'Publisher PIN must be exactly 6 digits.' };
  }
  return { valid: true };
}

export function validateTenDigitPassword(password: string): { valid: boolean; error?: string } {
  const trimmed = password.trim();
  if (!/^\d{10}$/.test(trimmed)) {
    return { valid: false, error: 'Student password must be exactly 10 digits.' };
  }
  return { valid: true };
}

export function getBatchName(batches: Batch[], batchId: string): string {
  return batches.find((b) => b.id === batchId)?.name ?? batchId;
}

export function getBatchClassName(batches: Batch[], batchId: string): string {
  return batches.find((b) => b.id === batchId)?.className ?? '';
}

export function countStudentAttendanceEdits(
  students: Student[],
  existingRecords: StudentAttendanceRecord[],
  draftStatuses: Record<string, StudentAttendanceStatus | null>,
  batchId: string,
  date: string
): number {
  let count = 0;
  for (const st of students) {
    const saved =
      existingRecords.find(
        (r) => r.batchId === batchId && r.date === date && r.studentId === st.id
      )?.status ?? null;
    const draft = draftStatuses[st.id] ?? null;
    if (draft !== saved) {
      count += 1;
    }
  }
  return count;
}

export function mergeStudentAttendanceDraft(
  students: Student[],
  existingRecords: StudentAttendanceRecord[],
  draftStatuses: Record<string, StudentAttendanceStatus | null>,
  batchId: string,
  date: string
): StudentAttendanceRecord[] {
  const idsToReplace = new Set(students.map((st) => `${batchId}_${date}_${st.id}`));
  const preserved = existingRecords.filter((r) => !idsToReplace.has(r.id));
  const nextForBatchDate: StudentAttendanceRecord[] = [];
  for (const st of students) {
    const status = draftStatuses[st.id];
    if (status) {
      nextForBatchDate.push({
        id: `${batchId}_${date}_${st.id}`,
        studentId: st.id,
        batchId,
        date,
        status,
      });
    }
  }
  return [...preserved, ...nextForBatchDate];
}

export function countStaffAttendanceEdits(
  staff: StaffMember[],
  existingRecords: StaffAttendanceRecord[],
  draftStatuses: Record<string, StaffAttendanceStatus | null>,
  draftRemarks: Record<string, string>,
  date: string
): number {
  let count = 0;
  for (const member of staff) {
    const saved = existingRecords.find(
      (r) => r.staffId === member.id && r.date === date
    );
    const savedStatus = saved?.status ?? null;
    const savedRemarks = saved?.remarks ?? '';
    const draftStatus = draftStatuses[member.id] ?? null;
    const draftRemark = draftRemarks[member.id] ?? '';
    if (draftStatus !== savedStatus || draftRemark !== savedRemarks) {
      count += 1;
    }
  }
  return count;
}

export function mergeStaffAttendanceDraft(
  staff: StaffMember[],
  existingRecords: StaffAttendanceRecord[],
  draftStatuses: Record<string, StaffAttendanceStatus | null>,
  draftRemarks: Record<string, string>,
  date: string
): StaffAttendanceRecord[] {
  const idsToReplace = new Set(staff.map((m) => `${date}_${m.id}`));
  const preserved = existingRecords.filter((r) => !idsToReplace.has(r.id));
  const nextForDate: StaffAttendanceRecord[] = [];
  for (const member of staff) {
    const draftRemark = draftRemarks[member.id] ?? '';
    const status = draftStatuses[member.id] ?? (draftRemark.trim() ? 'Present' : null);
    if (status) {
      nextForDate.push({
        id: `${date}_${member.id}`,
        staffId: member.id,
        date,
        status,
        remarks: draftRemark,
      });
    }
  }
  return [...preserved, ...nextForDate];
}

export function hasWeeklyScoreEdits(
  students: Student[],
  existingScores: WeeklyTestScore[],
  scoreInputs: Record<string, { raw: string; isAbsent: boolean }>,
  testTitle: string,
  maxMarksRaw: string
): boolean {
  if (existingScores.length === 0) {
    return students.some((st) => {
      const item = scoreInputs[st.id];
      return Boolean(item && (item.isAbsent || item.raw.trim() !== ''));
    });
  }

  const savedTitle = existingScores[0].testTitle.trim();
  const savedMax = String(existingScores[0].maxMarks);
  if (testTitle.trim() !== savedTitle || maxMarksRaw.trim() !== savedMax) {
    return true;
  }

  for (const st of students) {
    const existing = existingScores.find((s) => s.studentId === st.id);
    const draft = scoreInputs[st.id] ?? { raw: '', isAbsent: false };
    const savedAbsent = existing?.isAbsent ?? false;
    const savedRaw =
      existing && !existing.isAbsent && existing.marksScored !== null
        ? String(existing.marksScored)
        : '';
    if (draft.isAbsent !== savedAbsent) {
      return true;
    }
    if (!draft.isAbsent && draft.raw.trim() !== savedRaw) {
      return true;
    }
  }

  return false;
}

