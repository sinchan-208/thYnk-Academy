import React, { useMemo, useState } from 'react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import {
  ChevronDown,
  ChevronUp,
  FileSpreadsheet,
  FileText,
  FileType2,
  Search,
  Users,
} from 'lucide-react';
import { AVAILABLE_MONTHS, DEFAULT_SUBJECTS } from '../config/institute';
import type { AcademicDataState, AuthSession } from '../types/academic';
import {
  computeBatchSubjectSummary,
  computeMonthlyComparisonSeries,
  computeStaffAttendanceSummary,
  computeStudentAttendanceSummary,
  computeStudentMonthlyPerformance,
  computeWeeklyChartSeries,
  getBatchName,
} from '../utils/calculations';
import {
  exportAcademicReportExcel,
  exportAcademicReportPDF,
  exportAcademicReportWord,
  exportStudentReportCardPDF,
} from '../utils/exports';

interface DashboardViewProps {
  data: AcademicDataState;
  session: AuthSession;
}

export const DashboardView: React.FC<DashboardViewProps> = ({ data, session }) => {
  const isStudent = session.role === 'student';

  const initialBatchId = isStudent
    ? session.batchId
    : data.batches[0]?.id ?? 'batch-10-cbse-a';

  const [selectedBatchId, setSelectedBatchId] = useState(initialBatchId);
  const [selectedSubject, setSelectedSubject] = useState<string>('ALL');
  const [selectedMonth, setSelectedMonth] = useState<string>(
    AVAILABLE_MONTHS[AVAILABLE_MONTHS.length - 1].key
  );
  const [selectedStudentId, setSelectedStudentId] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [chartType, setChartType] = useState<'weekly' | 'monthly'>('weekly');
  const [staffExpanded, setStaffExpanded] = useState(false);

  const monthLabel =
    AVAILABLE_MONTHS.find((m) => m.key === selectedMonth)?.label ?? selectedMonth;

  const activeBatchId = isStudent ? session.batchId : selectedBatchId;
  const activeBatchName = getBatchName(data.batches, activeBatchId);

  const batchStudents = useMemo(() => {
    if (isStudent) return [];
    return data.students.filter((s) => s.batchId === activeBatchId);
  }, [data.students, activeBatchId, isStudent]);

  // Student personal view data (strictly individual)
  const loggedInStudent = useMemo(() => {
    if (!isStudent) return null;
    return data.students.find((s) => s.id === session.studentId) ?? null;
  }, [data.students, isStudent, session]);

  const studentMonthlyPerf = useMemo(() => {
    if (!loggedInStudent) return null;
    return computeStudentMonthlyPerformance(
      loggedInStudent,
      selectedSubject,
      selectedMonth,
      data.weeklyScores
    );
  }, [loggedInStudent, selectedSubject, selectedMonth, data.weeklyScores]);

  const studentFullMonthPerf = useMemo(() => {
    if (!loggedInStudent) return null;
    return computeStudentMonthlyPerformance(
      loggedInStudent,
      'ALL',
      selectedMonth,
      data.weeklyScores
    );
  }, [loggedInStudent, selectedMonth, data.weeklyScores]);

  const studentPersonalAttendance = useMemo(() => {
    if (!loggedInStudent) return null;
    return computeStudentAttendanceSummary(
      loggedInStudent.id,
      selectedMonth,
      data.studentAttendance
    );
  }, [loggedInStudent, selectedMonth, data.studentAttendance]);

  const studentPersonalDailyLog = useMemo(() => {
    if (!loggedInStudent) return [];
    return data.studentAttendance
      .filter((r) => r.studentId === loggedInStudent.id && r.date.startsWith(selectedMonth))
      .sort((a, b) => b.date.localeCompare(a.date));
  }, [loggedInStudent, selectedMonth, data.studentAttendance]);

  // Publisher view calculations (skipped in student mode)
  const batchSummary = useMemo(() => {
    if (isStudent) {
      return {
        performances: [],
        studentCount: 0,
        avgPercentage: 0,
        avgMonthlyScore: 0,
        topPerformer: null,
      };
    }
    return computeBatchSubjectSummary(
      data.students,
      activeBatchId,
      selectedSubject,
      selectedMonth,
      data.weeklyScores
    );
  }, [isStudent, data.students, activeBatchId, selectedSubject, selectedMonth, data.weeklyScores]);

  const filteredRows = useMemo(() => {
    if (isStudent) return [];
    const q = searchQuery.trim().toLowerCase();
    return batchSummary.performances
      .filter((perf) => {
        if (selectedStudentId !== 'ALL' && perf.studentId !== selectedStudentId) {
          return false;
        }
        if (q) {
          return perf.studentName.toLowerCase().includes(q);
        }
        return true;
      })
      .map((perf) => ({
        performance: perf,
        attendance: computeStudentAttendanceSummary(
          perf.studentId,
          selectedMonth,
          data.studentAttendance
        ),
      }));
  }, [batchSummary.performances, isStudent, selectedStudentId, searchQuery, selectedMonth, data.studentAttendance]);

  const weeklyChartData = useMemo(() => {
    if (isStudent && loggedInStudent && studentMonthlyPerf) {
      const isAll = selectedSubject === 'ALL';
      return studentMonthlyPerf.weeks
        .filter((w) => isAll || w.hasRecord)
        .map((w) => ({
          label: isAll ? `W${w.week} (${w.subject.slice(0, 4)})` : `Week ${w.week}`,
          avgPercentage: w.hasRecord && w.maxMarks > 0 ? Math.round((w.marksScored / w.maxMarks) * 10000) / 100 : 0,
          avgMarks: w.marksScored,
          maxMarks: w.maxMarks,
        }));
    }
    const targetStudents =
      selectedStudentId !== 'ALL'
        ? data.students.filter((s) => s.id === selectedStudentId)
        : data.students;
    return computeWeeklyChartSeries(
      targetStudents,
      activeBatchId,
      selectedSubject,
      selectedMonth,
      data.weeklyScores
    );
  }, [
    isStudent,
    loggedInStudent,
    selectedSubject,
    selectedMonth,
    data.weeklyScores,
    selectedStudentId,
    data.students,
    activeBatchId,
  ]);

  const monthlyComparisonData = useMemo(
    () =>
      computeMonthlyComparisonSeries(
        data.students,
        activeBatchId,
        selectedSubject,
        AVAILABLE_MONTHS,
        data.weeklyScores,
        isStudent && loggedInStudent
          ? loggedInStudent.id
          : selectedStudentId !== 'ALL'
          ? selectedStudentId
          : undefined
      ),
    [
      data.students,
      activeBatchId,
      selectedSubject,
      data.weeklyScores,
      isStudent,
      loggedInStudent,
      selectedStudentId,
    ]
  );

  // Latest staff attendance date
  const latestStaffDate = useMemo(() => {
    const dates = Array.from(new Set(data.staffAttendance.map((r) => r.date))).sort();
    return dates[dates.length - 1] ?? '2026-12-09';
  }, [data.staffAttendance]);

  const staffSummary = useMemo(
    () => computeStaffAttendanceSummary(data.staff, latestStaffDate, data.staffAttendance),
    [data.staff, latestStaffDate, data.staffAttendance]
  );

  const handleBatchFilterChange = (newBatchId: string) => {
    setSelectedBatchId(newBatchId);
    setSelectedStudentId('ALL');
  };

  // ==================== STUDENT DASHBOARD VIEW ====================
  if (isStudent && loggedInStudent && studentPersonalAttendance && studentMonthlyPerf && studentFullMonthPerf) {
    const activePerf = studentMonthlyPerf;
    const isAllSubjects = selectedSubject === 'ALL';
    const scheduleHeading = isAllSubjects
      ? '4 Weekly Tests (Math, Chem, Phys, Bio)'
      : selectedSubject;

    return (
      <div className="space-y-6" data-testid="student-dashboard">
        {/* Header & Personal Report Card PDF Action */}
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div>
            <h1 className="font-display text-2xl font-bold text-slate-900">
              {loggedInStudent.name}
            </h1>
            <p className="mt-1 text-sm text-slate-700">
              {activeBatchName}
            </p>
          </div>
          <button
            type="button"
            onClick={() =>
              exportStudentReportCardPDF(
                loggedInStudent,
                activeBatchName,
                monthLabel,
                studentFullMonthPerf,
                studentPersonalAttendance
              )
            }
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-[#cd0046] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#a60039] transition-colors whitespace-nowrap shrink-0 min-h-[44px]"
          >
            <FileText className="w-4 h-4" aria-hidden="true" />
            <span>Download Report Card (PDF)</span>
          </button>
        </div>

        {/* Filters */}
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
          <div>
            <label htmlFor="stu-subject-filter" className="block text-xs font-semibold text-slate-800">
              Schedule / Subject
            </label>
            <select
              id="stu-subject-filter"
              value={selectedSubject}
              onChange={(e) => setSelectedSubject(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
            >
              <option value="ALL">All 4 Weekly Tests (Monthly Schedule)</option>
              {DEFAULT_SUBJECTS.map((subj) => (
                <option key={subj} value={subj}>
                  {subj}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="stu-month-filter" className="block text-xs font-semibold text-slate-800">
              Month
            </label>
            <select
              id="stu-month-filter"
              value={selectedMonth}
              onChange={(e) => setSelectedMonth(e.target.value)}
              className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
            >
              {AVAILABLE_MONTHS.map((m) => (
                <option key={m.key} value={m.key}>
                  {m.label}
                </option>
              ))}
            </select>
          </div>
        </div>

        {/* Personal KPI Summary */}
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
            <p className="text-xs font-semibold text-slate-700">
              {isAllSubjects ? 'Monthly Total (4 Tests)' : `${selectedSubject} Score`}
            </p>
            <p className="mt-2 font-mono-tabular text-2xl font-bold text-slate-900">
              {activePerf.monthlyTotalScored}
              <span className="text-sm font-normal text-slate-700">
                /{activePerf.monthlyTotalMax}
              </span>
            </p>
          </div>
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
            <p className="text-xs font-semibold text-slate-700">
              {isAllSubjects ? '4-Test Average' : 'Test Average'}
            </p>
            <p className="mt-2 font-mono-tabular text-2xl font-bold text-slate-900">
              {activePerf.monthlyAverageMarks}
              <span className="text-xs font-normal text-slate-700"> marks/test</span>
            </p>
          </div>
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
            <p className="text-xs font-semibold text-slate-700">Monthly Percentage</p>
            <p className="mt-2 font-mono-tabular text-2xl font-bold text-[#9e0036]">
              {activePerf.monthlyPercentage.toFixed(2)}%
            </p>
          </div>
          <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
            <p className="text-xs font-semibold text-slate-700">Attendance ({monthLabel})</p>
            <p className="mt-2 font-mono-tabular text-2xl font-bold text-emerald-900">
              {studentPersonalAttendance.attendancePercentage.toFixed(1)}%
            </p>
            <p className="mt-0.5 text-xs text-slate-700 font-mono-tabular">
              {studentPersonalAttendance.daysPresent + studentPersonalAttendance.daysLate}/
              {studentPersonalAttendance.totalWorkingDays} days
            </p>
          </div>
        </div>

        {/* Weekly Breakdown */}
        <section className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-5">
          <div className="flex items-center justify-between gap-2">
            <h2 className="font-display text-base font-bold text-slate-900">
              Weekly Test Marks · {scheduleHeading}
            </h2>
            <span className="text-xs font-medium text-slate-700">{monthLabel}</span>
          </div>

          <div className="mt-4 grid grid-cols-2 sm:grid-cols-4 divide-y sm:divide-y-0 sm:divide-x divide-slate-900/10 border-t border-slate-900/10 pt-3">
            {activePerf.weeks.map((w) => (
              <div
                key={w.week}
                className="p-3 sm:px-4 first:pl-0 last:pr-0"
              >
                <div className="flex items-center justify-between text-xs text-slate-700 gap-1">
                  <span className="font-semibold text-slate-900">Week {w.week}</span>
                  <span className="font-mono-tabular">
                    {w.hasRecord ? `Max ${w.maxMarks}` : '—'}
                  </span>
                </div>
                <p className="mt-0.5 text-xs font-bold text-[#9e0036]">
                  {w.subject}
                </p>
                <p
                  className={`mt-1.5 font-mono-tabular text-xl font-bold ${
                    w.isAbsent
                      ? 'text-[#9e0036]'
                      : w.hasRecord
                      ? 'text-slate-900'
                      : 'text-slate-600'
                  }`}
                >
                  {w.isAbsent ? 'Absent' : w.displayText}
                </p>
                <p className="mt-1 text-xs text-slate-700 truncate" title={w.testTitle}>
                  {w.testTitle}
                </p>
              </div>
            ))}
          </div>
        </section>

        {/* Chart & Daily Attendance */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
          <section className="lg:col-span-7 rounded-2xl bg-[#fffae5] border border-slate-900/15 p-5">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="font-display text-base font-bold text-slate-900">
                  Performance Trend
                </h2>
                <p className="text-xs text-slate-700">
                  {chartType === 'weekly'
                    ? `${isAllSubjects ? '4 Weekly Tests' : selectedSubject} percentage (${monthLabel})`
                    : `${isAllSubjects ? 'Monthly Overall' : selectedSubject} month-to-month percentage`}
                </p>
              </div>
              <div className="flex items-center gap-1 rounded-lg bg-[#f4eed4] border border-slate-900/10 p-1">
                <button
                  type="button"
                  onClick={() => setChartType('weekly')}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                    chartType === 'weekly'
                      ? 'bg-[#cd0046] text-white'
                      : 'text-slate-800 hover:text-slate-950'
                  }`}
                >
                  Weekly
                </button>
                <button
                  type="button"
                  onClick={() => setChartType('monthly')}
                  className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                    chartType === 'monthly'
                      ? 'bg-[#cd0046] text-white'
                      : 'text-slate-800 hover:text-slate-950'
                  }`}
                >
                  Monthly History
                </button>
              </div>
            </div>

            <div className="mt-4 h-60 w-full">
              <ResponsiveContainer width="100%" height="100%">
                {chartType === 'weekly' ? (
                  <BarChart data={weeklyChartData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#0F172A22" vertical={false} />
                    <XAxis dataKey="label" tick={{ fontSize: 12, fill: '#1E293B' }} />
                    <YAxis domain={[0, 100]} tick={{ fontSize: 12, fill: '#1E293B' }} unit="%" />
                    <Tooltip
                      formatter={(value: unknown) => [`${value}%`, 'Score %']}
                      contentStyle={{
                        backgroundColor: '#fffae5',
                        borderRadius: 12,
                        borderColor: '#0F172A33',
                        fontSize: 12,
                        color: '#0F172A',
                      }}
                    />
                    <Bar dataKey="avgPercentage" fill="#cd0046" radius={[6, 6, 0, 0]} />
                  </BarChart>
                ) : (
                  <LineChart data={monthlyComparisonData}>
                    <CartesianGrid strokeDasharray="3 3" stroke="#0F172A22" vertical={false} />
                    <XAxis dataKey="monthLabel" tick={{ fontSize: 12, fill: '#1E293B' }} />
                    <YAxis domain={[0, 100]} tick={{ fontSize: 12, fill: '#1E293B' }} unit="%" />
                    <Tooltip
                      formatter={(value: unknown) => [`${value}%`, 'Monthly %']}
                      contentStyle={{
                        backgroundColor: '#fffae5',
                        borderRadius: 12,
                        borderColor: '#0F172A33',
                        fontSize: 12,
                        color: '#0F172A',
                      }}
                    />
                    <Line
                      type="monotone"
                      dataKey="percentage"
                      stroke="#cd0046"
                      strokeWidth={3}
                      dot={{ r: 5, fill: '#cd0046' }}
                    />
                  </LineChart>
                )}
              </ResponsiveContainer>
            </div>
          </section>

          {/* Daily Attendance Log */}
          <section className="lg:col-span-5 rounded-2xl bg-[#fffae5] border border-slate-900/15 p-5">
            <h2 className="font-display text-base font-bold text-slate-900">
              Daily Attendance Record
            </h2>
            <p className="mt-0.5 text-xs text-slate-700">
              Present: {studentPersonalAttendance.daysPresent} · Late:{' '}
              {studentPersonalAttendance.daysLate} · Absent:{' '}
              {studentPersonalAttendance.daysAbsent}
            </p>
            <div className="mt-4 max-h-60 overflow-y-auto divide-y divide-slate-900/10">
              {studentPersonalDailyLog.length === 0 ? (
                <p className="py-8 text-center text-sm text-slate-700">
                  No attendance entries recorded for {monthLabel}.
                </p>
              ) : (
                studentPersonalDailyLog.map((rec) => (
                  <div
                    key={rec.id}
                    className="py-2.5 flex items-center justify-between text-sm"
                  >
                    <span className="font-mono-tabular text-slate-800">{rec.date}</span>
                    <span
                      className={`font-semibold text-xs ${
                        rec.status === 'Present'
                          ? 'text-emerald-900'
                          : rec.status === 'Late'
                          ? 'text-amber-900'
                          : 'text-[#9e0036]'
                      }`}
                    >
                      {rec.status}
                    </span>
                  </div>
                ))
              )}
            </div>
          </section>
        </div>
      </div>
    );
  }

  // ==================== PUBLISHER DASHBOARD VIEW ====================
  return (
    <div className="space-y-6" data-testid="publisher-dashboard">
      {/* Header & Multi-Format Report Export Bar */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">
            Academic &amp; Attendance Dashboard
          </h1>
          <p className="mt-1 text-sm text-slate-700">
            Read-only analytics across weekly tests, monthly percentages, and attendance
          </p>
        </div>

        {/* Multi-Format Export Bar */}
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() =>
              exportAcademicReportPDF(
                filteredRows,
                activeBatchName,
                selectedSubject,
                monthLabel
              )
            }
            disabled={filteredRows.length === 0}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#fffae5] px-3.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#f4eed4] disabled:opacity-50 transition-colors min-h-[40px] whitespace-nowrap"
          >
            <FileText className="w-4 h-4 text-[#9e0036]" aria-hidden="true" />
            <span>Export PDF</span>
          </button>
          <button
            type="button"
            onClick={() =>
              exportAcademicReportExcel(
                filteredRows,
                activeBatchName,
                selectedSubject,
                monthLabel
              )
            }
            disabled={filteredRows.length === 0}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#fffae5] px-3.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#f4eed4] disabled:opacity-50 transition-colors min-h-[40px] whitespace-nowrap"
          >
            <FileSpreadsheet className="w-4 h-4 text-emerald-900" aria-hidden="true" />
            <span>Export Excel</span>
          </button>
          <button
            type="button"
            onClick={() =>
              exportAcademicReportWord(
                filteredRows,
                activeBatchName,
                selectedSubject,
                monthLabel
              )
            }
            disabled={filteredRows.length === 0}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-900/15 bg-[#fffae5] px-3.5 py-2 text-xs font-semibold text-slate-900 hover:bg-[#f4eed4] disabled:opacity-50 transition-colors min-h-[40px] whitespace-nowrap"
          >
            <FileType2 className="w-4 h-4 text-[#cd0046]" aria-hidden="true" />
            <span>Export Word</span>
          </button>
        </div>
      </div>

      {/* Filter Bar */}
      <section
        aria-label="Dashboard filters"
        className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3"
      >
        <div className="lg:col-span-2">
          <label htmlFor="dash-batch" className="block text-xs font-semibold text-slate-800">
            Batch
          </label>
          <select
            id="dash-batch"
            value={activeBatchId}
            onChange={(e) => handleBatchFilterChange(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
          >
            {data.batches.map((b) => (
              <option key={b.id} value={b.id}>
                {b.name}
              </option>
            ))}
          </select>
        </div>

        <div className="lg:col-span-2">
          <label htmlFor="dash-subject" className="block text-xs font-semibold text-slate-800">
            Schedule / Subject
          </label>
          <select
            id="dash-subject"
            value={selectedSubject}
            onChange={(e) => setSelectedSubject(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
          >
            <option value="ALL">All 4 Weekly Tests</option>
            {DEFAULT_SUBJECTS.map((subj) => (
              <option key={subj} value={subj}>
                {subj}
              </option>
            ))}
          </select>
        </div>

        <div className="lg:col-span-2">
          <label htmlFor="dash-month" className="block text-xs font-semibold text-slate-800">
            Month
          </label>
          <select
            id="dash-month"
            value={selectedMonth}
            onChange={(e) => setSelectedMonth(e.target.value)}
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
          <label htmlFor="dash-student" className="block text-xs font-semibold text-slate-800">
            Student
          </label>
          <select
            id="dash-student"
            value={selectedStudentId}
            onChange={(e) => setSelectedStudentId(e.target.value)}
            className="mt-1.5 w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] px-3 py-2.5 text-sm font-medium text-slate-900 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
          >
            <option value="ALL">All Students</option>
            {batchStudents.map((st) => (
              <option key={st.id} value={st.id}>
                {st.name}
              </option>
            ))}
          </select>
        </div>

        <div className="lg:col-span-3">
          <label htmlFor="dash-search" className="block text-xs font-semibold text-slate-800">
            Quick Search
          </label>
          <div className="mt-1.5 relative">
            <Search
              className="w-4 h-4 text-slate-600 absolute left-3 top-1/2 -translate-y-1/2"
              aria-hidden="true"
            />
            <input
              id="dash-search"
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search name..."
              className="w-full rounded-xl border border-slate-900/15 bg-[#f4eed4] pl-9 pr-3 py-2.5 text-sm text-slate-900 placeholder:text-slate-600 focus:border-[#cd0046] focus:outline-none min-h-[44px]"
            />
          </div>
        </div>
      </section>

      {/* KPI Metrics Row */}
      <div className="grid grid-cols-2 lg:grid-cols-4 gap-3 sm:gap-4">
        <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
          <p className="text-xs font-semibold text-slate-700">Batch Enrollment</p>
          <p className="mt-2 font-mono-tabular text-2xl font-bold text-slate-900">
            {batchSummary.studentCount}
          </p>
          <p className="mt-0.5 text-xs text-slate-700">{activeBatchName}</p>
        </div>

        <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
          <p className="text-xs font-semibold text-slate-700">Batch Monthly Avg %</p>
          <p className="mt-2 font-mono-tabular text-2xl font-bold text-[#9e0036]">
            {batchSummary.avgPercentage.toFixed(2)}%
          </p>
          <p className="mt-0.5 text-xs text-slate-700">
            {selectedSubject === 'ALL' ? '4 Weekly Tests' : selectedSubject} · {monthLabel}
          </p>
        </div>

        <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
          <p className="text-xs font-semibold text-slate-700">Avg Monthly Total</p>
          <p className="mt-2 font-mono-tabular text-2xl font-bold text-slate-900">
            {batchSummary.avgMonthlyScore}
          </p>
          <p className="mt-0.5 text-xs text-slate-700">
            {selectedSubject === 'ALL' ? 'Across 4 weekly tests' : `${selectedSubject} test`}
          </p>
        </div>

        <div className="rounded-2xl bg-[#fffae5] border border-slate-900/15 p-4">
          <p className="text-xs font-semibold text-slate-700">Top Performer</p>
          <p className="mt-2 text-base font-bold text-emerald-900 truncate">
            {batchSummary.topPerformer?.studentName ?? 'No scores yet'}
          </p>
          <p className="mt-0.5 font-mono-tabular text-xs text-slate-700">
            {batchSummary.topPerformer
              ? `${batchSummary.topPerformer.monthlyPercentage.toFixed(2)}%`
              : '—'}
          </p>
        </div>
      </div>

      {/* Chart + Collapsible Staff Attendance Summary */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        <section className="lg:col-span-8 rounded-2xl bg-[#fffae5] border border-slate-900/15 p-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="font-display text-base font-bold text-slate-900">
                Performance Trend Chart
              </h2>
              <p className="text-xs text-slate-700">
                {chartType === 'weekly'
                  ? `Weekly test percentage average · ${selectedSubject === 'ALL' ? 'Math, Chem, Phys, Bio' : selectedSubject} (${monthLabel})`
                  : `Month-wise average % comparison · ${selectedSubject === 'ALL' ? '4 Weekly Tests' : selectedSubject}`}
              </p>
            </div>
            <div className="flex items-center gap-1 rounded-lg bg-[#f4eed4] border border-slate-900/10 p-1">
              <button
                type="button"
                onClick={() => setChartType('weekly')}
                className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                  chartType === 'weekly'
                    ? 'bg-[#cd0046] text-white'
                    : 'text-slate-800 hover:text-slate-950'
                }`}
              >
                Weekly Breakdown
              </button>
              <button
                type="button"
                onClick={() => setChartType('monthly')}
                className={`px-3 py-1.5 text-xs font-semibold rounded-md transition-colors ${
                  chartType === 'monthly'
                    ? 'bg-[#cd0046] text-white'
                    : 'text-slate-800 hover:text-slate-950'
                }`}
              >
                Month-Wise Trend
              </button>
            </div>
          </div>

          <div className="mt-4 h-64 w-full">
            <ResponsiveContainer width="100%" height="100%">
              {chartType === 'weekly' ? (
                <BarChart data={weeklyChartData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#0F172A22" vertical={false} />
                  <XAxis dataKey="label" tick={{ fontSize: 12, fill: '#1E293B' }} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 12, fill: '#1E293B' }} unit="%" />
                  <Tooltip
                    formatter={(value: unknown) => [`${value}%`, 'Average %']}
                    contentStyle={{
                      backgroundColor: '#fffae5',
                      borderRadius: 12,
                      borderColor: '#0F172A33',
                      fontSize: 12,
                      color: '#0F172A',
                    }}
                  />
                  <Bar dataKey="avgPercentage" fill="#cd0046" radius={[6, 6, 0, 0]} />
                </BarChart>
              ) : (
                <LineChart data={monthlyComparisonData}>
                  <CartesianGrid strokeDasharray="3 3" stroke="#0F172A22" vertical={false} />
                  <XAxis dataKey="monthLabel" tick={{ fontSize: 12, fill: '#1E293B' }} />
                  <YAxis domain={[0, 100]} tick={{ fontSize: 12, fill: '#1E293B' }} unit="%" />
                  <Tooltip
                    formatter={(value: unknown) => [`${value}%`, 'Monthly Average %']}
                    contentStyle={{
                      backgroundColor: '#fffae5',
                      borderRadius: 12,
                      borderColor: '#0F172A33',
                      fontSize: 12,
                      color: '#0F172A',
                    }}
                  />
                  <Line
                    type="monotone"
                    dataKey="percentage"
                    stroke="#cd0046"
                    strokeWidth={3}
                    dot={{ r: 5, fill: '#cd0046' }}
                  />
                </LineChart>
              )}
            </ResponsiveContainer>
          </div>
        </section>

        {/* Collapsible Staff Attendance Summary Widget */}
        <section className="lg:col-span-4 rounded-2xl bg-[#fffae5] border border-slate-900/15 p-5">
          <button
            type="button"
            aria-expanded={staffExpanded}
            onClick={() => setStaffExpanded((e) => !e)}
            className="w-full flex items-center justify-between gap-3 text-left min-h-[44px]"
          >
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#cd0046]/12 text-[#9e0036] shrink-0">
                <Users className="w-4 h-4" aria-hidden="true" />
              </div>
              <div>
                <h2 className="font-display text-sm font-bold text-slate-900">
                  Staff Attendance Summary
                </h2>
                <p className="text-xs text-slate-700 font-mono-tabular">
                  {latestStaffDate} · {staffSummary.presentCount}/{staffSummary.totalStaff} Present
                </p>
              </div>
            </div>
            {staffExpanded ? (
              <ChevronUp className="w-4 h-4 text-slate-700 shrink-0" />
            ) : (
              <ChevronDown className="w-4 h-4 text-slate-700 shrink-0" />
            )}
          </button>

          <div className="mt-3 grid grid-cols-3 gap-2 text-center">
            <div className="rounded-xl bg-[#f4eed4] border border-slate-900/10 py-2 px-1">
              <p className="font-mono-tabular text-lg font-bold text-emerald-900">
                {staffSummary.presentCount}
              </p>
              <p className="text-[11px] font-semibold text-emerald-900">Present</p>
            </div>
            <div className="rounded-xl bg-[#f4eed4] border border-slate-900/10 py-2 px-1">
              <p className="font-mono-tabular text-lg font-bold text-amber-900">
                {staffSummary.halfDayCount}
              </p>
              <p className="text-[11px] font-semibold text-amber-900">Half-Day</p>
            </div>
            <div className="rounded-xl bg-[#f4eed4] border border-slate-900/10 py-2 px-1">
              <p className="font-mono-tabular text-lg font-bold text-[#9e0036]">
                {staffSummary.absentCount}
              </p>
              <p className="text-[11px] font-semibold text-[#9e0036]">Absent</p>
            </div>
          </div>

          {staffExpanded && (
            <div className="mt-4 pt-3 border-t border-slate-900/15 divide-y divide-slate-900/10">
              {data.staff.map((member) => {
                const rec = data.staffAttendance.find(
                  (r) => r.staffId === member.id && r.date === latestStaffDate
                );
                const status = rec?.status ?? 'Unmarked';
                return (
                  <div
                    key={member.id}
                    className="py-2.5 flex items-center justify-between gap-2 text-xs"
                  >
                    <div className="min-w-0">
                      <p className="font-semibold text-slate-900 truncate">{member.name}</p>
                      <p className="text-slate-700 truncate">{member.department}</p>
                    </div>
                    <span
                      className={`font-semibold whitespace-nowrap ${
                        status === 'Present'
                          ? 'text-emerald-900'
                          : status === 'Half-Day / Leave'
                          ? 'text-amber-900'
                          : status === 'Absent'
                          ? 'text-[#9e0036]'
                          : 'text-slate-600'
                      }`}
                    >
                      {status}
                    </span>
                  </div>
                );
              })}
            </div>
          )}
        </section>
      </div>

      {/* Weekly & Monthly Score Breakdown Table + Mobile Cards */}
      <section className="rounded-2xl bg-[#fffae5] border border-slate-900/15 overflow-hidden">
        <div className="px-5 py-4 border-b border-slate-900/15 flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-display text-base font-bold text-slate-900">
              Weekly &amp; Monthly Student Performance ({selectedSubject === 'ALL' ? '4 Weekly Tests' : selectedSubject})
            </h2>
            <p className="text-xs text-slate-700">
              {activeBatchName} · {monthLabel} · Read-only computed totals &amp; 4-test averages
            </p>
          </div>
          <span className="font-mono-tabular text-xs font-semibold text-slate-700">
            {filteredRows.length} student{filteredRows.length === 1 ? '' : 's'}
          </span>
        </div>

        {filteredRows.length === 0 ? (
          <div className="p-10 text-center text-sm text-slate-700">
            No students match the selected filters.
          </div>
        ) : (
          <>
            {/* Desktop Table */}
            <div className="hidden md:block overflow-x-auto">
              <table className="w-full text-left border-collapse">
                <thead>
                  <tr className="bg-[#f4eed4] border-b border-slate-900/15 text-xs font-semibold text-slate-800">
                    <th className="py-3 px-4">Student</th>
                    <th className="py-3 px-3 text-right">
                      {selectedSubject === 'ALL' ? 'W1 · Math' : 'Week 1'}
                    </th>
                    <th className="py-3 px-3 text-right">
                      {selectedSubject === 'ALL' ? 'W2 · Chem' : 'Week 2'}
                    </th>
                    <th className="py-3 px-3 text-right">
                      {selectedSubject === 'ALL' ? 'W3 · Phys' : 'Week 3'}
                    </th>
                    <th className="py-3 px-3 text-right">
                      {selectedSubject === 'ALL' ? 'W4 · Bio' : 'Week 4'}
                    </th>
                    <th className="py-3 px-3 text-right">Monthly Total</th>
                    <th className="py-3 px-3 text-right">4-Test Avg</th>
                    <th className="py-3 px-3 text-right">Monthly %</th>
                    <th className="py-3 px-4 text-right">Attendance</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-900/10 text-sm">
                  {filteredRows.map(({ performance: p, attendance: a }) => (
                    <tr key={p.studentId} className="hover:bg-[#f4eed4]/60">
                      <td className="py-3 px-4">
                        <p className="font-semibold text-slate-900">{p.studentName}</p>
                      </td>
                      {p.weeks.map((w) => (
                        <td
                          key={w.week}
                          className={`py-3 px-3 text-right font-mono-tabular ${
                            w.isAbsent
                              ? 'text-[#9e0036] font-semibold'
                              : w.hasRecord
                              ? 'text-slate-900'
                              : 'text-slate-600'
                          }`}
                        >
                          {w.displayText}
                        </td>
                      ))}
                      <td className="py-3 px-3 text-right font-mono-tabular font-semibold text-slate-900">
                        {p.monthlyTotalScored}/{p.monthlyTotalMax}
                      </td>
                      <td className="py-3 px-3 text-right font-mono-tabular text-slate-800">
                        {p.monthlyAverageMarks}
                      </td>
                      <td className="py-3 px-3 text-right font-mono-tabular font-bold text-[#9e0036]">
                        {p.monthlyPercentage.toFixed(2)}%
                      </td>
                      <td className="py-3 px-4 text-right">
                        <span className="font-mono-tabular font-semibold text-emerald-900">
                          {a.attendancePercentage.toFixed(1)}%
                        </span>
                        <span className="block font-mono-tabular text-xs text-slate-700">
                          {a.daysPresent + a.daysLate}/{a.totalWorkingDays} days
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Mobile Card List */}
            <div className="md:hidden divide-y divide-slate-900/10">
              {filteredRows.map(({ performance: p, attendance: a }) => (
                <div key={p.studentId} className="p-4 space-y-3">
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <p className="font-semibold text-slate-900">{p.studentName}</p>
                    </div>
                    <div className="text-right">
                      <p className="font-mono-tabular text-lg font-bold text-[#9e0036]">
                        {p.monthlyPercentage.toFixed(2)}%
                      </p>
                      <p className="font-mono-tabular text-xs text-emerald-900 font-semibold">
                        Att: {a.daysPresent + a.daysLate}/{a.totalWorkingDays} ({a.attendancePercentage.toFixed(0)}%)
                      </p>
                    </div>
                  </div>

                  <div className="grid grid-cols-4 gap-2 text-center border-t border-slate-900/10 pt-2">
                    {p.weeks.map((w) => (
                      <div key={w.week} className="py-1 px-1">
                        <p className="text-[11px] font-medium text-slate-700">
                          W{w.week} {w.subject.slice(0, 4)}
                        </p>
                        <p
                          className={`font-mono-tabular text-xs font-semibold mt-0.5 ${
                            w.isAbsent ? 'text-[#9e0036]' : 'text-slate-900'
                          }`}
                        >
                          {w.displayText}
                        </p>
                      </div>
                    ))}
                  </div>

                  <div className="flex items-center justify-between text-xs text-slate-700 pt-1">
                    <span>
                      Total:{' '}
                      <strong className="font-mono-tabular text-slate-900">
                        {p.monthlyTotalScored}/{p.monthlyTotalMax}
                      </strong>
                    </span>
                    <span>
                      4-Test Avg:{' '}
                      <strong className="font-mono-tabular text-slate-900">
                        {p.monthlyAverageMarks}
                      </strong>
                    </span>
                  </div>
                </div>
              ))}
            </div>
          </>
        )}
      </section>
    </div>
  );
};
