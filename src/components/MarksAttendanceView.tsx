import React, { useEffect, useMemo, useState } from 'react';
import {
  CalendarCheck,
  CheckCheck,
  ClipboardEdit,
  FileSpreadsheet,
  FileText,
  FileType2,
  History,
  Save,
  UserCheck,
  X,
} from 'lucide-react';
import {
  AVAILABLE_MONTHS,
  DEFAULT_SUBJECTS,
  WEEKLY_SUBJECT_SCHEDULE,
  WEEKS,
  type WeekNumber,
} from '../config/institute';
import type {
  AcademicDataState,
  MaxMarksOption,
  StaffAttendanceRecord,
  StaffAttendanceStatus,
  StudentAttendanceRecord,
  StudentAttendanceStatus,
  WeeklyTestScore,
} from '../types/academic';
import {
  computeStudentAttendanceSummary,
  computeStudentMonthlyPerformance,
  countStaffAttendanceEdits,
  countStudentAttendanceEdits,
  getBatchName,
  hasWeeklyScoreEdits,
  mergeStaffAttendanceDraft,
  mergeStudentAttendanceDraft,
  validateMaxMarksInput,
  validateWeeklyScoreInput,
} from '../utils/calculations';
import {
  exportAcademicReportExcel,
  exportAcademicReportPDF,
  exportAcademicReportWord,
  exportStaffAttendanceExcel,
  exportStaffAttendancePDF,
  exportStaffAttendanceWord,
  exportStudentAttendanceExcel,
  exportStudentAttendancePDF,
  exportStudentAttendanceWord,
} from '../utils/exports';

interface MarksAttendanceViewProps {
  data: AcademicDataState;
  onUpdateStudentAttendance: (records: StudentAttendanceRecord[]) => void;
  onUpdateStaffAttendance: (records: StaffAttendanceRecord[]) => void;
  onSaveWeeklyScores: (scores: WeeklyTestScore[]) => void;
}

type SubTab = 'student-attendance' | 'staff-attendance' | 'weekly-marks';

