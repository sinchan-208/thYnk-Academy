import test from 'node:test';
import assert from 'node:assert/strict';
import {
  computeStudentMonthlyPerformance,
  computeStudentAttendanceSummary,
  validateMaxMarksInput,
  validateWeeklyScoreInput,
  generateNextStudentId,
  validateSixDigitPin,
  validateTenDigitPassword,
  countStudentAttendanceEdits,
  mergeStudentAttendanceDraft,
  countStaffAttendanceEdits,
  mergeStaffAttendanceDraft,
  hasWeeklyScoreEdits,
} from './calculations';
import { createInitialAcademicData } from '../data/sampleData';
import { CLASS_NAMES, DEFAULT_SUBJECTS, WEEKLY_SUBJECT_SCHEDULE } from '../config/institute';
import type {
  StaffAttendanceRecord,
  StaffMember,
  Student,
  StudentAttendanceRecord,
  WeeklyTestScore,
} from '../types/academic';

const sampleStudent: Student = {
  id: 'STU-101',
  name: 'Aarav Sharma',
  batchId: 'batch-10-cbse-a',
  password: '9845011201',
  parentName: 'Rajesh Sharma',
  phone: '9876543210',
  joinedDate: '2026-04-01',
};

test('computeStudentMonthlyPerformance combines 4 weekly subject tests with custom adjustable max marks', () => {
  const scores: WeeklyTestScore[] = [
    {
      id: '1',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Mathematics',
      month: '2026-12',
      week: 1,
      testTitle: 'Quadratic Equations',
      maxMarks: 20,
      marksScored: 18,
      isAbsent: false,
      updatedAt: '2026-12-02',
    },
    {
      id: '2',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Chemistry',
      month: '2026-12',
      week: 2,
      testTitle: 'Chemical Reactions',
      maxMarks: 30,
      marksScored: 27,
      isAbsent: false,
      updatedAt: '2026-12-09',
    },
    {
      id: '3',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Physics',
      month: '2026-12',
      week: 3,
      testTitle: 'Light Reflection',
      maxMarks: 40,
      marksScored: 36,
      isAbsent: false,
      updatedAt: '2026-12-16',
    },
    {
      id: '4',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Biology',
      month: '2026-12',
      week: 4,
      testTitle: 'Life Processes',
      maxMarks: 50,
      marksScored: 45,
      isAbsent: false,
      updatedAt: '2026-12-23',
    },
  ];

  const perf = computeStudentMonthlyPerformance(sampleStudent, 'ALL', '2026-12', scores);
  // Total = 18 + 27 + 36 + 45 = 126 out of 140
  assert.equal(perf.monthlyTotalScored, 126);
  assert.equal(perf.monthlyTotalMax, 140);
  // 4-Test Avg = 126 / 4 = 31.5
  assert.equal(perf.monthlyAverageMarks, 31.5);
  // Percentage = (126 / 140) * 100 = 90
  assert.equal(perf.monthlyPercentage, 90);
  assert.equal(perf.weeks[0].subject, 'Mathematics');
  assert.equal(perf.weeks[1].subject, 'Chemistry');
  assert.equal(perf.weeks[2].subject, 'Physics');
  assert.equal(perf.weeks[3].subject, 'Biology');
  assert.equal(perf.weeks[2].displayText, '36/40');
  assert.equal(perf.weeks[3].displayText, '45/50');
});

test('computeStudentMonthlyPerformance treats absent week as 0 marks while preserving maxMarks', () => {
  const scores: WeeklyTestScore[] = [
    {
      id: '1',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Mathematics',
      month: '2026-12',
      week: 1,
      testTitle: 'Algebra',
      maxMarks: 20,
      marksScored: 16,
      isAbsent: false,
      updatedAt: '2026-12-02',
    },
    {
      id: '2',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Chemistry',
      month: '2026-12',
      week: 2,
      testTitle: 'Acids & Bases',
      maxMarks: 30,
      marksScored: null,
      isAbsent: true,
      updatedAt: '2026-12-09',
    },
    {
      id: '3',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Physics',
      month: '2026-12',
      week: 3,
      testTitle: 'Optics',
      maxMarks: 25,
      marksScored: 20,
      isAbsent: false,
      updatedAt: '2026-12-16',
    },
    {
      id: '4',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Biology',
      month: '2026-12',
      week: 4,
      testTitle: 'Respiration',
      maxMarks: 25,
      marksScored: 24,
      isAbsent: false,
      updatedAt: '2026-12-23',
    },
  ];

  const perf = computeStudentMonthlyPerformance(sampleStudent, 'ALL', '2026-12', scores);
  assert.equal(perf.monthlyTotalScored, 60);
  assert.equal(perf.monthlyTotalMax, 100);
  assert.equal(perf.monthlyAverageMarks, 15);
  assert.equal(perf.monthlyPercentage, 60);
  assert.equal(perf.absentCount, 1);
  assert.equal(perf.weeks[1].displayText, 'AB/30');
});

