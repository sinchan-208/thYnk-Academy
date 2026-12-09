import type { ClassName } from '../config/institute';

export type UserRole = 'publisher' | 'student';

export type AuthSession =
  | {
      role: 'publisher';
      displayName: string;
    }
  | {
      role: 'student';
      studentId: string;
      batchId: string;
      className: ClassName;
      displayName: string;
    };

export type TabKey = 'dashboard' | 'notes' | 'marks-attendance' | 'registrations';

export interface Batch {
  id: string;
  name: string;
  className: ClassName;
  batchCode: string;
  subjects: string[];
}

export interface Student {
  id: string; // Internal key only; never displayed in UI
  name: string;
  batchId: string;
  password: string; // 10-digit student login password
  parentName: string;
  phone: string;
  joinedDate: string;
}

export interface StaffMember {
  id: string;
  name: string;
  roleTitle: string;
  department: string;
}

export type StudentAttendanceStatus = 'Present' | 'Absent' | 'Late';
export type StaffAttendanceStatus = 'Present' | 'Absent' | 'Half-Day / Leave';

export interface StudentAttendanceRecord {
  id: string; // `${batchId}_${date}_${studentId}`
  studentId: string;
  batchId: string;
  date: string; // YYYY-MM-DD
  status: StudentAttendanceStatus;
}

export interface StaffAttendanceRecord {
  id: string; // `${date}_${staffId}`
  staffId: string;
  date: string; // YYYY-MM-DD
  status: StaffAttendanceStatus;
  remarks?: string;
}

export type MaxMarksOption = number;

export interface WeeklyTestScore {
  id: string; // `${batchId}_${subject}_${month}_${week}_${studentId}`
  studentId: string;
  batchId: string;
  subject: string;
  month: string; // YYYY-MM e.g. '2026-12'
  week: 1 | 2 | 3 | 4;
  testTitle: string;
  maxMarks: MaxMarksOption;
  marksScored: number | null; // null when isAbsent is true
  isAbsent: boolean;
  updatedAt: string;
}

export type MaterialFileType = 'PDF' | 'Doc' | 'Worksheet';

export interface StudyMaterial {
  id: string;
  title: string;
  className: ClassName;
  subject: string;
  week: 1 | 2 | 3 | 4;
  fileType: MaterialFileType;
  uploadDate: string; // YYYY-MM-DD
  summary: string;
  contentBody: string;
  externalLink?: string;
  attachmentName?: string;
  attachmentDataUrl?: string;
  uploadedBy: string;
}

export type InquiryStatus =
  | 'New Inquiry'
  | 'Demo Class Scheduled'
  | 'Fee Pending'
  | 'Confirmed';

export interface RegistrationInquiry {
  id: string;
  fullName: string;
  parentName: string;
  phone: string;
  currentGrade: ClassName | string;
  targetBatchId: string;
  subjectsInterested: string[];
  expectedJoiningDate: string; // YYYY-MM-DD
  status: InquiryStatus;
  remarks: string;
  enrolledStudentId?: string;
  createdAt: string;
}

export interface AcademicDataState {
  version: number;
  batches: Batch[];
  students: Student[];
  staff: StaffMember[];
  studentAttendance: StudentAttendanceRecord[];
  staffAttendance: StaffAttendanceRecord[];
  weeklyScores: WeeklyTestScore[];
  materials: StudyMaterial[];
  registrations: RegistrationInquiry[];
}