export const MarksAttendanceView: React.FC<MarksAttendanceViewProps> = ({
  data,
  onUpdateStudentAttendance,
  onUpdateStaffAttendance,
  onSaveWeeklyScores,
}) => {
  const [subTab, setSubTab] = useState<SubTab>('student-attendance');
  const [recordsModalOpen, setRecordsModalOpen] = useState(false);

  // Student Attendance state
  const [attBatchId, setAttBatchId] = useState(data.batches[0]?.id ?? 'batch-10-cbse-a');
  const [attDate, setAttDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [attDraft, setAttDraft] = useState<Record<string, StudentAttendanceStatus | null>>({});
  const [attBanner, setAttBanner] = useState('');

  // Staff Attendance state
  const [staffDate, setStaffDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [staffStatusDraft, setStaffStatusDraft] = useState<
    Record<string, StaffAttendanceStatus | null>
  >({});
  const [staffRemarksDraft, setStaffRemarksDraft] = useState<Record<string, string>>({});
  const [staffBanner, setStaffBanner] = useState('');

  // Weekly Marks state
  const [marksBatchId, setMarksBatchId] = useState(data.batches[0]?.id ?? 'batch-10-cbse-a');
  const [marksMonth, setMarksMonth] = useState<string>(
    AVAILABLE_MONTHS[AVAILABLE_MONTHS.length - 1].key
  );
  const [marksWeek, setMarksWeek] = useState<WeekNumber>(1);
  const [marksSubject, setMarksSubject] = useState<string>(WEEKLY_SUBJECT_SCHEDULE[1]);
  const [maxMarksRaw, setMaxMarksRaw] = useState<string>('20');
  const [maxMarksError, setMaxMarksError] = useState<string>('');
  const [testTitle, setTestTitle] = useState('Week 1 Assessment');
  const [scoreInputs, setScoreInputs] = useState<
    Record<string, { raw: string; isAbsent: boolean; error?: string }>
  >({});
  const [marksSavedNotice, setMarksSavedNotice] = useState('');

  const parsedMaxMarks = useMemo(() => {
    const check = validateMaxMarksInput(maxMarksRaw);
    return check.valid && check.value !== null ? check.value : 20;
  }, [maxMarksRaw]);

  const attBatchStudents = useMemo(
    () => data.students.filter((s) => s.batchId === attBatchId),
    [data.students, attBatchId]
  );

  const marksBatchStudents = useMemo(
    () => data.students.filter((s) => s.batchId === marksBatchId),
    [data.students, marksBatchId]
  );

  const matchingWeeklyScores = useMemo(
    () =>
      data.weeklyScores.filter(
        (s) =>
          s.batchId === marksBatchId &&
          s.month === marksMonth &&
          s.week === marksWeek &&
          s.subject === marksSubject
      ),
    [data.weeklyScores, marksBatchId, marksMonth, marksWeek, marksSubject]
  );

  // Sync student attendance draft on batch/date/saved change
  useEffect(() => {
    const nextDraft: Record<string, StudentAttendanceStatus | null> = {};
    for (const st of attBatchStudents) {
      const rec = data.studentAttendance.find(
        (r) => r.batchId === attBatchId && r.date === attDate && r.studentId === st.id
      );
      nextDraft[st.id] = rec?.status ?? null;
    }
    setAttDraft(nextDraft);
  }, [attBatchId, attDate, attBatchStudents, data.studentAttendance]);

  // Sync draft marks inputs whenever filter or saved scores change
  useEffect(() => {
    if (matchingWeeklyScores.length > 0) {
      setMaxMarksRaw(String(matchingWeeklyScores[0].maxMarks));
      setMaxMarksError('');
      setTestTitle(matchingWeeklyScores[0].testTitle);
    } else {
      setTestTitle(`${marksSubject} · Week ${marksWeek} Test`);
    }

    const nextDrafts: Record<string, { raw: string; isAbsent: boolean; error?: string }> = {};
    for (const st of marksBatchStudents) {
      const existing = matchingWeeklyScores.find((s) => s.studentId === st.id);
      if (existing) {
        nextDrafts[st.id] = {
          raw: existing.isAbsent ? '' : String(existing.marksScored ?? ''),
          isAbsent: existing.isAbsent,
        };
      } else {
        nextDrafts[st.id] = { raw: '', isAbsent: false };
      }
    }
    setScoreInputs(nextDrafts);
  }, [marksSubject, marksWeek, marksBatchStudents, matchingWeeklyScores]);

  // Sync staff attendance status + remarks draft on date change
  useEffect(() => {
    const nextStatuses: Record<string, StaffAttendanceStatus | null> = {};
    const nextRemarks: Record<string, string> = {};
    for (const m of data.staff) {
      const rec = data.staffAttendance.find((r) => r.staffId === m.id && r.date === staffDate);
      nextStatuses[m.id] = rec?.status ?? null;
      nextRemarks[m.id] = rec?.remarks ?? '';
    }
    setStaffStatusDraft(nextStatuses);
    setStaffRemarksDraft(nextRemarks);
  }, [staffDate, data.staff, data.staffAttendance]);

  const attEditCount = useMemo(
    () =>
      countStudentAttendanceEdits(
        attBatchStudents,
        data.studentAttendance,
        attDraft,
        attBatchId,
        attDate
      ),
    [attBatchStudents, data.studentAttendance, attDraft, attBatchId, attDate]
  );

  const staffEditCount = useMemo(
    () =>
      countStaffAttendanceEdits(
        data.staff,
        data.staffAttendance,
        staffStatusDraft,
        staffRemarksDraft,
        staffDate
      ),
    [data.staff, data.staffAttendance, staffStatusDraft, staffRemarksDraft, staffDate]
  );

  const marksHasEdits = useMemo(
    () =>
      hasWeeklyScoreEdits(
        marksBatchStudents,
        matchingWeeklyScores,
        scoreInputs,
        testTitle,
        maxMarksRaw
      ),
    [marksBatchStudents, matchingWeeklyScores, scoreInputs, testTitle, maxMarksRaw]
  );

  // Handlers for Student Attendance
  const handleSetStudentStatus = (studentId: string, status: StudentAttendanceStatus) => {
    setAttDraft((prev) => ({
      ...prev,
      [studentId]: status,
    }));
    setAttBanner('');
  };

  const handleMarkAllPresent = () => {
    const nextDraft: Record<string, StudentAttendanceStatus | null> = {};
    for (const st of attBatchStudents) {
      nextDraft[st.id] = 'Present';
    }
    setAttDraft(nextDraft);
    setAttBanner('');
  };

  const handleDiscardStudentAttendance = () => {
    const nextDraft: Record<string, StudentAttendanceStatus | null> = {};
    for (const st of attBatchStudents) {
      const rec = data.studentAttendance.find(
        (r) => r.batchId === attBatchId && r.date === attDate && r.studentId === st.id
      );
      nextDraft[st.id] = rec?.status ?? null;
    }
    setAttDraft(nextDraft);
    setAttBanner('');
  };

  const handleSaveStudentAttendance = () => {
    const updated = mergeStudentAttendanceDraft(
      attBatchStudents,
      data.studentAttendance,
      attDraft,
      attBatchId,
      attDate
    );
    onUpdateStudentAttendance(updated);
    setAttBanner(`Saved student attendance for ${attDate}.`);
  };

  // Handlers for Staff Attendance
  const handleSetStaffStatus = (staffId: string, status: StaffAttendanceStatus) => {
    setStaffStatusDraft((prev) => ({
      ...prev,
      [staffId]: status,
    }));
    setStaffBanner('');
  };

  const handleDiscardStaffAttendance = () => {
    const nextStatuses: Record<string, StaffAttendanceStatus | null> = {};
    const nextRemarks: Record<string, string> = {};
    for (const m of data.staff) {
      const rec = data.staffAttendance.find((r) => r.staffId === m.id && r.date === staffDate);
      nextStatuses[m.id] = rec?.status ?? null;
      nextRemarks[m.id] = rec?.remarks ?? '';
    }
    setStaffStatusDraft(nextStatuses);
    setStaffRemarksDraft(nextRemarks);
    setStaffBanner('');
  };

  const handleSaveStaffAttendance = () => {
    const updated = mergeStaffAttendanceDraft(
      data.staff,
      data.staffAttendance,
      staffStatusDraft,
      staffRemarksDraft,
      staffDate
    );
    onUpdateStaffAttendance(updated);
    setStaffBanner(`Saved staff attendance for ${staffDate}.`);
  };

  const handleDiscardWeeklyMarks = () => {
    if (matchingWeeklyScores.length > 0) {
      setMaxMarksRaw(String(matchingWeeklyScores[0].maxMarks));
      setTestTitle(matchingWeeklyScores[0].testTitle);
    } else {
      setTestTitle(`${marksSubject} · Week ${marksWeek} Test`);
    }
    setMaxMarksError('');
    const nextDrafts: Record<string, { raw: string; isAbsent: boolean; error?: string }> = {};
    for (const st of marksBatchStudents) {
      const existing = matchingWeeklyScores.find((s) => s.studentId === st.id);
      if (existing) {
        nextDrafts[st.id] = {
          raw: existing.isAbsent ? '' : String(existing.marksScored ?? ''),
          isAbsent: existing.isAbsent,
        };
      } else {
        nextDrafts[st.id] = { raw: '', isAbsent: false };
      }
    }
    setScoreInputs(nextDrafts);
    setMarksSavedNotice('');
  };

  // Handlers for Weekly Test Marks
  const handleMaxMarksRawChange = (raw: string) => {
    setMaxMarksRaw(raw);
    const check = validateMaxMarksInput(raw);
    if (!check.valid || check.value === null) {
      setMaxMarksError(check.error || 'Invalid max marks');
      return;
    }
    setMaxMarksError('');
    const nextMax = check.value;
    setScoreInputs((prev) => {
      const next = { ...prev };
      for (const stId of Object.keys(next)) {
        const item = next[stId];
        if (!item.isAbsent && item.raw.trim() !== '') {
          const scoreCheck = validateWeeklyScoreInput(item.raw, nextMax);
          next[stId] = { ...item, error: scoreCheck.valid ? undefined : scoreCheck.error };
        }
      }
      return next;
    });
    setMarksSavedNotice('');
  };

  const handleScoreRawChange = (studentId: string, raw: string) => {
    const check =
      raw.trim() === ''
        ? { valid: true, error: undefined }
        : validateWeeklyScoreInput(raw, parsedMaxMarks);
    setScoreInputs((prev) => ({
      ...prev,
      [studentId]: {
        raw,
        isAbsent: false,
        error: check.valid ? undefined : check.error,
      },
    }));
    setMarksSavedNotice('');
  };

  const handleToggleScoreAbsent = (studentId: string) => {
    setScoreInputs((prev) => {
      const curr = prev[studentId] ?? { raw: '', isAbsent: false };
      const nextAbsent = !curr.isAbsent;
      return {
        ...prev,
        [studentId]: {
          raw: nextAbsent ? '' : curr.raw,
          isAbsent: nextAbsent,
          error: undefined,
        },
      };
    });
    setMarksSavedNotice('');
  };

  const handleSaveWeeklyMarks = (e: React.FormEvent) => {
    e.preventDefault();
    const maxCheck = validateMaxMarksInput(maxMarksRaw);
    if (!maxCheck.valid || maxCheck.value === null) {
      setMaxMarksError(maxCheck.error || 'Enter a valid maximum marks value.');
      setMarksSavedNotice('');
      return;
    }
    const validMaxMarks = maxCheck.value;

    let hasErrors = false;
    const nextInputs = { ...scoreInputs };
    const newRecords: WeeklyTestScore[] = [];

    for (const st of marksBatchStudents) {
      const entry = nextInputs[st.id] ?? { raw: '', isAbsent: false };
      if (entry.isAbsent) {
        newRecords.push({
          id: `${marksBatchId}_${marksMonth}_${marksWeek}_${st.id}`,
          studentId: st.id,
          batchId: marksBatchId,
          subject: marksSubject,
          month: marksMonth,
          week: marksWeek,
          testTitle: testTitle.trim() || `Week ${marksWeek} Test`,
          maxMarks: validMaxMarks,
          marksScored: null,
          isAbsent: true,
          updatedAt: new Date().toISOString(),
        });
      } else {
        const validation = validateWeeklyScoreInput(entry.raw, validMaxMarks);
        if (!validation.valid || validation.value === null) {
          hasErrors = true;
          nextInputs[st.id] = { ...entry, error: validation.error };
        } else {
          newRecords.push({
            id: `${marksBatchId}_${marksMonth}_${marksWeek}_${st.id}`,
            studentId: st.id,
            batchId: marksBatchId,
            subject: marksSubject,
            month: marksMonth,
            week: marksWeek,
            testTitle: testTitle.trim() || `Week ${marksWeek} Test`,
            maxMarks: validMaxMarks,
            marksScored: validation.value,
            isAbsent: false,
            updatedAt: new Date().toISOString(),
          });
        }
      }
    }

    if (hasErrors) {
      setScoreInputs(nextInputs);
      setMarksSavedNotice('');
      return;
    }

    // 1 test per week per batch & month: replace existing records for that slot
    const merged = [
      ...data.weeklyScores.filter(
        (s) =>
          !(s.batchId === marksBatchId && s.month === marksMonth && s.week === marksWeek)
      ),
      ...newRecords,
    ];
    onSaveWeeklyScores(merged);
    setMarksSavedNotice(
      `Saved Week ${marksWeek} ${marksSubject} marks (out of ${validMaxMarks}) for ${marksBatchStudents.length} students.`
    );
  };

  // Saved History summaries for "Edit / View All Records" modal
  const savedAttendanceDates = useMemo(() => {
    const map = new Map<string, { batchId: string; date: string; count: number }>();
    for (const r of data.studentAttendance) {
      const key = `${r.batchId}_${r.date}`;
      const existing = map.get(key);
      if (existing) existing.count += 1;
      else map.set(key, { batchId: r.batchId, date: r.date, count: 1 });
    }
    return Array.from(map.values()).sort((a, b) => b.date.localeCompare(a.date));
  }, [data.studentAttendance]);

  const savedTestGroups = useMemo(() => {
    const map = new Map<
      string,
      {
        batchId: string;
        subject: string;
        month: string;
        week: 1 | 2 | 3 | 4;
        testTitle: string;
        maxMarks: MaxMarksOption;
        count: number;
      }
    >();
    for (const s of data.weeklyScores) {
      const key = `${s.batchId}_${s.subject}_${s.month}_${s.week}`;
      const existing = map.get(key);
      if (existing) existing.count += 1;
      else {
        map.set(key, {
          batchId: s.batchId,
          subject: s.subject,
          month: s.month,
          week: s.week,
          testTitle: s.testTitle,
          maxMarks: s.maxMarks,
          count: 1,
        });
      }
    }
    return Array.from(map.values()).sort(
      (a, b) => b.month.localeCompare(a.month) || b.week - a.week
    );
  }, [data.weeklyScores]);

  const marksExportRows = useMemo(() => {
    return marksBatchStudents.map((st) => ({
      performance: computeStudentMonthlyPerformance(
        st,
        'ALL',
        marksMonth,
        data.weeklyScores
      ),
      attendance: computeStudentAttendanceSummary(
        st.id,
        marksMonth,
        data.studentAttendance
      ),
    }));
  }, [marksBatchStudents, marksMonth, data.weeklyScores, data.studentAttendance]);

  const marksMonthLabel =
    AVAILABLE_MONTHS.find((m) => m.key === marksMonth)?.label ?? marksMonth;

  return (
    <div className="space-y-6" data-testid="marks-attendance-view">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">
            Marks &amp; Attendance Entry
          </h1>
          <p className="mt-1 text-sm text-slate-700">
            Publisher workspace for daily attendance registers and weekly test scores
          </p>
        </div>

        <button
          type="button"
          onClick={() => setRecordsModalOpen(true)}
          className="inline-flex items-center justify-center gap-2 rounded-xl border border-slate-900/15 bg-[#fffae5] px-4 py-2.5 text-xs font-semibold text-slate-900 hover:bg-[#f4eed4] transition-colors whitespace-nowrap shrink-0 min-h-[44px]"
        >
          <History className="w-4 h-4 text-[#cd0046]" aria-hidden="true" />
          <span>Edit / View All Records</span>
        </button>
      </div>

      {/* 3 Sub-Tabs */}
      <div
        role="tablist"
        aria-label="Entry sections"
        className="grid grid-cols-1 sm:grid-cols-3 gap-1.5 rounded-2xl bg-[#fffae5] border border-slate-900/15 p-1.5"
      >
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'student-attendance'}
          onClick={() => setSubTab('student-attendance')}
          className={`flex items-center justify-center gap-2 rounded-xl px-3 py-2.5 text-sm font-semibold transition-colors min-h-[44px] whitespace-nowrap ${
            subTab === 'student-attendance'
              ? 'bg-[#cd0046] text-white shadow-xs'
              : 'text-slate-800 hover:bg-[#f4eed4]'
          }`}
        >
          <CalendarCheck className="w-4 h-4 shrink-0" aria-hidden="true" />
          <span>Student Daily Attendance</span>
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'staff-attendance'}
          onClick={() => setSubTab('staff-attendance')}
          className={`flex items-center justify-center gap-2 rounded-xl px-3 py-2.5 text-sm font-semibold transition-colors min-h-[44px] whitespace-nowrap ${
            subTab === 'staff-attendance'
              ? 'bg-[#cd0046] text-white shadow-xs'
              : 'text-slate-800 hover:bg-[#f4eed4]'
          }`}
        >
          <UserCheck className="w-4 h-4 shrink-0" aria-hidden="true" />
          <span>Staff Daily Attendance</span>
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={subTab === 'weekly-marks'}
          onClick={() => setSubTab('weekly-marks')}
          className={`flex items-center justify-center gap-2 rounded-xl px-3 py-2.5 text-sm font-semibold transition-colors min-h-[44px] whitespace-nowrap ${
            subTab === 'weekly-marks'
              ? 'bg-[#cd0046] text-white shadow-xs'
              : 'text-slate-800 hover:bg-[#f4eed4]'
          }`}
        >
          <ClipboardEdit className="w-4 h-4 shrink-0" aria-hidden="true" />
          <span>Weekly Test Marks Entry</span>
        </button>
      </div>

      {/* SUB-TAB 1: STUDENT DAILY ATTENDANCE */}
      {subTab === 'student-attendance' && (
        <section className="space-y-4">
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4 flex flex-col lg:flex-row lg:items-end justify-between gap-4">
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 flex-1">
              <div>
                <label
                  htmlFor="att-batch"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Batch
                </label>
                <select
                  id="att-batch"
                  value={attBatchId}
                  onChange={(e) => {
                    setAttBatchId(e.target.value);
                    setAttBanner('');
                  }}
                  className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                >
                  {data.batches.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.name}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label
                  htmlFor="att-date"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Attendance Date
                </label>
                <input
                  id="att-date"
                  type="date"
                  value={attDate}
                  onChange={(e) => {
                    setAttDate(e.target.value);
                    setAttBanner('');
                  }}
                  className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-mono-tabular text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={handleMarkAllPresent}
                className="inline-flex items-center gap-2 rounded-xl bg-emerald-700 px-4 py-2.5 text-xs font-semibold text-white hover:bg-emerald-800 transition-colors min-h-[44px] whitespace-nowrap"
              >
                <CheckCheck className="w-4 h-4" aria-hidden="true" />
                <span>Mark All Present</span>
              </button>
              <button
                type="button"
                onClick={() =>
                  exportStudentAttendancePDF(
                    attBatchStudents,
                    data.studentAttendance,
                    getBatchName(data.batches, attBatchId),
                    attDate
                  )
                }
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
              >
                <FileText className="w-4 h-4 text-[#9e0036]" aria-hidden="true" />
                <span>PDF</span>
              </button>
              <button
                type="button"
                onClick={() =>
                  exportStudentAttendanceExcel(
                    attBatchStudents,
                    data.studentAttendance,
                    getBatchName(data.batches, attBatchId),
                    attDate
                  )
                }
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
              >
                <FileSpreadsheet className="w-4 h-4 text-emerald-900" aria-hidden="true" />
                <span>Excel</span>
              </button>
              <button
                type="button"
                onClick={() =>
                  exportStudentAttendanceWord(
                    attBatchStudents,
                    data.studentAttendance,
                    getBatchName(data.batches, attBatchId),
                    attDate
                  )
                }
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
              >
                <FileType2 className="w-4 h-4 text-[#cd0046]" aria-hidden="true" />
                <span>Word</span>
              </button>
            </div>
          </div>

          {attEditCount > 0 && (
            <div
              role="region"
              aria-label="Save pending student attendance edits"
              className="sticky top-16 z-20 rounded-2xl bg-[#fffae5] border-2 border-[#cd0046] shadow-lg px-4 py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
            >
              <p className="text-xs sm:text-sm font-bold text-slate-900">
                {attEditCount} unsaved attendance {attEditCount === 1 ? 'edit' : 'edits'} for{' '}
                <span className="font-mono-tabular">{attDate}</span>
              </p>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handleDiscardStudentAttendance}
                  className="rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[40px]"
                >
                  Discard
                </button>
                <button
                  type="button"
                  onClick={handleSaveStudentAttendance}
                  className="inline-flex items-center justify-center gap-2 rounded-xl bg-[#cd0046] px-4 py-2 text-xs font-semibold text-white hover:bg-[#a60039] transition-colors min-h-[40px]"
                >
                  <Save className="w-4 h-4" aria-hidden="true" />
                  <span>Save Attendance</span>
                </button>
              </div>
            </div>
          )}

          {attBanner && (
            <div
              role="status"
              className="rounded-xl bg-[#f4eed4] border border-emerald-800/30 px-4 py-2.5 text-xs font-semibold text-emerald-950"
            >
              {attBanner}
            </div>
          )}

          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 divide-y divide-slate-900/10">
            {attBatchStudents.map((st) => {
              const status = attDraft[st.id] ?? null;
              return (
                <div
                  key={st.id}
                  className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                >
                  <div>
                    <p className="font-semibold text-slate-900">{st.name}</p>
                    <p className="text-xs text-slate-700">
                      Parent: {st.parentName}
                    </p>
                  </div>

                  <div className="grid grid-cols-3 gap-2 sm:w-auto">
                    {(['Present', 'Absent', 'Late'] as StudentAttendanceStatus[]).map(
                      (option) => {
                        const active = status === option;
                        const activeStyles =
                          option === 'Present'
                            ? 'bg-emerald-700 text-white border-emerald-700'
                            : option === 'Absent'
                            ? 'bg-[#cd0046] text-white border-[#cd0046]'
                            : 'bg-amber-700 text-white border-amber-700';
                        return (
                          <button
                            key={option}
                            type="button"
                            aria-label={`Mark ${st.name} ${option}`}
                            aria-pressed={active}
                            onClick={() => handleSetStudentStatus(st.id, option)}
                            className={`rounded-xl border px-3 py-2 text-xs font-semibold transition-colors min-h-[42px] whitespace-nowrap ${
                              active
                                ? activeStyles
                                : 'bg-[#f4eed4] border-slate-900/15 text-slate-900 hover:bg-[#ebe3c3]'
                            }`}
                          >
                            {option}
                          </button>
                        );
                      }
                    )}
                  </div>
                </div>
              );
            })}
          </div>

          <div className="flex justify-end">
            <button
              type="button"
              onClick={handleSaveStudentAttendance}
              disabled={attEditCount === 0}
              className={`w-full sm:w-auto inline-flex items-center justify-center gap-2 rounded-xl px-6 py-3 text-sm font-semibold transition min-h-[48px] ${
                attEditCount > 0
                  ? 'bg-[#cd0046] text-white hover:bg-[#a60039] active:scale-[0.99]'
                  : 'bg-[#f4eed4] border border-slate-900/15 text-slate-600 cursor-not-allowed'
              }`}
            >
              <Save className="w-4 h-4" aria-hidden="true" />
              <span>
                {attEditCount > 0 ? `Save Attendance (${attEditCount})` : 'Attendance Saved'}
              </span>
            </button>
          </div>
        </section>
      )}

      {/* SUB-TAB 2: STAFF DAILY ATTENDANCE */}
      {subTab === 'staff-attendance' && (
        <section className="space-y-4">
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4 flex flex-col sm:flex-row sm:items-end justify-between gap-4">
            <div className="w-full sm:max-w-xs">
              <label
                htmlFor="staff-att-date"
                className="block text-xs font-semibold text-slate-800"
              >
                Staff Attendance Date
              </label>
              <input
                id="staff-att-date"
                type="date"
                value={staffDate}
                onChange={(e) => setStaffDate(e.target.value)}
                className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-mono-tabular text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
              />
            </div>

            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={() =>
                  exportStaffAttendancePDF(data.staff, data.staffAttendance, staffDate)
                }
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
              >
                <FileText className="w-4 h-4 text-[#9e0036]" aria-hidden="true" />
                <span>PDF</span>
              </button>
              <button
                type="button"
                onClick={() =>
                  exportStaffAttendanceExcel(data.staff, data.staffAttendance, staffDate)
                }
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
              >
                <FileSpreadsheet className="w-4 h-4 text-emerald-900" aria-hidden="true" />
                <span>Excel</span>
              </button>
              <button
                type="button"
                onClick={() =>
                  exportStaffAttendanceWord(data.staff, data.staffAttendance, staffDate)
                }
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px]"
              >
                <FileType2 className="w-4 h-4 text-[#cd0046]" aria-hidden="true" />
                <span>Word</span>
              </button>
            </div>
          </div>

          {staffEditCount > 0 && (
            <div
              role="region"
              aria-label="Save pending staff attendance edits"
              className="sticky top-16 z-20 rounded-2xl bg-[#fffae5] border-2 border-[#cd0046] shadow-lg px-4 py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
            >
              <p className="text-xs sm:text-sm font-bold text-slate-900">
                {staffEditCount} unsaved staff attendance {staffEditCount === 1 ? 'edit' : 'edits'} for{' '}
                <span className="font-mono-tabular">{staffDate}</span>
              </p>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handleDiscardStaffAttendance}
                  className="rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[40px]"
                >
                  Discard
                </button>
                <button
                  type="button"
                  onClick={handleSaveStaffAttendance}
                  className="inline-flex items-center justify-center gap-2 rounded-xl bg-[#cd0046] px-4 py-2 text-xs font-semibold text-white hover:bg-[#a60039] transition-colors min-h-[40px]"
                >
                  <Save className="w-4 h-4" aria-hidden="true" />
                  <span>Save Staff Attendance</span>
                </button>
              </div>
            </div>
          )}

          {staffBanner && (
            <div
              role="status"
              className="rounded-xl bg-[#f4eed4] border border-emerald-800/30 px-4 py-2.5 text-xs font-semibold text-emerald-950"
            >
              {staffBanner}
            </div>
          )}

          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 divide-y divide-slate-900/10">
            {data.staff.map((member) => {
              const status = staffStatusDraft[member.id] ?? null;
              return (
                <div key={member.id} className="p-4 space-y-3">
                  <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
                    <div>
                      <p className="font-semibold text-slate-900">{member.name}</p>
                      <p className="text-xs text-slate-700">
                        <span className="font-mono-tabular">{member.id}</span> · {member.roleTitle} ·{' '}
                        {member.department}
                      </p>
                    </div>

                    <div className="grid grid-cols-3 gap-2">
                      {(
                        ['Present', 'Absent', 'Half-Day / Leave'] as StaffAttendanceStatus[]
                      ).map((option) => {
                        const active = status === option;
                        const activeStyles =
                          option === 'Present'
                            ? 'bg-emerald-700 text-white border-emerald-700'
                            : option === 'Absent'
                            ? 'bg-[#cd0046] text-white border-[#cd0046]'
                            : 'bg-amber-700 text-white border-amber-700';
                        return (
                          <button
                            key={option}
                            type="button"
                            aria-label={`Mark ${member.name} ${option}`}
                            aria-pressed={active}
                            onClick={() => handleSetStaffStatus(member.id, option)}
                            className={`rounded-xl border px-2.5 py-2 text-xs font-semibold transition-colors min-h-[42px] whitespace-nowrap ${
                              active
                                ? activeStyles
                                : 'bg-[#f4eed4] border-slate-900/15 text-slate-900 hover:bg-[#ebe3c3]'
                            }`}
                          >
                            {option === 'Half-Day / Leave' ? 'Half-Day' : option}
                          </button>
                        );
                      })}
                    </div>
                  </div>

                  <div>
                    <input
                      type="text"
                      aria-label={`Remarks for ${member.name}`}
                      value={staffRemarksDraft[member.id] ?? ''}
                      onChange={(e) => {
                        setStaffRemarksDraft((prev) => ({
                          ...prev,
                          [member.id]: e.target.value,
                        }));
                        setStaffBanner('');
                      }}
                      placeholder="Optional remarks (e.g., Afternoon leave, substitution note)"
                      className="w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2 text-xs text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[40px]"
                    />
                  </div>
                </div>
              );
            })}
          </div>

          <div className="flex justify-end">
            <button
              type="button"
              onClick={handleSaveStaffAttendance}
              disabled={staffEditCount === 0}
              className={`w-full sm:w-auto inline-flex items-center justify-center gap-2 rounded-xl px-6 py-3 text-sm font-semibold transition min-h-[48px] ${
                staffEditCount > 0
                  ? 'bg-[#cd0046] text-white hover:bg-[#a60039] active:scale-[0.99]'
                  : 'bg-[#f4eed4] border border-slate-900/15 text-slate-600 cursor-not-allowed'
              }`}
            >
              <Save className="w-4 h-4" aria-hidden="true" />
              <span>
                {staffEditCount > 0
                  ? `Save Staff Attendance (${staffEditCount})`
                  : 'Staff Attendance Saved'}
              </span>
            </button>
          </div>
        </section>
      )}

      {/* SUB-TAB 3: WEEKLY TEST MARKS ENTRY */}
      {subTab === 'weekly-marks' && (
        <form onSubmit={handleSaveWeeklyMarks} className="space-y-4">
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4 space-y-4">
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-12 gap-3">
              <div className="lg:col-span-4">
                <label
                  htmlFor="marks-batch"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Batch
                </label>
                <select
                  id="marks-batch"
                  value={marksBatchId}
                  onChange={(e) => {
                    setMarksBatchId(e.target.value);
                    setMarksSavedNotice('');
                  }}
                  className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                >
                  {data.batches.map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.name}
                    </option>
                  ))}
                </select>
              </div>

              <div className="lg:col-span-3">
                <label
                  htmlFor="marks-month"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Month
                </label>
                <select
                  id="marks-month"
                  value={marksMonth}
                  onChange={(e) => {
                    setMarksMonth(e.target.value);
                    setMarksSavedNotice('');
                  }}
                  className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                >
                  {AVAILABLE_MONTHS.map((m) => (
                    <option key={m.key} value={m.key}>
                      {m.label}
                    </option>
                  ))}
                </select>
              </div>

              <div className="lg:col-span-3">
                <label
                  htmlFor="marks-week"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Week
                </label>
                <select
                  id="marks-week"
                  value={marksWeek}
                  onChange={(e) => {
                    const nextWeek = Number(e.target.value) as WeekNumber;
                    setMarksWeek(nextWeek);
                    setMarksSubject(WEEKLY_SUBJECT_SCHEDULE[nextWeek]);
                    setMarksSavedNotice('');
                  }}
                  className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                >
                  {WEEKS.map((w) => (
                    <option key={w} value={w}>
                      Week {w} ({WEEKLY_SUBJECT_SCHEDULE[w]})
                    </option>
                  ))}
                </select>
              </div>

              <div className="lg:col-span-2">
                <label
                  htmlFor="marks-subject"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Test Subject
                </label>
                <select
                  id="marks-subject"
                  value={marksSubject}
                  onChange={(e) => {
                    setMarksSubject(e.target.value);
                    setMarksSavedNotice('');
                  }}
                  className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                >
                  {DEFAULT_SUBJECTS.map((s) => (
                    <option key={s} value={s}>
                      {s}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-12 gap-4 items-end">
              <div className="sm:col-span-5">
                <label
                  htmlFor="marks-title"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Test Topic / Title
                </label>
                <input
                  id="marks-title"
                  type="text"
                  value={testTitle}
                  onChange={(e) => {
                    setTestTitle(e.target.value);
                    setMarksSavedNotice('');
                  }}
                  placeholder="e.g. Quadratic Equations"
                  className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
                />
              </div>

              <div className="sm:col-span-4">
                <label
                  htmlFor="marks-max-input"
                  className="block text-xs font-semibold text-slate-800"
                >
                  Maximum Marks (Adjustable)
                </label>
                <div className="mt-1.5 flex items-center gap-2">
                  <input
                    id="marks-max-input"
                    type="number"
                    min={1}
                    max={1000}
                    step="1"
                    value={maxMarksRaw}
                    onChange={(e) => handleMaxMarksRawChange(e.target.value)}
                    placeholder="e.g. 25, 30, 50"
                    className={`w-24 rounded-xl border px-3 py-2.5 text-sm font-mono-tabular font-bold focus:outline-none min-h-[44px] ${
                      maxMarksError
                        ? 'border-[#cd0046] bg-[#cd0046]/10 text-[#9e0036]'
                        : 'border-slate-900/20 bg-[#f4eed4] text-slate-900 focus:border-[#cd0046]'
                    }`}
                  />
                  <div className="flex items-center gap-1 flex-wrap">
                    {[20, 25, 30, 50, 100].map((preset) => (
                      <button
                        key={preset}
                        type="button"
                        onClick={() => handleMaxMarksRawChange(String(preset))}
                        className={`rounded-lg border px-2 py-1.5 text-xs font-mono-tabular font-semibold transition-colors min-h-[36px] ${
                          parsedMaxMarks === preset && !maxMarksError
                            ? 'bg-[#cd0046] border-[#cd0046] text-white'
                            : 'bg-[#f4eed4] border-slate-900/15 text-slate-800 hover:bg-[#ebe3c3]'
                        }`}
                      >
                        {preset}
                      </button>
                    ))}
                  </div>
                </div>
                {maxMarksError && (
                  <p role="alert" className="mt-1 text-xs font-semibold text-[#9e0036]">
                    {maxMarksError}
                  </p>
                )}
              </div>

              <div className="sm:col-span-3 flex items-center gap-1.5 sm:justify-end">
                <button
                  type="button"
                  onClick={() =>
                    exportAcademicReportPDF(
                      marksExportRows,
                      getBatchName(data.batches, marksBatchId),
                      'ALL',
                      marksMonthLabel
                    )
                  }
                  className="inline-flex items-center gap-1 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-2.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px] whitespace-nowrap"
                  title="Export Marks PDF"
                >
                  <FileText className="w-3.5 h-3.5 text-[#9e0036]" aria-hidden="true" />
                  <span>PDF</span>
                </button>
                <button
                  type="button"
                  onClick={() =>
                    exportAcademicReportExcel(
                      marksExportRows,
                      getBatchName(data.batches, marksBatchId),
                      'ALL',
                      marksMonthLabel
                    )
                  }
                  className="inline-flex items-center gap-1 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-2.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px] whitespace-nowrap"
                  title="Export Marks Excel"
                >
                  <FileSpreadsheet className="w-3.5 h-3.5 text-emerald-900" aria-hidden="true" />
                  <span>Excel</span>
                </button>
                <button
                  type="button"
                  onClick={() =>
                    exportAcademicReportWord(
                      marksExportRows,
                      getBatchName(data.batches, marksBatchId),
                      'ALL',
                      marksMonthLabel
                    )
                  }
                  className="inline-flex items-center gap-1 rounded-xl border border-slate-900/15 bg-[#f4eed4] px-2.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[44px] whitespace-nowrap"
                  title="Export Marks Word"
                >
                  <FileType2 className="w-3.5 h-3.5 text-[#cd0046]" aria-hidden="true" />
                  <span>Word</span>
                </button>
              </div>
            </div>
          </div>

          {marksHasEdits && (
            <div
              role="region"
              aria-label="Save pending weekly test mark edits"
              className="sticky top-16 z-20 rounded-2xl bg-[#fffae5] border-2 border-[#cd0046] shadow-lg px-4 py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
            >
              <p className="text-xs sm:text-sm font-bold text-slate-900">
                Unsaved edits for Week {marksWeek} ({marksSubject})
              </p>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={handleDiscardWeeklyMarks}
                  className="rounded-xl border border-slate-900/20 bg-[#f4eed4] px-3.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#ebe3c3] min-h-[40px]"
                >
                  Discard
                </button>
                <button
                  type="submit"
                  className="inline-flex items-center justify-center gap-2 rounded-xl bg-[#cd0046] px-4 py-2 text-xs font-semibold text-white hover:bg-[#a60039] transition-colors min-h-[40px]"
                >
                  <Save className="w-4 h-4" aria-hidden="true" />
                  <span>Save Weekly Scores</span>
                </button>
              </div>
            </div>
          )}

          {marksSavedNotice && (
            <div
              role="status"
              className="rounded-xl bg-[#f4eed4] border border-emerald-800/30 px-4 py-3 text-xs font-semibold text-emerald-950"
            >
              {marksSavedNotice}
            </div>
          )}

          {/* Student Marks Input List */}
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 divide-y divide-slate-900/10">
            {marksBatchStudents.map((st) => {
              const entry = scoreInputs[st.id] ?? { raw: '', isAbsent: false };
              return (
                <div
                  key={st.id}
                  className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                >
                  <div>
                    <p className="font-semibold text-slate-900">{st.name}</p>
                    {entry.error && (
                      <p role="alert" className="mt-1 text-xs font-semibold text-[#9e0036]">
                        {entry.error}
                      </p>
                    )}
                  </div>

                  <div className="flex items-center gap-3">
                    <div className="relative w-32">
                      <input
                        type="number"
                        step="0.5"
                        min={0}
                        max={parsedMaxMarks}
                        disabled={entry.isAbsent}
                        aria-label={`Marks for ${st.name}`}
                        value={entry.isAbsent ? '' : entry.raw}
                        onChange={(e) => handleScoreRawChange(st.id, e.target.value)}
                        placeholder={entry.isAbsent ? 'Absent' : `0–${parsedMaxMarks}`}
                        className={`w-full rounded-xl border px-3 py-2.5 pr-12 text-sm font-mono-tabular font-semibold focus:outline-none min-h-[44px] ${
                          entry.error
                            ? 'border-[#cd0046] bg-[#cd0046]/10 text-[#9e0036]'
                            : entry.isAbsent
                            ? 'border-slate-900/15 bg-[#e9e1c4] text-slate-600'
                            : 'border-slate-900/20 bg-[#f4eed4] text-slate-900 focus:border-[#cd0046]'
                        }`}
                      />
                      <span className="absolute right-3 top-1/2 -translate-y-1/2 text-xs font-mono-tabular text-slate-700 pointer-events-none">
                        /{parsedMaxMarks}
                      </span>
                    </div>

                    <button
                      type="button"
                      aria-pressed={entry.isAbsent}
                      aria-label={`Toggle absent for ${st.name}`}
                      onClick={() => handleToggleScoreAbsent(st.id)}
                      className={`rounded-xl border px-3.5 py-2.5 text-xs font-semibold transition-colors min-h-[44px] whitespace-nowrap ${
                        entry.isAbsent
                          ? 'bg-[#cd0046] text-white border-[#cd0046]'
                          : 'bg-[#f4eed4] border-slate-900/15 text-slate-900 hover:bg-[#ebe3c3]'
                      }`}
                    >
                      {entry.isAbsent ? 'Marked Absent' : 'Absent'}
                    </button>
                  </div>
                </div>
              );
            })}
          </div>

          <div className="flex justify-end">
            <button
              type="submit"
              className="w-full sm:w-auto inline-flex items-center justify-center gap-2 rounded-xl bg-[#cd0046] px-6 py-3 text-sm font-semibold text-white hover:bg-[#a60039] active:scale-[0.99] transition min-h-[48px]"
            >
              <Save className="w-4 h-4" aria-hidden="true" />
              <span>Save Weekly Scores</span>
            </button>
          </div>
        </form>
      )}

      {/* Edit / View All Records Modal */}
      {recordsModalOpen && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="all-records-title"
          className="fixed inset-0 z-50 flex items-end sm:items-center justify-center bg-slate-950/55 sm:p-4 backdrop-blur-xs"
        >
          <div className="w-full sm:max-w-2xl max-h-[86vh] flex flex-col rounded-t-3xl sm:rounded-3xl bg-[#fffae5] border border-slate-900/20 shadow-2xl overflow-hidden">
            <div className="px-6 py-4 border-b border-slate-900/15 flex items-center justify-between">
              <div>
                <h3 id="all-records-title" className="font-display text-lg font-bold text-slate-900">
                  Saved Attendance &amp; Weekly Test Records
                </h3>
                <p className="text-xs text-slate-700">
                  Select any saved register or test to open and edit immediately
                </p>
              </div>
              <button
                type="button"
                onClick={() => setRecordsModalOpen(false)}
                aria-label="Close saved records modal"
                className="p-2 rounded-xl text-slate-700 hover:bg-[#f4eed4] min-h-[44px] min-w-[44px] flex items-center justify-center"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="p-6 overflow-y-auto space-y-6">
              <div>
                <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700 mb-2.5">
                  Saved Weekly Tests ({savedTestGroups.length})
                </h4>
                <div className="divide-y divide-slate-900/10 border border-slate-900/15 bg-[#f4eed4]/60 rounded-2xl overflow-hidden">
                  {savedTestGroups.map((g) => (
                    <button
                      key={`${g.batchId}_${g.subject}_${g.month}_${g.week}`}
                      type="button"
                      onClick={() => {
                        setMarksBatchId(g.batchId);
                        setMarksSubject(g.subject);
                        setMarksMonth(g.month);
                        setMarksWeek(g.week);
                        setSubTab('weekly-marks');
                        setRecordsModalOpen(false);
                      }}
                      className="w-full px-4 py-3 text-left hover:bg-[#f4eed4] flex items-center justify-between gap-3"
                    >
                      <div>
                        <p className="text-sm font-semibold text-slate-900">
                          {g.subject} · Week {g.week} ({g.testTitle})
                        </p>
                        <p className="text-xs text-slate-700">
                          {getBatchName(data.batches, g.batchId)} · {g.month} · Max {g.maxMarks}
                        </p>
                      </div>
                      <span className="text-xs font-bold text-[#9e0036] shrink-0">
                        Edit →
                      </span>
                    </button>
                  ))}
                </div>
              </div>

              <div>
                <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700 mb-2.5">
                  Saved Student Attendance Dates ({savedAttendanceDates.length})
                </h4>
                <div className="divide-y divide-slate-900/10 border border-slate-900/15 bg-[#f4eed4]/60 rounded-2xl overflow-hidden">
                  {savedAttendanceDates.slice(0, 12).map((d) => (
                    <button
                      key={`${d.batchId}_${d.date}`}
                      type="button"
                      onClick={() => {
                        setAttBatchId(d.batchId);
                        setAttDate(d.date);
                        setSubTab('student-attendance');
                        setRecordsModalOpen(false);
                      }}
                      className="w-full px-4 py-3 text-left hover:bg-[#f4eed4] flex items-center justify-between gap-3"
                    >
                      <div>
                        <p className="text-sm font-semibold font-mono-tabular text-slate-900">
                          {d.date}
                        </p>
                        <p className="text-xs text-slate-700">
                          {getBatchName(data.batches, d.batchId)} · {d.count} marked
                        </p>
                      </div>
                      <span className="text-xs font-bold text-[#9e0036] shrink-0">
                        Open →
                      </span>
                    </button>
                  ))}
                </div>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