test('computeStudentAttendanceSummary counts present, late, absent and percentage', () => {
  const records: StudentAttendanceRecord[] = [
    { id: '1', studentId: 'STU-101', batchId: 'batch-10-cbse-a', date: '2026-12-01', status: 'Present' },
    { id: '2', studentId: 'STU-101', batchId: 'batch-10-cbse-a', date: '2026-12-02', status: 'Present' },
    { id: '3', studentId: 'STU-101', batchId: 'batch-10-cbse-a', date: '2026-12-03', status: 'Late' },
    { id: '4', studentId: 'STU-101', batchId: 'batch-10-cbse-a', date: '2026-12-04', status: 'Absent' },
    { id: '5', studentId: 'STU-101', batchId: 'batch-10-cbse-a', date: '2026-11-28', status: 'Present' },
  ];

  const summary = computeStudentAttendanceSummary('STU-101', '2026-12', records);
  assert.equal(summary.totalWorkingDays, 4);
  assert.equal(summary.daysPresent, 2);
  assert.equal(summary.daysLate, 1);
  assert.equal(summary.daysAbsent, 1);
  assert.equal(summary.attendancePercentage, 75);
});

test('validateMaxMarksInput and validateWeeklyScoreInput support custom adjustable maximum marks', () => {
  assert.equal(validateMaxMarksInput('50').valid, true);
  assert.equal(validateMaxMarksInput('35').value, 35);
  assert.equal(validateMaxMarksInput('100').valid, true);
  assert.equal(validateMaxMarksInput('0').valid, false);
  assert.equal(validateMaxMarksInput('-10').valid, false);
  assert.equal(validateMaxMarksInput('1500').valid, false);

  assert.equal(validateWeeklyScoreInput('42', 50).valid, true);
  assert.equal(validateWeeklyScoreInput('35', 35).valid, true);
  assert.equal(validateWeeklyScoreInput('36', 35).valid, false);
  assert.equal(validateWeeklyScoreInput('-1', 50).valid, false);
  assert.equal(validateWeeklyScoreInput('', 50).valid, false);
});

test('generateNextStudentId increments internal key and creates 10-digit password', () => {
  const next = generateNextStudentId([
    sampleStudent,
    { ...sampleStudent, id: 'STU-108' },
  ]);
  assert.equal(next.id, 'STU-109');
  assert.match(next.password, /^\d{10}$/);
});

test('validateSixDigitPin and validateTenDigitPassword enforce exact lengths', () => {
  assert.equal(validateSixDigitPin('123456').valid, true);
  assert.equal(validateSixDigitPin('1234').valid, false);
  assert.equal(validateTenDigitPassword('9845011201').valid, true);
  assert.equal(validateTenDigitPassword('12345').valid, false);
});

test('initial academic dataset provides BATCH - 01/02/03 names, 1 test/week subject schedule, and 30 students per batch', () => {
  const initial = createInitialAcademicData();
  assert.deepEqual([...DEFAULT_SUBJECTS], ['Mathematics', 'Chemistry', 'Physics', 'Biology']);
  assert.equal(WEEKLY_SUBJECT_SCHEDULE[1], 'Mathematics');
  assert.equal(WEEKLY_SUBJECT_SCHEDULE[2], 'Chemistry');
  assert.equal(WEEKLY_SUBJECT_SCHEDULE[3], 'Physics');
  assert.equal(WEEKLY_SUBJECT_SCHEDULE[4], 'Biology');
  assert.equal(initial.batches.length, 6);
  assert.equal(initial.batches[0].name, 'Class 10 CBSE · BATCH - 01');
  assert.equal(initial.batches[1].name, 'Class 10 CBSE · BATCH - 02');
  assert.equal(initial.batches[2].name, 'Class 10 CBSE · BATCH - 03');
  assert.equal(initial.students.length, 180);

  for (const batch of initial.batches) {
    assert.equal(initial.students.filter((s) => s.batchId === batch.id).length, 30);
  }

  // 180 students * 4 weekly tests * 2 months = 1440 weekly test records
  assert.equal(initial.weeklyScores.length, 1440);
  for (const cls of CLASS_NAMES) {
    assert.ok(initial.materials.some((m) => m.className === cls));
  }
});

