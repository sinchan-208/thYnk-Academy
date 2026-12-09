export const INSTITUTE_NAME = 'thYnk. Academy';
export const INSTITUTE_SHORT_NAME = 'thYnk.Academy';
export const INSTITUTE_SUBTITLE = 'beyond rote';
export const DEMO_PUBLISHER_PIN = '123456';

export const CLASS_NAMES = [
  'Class 10 CBSE',
  'Class 10 ICSE',
  'Class 9 CBSE',
] as const;

export type ClassName = (typeof CLASS_NAMES)[number];

export const DEFAULT_SUBJECTS = [
  'Mathematics',
  'Chemistry',
  'Physics',
  'Biology',
] as const;

export type SubjectName = (typeof DEFAULT_SUBJECTS)[number];

export const WEEKS = [1, 2, 3, 4] as const;
export type WeekNumber = (typeof WEEKS)[number];

/**
 * 1 test per week (4 tests per month):
 * Week 1: Mathematics, Week 2: Chemistry, Week 3: Physics, Week 4: Biology
 */
export const WEEKLY_SUBJECT_SCHEDULE: Record<WeekNumber, SubjectName> = {
  1: 'Mathematics',
  2: 'Chemistry',
  3: 'Physics',
  4: 'Biology',
};

export const AVAILABLE_MONTHS = [
  { key: '2026-11', label: 'November 2026' },
  { key: '2026-12', label: 'December 2026' },
] as const;