test('attendance and weekly marks edit helpers detect unsaved changes and merge cleanly on save', () => {
  const students: Student[] = [
    sampleStudent,
    { ...sampleStudent, id: 'STU-102', name: 'Saanvi Rao' },
  ];
  const savedStudentAtt: StudentAttendanceRecord[] = [
    { id: 'batch-10-cbse-a_2026-12-09_STU-101', studentId: 'STU-101', batchId: 'batch-10-cbse-a', date: '2026-12-09', status: 'Present' },
    { id: 'batch-10-cbse-a_2026-12-09_STU-102', studentId: 'STU-102', batchId: 'batch-10-cbse-a', date: '2026-12-09', status: 'Present' },
  ];

  assert.equal(
    countStudentAttendanceEdits(
      students,
      savedStudentAtt,
      { 'STU-101': 'Present', 'STU-102': 'Present' },
      'batch-10-cbse-a',
      '2026-12-09'
    ),
    0
  );
  assert.equal(
    countStudentAttendanceEdits(
      students,
      savedStudentAtt,
      { 'STU-101': 'Absent', 'STU-102': 'Present' },
      'batch-10-cbse-a',
      '2026-12-09'
    ),
    1
  );

  const mergedStudentAtt = mergeStudentAttendanceDraft(
    students,
    savedStudentAtt,
    { 'STU-101': 'Absent', 'STU-102': 'Present' },
    'batch-10-cbse-a',
    '2026-12-09'
  );
  assert.equal(mergedStudentAtt.find((r) => r.studentId === 'STU-101')?.status, 'Absent');

  const staff: StaffMember[] = [
    { id: 'STF-01', name: 'Ananya', roleTitle: 'Lead', department: 'Math' },
  ];
  const savedStaffAtt: StaffAttendanceRecord[] = [
    { id: '2026-12-09_STF-01', staffId: 'STF-01', date: '2026-12-09', status: 'Present', remarks: '' },
  ];
  assert.equal(
    countStaffAttendanceEdits(staff, savedStaffAtt, { 'STF-01': 'Present' }, { 'STF-01': '' }, '2026-12-09'),
    0
  );
  assert.equal(
    countStaffAttendanceEdits(staff, savedStaffAtt, { 'STF-01': 'Present' }, { 'STF-01': 'Covering Lab' }, '2026-12-09'),
    1
  );
  const mergedStaff = mergeStaffAttendanceDraft(
    staff,
    savedStaffAtt,
    { 'STF-01': 'Half-Day / Leave' },
    { 'STF-01': 'Afternoon leave' },
    '2026-12-09'
  );
  assert.equal(mergedStaff[0].status, 'Half-Day / Leave');
  assert.equal(mergedStaff[0].remarks, 'Afternoon leave');

  const savedScores: WeeklyTestScore[] = [
    {
      id: 'batch-10-cbse-a_2026-12_1_STU-101',
      studentId: 'STU-101',
      batchId: 'batch-10-cbse-a',
      subject: 'Mathematics',
      month: '2026-12',
      week: 1,
      testTitle: 'Quadratics',
      maxMarks: 20,
      marksScored: 14,
      isAbsent: false,
      updatedAt: '2026-12-09',
    },
    {
      id: 'batch-10-cbse-a_2026-12_1_STU-102',
      studentId: 'STU-102',
      batchId: 'batch-10-cbse-a',
      subject: 'Mathematics',
      month: '2026-12',
      week: 1,
      testTitle: 'Quadratics',
      maxMarks: 20,
      marksScored: 16,
      isAbsent: false,
      updatedAt: '2026-12-09',
    },
  ];
  assert.equal(
    hasWeeklyScoreEdits(
      students,
      savedScores,
      { 'STU-101': { raw: '14', isAbsent: false }, 'STU-102': { raw: '16', isAbsent: false } },
      'Quadratics',
      '20'
    ),
    false
  );
  assert.equal(
    hasWeeklyScoreEdits(
      students,
      savedScores,
      { 'STU-101': { raw: '18', isAbsent: false }, 'STU-102': { raw: '16', isAbsent: false } },
      'Quadratics',
      '20'
    ),
    true
  );
});

